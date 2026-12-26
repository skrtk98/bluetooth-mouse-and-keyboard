package io.github.skrtk98.btkeyboard

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log

/**
 * スマホを Bluetooth HID のキーボード・マウス・ゲームコントローラーとして登録し、PCとの接続とレポート送信を受け持つ。
 * すべてメインスレッドで動く。呼び出し側が BLUETOOTH_CONNECT 権限を確認してから [start] すること。
 */
@SuppressLint("MissingPermission")
class HidDevice(
    private val context: Context,
    private val adapter: BluetoothAdapter,
    private val autoReconnect: () -> Boolean,
) {
    interface Listener {
        fun onStateChanged(state: State)
        fun onLeds(leds: Int)
        fun onConnectFailed()
    }

    sealed interface State {
        data object Stopped : State
        data object Unsupported : State
        data object Registering : State
        data object RegisterFailed : State
        data object Ready : State
        data class Connecting(val device: BluetoothDevice) : State

        /** 切れた接続を自動でつなぎ直している。接続を試している間と、次に試すまでの間の両方を含む。 */
        data class Reconnecting(val device: BluetoothDevice) : State
        data class Connected(val device: BluetoothDevice) : State
    }

    /** 画面が表示されている間だけ設定される。 */
    var listener: Listener? = null

    /** PCから通知された LED の状態。 */
    var leds = 0
        private set(value) {
            field = value
            listener?.onLeds(value)
        }

    var state: State = State.Stopped
        private set(value) {
            if (field == value) return
            field = value
            Log.i(TAG, "state: ${value::class.simpleName}")
            if (value !is State.Connected) leds = 0
            listener?.onStateChanged(value)
        }

    private val handler = Handler(Looper.getMainLooper())
    private var hid: BluetoothHidDevice? = null
    private var proxyListener: ProxyListener? = null
    private var session: Session? = null
    private val prefs = context.getSharedPreferences("hid", Context.MODE_PRIVATE)

    /** 直近の状態。ホストからの GET_REPORT に応答するために保持する。 */
    private var lastKeyboard = ByteArray(KeyboardReport.SIZE)
    private var lastConsumer = 0
    private var lastButtons = 0
    private val lastController = Controller.entries.associateWith { ControllerReport(it) }.toMutableMap()

    private sealed interface Pending
    private class KeyboardPending(val report: ByteArray) : Pending
    private class ConsumerPending(val usage: Int) : Pending
    private class MousePending(val report: MouseReport) : Pending
    private class ControllerPending(val report: ControllerReport) : Pending

    private val queue = ArrayDeque<Pending>()
    private var retries = 0
    private val flush = Runnable { flushQueue() }

    /** 自動でつなぎ直す相手。ユーザーが切断したり、別のPCを選んだりしたら null にする。 */
    private var reconnectTarget: BluetoothDevice? = null
    private val backoff = ReconnectBackoff()
    private val reconnectAttempt = Runnable { tryReconnect() }

    /** ユーザーの操作で切断している。 */
    private var disconnecting = false

    /** 開始ごとに作り直し、停止前の要求に対する遅れた応答を無視する。 */
    private inner class ProxyListener : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (proxyListener !== this) {
                adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
                return
            }
            hid = proxy as BluetoothHidDevice
            register()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (proxyListener !== this) return
            hid = null
            session = null
            clearQueue()
            forgetReconnect()
            state = State.Registering
        }
    }

    /** 登録ごとに作り直し、解除済みの登録に対する遅れた通知を無視する。 */
    private inner class Session : BluetoothHidDevice.Callback() {
        private val active get() = session === this

        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            if (!active) return
            if (registered) {
                state = State.Ready
                reconnect()
            } else {
                clearQueue()
                forgetReconnect()
                state = State.RegisterFailed
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, newState: Int) {
            if (!active) return
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    clearQueue()
                    forgetReconnect()
                    disconnecting = false
                    state = State.Connected(device)
                    prefs.edit().putString(PREF_LAST_DEVICE, device.address).apply()
                }
                BluetoothProfile.STATE_CONNECTING ->
                    if (state !is State.Reconnecting) state = State.Connecting(device)
                BluetoothProfile.STATE_DISCONNECTED -> {
                    val current = state
                    if (current is State.Connecting && current.device == device) {
                        state = State.Ready
                        listener?.onConnectFailed()
                    } else if (current is State.Connected && current.device == device) {
                        clearQueue()
                        if (!disconnecting && autoReconnect()) {
                            backoff.start(SystemClock.elapsedRealtime())
                            reconnectTarget = device
                            scheduleReconnect(device)
                        } else {
                            state = State.Ready
                        }
                    } else if (current is State.Reconnecting && current.device == device) {
                        scheduleReconnect(device)
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            if (!active) return
            val report = when {
                type != BluetoothHidDevice.REPORT_TYPE_INPUT -> null
                id.toInt() == KeyboardReport.ID -> lastKeyboard
                id.toInt() == ConsumerReport.ID -> ConsumerReport.toBytes(lastConsumer)
                id.toInt() == MouseReport.ID -> MouseReport(lastButtons).toBytes()
                else -> lastController.values.find { it.controller.id == id.toInt() }?.toBytes()
            }
            if (report != null) {
                hid?.replyReport(device, type, id, report)
            } else {
                hid?.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
            }
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
            if (!active) return
            hid?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
            if (type == BluetoothHidDevice.REPORT_TYPE_OUTPUT) onOutput(data)
        }

        override fun onInterruptData(device: BluetoothDevice, reportId: Byte, data: ByteArray) =
            onOutput(data)

        private fun onOutput(data: ByteArray) {
            if (active && data.isNotEmpty()) leds = data[0].toInt()
        }
    }

    fun start() {
        if (proxyListener != null) return
        val listener = ProxyListener().also { proxyListener = it }
        state = State.Registering
        if (!adapter.getProfileProxy(context, listener, BluetoothProfile.HID_DEVICE)) {
            proxyListener = null
            state = State.Unsupported
        }
    }

    fun stop() {
        if (proxyListener == null) return
        proxyListener = null
        session = null
        clearQueue()
        forgetReconnect()
        hid?.let {
            it.unregisterApp()
            adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, it)
        }
        hid = null
        state = State.Stopped
    }

    fun register() {
        val hid = hid ?: return
        state = State.Registering
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "BT Keyboard & Mouse",
            "Bluetooth keyboard, mouse and game controllers",
            "BT Keyboard & Mouse",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HidDescriptor.BYTES,
        )
        val session = Session().also { session = it }
        if (!hid.registerApp(sdp, null, null, context.mainExecutor, session)) {
            state = State.RegisterFailed
        }
    }

    /** 前回接続したPCがペアリング済みのままなら、つなぎ直す。 */
    private fun reconnect() {
        val address = prefs.getString(PREF_LAST_DEVICE, null) ?: return
        val device = adapter.bondedDevices.find { it.address == address } ?: return
        if (autoReconnect()) startReconnecting(device) else connect(device)
    }

    private fun startReconnecting(device: BluetoothDevice) {
        backoff.start(SystemClock.elapsedRealtime())
        reconnectTarget = device
        state = State.Reconnecting(device)
        tryReconnect()
    }

    private fun tryReconnect() {
        val device = (state as? State.Reconnecting)?.device ?: return
        handler.removeCallbacks(reconnectAttempt)
        if (!autoReconnect() || device.bondState != BluetoothDevice.BOND_BONDED) return stopReconnecting()
        if (hid?.connect(device) == true) {
            Log.i(TAG, "reconnecting")
            // 失敗しても通知されないことがあるので、時間を置いて次を予約しておく。
            scheduleReconnect(device, ATTEMPT_TIMEOUT_MS)
        } else {
            scheduleReconnect(device)
        }
    }

    /** [wait] は、今の試行の結果を待つ時間。 */
    private fun scheduleReconnect(device: BluetoothDevice, wait: Long = 0) {
        handler.removeCallbacks(reconnectAttempt)
        val delay = backoff.nextDelay(SystemClock.elapsedRealtime())
        if (delay == null) {
            // reconnectTarget は残し、次に画面を開いたときに再開する。
            state = State.Ready
        } else {
            state = State.Reconnecting(device)
            handler.postDelayed(reconnectAttempt, wait + delay)
        }
    }

    private fun forgetReconnect() {
        reconnectTarget = null
        handler.removeCallbacks(reconnectAttempt)
    }

    /** ペアリングを始めるときなど、自動の再接続をやめる。試行中の接続も取り消す。 */
    fun stopReconnecting() {
        forgetReconnect()
        val device = (state as? State.Reconnecting)?.device ?: return
        state = State.Ready
        hid?.disconnect(device)
    }

    /** 画面を開いたときに呼ぶ。再接続の途中か、時間切れでやめた後なら、すぐに試し直す。 */
    fun resumeReconnecting() {
        val device = reconnectTarget ?: return
        if (!autoReconnect()) return stopReconnecting()
        if (state == State.Ready || state is State.Reconnecting) startReconnecting(device)
    }

    fun connect(device: BluetoothDevice) {
        val hid = hid ?: return
        if (state != State.Ready) return
        forgetReconnect()
        state = State.Connecting(device)
        if (!hid.connect(device)) {
            state = State.Ready
            listener?.onConnectFailed()
        }
    }

    fun disconnect() {
        val device = when (val s = state) {
            is State.Connected -> s.device
            is State.Connecting -> s.device
            is State.Reconnecting -> return stopReconnecting()
            else -> return
        }
        disconnecting = state is State.Connected
        // 自分で切るときは「接続できませんでした」を出さない。
        if (state is State.Connecting) state = State.Ready
        hid?.disconnect(device)
    }

    fun sendKeyboard(report: ByteArray) {
        lastKeyboard = report
        enqueue(KeyboardPending(report))
    }

    /** [usage] のキーを押す。0 なら離す。 */
    fun sendConsumer(usage: Int) {
        lastConsumer = usage
        enqueue(ConsumerPending(usage))
    }

    fun sendMouse(report: MouseReport) {
        lastButtons = report.buttons
        // 送信が詰まっている間の移動はまとめる。古い移動が溜まるとポインターが遅れて動く。
        val merged = (queue.lastOrNull() as? MousePending)?.report?.mergeOrNull(report)
        if (merged != null) queue[queue.lastIndex] = MousePending(merged) else enqueue(MousePending(report))
    }

    fun sendController(report: ControllerReport) {
        lastController[report.controller] = report
        // 絶対値なので、送信が詰まっている間は最新の軸の値だけを送ればよい。
        val replaces = (queue.lastOrNull() as? ControllerPending)?.report?.let(report::canReplace) == true
        if (replaces) queue[queue.lastIndex] = ControllerPending(report) else enqueue(ControllerPending(report))
    }

    private fun enqueue(pending: Pending) {
        if (state !is State.Connected) return
        queue.addLast(pending)
        if (queue.size == 1) flushQueue()
    }

    private fun BluetoothHidDevice.send(device: BluetoothDevice, pending: Pending) = when (pending) {
        is KeyboardPending -> sendReport(device, KeyboardReport.ID, pending.report)
        is ConsumerPending -> sendReport(device, ConsumerReport.ID, ConsumerReport.toBytes(pending.usage))
        is MousePending -> sendReport(device, MouseReport.ID, pending.report.toBytes())
        is ControllerPending -> sendReport(device, pending.report.controller.id, pending.report.toBytes())
    }

    /**
     * 送信に失敗したレポートを捨てると、PC側でキーが押されたままになる。
     * 順序を保って再送し、それでも送れなければ接続を切ってPC側に全キーを離させる。
     */
    private fun flushQueue() {
        val device = (state as? State.Connected)?.device ?: return clearQueue()
        while (queue.isNotEmpty()) {
            if (hid?.send(device, queue.first()) != true) {
                if (++retries > MAX_RETRIES) {
                    Log.w(TAG, "sendReport keeps failing; disconnecting")
                    clearQueue()
                    hid?.disconnect(device)
                } else {
                    handler.postDelayed(flush, RETRY_DELAY_MS)
                }
                return
            }
            retries = 0
            queue.removeFirst()
        }
    }

    private fun clearQueue() {
        handler.removeCallbacks(flush)
        queue.clear()
        retries = 0
    }

    private companion object {
        const val PREF_LAST_DEVICE = "last_device"
        const val TAG = "HidDevice"
        const val RETRY_DELAY_MS = 10L
        const val MAX_RETRIES = 100
        const val ATTEMPT_TIMEOUT_MS = 8_000L
    }
}
