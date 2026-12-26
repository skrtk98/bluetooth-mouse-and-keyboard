package io.github.skrtk98.btkeyboard

import kotlin.math.abs
import kotlin.math.roundToInt

/** ゲームパッドの部品の置き場所。[x] と [y] は中心の位置で、画面の幅と高さを1000とする。[scale] は標準に対する割合(%)。 */
data class Placement(val x: Int, val y: Int, val scale: Int = 100)

/** 標準から変えた部品だけを、部品の名前ごとに持つ。 */
object GamepadLayout {
    const val UNIT = 1000
    val SCALES = 50..200 step 10

    fun format(layout: Map<String, Placement>) =
        layout.entries.joinToString(";") { (id, p) -> "$id,${p.x},${p.y},${p.scale}" }

    /** 読み取れないものは飛ばし、標準の位置に置く。 */
    fun parse(text: String): Map<String, Placement> = text.split(";").mapNotNull { entry ->
        val parts = entry.split(",")
        val (x, y, scale) = parts.drop(1).mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 && parts.size == 4 }
            ?: return@mapNotNull null
        if (x !in 0..UNIT || y !in 0..UNIT || scale !in SCALES) return@mapNotNull null
        parts[0] to Placement(x, y, scale)
    }.toMap()

    /** 長さ [size] の部品を、[total] からはみ出さないように置いたときの両端。 */
    fun span(center: Float, size: Float, total: Float): Pair<Float, Float> {
        val length = size.coerceAtMost(total)
        val start = (center - length / 2).coerceIn(0f, total - length)
        return start to start + length
    }

    /** [value] から [distance] 以内に [guides] があれば、最も近いものにそろえる。 */
    fun snap(value: Float, guides: List<Float>, distance: Float): Float =
        guides.minByOrNull { abs(it - value) }?.takeIf { abs(it - value) <= distance } ?: value

    fun toUnit(value: Float, total: Float) = (value / total * UNIT).roundToInt().coerceIn(0, UNIT)
}
