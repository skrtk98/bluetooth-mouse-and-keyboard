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

    @Test fun heldModifierIsNotLatchedAfterMouseUse() {
        state.down(shift); state.onMouseUsed(); state.up(shift)
        assertEquals(listOf(report(2), report(0)), reports)
        tap(shift)
        assertEquals(KeyboardState.Sticky.LATCHED, state.sticky(shift))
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

    @Test fun fnIsStickyButNeverSent() {
        tap(Usage.FN)
        assertEquals(KeyboardState.Sticky.LATCHED, state.sticky(Usage.FN))
        assertEquals(true, state.fnActive)
        tap(a)
        assertEquals(false, state.fnActive)
        assertEquals(listOf(report(0, a), report(0)), reports)
    }

    @Test fun fnCombinesWithRealModifiers() {
        tap(shift); tap(Usage.FN)
        reports.clear()
        tap(a)
        assertEquals(listOf(report(2, a), report(0)), reports)
    }

    @Test fun shortcutPressesModifierFirstAndReleasesItLast() {
        state.shortcutDown(KeyboardReport.CTRL, b); state.shortcutUp()
        assertEquals(listOf(report(1), report(1, b), report(1), report(0)), reports)
    }

    @Test fun shortcutIgnoresAndKeepsStickyModifiers() {
        tap(shift); tap(shift)
        reports.clear()
        state.shortcutDown(KeyboardReport.CTRL, b); state.shortcutUp()
        assertEquals(listOf(report(1), report(1, b), report(1), report(2)), reports)
        assertEquals(KeyboardState.Sticky.LOCKED, state.sticky(shift))
    }

    @Test fun shortcutWithoutModifiersIgnoresStickyModifiers() {
        tap(shift); tap(shift)
        reports.clear()
        state.shortcutDown(0, b); state.shortcutUp()
        assertEquals(listOf(report(0), report(0, b), report(0), report(2)), reports)
    }

    @Test fun releaseAllDropsShortcut() {
        state.shortcutDown(KeyboardReport.CTRL, b); state.releaseAll()
        assertEquals(report(0), reports.last())
        val count = reports.size
        state.shortcutUp()
        assertEquals(count, reports.size)
    }

    @Test fun releasingFnKeepsLatchedModifierOnHeldKey() {
        state.down(Usage.FN); tap(shift); state.down(a)
        reports.clear()
        state.up(Usage.FN)
        assertEquals(emptyList<List<Int>>(), reports)
    }
}

class KeyLayoutTest {
    private val variants = KeyLayout.entries.flatMap { listOf(it to it.full, it to it.compact, it to it.divided) }

    @Test fun everyRowHasTheSameWidth() {
        for ((layout, rows) in variants) {
            val expected = if (rows === layout.full) 16f else 15f
            for ((i, row) in rows.withIndex()) {
                assertEquals("$layout row $i", expected, row.map { it.width }.sum(), 0.001f)
            }
        }
    }

    @Test fun usagesFitTheDescriptor() {
        for (key in variants.flatMap { it.second }.flatten()) {
            assert(key.usage in Usage.A..0xDD || KeyboardState.isModifier(key.usage)) { key.label }
        }
    }

    @Test fun joinedKeysAlignWithTheKeyAbove() {
        for ((layout, rows) in variants) for ((i, row) in rows.withIndex()) {
            for ((k, key) in row.withIndex()) if (key.joinsAbove) {
                val above = rows[i - 1].indexOfFirst { it.usage == key.usage }
                fun right(keys: List<Key>, index: Int) = keys.take(index + 1).map { it.width }.sum()
                assertEquals("$layout", right(rows[i - 1], above), right(row, k), 0.001f)
            }
        }
    }

    @Test fun eachUsageAppearsOnce() {
        for ((layout, rows) in variants) {
            var usages = rows.flatten().filterNot { it.joinsAbove }.map { it.usage }
            // 左右に分けた配列では、Space だけが両側にある。
            if (rows === layout.divided) usages = usages - Usage.SPACE
            assertEquals("$layout", usages.distinct(), usages)
        }
    }

    @Test fun dividedRowsBreakAtTheSameWidth() {
        for (layout in KeyLayout.entries) for ((i, row) in layout.divided.withIndex()) {
            val edges = row.runningFold(0f) { x, key -> x + key.width }
            assert(KeyLayout.DIVIDED_LEFT in edges) { "$layout row $i: $edges" }
            assertEquals(KeyLayout.DIVIDED_WIDTH, edges.last(), 0f)
        }
    }

    @Test fun dividedLayoutHasTheSameKeysAsTheCompactLayout() {
        fun List<List<Key>>.keys() = flatten().map { Triple(it.label, it.usage, it.shifted) }.distinct()
        for (layout in KeyLayout.entries) assertEquals("$layout", layout.compact.keys(), layout.divided.keys())
    }

    @Test fun compactLayoutReachesEveryKeyOfTheFullLayout() {
        for (layout in KeyLayout.entries) {
            val direct = layout.compact.flatten().map { it.usage }
            val reachable = direct + direct.mapNotNull { layout.fnKey(it)?.usage }
            assertEquals("$layout", emptySet<Int>(), layout.full.flatten().map { it.usage }.toSet() - reachable.toSet())
        }
    }

    @Test fun lettersAndDigitsFollowTheHidTable() {
        val keys = KeyLayout.JIS.full.flatten().associate { it.label to it.usage }
        assertArrayEquals(
            intArrayOf(0x04, 0x1D, 0x1E, 0x26, 0x27),
            listOf("A", "Z", "1", "9", "0").map { keys.getValue(it) }.toIntArray(),
        )
    }
}
