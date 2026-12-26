package io.github.skrtk98.btkeyboard

import android.content.Context
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** 端末に保存する設定。 */
class Preferences(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var layout: KeyLayout
        get() = KeyLayout.entries.find { it.name == prefs.getString("layout", null) } ?: KeyLayout.JIS
        set(value) = prefs.edit().putString("layout", value.name).apply()

    /** キーボードだけを表示するときの大きさ。並べて表示するときは、常に60%配列を使う。 */
    var compact by flag("compact")
    var keyboardOnRight by flag("keyboard_on_right")

    /** 2本指のスクロールの上下を逆にする。 */
    var reverseScroll by flag("reverse_scroll")
    var edgeScroll by flag("edge_scroll")
    var circularScroll by flag("circular_scroll")

    /** [edgeScroll] と [circularScroll] の上下を逆にする。 */
    var reverseEdgeScroll by flag("reverse_edge_scroll")

    /** 最後に表示した画面。設定画面には出さない。 */
    var mode: String?
        get() = prefs.getString("mode", null)
        set(value) = prefs.edit().putString("mode", value).apply()

    private fun flag(key: String) = object : ReadWriteProperty<Preferences, Boolean> {
        override fun getValue(thisRef: Preferences, property: KProperty<*>) = prefs.getBoolean(key, false)

        override fun setValue(thisRef: Preferences, property: KProperty<*>, value: Boolean) =
            prefs.edit().putBoolean(key, value).apply()
    }
}
