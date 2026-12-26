package io.github.skrtk98.btkeyboard

/**
 * 押下状態を保持し、変化のたびに HID レポートを [onReport] へ渡す。
 *
 * Shift / Ctrl / Alt は、押している間だけ有効になるほか、単独でタップすると
 * 次の1キーに効き(LATCHED)、続けてもう一度タップすると固定される(LOCKED)。
 * Fn も同じように扱うが、レポートには含めず、操作しても送信しない。送信すると、
 * 押している途中のキーから、使い切ったラッチの修飾キーが外れてしまう。
 */
class KeyboardState(private val onReport: (ByteArray) -> Unit) {
    enum class Sticky { OFF, LATCHED, LOCKED }

    private val keys = LinkedHashSet<Int>()
    private var held = 0
    private var latched = 0
    private var locked = 0

    /** 押している間に通常キーやマウスと組み合わせて使われた修飾キー。離してもラッチしない。 */
    private var usedInChord = 0

    /** ショートカットのボタンで押しているキー。0 は押していない。 */
    private var shortcutModifiers = 0
    private var shortcutKey = 0

    val fnActive get() = (held or latched or locked) and bit(Usage.FN) != 0

    fun isPressed(usage: Int): Boolean =
        if (isModifier(usage)) held and bit(usage) != 0 else usage in keys

    fun sticky(usage: Int): Sticky = when {
        !isModifier(usage) -> Sticky.OFF
        locked and bit(usage) != 0 -> Sticky.LOCKED
        latched and bit(usage) != 0 -> Sticky.LATCHED
        else -> Sticky.OFF
    }

    fun down(usage: Int) {
        if (isPressed(usage)) return
        if (isModifier(usage)) {
            held = held or bit(usage)
            usedInChord = usedInChord and bit(usage).inv()
            if (usage != Usage.FN) emit()
        } else {
            keys += usage
            usedInChord = usedInChord or held
            emit()
            // ラッチはこのキーで使い切る。次のレポートから外れる。
            latched = 0
        }
    }

    fun up(usage: Int) {
        if (!isPressed(usage)) return
        if (isModifier(usage)) {
            val bit = bit(usage)
            held = held and bit.inv()
            if (usage in STICKY && usedInChord and bit == 0) advanceSticky(bit)
        } else {
            keys -= usage
        }
        if (usage != Usage.FN) emit()
    }

    /**
     * [modifiers] と [usage] を同時に押す。ラッチや固定した修飾キーは、混ざると別の操作になるため、
     * 離すまで外しておく。実際のキーボードと同じく、修飾キーを先に押し、後に離す。
     */
    fun shortcutDown(modifiers: Int, usage: Int) {
        shortcutUp()
        usedInChord = usedInChord or held
        shortcutModifiers = modifiers
        emit()
        shortcutKey = usage
        emit()
    }

    fun shortcutUp() {
        if (shortcutKey == 0) return
        shortcutKey = 0
        emit()
        shortcutModifiers = 0
        emit()
    }

    /** 押している修飾キーがマウス操作と組み合わせて使われたことを記録する。 */
    fun onMouseUsed() {
        usedInChord = usedInChord or held
    }

    /** すべてのキーを離し、ラッチと固定も解除する。 */
    fun releaseAll() {
        keys.clear()
        held = 0
        latched = 0
        locked = 0
        usedInChord = 0
        shortcutModifiers = 0
        shortcutKey = 0
        emit()
    }

    private fun advanceSticky(bit: Int) {
        when {
            locked and bit != 0 -> locked = locked and bit.inv()
            latched and bit != 0 -> {
                latched = latched and bit.inv()
                locked = locked or bit
            }
            else -> latched = latched or bit
        }
    }

    private fun emit() {
        val report = ByteArray(KeyboardReport.SIZE)
        // 下位8ビットが修飾キー。その上の Fn のビットはここで落ちる。
        val sticky = if (shortcutModifiers == 0) latched or locked else shortcutModifiers
        report[0] = (held or sticky).toByte()
        val pressed = if (shortcutKey == 0) keys else keys + shortcutKey
        if (pressed.size > KeyboardReport.MAX_KEYS) {
            report.fill(KeyboardReport.ERROR_ROLL_OVER.toByte(), fromIndex = 2)
        } else {
            pressed.forEachIndexed { i, usage -> report[2 + i] = usage.toByte() }
        }
        onReport(report)
    }

    companion object {
        /** GUI(Windows)キーは単独タップでメニューを開くため、固定の対象にしない。 */
        private val STICKY = setOf(
            Usage.LEFT_CTRL, Usage.LEFT_SHIFT, Usage.LEFT_ALT,
            Usage.RIGHT_CTRL, Usage.RIGHT_SHIFT, Usage.RIGHT_ALT,
            Usage.FN,
        )

        fun isModifier(usage: Int) = usage in Usage.LEFT_CTRL..Usage.FN
        private fun bit(usage: Int) = 1 shl (usage - Usage.LEFT_CTRL)
    }
}
