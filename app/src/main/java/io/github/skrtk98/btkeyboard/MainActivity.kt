package io.github.skrtk98.btkeyboard

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import io.github.skrtk98.btkeyboard.HidDevice.State

@SuppressLint("MissingPermission") // Bluetooth の API は hasPermission() の確認後にだけ呼ぶ
class MainActivity : Activity(), HidDevice.Listener {
    private enum class Mode(val button: Int) {
        KEYBOARD(R.id.mode_keyboard),
        MOUSE(R.id.mode_mouse),
        SPLIT(R.id.mode_split),
        GAMEPAD(R.id.mode_gamepad),
        JOYSTICK(R.id.mode_joystick),
    }

    private val preferences by lazy { (application as App).preferences }
    private lateinit var adapter: BluetoothAdapter
    private lateinit var hid: HidDevice

    private var mode = Mode.KEYBOARD
    private var lightTheme = false
    private val dim = Runnable { setBrightness(DIM_BRIGHTNESS) }

    private lateinit var status: TextView
    private lateinit var action: Button
    private lateinit var pair: Button
    private lateinit var shortcuts: ShortcutBar
    private lateinit var panes: ViewGroup
    private lateinit var keyboard: KeyboardView
    private lateinit var trackpad: TrackpadView
    private lateinit var controller: ControllerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lightTheme = preferences.lightTheme
        applyTheme(lightTheme)
        setContentView(R.layout.activity_main)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        status = findViewById(R.id.status)
        action = findViewById(R.id.action)
        pair = findViewById(R.id.pair)
        shortcuts = findViewById(R.id.shortcuts)
        panes = findViewById(R.id.panes)
        keyboard = findViewById(R.id.keyboard)
        trackpad = findViewById(R.id.trackpad)
        controller = findViewById(R.id.controller)

        adapter = (application as App).adapter
        hid = (application as App).hid

        keyboard.onReport = hid::sendKeyboard
        trackpad.onReport = { report ->
            // ボタンを押さずにポインターを動かしただけなら、修飾キーと組み合わせたとはみなさない。
            // 移動のないレポートは、ボタンを押した・離した、またはスクロールしたことを示す。
            val onlyMoved = report.buttons == 0 && (report.dx != 0 || report.dy != 0)
            if (!onlyMoved) keyboard.onMouseUsed()
            hid.sendMouse(report)
        }
        controller.onReport = hid::sendController
        shortcuts.onChange = { keys ->
            // 押すボタンが替わるときも、前のキーを必ず離す。
            keyboard.setShortcut(keys?.takeUnless { it.consumer })
            hid.sendConsumer(keys?.takeIf { it.consumer }?.usage ?: 0)
        }
        findViewById<View>(R.id.settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        for (mode in Mode.entries) findViewById<View>(mode.button).setOnClickListener { show(mode) }
        savedInstanceState?.let { controller.throttle = it.getInt(KEY_THROTTLE) }
        show(Mode.entries.find { it.name == preferences.mode } ?: Mode.KEYBOARD)
        status.setOnClickListener { chooseDevice() }
        action.setOnClickListener { onAction() }
        pair.setOnClickListener { startPairing() }

        if (!hasPermission()) requestPermissions(PERMISSIONS + OPTIONAL_PERMISSIONS, REQUEST_PERMISSIONS)
    }

    override fun onStart() {
        super.onStart()
        if (preferences.lightTheme != lightTheme) recreate()
        applySettings()
        hid.listener = this
        keyboard.leds = hid.leds
        if (hasPermission()) hid.resumeReconnecting()
        startService()
    }

    /** 配色を変えて作り直しても、スロットルの位置を保つ。 */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_THROTTLE, controller.throttle)
    }

    override fun onStop() {
        hid.listener = null
        super.onStop()
    }

    override fun onPause() {
        // ダイアログや通知に操作が移ったとき、PC側でキーが押されたままになるのを防ぐ。
        releaseAll()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
        wakeScreen()
        if (hasFocus) scheduleDim()
    }

    /** 暗くなった後の最初のタッチも、そのまま入力として扱う。 */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> wakeScreen()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> scheduleDim()
        }
        return super.dispatchTouchEvent(event)
    }

    private fun wakeScreen() {
        window.decorView.removeCallbacks(dim)
        setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
    }

    private fun scheduleDim() {
        window.decorView.removeCallbacks(dim)
        val seconds = preferences.dimAfter
        if (seconds > 0 && hasWindowFocus()) window.decorView.postDelayed(dim, seconds * 1000L)
    }

    private fun setBrightness(brightness: Float) {
        val attributes = window.attributes
        if (attributes.screenBrightness == brightness) return
        attributes.screenBrightness = brightness
        window.attributes = attributes
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, results: IntArray) {
        if (requestCode == REQUEST_PERMISSIONS) startService()
    }

    private fun startService() {
        if (hasPermission()) HidService.start(this)
        render()
    }

    private fun releaseAll() {
        shortcuts.releaseAll()
        keyboard.releaseAll()
        trackpad.releaseAll()
        controller.releaseAll()
    }

    private fun onAction() {
        when {
            !hasPermission() -> askPermissionAgain()
            !adapter.isEnabled -> startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            else -> when (hid.state) {
                State.Stopped, State.Unsupported -> startService()
                State.Ready -> chooseDevice()
                State.RegisterFailed -> hid.register()
                is State.Connecting, is State.Reconnecting, is State.Connected -> hid.disconnect()
                else -> Unit
            }
        }
    }

    /** 権限を二度拒否されるとシステムのダイアログは出なくなるので、設定画面を開く。 */
    private fun askPermissionAgain() {
        if (PERMISSIONS.any(::shouldShowRequestPermissionRationale)) {
            requestPermissions(PERMISSIONS, REQUEST_PERMISSIONS)
        } else {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
        }
    }

    @Suppress("DEPRECATION") // 代替の Activity Result API は AndroidX にしかない
    private fun startPairing() {
        hid.stopReconnecting()
        startActivityForResult(
            Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, DISCOVERABLE_SECONDS),
            REQUEST_DISCOVERABLE,
        )
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQUEST_DISCOVERABLE || resultCode == RESULT_CANCELED) return
        // ColorOS などでは、許可した直後に設定アプリが検出可能状態を解除してしまう。
        keyboard.postDelayed({ if (!isDestroyed) showPairingHint() }, SCAN_MODE_CHECK_DELAY_MS)
    }

    private fun showPairingHint() {
        if (adapter.scanMode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE) {
            toast(getString(R.string.pairing_hint, adapter.name))
            return
        }
        AlertDialog.Builder(this)
            .setMessage(getString(R.string.pairing_via_settings, adapter.name))
            .setPositiveButton(R.string.open_settings) { _, _ ->
                startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun chooseDevice() {
        val devices = adapter.bondedDevices.sortedByDescending { it.isComputer() }
        if (devices.isEmpty()) {
            toast(getString(R.string.no_paired_devices))
            return
        }
        val current = hid.state.device
        AlertDialog.Builder(this)
            .setTitle(R.string.choose_device)
            .setSingleChoiceItems(
                devices.map { it.displayName() }.toTypedArray(), devices.indexOf(current),
            ) { dialog, i ->
                dialog.dismiss()
                releaseAll()
                hid.switchTo(devices[i])
            }
            .show()
    }

    override fun onStateChanged(state: State) {
        // 切断時にPC側ではすべて離されるため、固定した修飾キーなどの表示もそろえる。
        if (state !is State.Connected) {
            releaseAll()
        } else {
            // PCごとの設定に切り替える。
            applySettings()
        }
        if (state is State.Connected && controller.visibility == View.VISIBLE) controller.sendCurrent()
        render()
    }

    override fun onLeds(leds: Int) {
        keyboard.leds = leds
    }

    override fun onConnectFailed() = toast(getString(R.string.connect_failed))

    private fun render() {
        val state = hid.state
        status.text = when {
            !hasPermission() -> getString(R.string.status_no_permission)
            !adapter.isEnabled -> getString(R.string.status_bluetooth_off)
            else -> when (state) {
                State.Stopped -> getString(R.string.status_stopped)
                State.Registering -> getString(R.string.status_registering)
                State.Unsupported -> getString(R.string.status_unsupported)
                State.RegisterFailed -> getString(R.string.status_register_failed)
                State.Ready -> getString(R.string.status_ready)
                is State.Connecting -> getString(R.string.status_connecting, state.device.displayName())
                is State.Reconnecting -> getString(R.string.status_reconnecting, state.device.displayName())
                is State.Connected -> getString(R.string.status_connected, state.device.displayName())
            }
        }
        // 接続先があるときは、PC名を押して別のPCに切り替えられる。
        val canSwitch = hasPermission() && adapter.isEnabled && state.device != null
        status.isClickable = canSwitch
        status.setCompoundDrawablesRelativeWithIntrinsicBounds(
            0, 0, if (canSwitch) R.drawable.ic_expand else 0, 0,
        )
        action.setText(
            when {
                !hasPermission() -> R.string.allow
                !adapter.isEnabled -> R.string.turn_on
                state == State.Stopped -> R.string.start
                state == State.RegisterFailed || state == State.Unsupported -> R.string.retry
                state is State.Reconnecting -> R.string.stop
                state is State.Connecting || state is State.Connected -> R.string.disconnect
                else -> R.string.connect
            },
        )
        pair.visibility = if (state == State.Ready || state is State.Reconnecting) View.VISIBLE else View.GONE
    }

    /** 設定画面での変更を反映する。 */
    private fun applySettings() {
        applyLayout()
        trackpad.options = TrackpadGestures.Options(
            reverseScroll = preferences.reverseScroll,
            edgeScroll = preferences.edgeScroll,
            circularScroll = preferences.circularScroll,
            reverseEdgeScroll = preferences.reverseEdgeScroll,
            pointerSpeed = preferences.pointerSpeed / 100f,
            acceleration = preferences.acceleration / 100f,
            scrollSpeed = preferences.scrollSpeed / 100f,
        )
        shortcuts.buttons = preferences.shortcuts.map {
            ShortcutBar.Button(it.label(this, preferences), it.keys(preferences.mac))
        }
        showShortcuts()
        for (view in listOf(shortcuts, keyboard, trackpad, controller)) {
            view.isHapticFeedbackEnabled = preferences.haptics
        }
        keyboard.setWeight(preferences.keyboardWidth)
        trackpad.setWeight(100 - preferences.keyboardWidth)
        panes.bringChildToFront(if (preferences.keyboardOnRight) keyboard else trackpad)
    }

    private fun View.setWeight(weight: Int) {
        layoutParams = (layoutParams as LinearLayout.LayoutParams).also { it.weight = weight.toFloat() }
    }

    private fun showShortcuts() = shortcuts.show(
        preferences.shortcutBar && shortcuts.buttons.isNotEmpty() && mode != Mode.GAMEPAD && mode != Mode.JOYSTICK,
    )

    private fun applyLayout() =
        keyboard.setLayout(preferences.layout, preferences.compact || mode == Mode.SPLIT)

    /**
     * 固定した修飾キーは、配列が変わらない限り切り替えても保つ。
     * Ctrl を固定してからマウスの画面でクリックする、といった操作ができる。
     */
    private fun show(mode: Mode) {
        this.mode = mode
        shortcuts.releaseAll()
        showShortcuts()
        trackpad.releaseAll()
        controller.releaseAll()
        val split = mode == Mode.SPLIT
        keyboard.show(split || mode == Mode.KEYBOARD)
        trackpad.show(split || mode == Mode.MOUSE)
        if (keyboard.visibility == View.VISIBLE) applyLayout()
        val shown = when (mode) {
            Mode.GAMEPAD -> Controller.GAMEPAD
            Mode.JOYSTICK -> Controller.JOYSTICK
            else -> null
        }
        controller.show(shown != null)
        panes.show(shown == null)
        if (shown != null) {
            controller.controller = shown
            controller.contentDescription =
                getString(if (shown == Controller.GAMEPAD) R.string.gamepad_description else R.string.joystick_description)
            controller.sendCurrent()
        }
        for (m in Mode.entries) findViewById<View>(m.button).isSelected = m == mode
        preferences.mode = mode.name
    }

    private fun View.show(visible: Boolean) {
        visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.run {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    private fun hasPermission() =
        PERMISSIONS.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun BluetoothDevice.isComputer() =
        bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.COMPUTER

    private companion object {
        const val DIM_BRIGHTNESS = 0.01f
        const val KEY_THROTTLE = "throttle"
        const val REQUEST_PERMISSIONS = 1
        const val REQUEST_DISCOVERABLE = 2
        const val SCAN_MODE_CHECK_DELAY_MS = 1000L
        const val DISCOVERABLE_SECONDS = 120

        val PERMISSIONS: Array<String> =
            if (Build.VERSION.SDK_INT >= 31) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_SCAN,
                )
            } else {
                emptyArray()
            }

        /** 拒否されても動作する権限。通知から「終了」できるようになる。 */
        val OPTIONAL_PERMISSIONS: Array<String> =
            if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()
    }
}
