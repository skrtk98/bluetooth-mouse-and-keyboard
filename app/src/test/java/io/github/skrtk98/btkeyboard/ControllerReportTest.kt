package io.github.skrtk98.btkeyboard

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerReportTest {
    @Test fun encodesButtonsHatAndAxes() {
        assertArrayEquals(
            byteArrayOf(-1, 0x7F, 1, -128, 0, 0, 0x2C, 1, 1, 0x40, 2),
            ControllerReport(
                Controller.GAMEPAD, ControllerReport.A or ControllerReport.R3, 2, listOf(32767, -32767, 0, 300),
            ).toBytes(),
        )
    }

    /** 記述子が宣言する入力のビット数と、実際に送る長さが食い違うとPC側で読めない。 */
    @Test fun descriptorMatchesReportLength() {
        val d = HidDescriptor.BYTES.map { it.toInt() and 0xFF }
        val bits = mutableMapOf<Int, Int>()
        var i = 0
        var id = 0
        var size = 0
        var count = 0
        while (i < d.size) {
            when (d[i]) {
                0x85 -> id = d[i + 1]
                0x75 -> size = d[i + 1]
                0x95 -> count = d[i + 1]
                0x81 -> bits[id] = (bits[id] ?: 0) + size * count
            }
            i += 1 + d[i] % 4
        }
        val lengths = mapOf(KeyboardReport.ID to KeyboardReport.SIZE, MouseReport.ID to MouseReport(0).toBytes().size) +
            (ConsumerReport.ID to ConsumerReport.toBytes(0).size) +
            Controller.entries.associate { it.id to ControllerReport(it).toBytes().size }
        assertEquals(lengths.mapValues { it.value * 8 }, bits)
    }

    @Test fun descriptorFitsInSdpRecord() {
        assertTrue("${HidDescriptor.BYTES.size}", HidDescriptor.BYTES.size <= HidDescriptor.MAX_SIZE)
    }

    @Test fun hatGoesClockwiseFromUp() {
        val directions = listOf(0 to -9, 9 to -9, 9 to 0, 9 to 9, 0 to 9, -9 to 9, -9 to 0, -9 to -9)
        assertEquals((0..7).toList(), directions.map { (x, y) -> ControllerReport.hat(x.toFloat(), y.toFloat(), 5f) })
        assertEquals(0, ControllerReport.hat(-1f, -9f, 5f))
        assertEquals(ControllerReport.HAT_CENTER, ControllerReport.hat(3f, 3f, 5f))
    }

    @Test fun stickStaysInsideTheCircle() {
        assertEquals(0 to 0, ControllerReport.stick(0f, 0f, 10f))
        assertEquals(16384 to 0, ControllerReport.stick(5f, 0f, 10f))
        assertEquals(19660 to -26214, ControllerReport.stick(30f, -40f, 10f))
        assertEquals(-32767, ControllerReport.axis(-3f))
    }

    @Test fun onlyAxisChangesMayBeSkipped() {
        val report = ControllerReport(Controller.GAMEPAD, buttons = 1)
        assertTrue(report.copy(axes = listOf(1, 2, 3, 4)).canReplace(report))
        assertFalse(report.copy(buttons = 0).canReplace(report))
        assertFalse(report.copy(hat = 0).canReplace(report))
        assertFalse(report.copy(controller = Controller.JOYSTICK).canReplace(report))
    }
}
