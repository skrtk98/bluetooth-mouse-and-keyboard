package io.github.skrtk98.btkeyboard

/**
 * 音量とメディア操作のレポート。内容は押しているキーの Usage 1つで、0 は何も押していないことを表す。
 * キーボードの Usage にも音量はあるが、Windows では効かないため、専用のレポートを使う。
 */
object ConsumerReport {
    const val ID = 5

    // HID Usage Tables の Consumer Page の値。
    const val NEXT = 0xB5
    const val PREVIOUS = 0xB6
    const val PLAY_PAUSE = 0xCD
    const val MUTE = 0xE2
    const val VOLUME_UP = 0xE9
    const val VOLUME_DOWN = 0xEA

    fun toBytes(usage: Int) = byteArrayOf(usage.toByte())

    /** 値の範囲(0〜0xFF)と Report Size (8) は、直前の [KeyboardReport] から引き継ぐ。 */
    val DESCRIPTOR: ByteArray = intArrayOf(
        0x05, 0x0C, // Usage Page (Consumer)
        0x09, 0x01, // Usage (Consumer Control)
        0xA1, 0x01, // Collection (Application)
        0x85, ID, //   Report ID
        0x19, 0x00, //   Usage Minimum (0)
        0x29, 0xFF, //   Usage Maximum (0xFF)
        0x95, 0x01, //   Report Count (1)
        0x81, 0x00, //   Input (Data, Array)
        0xC0, // End Collection
    ).map { it.toByte() }.toByteArray()
}
