package io.github.skrtk98.btkeyboard

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MouseReportTest {
    @Test fun encodesMovesAsLittleEndian() {
        assertArrayEquals(
            byteArrayOf(5, 0x34, 0x12, -2, -1, 3, -4),
            MouseReport(MouseReport.LEFT or MouseReport.MIDDLE, 0x1234, -2, 3, -4).toBytes(),
        )
        assertArrayEquals(
            byteArrayOf(0, -52, -19, 0x78, 0x56, 0, 0),
            MouseReport(0, -0x1234, 0x5678).toBytes(),
        )
    }

    @Test fun clampsMovesAndWheelToTheDescriptorRange() {
        assertArrayEquals(
            byteArrayOf(0, -1, 0x7F, 1, -128, 127, -127),
            MouseReport(0, 40000, -40000, 200, -200).toBytes(),
        )
        assertArrayEquals(
            byteArrayOf(0, 1, -128, -1, 0x7F, -127, 127),
            MouseReport(0, -32768, 32768, -128, 128).toBytes(),
        )
    }

    @Test fun mergesReportsWithTheSameButtons() {
        val first = MouseReport(MouseReport.LEFT, 1, -2, 3, -4)
        val next = MouseReport(MouseReport.LEFT, 10, 20, -30, 40)
        assertEquals(MouseReport(MouseReport.LEFT, 11, 18, -27, 36), first.mergeOrNull(next))
    }

    @Test fun doesNotMergeAcrossButtonChanges() {
        assertNull(MouseReport(MouseReport.LEFT, 1).mergeOrNull(MouseReport(0, 1)))
        assertNull(MouseReport(0).mergeOrNull(MouseReport(MouseReport.RIGHT)))
    }
}
