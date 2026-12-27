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

    /** アプリ内だけで使う値。修飾キーの続きの番号だが、PCには送らない。 */
    const val FN = 0xE8
}

/**
 * [width] は通常キーを1とした幅。[shifted] は Shift 併用時の刻印。
 * [joinsAbove] のキーは、上の行にある同じ Usage のキーとつなげて1つのキーにする。
 */
class Key(
    val label: String,
    val usage: Int,
    val width: Float = 1f,
    val shifted: String? = null,
    val joinsAbove: Boolean = false,
)

enum class KeySize { FULL, COMPACT, DIVIDED }

/**
 * 刻印と HID Usage の対応。入力される文字はPC側の配列設定で決まるため、
 * PCの設定と同じ配列を選ぶ必要がある。1つの配列の中では、どの行も幅の合計が等しい。
 *
 * [full] はファンクションキーと矢印キーを含む75%配列。[compact] はそれらを省いた60%配列で、
 * 省いたキーは Fn と組み合わせて入力する。
 *
 * [divided] は [compact] と同じキーを左右に分けたもの。どの行も、左から [DIVIDED_LEFT] の幅で分かれる。
 */
enum class KeyLayout(
    val full: List<List<Key>>,
    val compact: List<List<Key>>,
    val divided: List<List<Key>>,
) {
    JIS(
        full = listOf(
            functionRow(),
            listOf(Key("半/全", 0x35)) + jisDigits() + Key("Home", 0x4A),
            jisUpper() + Key("PgUp", 0x4B),
            jisHome() + Key("PgDn", 0x4E),
            jisLower() + listOf(Key("Shift", Usage.RIGHT_SHIFT), Key("↑", 0x52), Key("End", 0x4D)),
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
                Key("←", 0x50),
                Key("↓", 0x51),
                Key("→", 0x4F),
            ),
        ),
        compact = listOf(
            listOf(Key("Esc", Usage.ESC)) + jisDigits(),
            jisUpper(),
            jisHome(),
            jisLower() + Key("Shift", Usage.RIGHT_SHIFT, 2f),
            listOf(
                Key("Ctrl", Usage.LEFT_CTRL, 1.25f),
                Key("半/全", 0x35, 1.25f),
                Key("Win", Usage.LEFT_GUI),
                Key("Alt", Usage.LEFT_ALT),
                Key("無変換", 0x8B, 1.25f),
                Key("", Usage.SPACE, 3.75f),
                Key("変換", 0x8A, 1.25f),
                Key("かな", 0x88, 1.25f),
                Key("Alt", Usage.RIGHT_ALT),
                Key("Fn", Usage.FN),
                Key("Ctrl", Usage.RIGHT_CTRL),
            ),
        ),
        divided = listOf(
            listOf(Key("Esc", Usage.ESC)) + jisDigits(),
            jisUpper(tab = 2f, enter = 1f),
            jisHome(caps = 2f, enter = 1f),
            jisLower() + Key("Shift", Usage.RIGHT_SHIFT, 2f),
            listOf(
                Key("Ctrl", Usage.LEFT_CTRL),
                Key("半/全", 0x35),
                Key("Win", Usage.LEFT_GUI),
                Key("Alt", Usage.LEFT_ALT),
                Key("無変換", 0x8B),
                Key("", Usage.SPACE, 2f),
                Key("", Usage.SPACE, 2.5f),
                Key("変換", 0x8A, 1.25f),
                Key("かな", 0x88, 1.25f),
                Key("Alt", Usage.RIGHT_ALT),
                Key("Fn", Usage.FN),
                Key("Ctrl", Usage.RIGHT_CTRL),
            ),
        ),
    ),
    US(
        full = listOf(
            functionRow(),
            listOf(Key("`", 0x35, shifted = "~")) + usDigits() + Key("Home", 0x4A),
            usUpper() + Key("PgUp", 0x4B),
            usHome() + Key("PgDn", 0x4E),
            usLower() +
                listOf(Key("Shift", Usage.RIGHT_SHIFT, 1.75f), Key("↑", 0x52), Key("End", 0x4D)),
            listOf(
                Key("Ctrl", Usage.LEFT_CTRL, 1.25f),
                Key("Win", Usage.LEFT_GUI, 1.25f),
                Key("Alt", Usage.LEFT_ALT, 1.25f),
                Key("", Usage.SPACE, 6.25f),
                Key("Alt", Usage.RIGHT_ALT),
                Key("Menu", 0x65),
                Key("Ctrl", Usage.RIGHT_CTRL),
                Key("←", 0x50),
                Key("↓", 0x51),
                Key("→", 0x4F),
            ),
        ),
        compact = listOf(
            listOf(Key("Esc", Usage.ESC)) + usDigits(),
            usUpper(),
            usHome(),
            usLower() + Key("Shift", Usage.RIGHT_SHIFT, 2.75f),
            listOf(
                Key("Ctrl", Usage.LEFT_CTRL, 1.25f),
                Key("Win", Usage.LEFT_GUI, 1.25f),
                Key("Alt", Usage.LEFT_ALT, 1.25f),
                Key("", Usage.SPACE, 6.25f),
                Key("Alt", Usage.RIGHT_ALT, 1.25f),
                Key("Menu", 0x65, 1.25f),
                Key("Fn", Usage.FN, 1.25f),
                Key("Ctrl", Usage.RIGHT_CTRL, 1.25f),
            ),
        ),
        divided = listOf(
            listOf(Key("Esc", Usage.ESC)) + usDigits(),
            usUpper(tab = 2f, backslash = 1f),
            usHome(caps = 2f, enter = 2f),
            usLower(shift = 2f) + Key("Shift", Usage.RIGHT_SHIFT, 3f),
            listOf(
                Key("Ctrl", Usage.LEFT_CTRL, 1.25f),
                Key("Win", Usage.LEFT_GUI, 1.25f),
                Key("Alt", Usage.LEFT_ALT, 1.25f),
                Key("", Usage.SPACE, 3.25f),
                Key("", Usage.SPACE, 3f),
                Key("Alt", Usage.RIGHT_ALT, 1.25f),
                Key("Menu", 0x65, 1.25f),
                Key("Fn", Usage.FN, 1.25f),
                Key("Ctrl", Usage.RIGHT_CTRL, 1.25f),
            ),
        ),
    );

    fun rows(size: KeySize) = when (size) {
        KeySize.FULL -> full
        KeySize.COMPACT -> compact
        KeySize.DIVIDED -> divided
    }

    /** Fn と組み合わせたときのキー。割り当てがなければ null。 */
    fun fnKey(usage: Int): Key? =
        if (this == US && usage == Usage.ESC) US_GRAVE else FN_KEYS[usage]

    /** ショートカットに使えるキー。修飾キーと Caps Lock は除く。 */
    val shortcutKeys: List<Key> get() = full.flatten().filter {
        !KeyboardState.isModifier(it.usage) && it.usage != Usage.CAPS_LOCK && !it.joinsAbove
    }

    /** この配列にないキーは番号で表す。 */
    fun keyName(usage: Int): String = when (usage) {
        Usage.SPACE -> "Space"
        else -> full.flatten().find { it.usage == usage }?.label ?: "0x%02X".format(usage)
    }

    companion object {
        /** [divided] の左側と全体の幅。どちらの配列でも同じ。 */
        const val DIVIDED_LEFT = 7f
        const val DIVIDED_WIDTH = 15f

        /** JIS では独立した半/全キーにあたる。 */
        private val US_GRAVE = Key("`", 0x35, shifted = "~")

        private val FN_KEYS: Map<Int, Key> =
            // 1〜0、-、^ (US は =) の Usage は 0x1E〜0x27、0x2D、0x2E。
            ((0x1E..0x27) + listOf(0x2D, 0x2E))
                .mapIndexed { i, usage -> usage to Key("F${i + 1}", Usage.F1 + i) }.toMap() +
                mapOf(
                    Usage.BACKSPACE to Key("Del", 0x4C),
                    letter('I') to Key("↑", 0x52),
                    letter('J') to Key("←", 0x50),
                    letter('K') to Key("↓", 0x51),
                    letter('L') to Key("→", 0x4F),
                    letter('U') to Key("Home", 0x4A),
                    letter('O') to Key("End", 0x4D),
                    letter('Y') to Key("PgUp", 0x4B),
                    letter('H') to Key("PgDn", 0x4E),
                    letter('N') to Key("Ins", 0x49),
                    letter('P') to Key("PrtSc", 0x46),
                )
    }
}

private fun jisDigits() = digits("!\"#$%&'()", zeroShifted = null) +
    listOf(
        Key("-", 0x2D, shifted = "="),
        Key("^", 0x2E, shifted = "~"),
        Key("¥", 0x89, shifted = "|"),
        Key("BS", Usage.BACKSPACE),
    )

private fun jisUpper(tab: Float = 1.5f, enter: Float = 1.5f) = listOf(Key("Tab", Usage.TAB, tab)) +
    letters("QWERTYUIOP") +
    listOf(
        Key("@", 0x2F, shifted = "`"),
        Key("[", 0x30, shifted = "{"),
        Key("Enter", Usage.ENTER, enter),
    )

private fun jisHome(caps: Float = 1.75f, enter: Float = 1.25f) = listOf(Key("Caps", Usage.CAPS_LOCK, caps)) +
    letters("ASDFGHJKL") +
    listOf(
        Key(";", 0x33, shifted = "+"),
        Key(":", 0x34, shifted = "*"),
        Key("]", 0x32, shifted = "}"),
        Key("Enter", Usage.ENTER, enter, joinsAbove = true),
    )

private fun jisLower() = listOf(Key("Shift", Usage.LEFT_SHIFT, 2f)) +
    letters("ZXCVBNM") +
    listOf(
        Key(",", 0x36, shifted = "<"),
        Key(".", 0x37, shifted = ">"),
        Key("/", 0x38, shifted = "?"),
        Key("\\", 0x87, shifted = "_"),
    )

private fun usDigits() = digits("!@#$%^&*(", zeroShifted = ")") +
    listOf(
        Key("-", 0x2D, shifted = "_"),
        Key("=", 0x2E, shifted = "+"),
        Key("BS", Usage.BACKSPACE, 2f),
    )

private fun usUpper(tab: Float = 1.5f, backslash: Float = 1.5f) = listOf(Key("Tab", Usage.TAB, tab)) +
    letters("QWERTYUIOP") +
    listOf(
        Key("[", 0x2F, shifted = "{"),
        Key("]", 0x30, shifted = "}"),
        Key("\\", 0x31, backslash, shifted = "|"),
    )

private fun usHome(caps: Float = 1.75f, enter: Float = 2.25f) = listOf(Key("Caps", Usage.CAPS_LOCK, caps)) +
    letters("ASDFGHJKL") +
    listOf(
        Key(";", 0x33, shifted = ":"),
        Key("'", 0x34, shifted = "\""),
        Key("Enter", Usage.ENTER, enter),
    )

private fun usLower(shift: Float = 2.25f) = listOf(Key("Shift", Usage.LEFT_SHIFT, shift)) +
    letters("ZXCVBNM") +
    listOf(
        Key(",", 0x36, shifted = "<"),
        Key(".", 0x37, shifted = ">"),
        Key("/", 0x38, shifted = "?"),
    )

private fun functionRow() = listOf(Key("Esc", Usage.ESC)) +
    (1..12).map { Key("F$it", Usage.F1 + it - 1) } +
    listOf(Key("PrtSc", 0x46), Key("Ins", 0x49), Key("Del", 0x4C))

/** 1〜9 と 0。HID では 1 が 0x1E、0 が 0x27。 */
private fun digits(shifted: String, zeroShifted: String?) =
    (1..9).map { Key("$it", 0x1E + it - 1, shifted = shifted[it - 1].toString()) } +
        Key("0", 0x27, shifted = zeroShifted)

private fun letters(chars: String) = chars.map { Key(it.toString(), letter(it)) }

fun letter(char: Char) = Usage.A + (char - 'A')
