package io.github.skrtk98.btkeyboard

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeScrollTest {
    /** 上向きに動き始めた状態。 */
    private fun startUpward(swipe: Boolean, circular: Boolean) = EdgeScroll(true, 0f, -10f, swipe, circular)

    /** [degrees] の向き(右が0、下が90)に [LENGTH] だけ動かす。 */
    private fun EdgeScroll.moveToward(degrees: Int): Float {
        val radians = degrees * PI.toFloat() / 180
        return move(LENGTH * cos(radians), LENGTH * sin(radians))
    }

    /** [from] の向きから、[step] 度ずつ向きを変えて1周する。 */
    private fun EdgeScroll.circle(step: Int, from: Int = -90) = (1..360 / STEP).map { moveToward(from + it * step) }

    @Test fun verticalEdgeFollowsOnlyVerticalMotion() {
        for (circular in listOf(false, true)) {
            val edge = startUpward(swipe = true, circular = circular)
            assertEquals(-12f, edge.move(1f, -12f), 0f)
            assertEquals(-9f, edge.move(-2f, -9f), 0f)
        }
    }

    @Test fun horizontalEdgeFollowsOnlyHorizontalMotion() {
        for (circular in listOf(false, true)) {
            val edge = EdgeScroll(false, 10f, 0f, true, circular)
            assertEquals(12f, edge.move(12f, 1f), 0f)
            assertEquals(9f, edge.move(9f, -2f), 0f)
        }
    }

    @Test fun clockwiseCircleScrollsDown() {
        val amounts = startUpward(swipe = false, circular = true).circle(STEP)
        // 曲がりが小さいうちは動かず、円とみなした時点でそれまでの分も加える。
        assertEquals(listOf(0f, 0f, 3 * LENGTH, LENGTH), amounts.take(4).map { Math.round(it).toFloat() })
        assertEquals(amounts.size * LENGTH, amounts.sum(), 0.01f)
    }

    @Test fun counterclockwiseCircleScrollsUp() {
        val amounts = startUpward(swipe = false, circular = true).circle(-STEP)
        assertEquals(-amounts.size * LENGTH, amounts.sum(), 0.01f)
    }

    @Test fun turningBackReversesTheCircle() {
        for (step in listOf(STEP, -STEP)) {
            val edge = startUpward(swipe = false, circular = true)
            edge.circle(step)
            val sign = if (step > 0) 1 else -1
            // 1周すると上向きに戻るので、下向きが引き返す動きになる。
            assertEquals(-sign * LENGTH, edge.moveToward(90), 0.01f)
            assertEquals(-sign * LENGTH, edge.moveToward(90), 0.01f)
            assertEquals(sign * LENGTH, edge.moveToward(-90), 0.01f)
        }
    }

    @Test fun turningBackAlongTheEdgeReversesTheSwipe() {
        for (circular in listOf(false, true)) {
            val edge = startUpward(swipe = true, circular = circular)
            assertEquals(-LENGTH, edge.moveToward(-90), 0.01f)
            assertEquals(LENGTH, edge.moveToward(90), 0.01f)
            assertEquals(-LENGTH, edge.moveToward(-90), 0.01f)
        }
    }

    @Test fun circleKeepsTheDirectionOfTheSwipe() {
        for (step in listOf(STEP, -STEP)) {
            // 上へなぞり始めてから下へ戻ると、円の向きによらず下へ進み続ける。
            val vertical = startUpward(swipe = true, circular = true)
            vertical.moveToward(90)
            val down = vertical.circle(step, from = 90)
            assertTrue("$step $down", down.all { it > 0 })
            val right = EdgeScroll(false, 10f, 0f, true, true).circle(step, from = 0)
            assertTrue("$step $right", right.all { it > 0 })
        }
    }

    private companion object {
        /** 1回の移動量。進行方向を調べる間隔より長くする。 */
        const val LENGTH = 10f

        /** 円を描くときに、1回の移動で向きを変える角度。 */
        const val STEP = 20
    }
}
