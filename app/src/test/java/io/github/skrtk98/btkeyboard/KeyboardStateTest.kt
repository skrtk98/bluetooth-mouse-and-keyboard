package io.github.skrtk98.btkeyboard

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardStateTest {
    private val reports = mutableListOf<List<Int>>()
    private val state = KeyboardState { r -> reports += r.map { it.toInt() and 0xFF } }

    private val a = Usage.A
    private val b = Usage.A + 1
    private val shift = Usage.LEFT_SHIFT

    private fun report(mods: Int, vararg keys: Int) =
        listOf(mods, 0) + keys.toList() + List(6 - keys.size) { 0 }

    private fun tap(usage: Int) {
        state.down(usage)
        state.up(usage)
    }

    @Test fun tapSendsPressAndRelease() {
        tap(a)
        assertEquals(listOf(report(0, a), report(0)), reports)
    }

    @Test fun heldModifierIsNotLatchedAfterChord() {
        state.down(shift); tap(a); state.up(shift)
        assertEquals(listOf(report(2), report(2, a), report(2), report(0)), reports)
    }

    @Test fun tappedModifierAppliesToNextKeyOnly() {
        tap(shift)
        reports.clear()
        state.down(a); state.down(b); state.up(a); state.up(b)
        assertEquals(listOf(report(2, a), report(0, a, b), report(0, b), report(0)), reports)
    }

    @Test fun doubleTapLocksAndThirdTapUnlocks() {
        tap(shift); tap(shift)
        assertEquals(KeyboardState.Sticky.LOCKED, state.sticky(shift))
        tap(a); tap(a)
        assertEquals(report(2), reports.last())
        tap(shift)
        assertEquals(KeyboardState.Sticky.OFF, state.sticky(shift))
        assertEquals(report(0), reports.last())
    }

    @Test fun windowsKeyIsNeverLatched() {
        tap(Usage.LEFT_GUI)
        assertEquals(listOf(report(8), report(0)), reports)
    }

    @Test fun rollOverIsReportedAndRecovers() {
        val keys = (0..6).map { a + it }
        keys.forEach(state::down)
        assertEquals(listOf(0, 0) + List(6) { 1 }, reports.last())
        state.up(keys.last())
        assertEquals(report(0, *keys.take(6).toIntArray()), reports.last())
    }

    @Test fun releaseAllClearsEverything() {
        tap(shift); tap(shift); state.down(a)
        state.releaseAll()
        assertEquals(report(0), reports.last())
        assertEquals(KeyboardState.Sticky.OFF, state.sticky(shift))
    }
}

class KeyLayoutTest {
    @Test fun everyRowHasTheSameWidth() {
        for (layout in KeyLayout.entries) for ((i, row) in layout.rows.withIndex()) {
            assertEquals("$layout row $i", KeyLayout.ROW_WIDTH, row.map { it.width }.sum(), 0.001f)
        }
    }

    @Test fun usagesFitTheDescriptor() {
        for (key in KeyLayout.entries.flatMap { it.rows }.flatten()) {
            assert(key.usage in Usage.A..0xDD || KeyboardState.isModifier(key.usage)) { key.label }
        }
    }

    @Test fun lettersAndDigitsFollowTheHidTable() {
        val keys = KeyLayout.JIS.rows.flatten().associate { it.label to it.usage }
        assertArrayEquals(
            intArrayOf(0x04, 0x1D, 0x1E, 0x26, 0x27),
            listOf("A", "Z", "1", "9", "0").map { keys.getValue(it) }.toIntArray(),
        )
    }
}
