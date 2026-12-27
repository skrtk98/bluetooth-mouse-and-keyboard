package io.github.skrtk98.btkeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.SharedPreferences.Editor
import java.util.Locale
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * 端末に保存する設定。PCごとの設定は、[selectPc] で選んだPCのものを読み書きする。
 * PCに一度も接続していない間は、PC名を付けずに保存し、最初に接続したPCへ引き継ぐ。
 */
class Preferences(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val pcKeys = mutableListOf<String>()

    /** 最後に接続したPCのアドレス。 */
    var pc: String? = prefs.getString("pc", null)
        private set
    val pcName: String? get() = pc?.let { prefs.getString("$it/name", null) }

    /** 画面が表示されている間だけ設定される。 */
    var onPcChanged: (() -> Unit)? = null

    // PCごとの設定
    private var layoutName by text("layout", KeyLayout.JIS.name, perPc = true)
    var layout: KeyLayout
        get() = KeyLayout.entries.find { it.name == layoutName } ?: KeyLayout.JIS
        set(value) {
            layoutName = value.name
        }
    var mac by flag("mac", perPc = true)

    private var shortcutIds by text("shortcuts", Shortcut.format(Shortcut.DEFAULT), perPc = true)
    var shortcuts: List<Shortcut>
        get() = Shortcut.parse(shortcutIds)
        set(value) {
            shortcutIds = Shortcut.format(value)
        }

    /** 標準を100とした割合(%)。 */
    var pointerSpeed by number("pointer_speed", 100, perPc = true)
    var acceleration by number("acceleration", 100, perPc = true)
    var scrollSpeed by number("scroll_speed", 100, perPc = true)

    /** 2本指のスクロールの上下を逆にする。 */
    var reverseScroll by flag("reverse_scroll", perPc = true)
    var edgeScroll by flag("edge_scroll", perPc = true)
    var circularScroll by flag("circular_scroll", perPc = true)

    /** [edgeScroll] と [circularScroll] の上下を逆にする。 */
    var reverseEdgeScroll by flag("reverse_edge_scroll", perPc = true)

    // すべてのPCに共通の設定
    /** キーボードだけを表示するときの大きさ。並べて表示するときは、常に60%配列を使う。 */
    var compact by flag("compact")

    /** 左右の2択だったときの設定。[keyboardPosition] を選ぶまで使う。 */
    private val keyboardOnRight by flag("keyboard_on_right")
    private var positionName by text("keyboard_position", "")
    var keyboardPosition: KeyboardPosition
        get() = KeyboardPosition.entries.find { it.name == positionName }
            ?: if (keyboardOnRight) KeyboardPosition.RIGHT else KeyboardPosition.LEFT
        set(value) {
            positionName = value.name
        }

    /** 幅が全配置で共通だったときの設定。[keyboardWidth] を配置ごとに変えるまで使う。 */
    private val commonKeyboardWidth by number("keyboard_width", 65)

    /** 並べて表示するときの、キーボードの幅の割合(%)。[keyboardPosition] ごとに保存する。 */
    var keyboardWidth: Int
        get() = prefs.getInt(keyboardWidthKey, commonKeyboardWidth)
        set(value) = prefs.edit().putInt(keyboardWidthKey, value).apply()
    private val keyboardWidthKey get() = "keyboard_width_${keyboardPosition.name.lowercase(Locale.ROOT)}"
    var shortcutBar by flag("shortcut_bar", default = true)
    var lightTheme by flag("light_theme")
    var haptics by flag("haptics", default = true)

    /** 操作がないときに画面を暗くするまでの秒数。0 なら暗くしない。 */
    var dimAfter by number("dim_after", 0)
    private var gamepadPlacements by text("gamepad_layout", "")
    var gamepadLayout: Map<String, Placement>
        get() = GamepadLayout.parse(gamepadPlacements)
        set(value) {
            gamepadPlacements = GamepadLayout.format(value)
        }
    var autoReconnect by flag("auto_reconnect", default = true)

    /** 最後に表示した画面。設定画面には出さない。 */
    var mode: String?
        get() = prefs.getString("mode", null)
        set(value) = prefs.edit().putString("mode", value).apply()

    /** 初めてのPCには、それまで使っていた設定を引き継ぐ。 */
    fun selectPc(address: String, name: String) {
        val editor = prefs.edit().putString("$address/name", name).putString("pc", address)
        if (!prefs.contains("$address/name")) {
            val all = prefs.all
            for (key in pcKeys) {
                when (val value = all[pcKey(key)]) {
                    is Boolean -> editor.putBoolean("$address/$key", value)
                    is Int -> editor.putInt("$address/$key", value)
                    is String -> editor.putString("$address/$key", value)
                }
            }
        }
        editor.apply()
        if (address == pc) return
        pc = address
        onPcChanged?.invoke()
    }

    private fun pcKey(key: String) = pc?.let { "$it/$key" } ?: key

    private fun flag(key: String, default: Boolean = false, perPc: Boolean = false) =
        stored(key, default, perPc, SharedPreferences::getBoolean, Editor::putBoolean)

    private fun number(key: String, default: Int, perPc: Boolean = false) =
        stored(key, default, perPc, SharedPreferences::getInt, Editor::putInt)

    private fun text(key: String, default: String, perPc: Boolean = false) =
        stored(key, default, perPc, { k, d -> getString(k, d) ?: d }, { k, v -> putString(k, v) })

    @SuppressLint("CommitPrefEdits") // put は編集途中の値を返すだけで、setValue で保存する
    private fun <T> stored(
        key: String,
        default: T,
        perPc: Boolean,
        get: SharedPreferences.(String, T) -> T,
        put: Editor.(String, T) -> Editor,
    ): ReadWriteProperty<Preferences, T> {
        if (perPc) pcKeys += key
        return object : ReadWriteProperty<Preferences, T> {
            private val name get() = if (perPc) pcKey(key) else key

            override fun getValue(thisRef: Preferences, property: KProperty<*>) = prefs.get(name, default)

            override fun setValue(thisRef: Preferences, property: KProperty<*>, value: T) =
                prefs.edit().put(name, value).apply()
        }
    }
}
