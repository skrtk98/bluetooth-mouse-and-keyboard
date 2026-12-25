package io.github.skrtk98.btkeyboard

import io.github.skrtk98.btkeyboard.TrackpadGestures.Point
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackpadGesturesTest {
    private val log = mutableListOf<String>()
    private var pending: (() -> Unit)? = null
    private var time = 0L

    private val gestures = TrackpadGestures(
        object : TrackpadGestures.Output {
            override fun move(dx: Int, dy: Int) { log += "move ${Integer.signum(dx)} ${Integer.signum(dy)}" }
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
