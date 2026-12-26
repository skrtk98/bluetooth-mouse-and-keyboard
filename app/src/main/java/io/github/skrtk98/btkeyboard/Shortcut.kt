package io.github.skrtk98.btkeyboard

/** ショートカットバーのボタン。[modifiers] はキーボードレポートの修飾キーのビット。 */
enum class Shortcut(val label: Int, val modifiers: Int, val usage: Int) {
    UNDO(R.string.shortcut_undo, KeyboardReport.CTRL, Usage.A + ('Z' - 'A')),
    CUT(R.string.shortcut_cut, KeyboardReport.CTRL, Usage.A + ('X' - 'A')),
    COPY(R.string.shortcut_copy, KeyboardReport.CTRL, Usage.A + ('C' - 'A')),
    PASTE(R.string.shortcut_paste, KeyboardReport.CTRL, Usage.A + ('V' - 'A')),
    SWITCH_APP(R.string.shortcut_switch_app, KeyboardReport.ALT, Usage.TAB),
    LOCK(R.string.shortcut_lock, KeyboardReport.GUI, Usage.A + ('L' - 'A')),
    PREVIOUS(R.string.shortcut_previous, ConsumerReport.PREVIOUS),
    PLAY_PAUSE(R.string.shortcut_play_pause, ConsumerReport.PLAY_PAUSE),
    NEXT(R.string.shortcut_next, ConsumerReport.NEXT),
    MUTE(R.string.shortcut_mute, ConsumerReport.MUTE),
    VOLUME_DOWN(R.string.shortcut_volume_down, ConsumerReport.VOLUME_DOWN),
    VOLUME_UP(R.string.shortcut_volume_up, ConsumerReport.VOLUME_UP);

    /** 修飾キーのないものは、すべて [ConsumerReport] で送る。 */
    constructor(label: Int, consumerUsage: Int) : this(label, 0, consumerUsage)

    val isConsumer get() = modifiers == 0
}
