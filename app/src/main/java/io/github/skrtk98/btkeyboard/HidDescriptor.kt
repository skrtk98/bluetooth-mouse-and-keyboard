package io.github.skrtk98.btkeyboard

/** PCに伝えるHIDレポート記述子の全体。前の項目の設定を引き継いで短くしているため、順序を変えてはならない。 */
object HidDescriptor {
    /**
     * Android は SDP レコードの長さ（記述子 + 4）を8ビットで書き込む（hidd_api.cc の HID_DevAddRecord）。
     * これを超えても登録は成功するが、レコードが壊れてPCから入力機器として認識されなくなる。
     */
    const val MAX_SIZE = 251

    val BYTES: ByteArray = KeyboardReport.DESCRIPTOR + ConsumerReport.DESCRIPTOR + MouseReport.DESCRIPTOR +
        Controller.GAMEPAD.descriptor + Controller.JOYSTICK.descriptor
}
