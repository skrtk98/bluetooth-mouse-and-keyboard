package io.github.skrtk98.btkeyboard

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * PCからは別々の機器に見えるゲームコントローラー。
 * レポートの形は共通で、軸の割り当てだけが異なる。[axes] は HID Usage Tables の Generic Desktop Page の値。
 */
enum class Controller(val id: Int, private val usage: Int, private val axes: IntArray) {
    /** X, Y, Rx, Ry。右スティックに Rx / Ry を使うのは Linux のゲームパッド仕様に合わせたもの。 */
    GAMEPAD(3, 0x05, intArrayOf(0x30, 0x31, 0x33, 0x34)),

    /** X, Y, Rz（ひねり）, Slider（スロットル）。 */
    JOYSTICK(4, 0x04, intArrayOf(0x30, 0x31, 0x35, 0x36));

    /** [HidDescriptor] の中での並び順に依存する。 */
    val descriptor: ByteArray
        get() = intArrayOf(
            *when (this) {
                GAMEPAD -> intArrayOf(0x05, 0x01) // Usage Page (Generic Desktop)
                // Usage Page は GAMEPAD の十字キーから引き継ぎ、物理量の指定だけを解除する。
                JOYSTICK -> intArrayOf(0x45, 0x00) // Physical Maximum (0)
            },
            0x09, usage, // Usage (Game Pad / Joystick)
            0xA1, 0x01, // Collection (Application)
            0x85, id, //   Report ID
            *axes.flatMap { listOf(0x09, it) }.toIntArray(), // Usage: 4つの軸
            0x16, 0x01, 0x80, // Logical Minimum (-32767)
            0x26, 0xFF, 0x7F, // Logical Maximum (32767)
            0x75, 0x10, //   Report Size (16)
            0x95, axes.size, // Report Count (4)
            0x81, 0x02, //   Input (Data, Variable, Absolute): 軸
            0x05, 0x09, //   Usage Page (Button)
            0x19, 0x01, //   Usage Minimum (1)
            0x29, 0x10, //   Usage Maximum (16)
            0x15, 0x00, //   Logical Minimum (0)
            0x25, 0x01, //   Logical Maximum (1)
            0x75, 0x01, //   Report Size (1)
            0x95, 0x10, //   Report Count (16)
            0x81, 0x02, //   Input (Data, Variable, Absolute): ボタン
            0x05, 0x01, //   Usage Page (Generic Desktop)
            0x09, 0x39, //   Usage (Hat Switch)
            0x25, 0x07, //   Logical Maximum (7)
            0x46, 0x3B, 0x01, // Physical Maximum (315): 度。最小値は既定の0
            0x75, 0x08, //   Report Size (8)
            0x95, 0x01, //   Report Count (1)
            0x81, 0x42, //   Input (Data, Variable, Absolute, Null State): 十字キー
            0xC0, // End Collection
        ).map { it.toByte() }.toByteArray()
}

/** ゲームコントローラーの入力レポート1件分。すべて現在の状態を表す絶対値。 */
data class ControllerReport(
    val controller: Controller,
    val buttons: Int = 0,
    val hat: Int = HAT_CENTER,
    val axes: List<Int> = List(AXES) { 0 },
) {
    fun toBytes(): ByteArray =
        axes.flatMap { listOf(it.toByte(), (it shr 8).toByte()) }.toByteArray() +
            byteArrayOf(buttons.toByte(), (buttons shr 8).toByte(), hat.toByte())

    /** ボタンと十字キーが同じなら、送信待ちのレポートを新しいもので置き換えてよい。 */
    fun canReplace(previous: ControllerReport) =
        controller == previous.controller && buttons == previous.buttons && hat == previous.hat

    companion object {
        const val AXES = 4
        const val AXIS_MAX = 32767

        /** 範囲外の値は「どの方向も押していない」を表す。 */
        const val HAT_CENTER = 8

        // ゲームパッドのボタン。Linux と Android が番号順に A, B, C, X, Y, Z… と解釈するのに合わせる。
        const val A = 1 shl 0
        const val B = 1 shl 1
        const val X = 1 shl 3
        const val Y = 1 shl 4
        const val L1 = 1 shl 6
        const val R1 = 1 shl 7
        const val L2 = 1 shl 8
        const val R2 = 1 shl 9
        const val SELECT = 1 shl 10
        const val START = 1 shl 11
        const val HOME = 1 shl 12
        const val L3 = 1 shl 13
        const val R3 = 1 shl 14

        /** 中心からのずれ（下が正）を8方向に変える。上が0で、時計回りに増える。 */
        fun hat(dx: Float, dy: Float, deadZone: Float): Int {
            if (hypot(dx, dy) < deadZone) return HAT_CENTER
            val turns = atan2(dx, -dy) / (2 * Math.PI)
            return Math.floorMod((turns * 8).roundToInt(), 8)
        }

        /** 中心からのずれを軸の値に変える。円の外に出たら、向きを保って円周上に収める。 */
        fun stick(dx: Float, dy: Float, radius: Float): Pair<Int, Int> {
            val scale = AXIS_MAX / maxOf(radius, hypot(dx, dy))
            return (dx * scale).roundToInt() to (dy * scale).roundToInt()
        }

        /** -1〜1 の位置を軸の値に変える。 */
        fun axis(position: Float) = (position.coerceIn(-1f, 1f) * AXIS_MAX).roundToInt()
    }
}
