package io.github.skrtk98.btkeyboard

import io.github.skrtk98.btkeyboard.TrackpadGestures.Point
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class TrackpadGesturesTest {
    private val log = mutableListOf<String>()
    private var moved = 0
    private var pending: (() -> Unit)? = null
    private var time = 0L

    private val gestures = TrackpadGestures(
        object : TrackpadGestures.Output {
            override fun move(dx: Int, dy: Int) { moved += dx; log += "move ${Integer.signum(dx)} ${Integer.signum(dy)}" }
            override fun scroll(wheel: Int, pan: Int) { log += "scroll $wheel $pan" }
            override fun button(button: Int, pressed: Boolean) { log += (if (pressed) "press " else "release ") + button }
        },
        object : TrackpadGestures.Timer {
            override fun schedule(delayMs: Long, action: () -> Unit) { pending = action }
            override fun cancel() { pending = null }
        },
    )

    private fun fireTimer() { pending!!.also { pending = null }() }
    private fun down(id: Int, x: Float = 0f, y: Float = 0f) = gestures.down(Point(id, x, y), time)
    private fun up(id: Int) { time += 20; gestures.up(id, time) }
    private fun move(vararg points: Point) { time += 10; gestures.move(points.toList(), time) }

    @Test fun tapClicksLeft() {
        down(0); up(0)
        assertEquals(listOf("press 1"), log)
        fireTimer()
        assertEquals(listOf("press 1", "release 1"), log)
    }

    @Test fun doubleTapClicksTwice() {
        down(0); up(0); down(0); up(0); fireTimer()
        assertEquals(listOf("press 1", "release 1", "press 1", "release 1"), log)
    }

    @Test fun tapThenMoveDrags() {
        down(0); up(0); down(0)
        assertNull(pending)
        move(Point(0, 10f, 0f)); move(Point(0, 20f, 0f)); up(0)
        assertEquals(listOf("press 1", "move 1 0", "release 1"), log)
        assertNull(pending)
    }

    @Test fun secondFingerEndsDrag() {
        down(0); up(0); down(0); move(Point(0, 10f, 0f)); down(1)
        assertEquals(listOf("press 1", "release 1"), log)
        up(0); up(1)
        assertEquals(2, log.size)
    }

    @Test fun twoAndThreeFingerTaps() {
        down(0); down(1); up(0); up(1)
        down(0); down(1); down(2); up(0); up(1); up(2)
        assertEquals(listOf("press 2", "release 2", "press 4", "release 4"), log)
    }

    @Test fun longPressAndMoveDoNotClick() {
        down(0); time += 500; up(0)
        assertTrue(log.isEmpty())
        down(0); move(Point(0, 10f, 0f)); up(0)
        assertTrue(log.isEmpty())
    }

    @Test fun twoFingersScrollWithTheContent() {
        down(0); down(1)
        move(Point(0, 0f, 10f), Point(1, 0f, 10f))
        move(Point(0, 0f, 42f), Point(1, 0f, 42f))
        move(Point(0, 32f, 42f), Point(1, 32f, 42f))
        assertEquals(listOf("scroll 2 0", "scroll 0 -2"), log)
        // 片方の指だけが残っても、ポインターは動かない
        up(0); move(Point(1, 100f, 100f)); up(1)
        assertEquals(2, log.size)
    }

    @Test fun slowMovementIsNotLost() {
        down(0); time += 300; move(Point(0, 0f, 0f))
        repeat(20) { move(Point(0, (it + 1) * 0.25f, 0f)) }
        assertTrue(log.isNotEmpty() && log.all { it == "move 1 0" })
    }

    @Test fun cancelReleasesButton() {
        down(0); up(0); gestures.cancel()
        assertEquals(listOf("press 1", "release 1"), log)
        assertNull(pending)
        down(0); up(0); down(0); gestures.cancel()
        assertEquals("release 1", log.last())
    }

    private fun swipe(options: TrackpadGestures.Options, step: Float): Int {
        gestures.options = options
        moved = 0
        down(0)
        for (i in 1..11) move(Point(0, i * step, 0f))
        up(0)
        return moved
    }

    @Test fun pointerSpeedScalesMovement() {
        val normal = swipe(TrackpadGestures.Options(), 10f)
        assertEquals(normal * 2, swipe(TrackpadGestures.Options(pointerSpeed = 2f), 10f))
    }

    @Test fun withoutAccelerationMovementIsProportional() {
        val options = TrackpadGestures.Options(acceleration = 0f)
        assertEquals(200, swipe(options, 10f))
        assertEquals(400, swipe(options, 20f))
        assertTrue(swipe(TrackpadGestures.Options(), 20f) > 400)
    }

    @Test fun scrollSpeedScalesTheWheel() {
        gestures.options = TrackpadGestures.Options(scrollSpeed = 2f)
        down(0); down(1)
        move(Point(0, 0f, 8f), Point(1, 0f, 8f)); log.clear()
        move(Point(0, 0f, 28f), Point(1, 0f, 28f))
        assertEquals(listOf("scroll 2 0"), log)
    }

    // 端スクロールと回転スクロール。パッドは 400 x 300 dp。

    private fun useEdges(swipe: Boolean = false, circular: Boolean = false, reverse: Boolean = false) {
        gestures.width = 400f
        gestures.height = 300f
        gestures.options = TrackpadGestures.Options(
            edgeScroll = swipe, circularScroll = circular, reverseEdgeScroll = reverse,
        )
    }

    /** 点を順に結んで、4 dp ずつ動かす。 */
    private fun trace(vararg path: Pair<Float, Float>) {
        var (x, y) = path.first()
        down(0, x, y)
        for ((toX, toY) in path.drop(1)) {
            val steps = (hypot(toX - x, toY - y) / 4).toInt().coerceAtLeast(1)
            val fromX = x
            val fromY = y
            for (i in 1..steps) {
                x = fromX + (toX - fromX) * i / steps
                y = fromY + (toY - fromY) * i / steps
                move(Point(0, x, y))
            }
        }
    }

    /** 中心 (cx, cy)、半径 r の円周上の点。角度は度で、増える向きが右回り。 */
    private fun arc(cx: Float, cy: Float, r: Float, from: Int, to: Int) =
        IntProgression.fromClosedRange(from, to, if (to > from) 5 else -5).map {
            val angle = Math.toRadians(it.toDouble())
            (cx + r * cos(angle)).toFloat() to (cy + r * sin(angle)).toFloat()
        }.toTypedArray()

    private fun takeWheel() = log.filter { it.startsWith("scroll") }.sumOf { it.split(" ")[1].toInt() }.also {
        assertTrue("$log", log.none { entry -> entry.startsWith("move") })
        log.clear()
    }

    private fun takePan() = log.filter { it.startsWith("scroll") }.sumOf { it.split(" ")[2].toInt() }

    @Test fun reverseScrollFlipsOnlyTheWheel() {
        gestures.options = TrackpadGestures.Options(reverseScroll = true)
        down(0); down(1)
        move(Point(0, 0f, 8f), Point(1, 0f, 8f)); log.clear()
        move(Point(0, 0f, 28f), Point(1, 0f, 28f))
        assertEquals(listOf("scroll -1 0"), log)
        log.clear()
        move(Point(0, 20f, 28f), Point(1, 20f, 28f))
        assertEquals(listOf("scroll 0 -1"), log)
    }

    @Test fun edgesMoveThePointerWhenDisabled() {
        useEdges()
        trace(390f to 50f, 390f to 200f)
        assertTrue(log.isNotEmpty() && log.all { it.startsWith("move") })
    }

    @Test fun sideEdgeScrollsVertically() {
        useEdges(swipe = true)
        trace(390f to 50f, 390f to 200f, 390f to 50f)
        val back = log.map { it.split(" ")[1].toInt() }
        assertEquals(-5, back.filter { it < 0 }.sum())
        assertTrue(back.filter { it > 0 }.sum() >= 5)
    }

    @Test fun reverseEdgeScrollFlipsTheWheel() {
        useEdges(swipe = true, reverse = true)
        trace(10f to 50f, 10f to 200f)
        assertTrue(takeWheel() > 0)
    }

    @Test fun bottomEdgeScrollsHorizontally() {
        useEdges(swipe = true)
        trace(100f to 290f, 250f to 290f)
        assertEquals(5, takePan())
        assertEquals(0, takeWheel())
    }

    @Test fun movingInwardFromTheEdgeMovesThePointer() {
        useEdges(swipe = true, circular = true)
        trace(390f to 150f, 200f to 140f)
        assertTrue(log.isNotEmpty() && log.all { it.startsWith("move") })
    }

    @Test fun dragsIgnoreTheEdge() {
        useEdges(swipe = true, circular = true)
        down(0, 390f, 50f); up(0)
        trace(390f to 50f, 390f to 200f)
        assertTrue(log.none { it.startsWith("scroll") })
        up(0); log.clear()
        gestures.buttonHeld = true
        down(0, 390f, 50f); move(Point(0, 390f, 70f)); move(Point(0, 390f, 90f)); up(0)
        assertEquals(listOf("move 0 1"), log)
        gestures.buttonHeld = false
        log.clear()
        // 指を置いた後でボタンを押してもよい。
        down(0, 390f, 50f)
        gestures.buttonHeld = true
        move(Point(0, 390f, 70f)); move(Point(0, 390f, 90f))
        assertEquals(listOf("move 0 1"), log)
    }

    @Test fun movingDiagonallyFromACornerMovesThePointer() {
        useEdges(swipe = true, circular = true)
        trace(390f to 10f, 290f to 105f)
        assertTrue(log.isNotEmpty() && log.all { it.startsWith("move") })
        up(0); log.clear()
        trace(390f to 10f, 390f to 150f)
        assertTrue(takeWheel() < 0)
    }

    @Test fun coarselySampledCirclesNeverReverse() {
        useEdges(circular = true)
        trace(*arc(370f, 150f, 20f, 0, 180))
        for (angle in 270..1440 step 90) {
            val radians = Math.toRadians(angle.toDouble())
            move(Point(0, (370 + 20 * cos(radians)).toFloat(), (150 + 20 * sin(radians)).toFloat()))
        }
        assertTrue("$log", log.isNotEmpty() && log.all { it.startsWith("scroll -") })
    }

    @Test fun turningRightAfterTheStartKeepsTheDirection() {
        useEdges(swipe = true, circular = true)
        down(0, 10f, 50f); move(Point(0, 10f, 58f)); move(Point(0, 26f, 58f))
        for (y in 54 downTo 10 step 4) move(Point(0, 26f, y.toFloat()))
        assertTrue("$log", log.isNotEmpty() && log.all { it.startsWith("scroll -") })
    }

    @Test fun edgeTapStillClicks() {
        useEdges(swipe = true, circular = true)
        down(0, 390f, 50f); up(0)
        assertEquals(listOf("press 1"), log)
    }

    @Test fun clockwiseCirclesScrollDownFromAnyEdge() {
        // 中心がパッドの中央でなくても、小さな円でもよい。
        for ((cx, cy, r, start) in listOf(
            listOf(200f, 150f, 140f, -90f), // 上端
            listOf(330f, 150f, 60f, 0f), // 右端
            listOf(70f, 150f, 60f, 180f), // 左端
            listOf(200f, 250f, 40f, 90f), // 下端
        )) {
            val from = start.toInt()
            useEdges(circular = true)
            val length = 2 * 2 * Math.PI * r
            trace(*arc(cx, cy, r, from, from + 720))
            up(0)
            assertEquals("right $cx", -length / 24, takeWheel().toDouble(), 2.0)
            trace(*arc(cx, cy, r, from, from - 720))
            up(0)
            assertEquals("left $cx", length / 24, takeWheel().toDouble(), 2.0)
        }
    }

    @Test fun straightSwipeDoesNotScrollWhenOnlyCirclesAreEnabled() {
        useEdges(circular = true)
        trace(390f to 50f, 390f to 250f, 390f to 50f)
        assertEquals(emptyList<String>(), log)
    }

    @Test fun reversingTheCircleReversesTheScroll() {
        useEdges(circular = true)
        trace(*arc(330f, 150f, 60f, 0, 360))
        assertTrue(takeWheel() < -10)
        for ((x, y) in arc(330f, 150f, 60f, 360, 0)) move(Point(0, x, y))
        assertTrue(takeWheel() > 10)
    }

    @Test fun circleContinuesTheEdgeSwipe() {
        // 左端を下へなぞり始めると左回りになるが、そのまま下へスクロールし続ける。
        useEdges(swipe = true, circular = true)
        trace(*arc(70f, 150f, 60f, 180, 100))
        assertTrue(takeWheel() < 0)
        repeat(3) {
            for ((x, y) in arc(70f, 150f, 60f, 100, -260)) move(Point(0, x, y))
            assertTrue(takeWheel() < -10)
        }
    }

    @Test fun edgeSwipeBackAndForthWorksWithCirclesEnabled() {
        useEdges(swipe = true, circular = true)
        // 親指でなぞると、少し弧を描く。
        val down = arc(190f, 150f, 200f, -25, 25)
        trace(*down)
        val first = takeWheel()
        for ((x, y) in down.reversed()) move(Point(0, x, y))
        val second = takeWheel()
        for ((x, y) in down) move(Point(0, x, y))
        val third = takeWheel()
        assertTrue("$first $second $third", first < -4 && second > 4 && third < -4)
    }

    @Test fun rectangularTraceKeepsScrolling() {
        useEdges(circular = true)
        trace(390f to 100f, 390f to 290f, 10f to 290f, 10f to 10f, 390f to 10f, 390f to 290f)
        assertEquals(-(190 + 380 + 280 + 380 + 280) / 24.0, takeWheel().toDouble(), 2.0)
    }
}

class MouseReportTest {
    @Test fun encodesSignedLittleEndian() {
        assertArrayEquals(
            byteArrayOf(1, 0x2C, 0x01, -2, -1, 1, -1),
            MouseReport(1, dx = 300, dy = -2, wheel = 1, pan = -1).toBytes(),
        )
    }

    @Test fun mergesOnlyWithSameButtons() {
        assertEquals(MouseReport(1, 3, 5), MouseReport(1, 1, 2).mergeOrNull(MouseReport(1, 2, 3)))
        assertNull(MouseReport(0).mergeOrNull(MouseReport(1)))
    }
}
