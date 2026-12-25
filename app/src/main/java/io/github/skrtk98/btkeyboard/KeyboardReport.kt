package io.github.skrtk98.btkeyboard

/** HIDレポートの定義。値は USB HID Usage Tables の Keyboard/Keypad Page に従う。 */
object KeyboardReport {
    /** ブートプロトコルのキーボードレポートIDと同じ値。 */
    const val ID = 1

    /** 修飾キー1バイト + 予約1バイト + 同時押し6キー。 */
    const val SIZE = 8
    const val MAX_KEYS = 6
    const val ERROR_ROLL_OVER = 0x01

    const val LED_NUM_LOCK = 0x01
    const val LED_CAPS_LOCK = 0x02

    val DESCRIPTOR: ByteArray = intArrayOf(
        0x05, 0x01, // Usage Page (Generic Desktop)
        0x09, 0x06, // Usage (Keyboard)
        0xA1, 0x01, // Collection (Application)
        0x85, ID, //   Report ID
        0x05, 0x07, //   Usage Page (Keyboard/Keypad)
        0x19, 0xE0, //   Usage Minimum (Left Control)
        0x29, 0xE7, //   Usage Maximum (Right GUI)
        0x15, 0x00, //   Logical Minimum (0)
        0x25, 0x01, //   Logical Maximum (1)
        0x75, 0x01, //   Report Size (1)
        0x95, 0x08, //   Report Count (8)
        0x81, 0x02, //   Input (Data, Variable, Absolute): 修飾キー
        0x75, 0x08, //   Report Size (8)
        0x95, 0x01, //   Report Count (1)
        0x81, 0x01, //   Input (Constant): 予約
        0x05, 0x08, //   Usage Page (LEDs)
        0x19, 0x01, //   Usage Minimum (Num Lock)
        0x29, 0x05, //   Usage Maximum (Kana)
        0x75, 0x01, //   Report Size (1)
        0x95, 0x05, //   Report Count (5)
        0x91, 0x02, //   Output (Data, Variable, Absolute): LED
        0x75, 0x03, //   Report Size (3)
        0x95, 0x01, //   Report Count (1)
        0x91, 0x01, //   Output (Constant): パディング
        0x05, 0x07, //   Usage Page (Keyboard/Keypad)
        0x19, 0x00, //   Usage Minimum (0)
        0x29, 0xDD, //   Usage Maximum (0xDD)
        0x15, 0x00, //   Logical Minimum (0)
        0x26, 0xDD, 0x00, // Logical Maximum (0xDD)
        0x75, 0x08, //   Report Size (8)
        0x95, MAX_KEYS, // Report Count (6)
        0x81, 0x00, //   Input (Data, Array): 押下中のキー
        0xC0, // End Collection
    ).map { it.toByte() }.toByteArray()
}
