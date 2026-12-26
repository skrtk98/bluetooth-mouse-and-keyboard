package io.github.skrtk98.btkeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.SharedPreferences.Editor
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

    /** 標準を100とした割合(%)。 */
    var pointerSpeed by percent("pointer_speed")
    var acceleration by percent("acceleration")
    var scrollSpeed by percent("scroll_speed")

    var shortcutBar by flag("shortcut_bar", default = true)
    var autoReconnect by flag("auto_reconnect", default = true)

    private fun flag(key: String, default: Boolean = false) =
        stored(default, SharedPreferences::getBoolean, Editor::putBoolean, key)

    private fun percent(key: String) = stored(100, SharedPreferences::getInt, Editor::putInt, key)

    @SuppressLint("CommitPrefEdits") // put は編集途中の値を返すだけで、setValue で保存する
    private fun <T> stored(
        default: T,
        get: SharedPreferences.(String, T) -> T,
        put: Editor.(String, T) -> Editor,
        key: String,
    ) = object : ReadWriteProperty<Preferences, T> {
        override fun getValue(thisRef: Preferences, property: KProperty<*>) = prefs.get(key, default)

        override fun setValue(thisRef: Preferences, property: KProperty<*>, value: T) =
            prefs.edit().put(key, value).apply()
    }
}
