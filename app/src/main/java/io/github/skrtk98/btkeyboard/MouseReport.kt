package io.github.skrtk98.btkeyboard

/** マウスの入力レポート1件分。移動量とホイールは前回からの相対値。 */
data class MouseReport(
    val buttons: Int,
    val dx: Int = 0,
    val dy: Int = 0,
    val wheel: Int = 0,
    val pan: Int = 0,
) {
    fun toBytes(): ByteArray {
        val x = dx.coerceIn(-MAX_MOVE, MAX_MOVE)
        val y = dy.coerceIn(-MAX_MOVE, MAX_MOVE)
        return byteArrayOf(
            buttons.toByte(),
            x.toByte(), (x shr 8).toByte(),
            y.toByte(), (y shr 8).toByte(),
            wheel.coerceIn(-MAX_WHEEL, MAX_WHEEL).toByte(),
            pan.coerceIn(-MAX_WHEEL, MAX_WHEEL).toByte(),
        )
    }

    /** ボタンの状態が同じなら、続けて届いた2件を1件にまとめられる。 */
    fun mergeOrNull(next: MouseReport): MouseReport? =
        if (buttons != next.buttons) null
        else MouseReport(buttons, dx + next.dx, dy + next.dy, wheel + next.wheel, pan + next.pan)

    companion object {
        const val ID = 2
        const val LEFT = 0x01
        const val RIGHT = 0x02
        const val MIDDLE = 0x04
        private const val MAX_MOVE = 32767
        private const val MAX_WHEEL = 127

        val DESCRIPTOR: ByteArray = intArrayOf(
            0x05, 0x01, // Usage Page (Generic Desktop)
            0x09, 0x02, // Usage (Mouse)
            0xA1, 0x01, // Collection (Application)
            0x85, ID, //   Report ID
            0x09, 0x01, //   Usage (Pointer)
            0xA1, 0x00, //   Collection (Physical)
            0x05, 0x09, //     Usage Page (Button)
            0x19, 0x01, //     Usage Minimum (1)
            0x29, 0x03, //     Usage Maximum (3)
            0x15, 0x00, //     Logical Minimum (0)
            0x25, 0x01, //     Logical Maximum (1)
            0x75, 0x01, //     Report Size (1)
            0x95, 0x03, //     Report Count (3)
            0x81, 0x02, //     Input (Data, Variable, Absolute): ボタン
            0x75, 0x05, //     Report Size (5)
            0x95, 0x01, //     Report Count (1)
            0x81, 0x01, //     Input (Constant): パディング
            0x05, 0x01, //     Usage Page (Generic Desktop)
            0x09, 0x30, //     Usage (X)
            0x09, 0x31, //     Usage (Y)
            0x16, 0x01, 0x80, // Logical Minimum (-32767)
            0x26, 0xFF, 0x7F, // Logical Maximum (32767)
            0x75, 0x10, //     Report Size (16)
            0x95, 0x02, //     Report Count (2)
            0x81, 0x06, //     Input (Data, Variable, Relative): 移動量
            0x09, 0x38, //     Usage (Wheel)
            0x15, 0x81, //     Logical Minimum (-127)
            0x25, 0x7F, //     Logical Maximum (127)
            0x75, 0x08, //     Report Size (8)
            0x95, 0x01, //     Report Count (1)
            0x81, 0x06, //     Input (Data, Variable, Relative): 縦スクロール
            0x05, 0x0C, //     Usage Page (Consumer)
            0x0A, 0x38, 0x02, // Usage (AC Pan)
            0x95, 0x01, //     Report Count (1)
            0x81, 0x06, //     Input (Data, Variable, Relative): 横スクロール
            0xC0, //         End Collection
            0xC0, //       End Collection
        ).map { it.toByte() }.toByteArray()
    }
}
