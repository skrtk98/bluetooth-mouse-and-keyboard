package io.github.skrtk98.btkeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutTest {
    private val custom = Keys(KeyboardReport.CTRL or KeyboardReport.SHIFT, letter('T'))

    @Test
    fun `保存した並びをそのまま読み戻す`() {
        val shortcuts = listOf(Preset.VOLUME_UP, custom, Preset.COPY, Keys(0, Usage.F1 + 4))
        assertEquals(shortcuts, Shortcut.parse(Shortcut.format(shortcuts)))
        assertEquals(emptyList<Shortcut>(), Shortcut.parse(Shortcut.format(emptyList())))
        assertEquals(Shortcut.DEFAULT, Shortcut.parse(Shortcut.format(Shortcut.DEFAULT)))
    }

    @Test
    fun `読み取れないものと重複は飛ばす`() {
        assertEquals(listOf(Preset.COPY), Shortcut.parse("COPY,UNKNOWN,1+,99+4,1+224,1+2+3,COPY"))
    }

    @Test
    fun `Mac では Command と組み合わせる`() {
        assertEquals(Keys(KeyboardReport.CTRL, letter('C')), Preset.COPY.keys(mac = false))
        assertEquals(Keys(KeyboardReport.GUI, letter('C')), Preset.COPY.keys(mac = true))
        assertEquals(Preset.MUTE.keys(mac = false), Preset.MUTE.keys(mac = true))
        assertEquals(custom, custom.keys(mac = true))
    }

    @Test
    fun `名前は配列とPCの種類に合わせる`() {
        assertEquals("Ctrl+Shift+T", custom.label(KeyLayout.JIS, mac = false))
        assertEquals("Option+Cmd+Space", Keys(0x0C, Usage.SPACE).label(KeyLayout.US, mac = true))
        assertEquals("@", Keys(0, 0x2F).label(KeyLayout.JIS, mac = false))
        assertEquals("[", Keys(0, 0x2F).label(KeyLayout.US, mac = false))
        assertEquals("0x89", Keys(0, 0x89).label(KeyLayout.US, mac = false))
    }

    @Test
    fun `選べるキーは重複せず、保存できる`() {
        for (layout in KeyLayout.entries) {
            val keys = layout.shortcutKeys.map { Keys(1, it.usage) }
            assertEquals(keys, Shortcut.parse(Shortcut.format(keys)))
            assertTrue(layout.shortcutKeys.none { layout.keyName(it.usage).isEmpty() })
        }
    }
}
