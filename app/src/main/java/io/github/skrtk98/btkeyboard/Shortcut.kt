package io.github.skrtk98.btkeyboard

import android.content.Context

/** ショートカットバーのボタン。 */
sealed interface Shortcut {
    /** 保存用の名前。 */
    val id: String

    fun keys(mac: Boolean): Keys

    companion object {
        val DEFAULT: List<Shortcut> = Preset.entries

        fun format(shortcuts: List<Shortcut>) = shortcuts.joinToString(",") { it.id }

        /** 読み取れないものは飛ばす。 */
        fun parse(text: String): List<Shortcut> = text.split(",").mapNotNull { id ->
            Preset.entries.find { it.id == id } ?: Keys.parse(id)
        }.distinct()
    }
}

/**
 * PCに送るキー。[modifiers] はキーボードレポートの修飾キーのビット。
 * [consumer] なら [usage] を [ConsumerReport] で送る。
 */
data class Keys(val modifiers: Int, val usage: Int, val consumer: Boolean = false) : Shortcut {
    override val id get() = "$modifiers+$usage"

    override fun keys(mac: Boolean) = this

    /** ボタンに表示する「Ctrl+Shift+T」のような名前。キーの刻印は [layout] に合わせる。 */
    fun label(layout: KeyLayout, mac: Boolean): String =
        (modifierNames(mac).filterKeys { modifiers and it != 0 }.values + layout.keyName(usage)).joinToString("+")

    companion object {
        fun modifierNames(mac: Boolean) = mapOf(
            KeyboardReport.CTRL to "Ctrl",
            KeyboardReport.SHIFT to "Shift",
            KeyboardReport.ALT to if (mac) "Option" else "Alt",
            KeyboardReport.GUI to if (mac) "Cmd" else "Win",
        )

        fun parse(id: String): Keys? {
            val parts = id.split("+").map { it.toIntOrNull() ?: return null }
            if (parts.size != 2 || parts[0] !in 0..0x0F || parts[1] !in Usage.A until Usage.LEFT_CTRL) return null
            return Keys(parts[0], parts[1])
        }
    }
}

/** あらかじめ用意したボタン。バーには [icon] だけを表示し、[label] は編集画面で使う。 */
enum class Preset(
    val label: Int,
    val icon: Int,
    private val windows: Keys,
    private val mac: Keys = windows,
) : Shortcut {
    UNDO(R.string.shortcut_undo, R.drawable.ic_undo, 'Z'),
    CUT(R.string.shortcut_cut, R.drawable.ic_content_cut, 'X'),
    COPY(R.string.shortcut_copy, R.drawable.ic_content_copy, 'C'),
    PASTE(R.string.shortcut_paste, R.drawable.ic_content_paste, 'V'),
    SWITCH_APP(
        R.string.shortcut_switch_app,
        R.drawable.ic_switch_app,
        Keys(KeyboardReport.ALT, Usage.TAB),
        Keys(KeyboardReport.GUI, Usage.TAB),
    ),
    LOCK(
        R.string.shortcut_lock,
        R.drawable.ic_lock,
        Keys(KeyboardReport.GUI, letter('L')),
        Keys(KeyboardReport.CTRL or KeyboardReport.GUI, letter('Q')),
    ),
    PREVIOUS(R.string.shortcut_previous, R.drawable.ic_skip_previous, ConsumerReport.PREVIOUS),
    PLAY_PAUSE(R.string.shortcut_play_pause, R.drawable.ic_play_pause, ConsumerReport.PLAY_PAUSE),
    NEXT(R.string.shortcut_next, R.drawable.ic_skip_next, ConsumerReport.NEXT),
    MUTE(R.string.shortcut_mute, R.drawable.ic_volume_off, ConsumerReport.MUTE),
    VOLUME_DOWN(R.string.shortcut_volume_down, R.drawable.ic_volume_down, ConsumerReport.VOLUME_DOWN),
    VOLUME_UP(R.string.shortcut_volume_up, R.drawable.ic_volume_up, ConsumerReport.VOLUME_UP);

    /** Ctrl(Mac では Command)と組み合わせるもの。 */
    constructor(label: Int, icon: Int, char: Char) :
        this(label, icon, Keys(KeyboardReport.CTRL, letter(char)), Keys(KeyboardReport.GUI, letter(char)))

    constructor(label: Int, icon: Int, consumerUsage: Int) :
        this(label, icon, Keys(0, consumerUsage, consumer = true))

    override val id get() = name

    override fun keys(mac: Boolean) = if (mac) this.mac else windows
}

fun Shortcut.label(context: Context, preferences: Preferences): String = when (this) {
    is Preset -> context.getString(label)
    is Keys -> label(preferences.layout, preferences.mac)
}

/** 自分で作ったキーの組み合わせには、対応する記号がない。 */
val Shortcut.icon: Int? get() = (this as? Preset)?.icon
