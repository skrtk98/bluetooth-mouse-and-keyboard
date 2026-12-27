package io.github.skrtk98.btkeyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import kotlin.reflect.KMutableProperty0

/** 設定に関する画面の共通部分。接続先のPCが変わったら、そのPCの設定で作り直す。 */
abstract class SettingsScreen(private val layout: Int) : Activity() {
    protected val preferences by lazy { (application as App).preferences }
    protected lateinit var list: ViewGroup
        private set
    private var pc: String? = null
    private val pcListener: () -> Unit = { recreate() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyTheme(preferences.lightTheme)
        setContentView(layout)
        pc = preferences.pc
        list = findViewById(R.id.list)
        // 作り直したときに、前のPCの値が部品に復元されて保存されるのを防ぐ。
        list.isSaveFromParentEnabled = false
        findViewById<View>(R.id.back).setOnClickListener { finish() }
    }

    override fun onStart() {
        super.onStart()
        preferences.onPcChanged = pcListener
        if (preferences.pc != pc) recreate()
    }

    override fun onStop() {
        // 次の設定画面の onStart が先に呼ばれるので、その登録を消さない。
        if (preferences.onPcChanged === pcListener) preferences.onPcChanged = null
        super.onStop()
    }
}

/** 変更はすぐに保存され、[MainActivity] に戻ったときに反映される。 */
class SettingsActivity : SettingsScreen(R.layout.activity_settings) {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        findViewById<TextView>(R.id.pc_heading).text =
            preferences.pcName?.let { getString(R.string.setting_pc, it) } ?: getString(R.string.setting_no_pc)
        bindChoice(R.id.layout, preferences::layout, R.id.layout_jis to KeyLayout.JIS, R.id.layout_us to KeyLayout.US)
        bindChoice(R.id.os, preferences::mac, R.id.os_windows to false, R.id.os_mac to true)
        findViewById<View>(R.id.edit_shortcuts).setOnClickListener {
            startActivity(Intent(this, ShortcutsActivity::class.java))
        }

        val reverseEdge = findViewById<View>(R.id.reverse_edge_scroll)
        fun updateReverseEdge() {
            reverseEdge.isEnabled = preferences.edgeScroll || preferences.circularScroll
        }
        bindSwitch(R.id.reverse_scroll, preferences::reverseScroll)
        bindSwitch(R.id.edge_scroll, preferences::edgeScroll, ::updateReverseEdge)
        bindSwitch(R.id.circular_scroll, preferences::circularScroll, ::updateReverseEdge)
        bindSwitch(R.id.reverse_edge_scroll, preferences::reverseEdgeScroll)
        updateReverseEdge()

        bindPercent(R.id.pointer_speed, R.id.pointer_speed_value, preferences::pointerSpeed, SPEEDS)
        bindPercent(R.id.acceleration, R.id.acceleration_value, preferences::acceleration, ACCELERATIONS)
        bindPercent(R.id.scroll_speed, R.id.scroll_speed_value, preferences::scrollSpeed, SPEEDS)

        bindChoice(R.id.size, preferences::compact, R.id.size_full to false, R.id.size_compact to true)
        bindChoice(
            R.id.position, preferences::keyboardPosition,
            R.id.position_left to KeyboardPosition.LEFT,
            R.id.position_right to KeyboardPosition.RIGHT,
            R.id.position_divided to KeyboardPosition.DIVIDED,
        ) {
            // 幅は位置ごとに保存しているので、選んだ位置の値を表示する。
            findViewById<SeekBar>(R.id.keyboard_width).progress = preferences.keyboardWidth / WIDTHS.step
        }
        bindPercent(R.id.keyboard_width, R.id.keyboard_width_value, preferences::keyboardWidth, WIDTHS)
        findViewById<View>(R.id.edit_gamepad).setOnClickListener {
            startActivity(Intent(this, GamepadEditActivity::class.java))
        }
        bindSwitch(R.id.shortcut_bar, preferences::shortcutBar)
        bindChoice(R.id.theme, preferences::lightTheme, R.id.theme_dark to false, R.id.theme_light to true) {
            recreate()
        }
        bindSwitch(R.id.haptics, preferences::haptics)
        bindChoice(
            R.id.dim, preferences::dimAfter,
            R.id.dim_never to 0, R.id.dim_30s to 30, R.id.dim_1m to 60, R.id.dim_5m to 300,
        )
        bindSwitch(R.id.auto_reconnect, preferences::autoReconnect)
    }

    /** [range] の刻みで選ぶ。 */
    private fun bindPercent(id: Int, valueId: Int, property: KMutableProperty0<Int>, range: IntProgression) {
        val value = findViewById<TextView>(valueId)
        value.text = getString(R.string.percent, property.get())
        findViewById<SeekBar>(id).run {
            min = range.first / range.step
            max = range.last / range.step
            progress = property.get() / range.step
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    property.set(progress * range.step)
                    value.text = getString(R.string.percent, property.get())
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
            })
        }
    }

    private fun <T> bindChoice(
        id: Int,
        property: KMutableProperty0<T>,
        vararg choices: Pair<Int, T>,
        onChange: () -> Unit = {},
    ) {
        findViewById<RadioGroup>(id).run {
            choices.find { it.second == property.get() }?.let { check(it.first) }
            setOnCheckedChangeListener { _, selected ->
                property.set(choices.first { it.first == selected }.second)
                onChange()
            }
        }
    }

    private fun bindSwitch(id: Int, property: KMutableProperty0<Boolean>, onChange: () -> Unit = {}) {
        findViewById<Switch>(id).run {
            isChecked = property.get()
            setOnCheckedChangeListener { _, checked ->
                property.set(checked)
                onChange()
            }
        }
    }

    private companion object {
        val SPEEDS = 25..300 step 25
        val ACCELERATIONS = 0..200 step 25
        val WIDTHS = 50..80 step 5
    }
}
