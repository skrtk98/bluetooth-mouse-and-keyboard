package io.github.skrtk98.btkeyboard

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.TextView

/** ゲームパッドの部品の位置と大きさを変える画面。[MainActivity] と同じ広さで表示し、変更はすぐに保存する。 */
class GamepadEditActivity : Activity() {
    private val preferences by lazy { (application as App).preferences }
    private lateinit var gamepad: ControllerView
    private var dialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyTheme(preferences.lightTheme)
        setContentView(R.layout.activity_gamepad_edit)
        gamepad = findViewById(R.id.gamepad)
        gamepad.placements = preferences.gamepadLayout
        gamepad.onEdit = ::save
        findViewById<View>(R.id.back).setOnClickListener { finish() }
        findViewById<View>(R.id.smaller).setOnClickListener { resize(-GamepadLayout.SCALES.step) }
        findViewById<View>(R.id.larger).setOnClickListener { resize(GamepadLayout.SCALES.step) }
        findViewById<View>(R.id.reset).setOnClickListener { confirmReset() }
        render()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        super.onDestroy()
    }

    private fun save() {
        preferences.gamepadLayout = gamepad.placements
        render()
    }

    private fun resize(change: Int) {
        gamepad.resizeSelected(gamepad.selectedScale + change)
        save()
    }

    private fun render() {
        val scale = gamepad.selectedScale
        val selected = gamepad.selected != null
        findViewById<TextView>(R.id.scale).text = if (selected) getString(R.string.percent, scale) else ""
        findViewById<View>(R.id.smaller).isEnabled = selected && scale > GamepadLayout.SCALES.first
        findViewById<View>(R.id.larger).isEnabled = selected && scale < GamepadLayout.SCALES.last
        findViewById<View>(R.id.reset).isEnabled = gamepad.placements.isNotEmpty()
    }

    private fun confirmReset() {
        dialog = AlertDialog.Builder(this)
            .setMessage(R.string.gamepad_reset_confirm)
            .setPositiveButton(R.string.reset) { _, _ ->
                gamepad.placements = emptyMap()
                save()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
