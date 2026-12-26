package io.github.skrtk98.btkeyboard

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import kotlin.reflect.KMutableProperty0

/** 変更はすぐに保存され、[MainActivity] に戻ったときに反映される。 */
class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        findViewById<View>(R.id.back).setOnClickListener { finish() }

        val preferences = (application as App).preferences
        bindChoice(R.id.layout, if (preferences.layout == KeyLayout.JIS) R.id.layout_jis else R.id.layout_us) {
            preferences.layout = if (it == R.id.layout_jis) KeyLayout.JIS else KeyLayout.US
        }
        bindChoice(R.id.size, if (preferences.compact) R.id.size_compact else R.id.size_full) {
            preferences.compact = it == R.id.size_compact
        }
        bindChoice(R.id.position, if (preferences.keyboardOnRight) R.id.position_right else R.id.position_left) {
            preferences.keyboardOnRight = it == R.id.position_right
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

        bindPercent(R.id.pointer_speed, R.id.pointer_speed_value, preferences::pointerSpeed, MIN_SPEED..MAX_SPEED)
        bindPercent(R.id.acceleration, R.id.acceleration_value, preferences::acceleration, 0..MAX_ACCELERATION)
        bindPercent(R.id.scroll_speed, R.id.scroll_speed_value, preferences::scrollSpeed, MIN_SPEED..MAX_SPEED)
        bindSwitch(R.id.shortcut_bar, preferences::shortcutBar)
        bindSwitch(R.id.auto_reconnect, preferences::autoReconnect)
    }

    /** 25%刻みで選ぶ。 */
    private fun bindPercent(id: Int, valueId: Int, property: KMutableProperty0<Int>, range: IntRange) {
        val value = findViewById<TextView>(valueId)
        value.text = getString(R.string.percent, property.get())
        findViewById<SeekBar>(id).run {
            min = range.first / PERCENT_STEP
            max = range.last / PERCENT_STEP
            progress = property.get() / PERCENT_STEP
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    property.set(progress * PERCENT_STEP)
                    value.text = getString(R.string.percent, property.get())
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
            })
        }
    }

    private fun bindChoice(id: Int, checked: Int, onChange: (Int) -> Unit) {
        findViewById<RadioGroup>(id).run {
            check(checked)
            setOnCheckedChangeListener { _, selected -> onChange(selected) }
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
        const val PERCENT_STEP = 25
        const val MIN_SPEED = 25
        const val MAX_SPEED = 300
        const val MAX_ACCELERATION = 200
    }
}
