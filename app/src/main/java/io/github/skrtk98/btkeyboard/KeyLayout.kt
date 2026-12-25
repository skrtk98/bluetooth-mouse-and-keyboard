package io.github.skrtk98.btkeyboard

object Usage {
    const val A = 0x04
    const val ENTER = 0x28
    const val ESC = 0x29
    const val BACKSPACE = 0x2A
    const val TAB = 0x2B
    const val SPACE = 0x2C
    const val CAPS_LOCK = 0x39
    const val F1 = 0x3A
    const val LEFT_CTRL = 0xE0
    const val LEFT_SHIFT = 0xE1
    const val LEFT_ALT = 0xE2
    const val LEFT_GUI = 0xE3
    const val RIGHT_CTRL = 0xE4
    const val RIGHT_SHIFT = 0xE5
    const val RIGHT_ALT = 0xE6
    const val RIGHT_GUI = 0xE7
}

/** [width] は通常キーを1とした幅。[shifted] は Shift 併用時の刻印。 */
class Key(val label: String, val usage: Int, val width: Float = 1f, val shifted: String? = null)

/**
 * 刻印と HID Usage の対応。入力される文字はPC側の配列設定で決まるため、
 * PCの設定と同じ配列を選ぶ必要がある。どの行も幅の合計は [ROW_WIDTH]。
 */
enum class KeyLayout(val rows: List<List<Key>>) {
    JIS(
        listOf(
            functionRow(),
            listOf(Key("半/全", 0x35)) +
                digits("!\"#$%&'()", zeroShifted = null) +
                listOf(
                    Key("-", 0x2D, shifted = "="),
                    Key("^", 0x2E, shifted = "~"),
                    Key("¥", 0x89, shifted = "|"),
                    Key("BS", Usage.BACKSPACE),
                    Key("Home", 0x4A),
                ),
            listOf(Key("Tab", Usage.TAB, 1.5f)) +
                letters("QWERTYUIOP") +
                listOf(
                    Key("@", 0x2F, shifted = "`"),
                    Key("[", 0x30, shifted = "{"),
                    Key("Enter", Usage.ENTER, 1.5f),
                    Key("PgUp", 0x4B),
                ),
            listOf(Key("Caps", Usage.CAPS_LOCK, 1.75f)) +
                letters("ASDFGHJKL") +
                listOf(
                    Key(";", 0x33, shifted = "+"),
                    Key(":", 0x34, shifted = "*"),
                    Key("]", 0x32, shifted = "}"),
                    Key("Enter", Usage.ENTER, 1.25f),
                    Key("PgDn", 0x4E),
                ),
            listOf(Key("Shift", Usage.LEFT_SHIFT, 2f)) +
                letters("ZXCVBNM") +
                listOf(
                    Key(",", 0x36, shifted = "<"),
                    Key(".", 0x37, shifted = ">"),
                    Key("/", 0x38, shifted = "?"),
                    Key("\\", 0x87, shifted = "_"),
                    Key("Shift", Usage.RIGHT_SHIFT),
                    Key("↑", 0x52),
                    Key("End", 0x4D),
                ),
            listOf(
                Key("Ctrl", Usage.LEFT_CTRL, 1.25f),
                Key("Win", Usage.LEFT_GUI),
                Key("Alt", Usage.LEFT_ALT),
                Key("無変換", 0x8B, 1.25f),
                Key("", Usage.SPACE, 4f),
                Key("変換", 0x8A, 1.25f),
                Key("かな", 0x88, 1.25f),
                Key("Alt", Usage.RIGHT_ALT),
                Key("Ctrl", Usage.RIGHT_CTRL),
            ) + bottomArrows(),
        ),
    ),
    US(
        listOf(
            functionRow(),
            listOf(Key("`", 0x35, shifted = "~")) +
                digits("!@#$%^&*(", zeroShifted = ")") +
                listOf(
                    Key("-", 0x2D, shifted = "_"),
                    Key("=", 0x2E, shifted = "+"),
                    Key("BS", Usage.BACKSPACE, 2f),
                    Key("Home", 0x4A),
                ),
            listOf(Key("Tab", Usage.TAB, 1.5f)) +
                letters("QWERTYUIOP") +
                listOf(
                    Key("[", 0x2F, shifted = "{"),
                    Key("]", 0x30, shifted = "}"),
                    Key("\\", 0x31, 1.5f, shifted = "|"),
                    Key("PgUp", 0x4B),
                ),
            listOf(Key("Caps", Usage.CAPS_LOCK, 1.75f)) +
                letters("ASDFGHJKL") +
                listOf(
                    Key(";", 0x33, shifted = ":"),
                    Key("'", 0x34, shifted = "\""),
                    Key("Enter", Usage.ENTER, 2.25f),
                    Key("PgDn", 0x4E),
                ),
            listOf(Key("Shift", Usage.LEFT_SHIFT, 2.25f)) +
                letters("ZXCVBNM") +
                listOf(
                    Key(",", 0x36, shifted = "<"),
                    Key(".", 0x37, shifted = ">"),
                    Key("/", 0x38, shifted = "?"),
                    Key("Shift", Usage.RIGHT_SHIFT, 1.75f),
                    Key("↑", 0x52),
                    Key("End", 0x4D),
                ),
            listOf(
                Key("Ctrl", Usage.LEFT_CTRL, 1.25f),
                Key("Win", Usage.LEFT_GUI, 1.25f),
                Key("Alt", Usage.LEFT_ALT, 1.25f),
                Key("", Usage.SPACE, 6.25f),
                Key("Alt", Usage.RIGHT_ALT),
                Key("Menu", 0x65),
                Key("Ctrl", Usage.RIGHT_CTRL),
            ) + bottomArrows(),
        ),
    );

    companion object {
        const val ROW_WIDTH = 16f
    }
}

private fun functionRow() = listOf(Key("Esc", Usage.ESC)) +
    (1..12).map { Key("F$it", Usage.F1 + it - 1) } +
    listOf(Key("PrtSc", 0x46), Key("Ins", 0x49), Key("Del", 0x4C))

/** 1〜9 と 0。HID では 1 が 0x1E、0 が 0x27。 */
private fun digits(shifted: String, zeroShifted: String?) =
    (1..9).map { Key("$it", 0x1E + it - 1, shifted = shifted[it - 1].toString()) } +
        Key("0", 0x27, shifted = zeroShifted)

private fun letters(chars: String) = chars.map { Key(it.toString(), Usage.A + (it - 'A')) }

private fun bottomArrows() = listOf(Key("←", 0x50), Key("↓", 0x51), Key("→", 0x4F))
