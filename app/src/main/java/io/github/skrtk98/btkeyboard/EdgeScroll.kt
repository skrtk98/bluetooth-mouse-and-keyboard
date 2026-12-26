package io.github.skrtk98.btkeyboard

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sign

/**
 * トラックパッドの端から始めた1本指の動きを、スクロール量に変換する。長さの単位は dp。
 *
 * [swipe] が有効なら、端に沿って動かした分だけスクロールする。[circular] が有効なら、
 * 円を描いている間、描いた長さだけスクロールし続ける。円の中心はどこでもよいように、
 * 位置ではなく進行方向の曲がり方で回転の向きを調べる。
 *
 * [swipe] が無効のときは、右回りが正の向き(下)になる。両方が有効のときは、端をなぞり
 * 始めた向きのスクロールが、円を描き始めても続く。
 *
 * [startX] と [startY] は、端に沿って動き始めたと判断するまでの移動量。
 */
class EdgeScroll(
    val vertical: Boolean,
    startX: Float,
    startY: Float,
    private val swipe: Boolean,
    private val circular: Boolean,
) {
    /** [rotation] は、この区間を進んだ時点の回転の向き。 */
    private class Segment(val heading: Float, val length: Float, val rotation: Int)

    private var segmentX = 0f
    private var segmentY = 0f
    private var previous = Segment(atan2(startY, startX), hypot(startX, startY), 0)
    private var beforePrevious: Segment? = null

    /** 進行方向が曲がった角度の累計。±[TURN] に制限する。 */
    private var turn = 0f

    /** 回転の向き。1 は右回り、-1 は左回り、0 はまだ円とみなしていない。 */
    private var rotation = 0

    /** 右回りのときのスクロールの向き。 */
    private var polarity = 1

    /** 端に沿って最後に動いた向き。1 は下または右。 */
    private var direction = sign(if (vertical) startY else startX).toInt()

    /** 回転の向きが決まるまでに動いた長さ。 */
    private var undecided = 0f

    /** スクロール量を返す。正は下または右。 */
    fun move(dx: Float, dy: Float): Float {
        val along = if (vertical) dy else dx
        if (!circular) return along
        trackHeading(dx, dy)
        val length = hypot(dx, dy)
        return when {
            rotation != 0 -> ((length + undecided) * rotation * polarity).also { undecided = 0f }
            swipe -> {
                if (abs(along) * 2 > length) direction = sign(along).toInt()
                along
            }
            else -> {
                undecided += length
                0f
            }
        }
    }

    private fun trackHeading(dx: Float, dy: Float) {
        segmentX += dx
        segmentY += dy
        val length = hypot(segmentX, segmentY)
        if (length < SEGMENT) return
        // 画面の座標は下が正なので、角度が増える向きが右回り。
        val heading = atan2(segmentY, segmentX)
        segmentX = 0f
        segmentY = 0f

        // 折り返す所が丸くなっても見つけられるよう、2つ前の区間とも比べる。
        // 長い距離をかけて曲がったときは円の一部なので、比べない。
        val sharp = length + previous.length < SHARP_TURN
        val turnedBackFrom = listOfNotNull(beforePrevious.takeIf { sharp }, previous)
            .find { abs(angle(it.heading, heading)) > TURN_BACK }
        if (turnedBackFrom != null) {
            // 来た道を引き返したら、スクロールも逆向きにする。
            rotation = -turnedBackFrom.rotation
            turn = rotation * TURN
            undecided = 0f
            beforePrevious = null
        } else {
            addTurn(angle(previous.heading, heading))
            beforePrevious = previous
        }
        previous = Segment(heading, length, rotation)
    }

    private fun addTurn(delta: Float) {
        turn = (turn + delta).coerceIn(-TURN, TURN)
        if (abs(turn) < TURN) return
        val turned = sign(turn).toInt()
        if (rotation == 0 && swipe) polarity = direction * turned
        rotation = turned
    }

    private fun angle(from: Float, to: Float): Float {
        val difference = to - from
        return when {
            difference > PI -> difference - 2 * PI.toFloat()
            difference < -PI -> difference + 2 * PI.toFloat()
            else -> difference
        }
    }

    private companion object {
        /** 進行方向を調べる間隔。短いと指の震えを拾う。 */
        const val SEGMENT = 8f

        /** この角度まで曲がったら、円を描いているとみなす。 */
        const val TURN = (PI / 4).toFloat()

        /** 2区間の合計がこの長さより短いときだけ、2区間での折り返しを調べる。 */
        const val SHARP_TURN = 3 * SEGMENT

        /** 1〜2区間のうちにこの角度を超えて向きが変わったら、引き返したとみなす。 */
        const val TURN_BACK = (PI * 3 / 4).toFloat()
    }
}
