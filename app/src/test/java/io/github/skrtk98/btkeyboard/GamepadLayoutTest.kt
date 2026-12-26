package io.github.skrtk98.btkeyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class GamepadLayoutTest {
    @Test fun `保存した配置をそのまま読み戻す`() {
        val layout = mapOf("A" to Placement(860, 720), "HAT" to Placement(0, 1000, 150))
        assertEquals(layout, GamepadLayout.parse(GamepadLayout.format(layout)))
        assertEquals(emptyMap<String, Placement>(), GamepadLayout.parse(GamepadLayout.format(emptyMap())))
    }

    @Test fun `読み取れないものは飛ばす`() {
        val text = "A,1,2,100;B,1,2;X,1,2,3,100;Y,-1,2,100;L1,1,2,55;L2,1,2,210;L3,a,2,100;R1,1,1001,100"
        assertEquals(mapOf("A" to Placement(1, 2)), GamepadLayout.parse(text))
    }

    @Test fun `画面からはみ出さない`() {
        assertEquals(40f to 60f, GamepadLayout.span(50f, 20f, 100f))
        assertEquals(0f to 20f, GamepadLayout.span(5f, 20f, 100f))
        assertEquals(80f to 100f, GamepadLayout.span(99f, 20f, 100f))
        assertEquals(0f to 100f, GamepadLayout.span(10f, 160f, 100f))
    }

    @Test fun `近くの部品と中心をそろえる`() {
        assertEquals(100f, GamepadLayout.snap(103f, listOf(90f, 100f, 200f), 5f))
        assertEquals(106f, GamepadLayout.snap(106f, listOf(100f, 200f), 5f))
        assertEquals(7f, GamepadLayout.snap(7f, emptyList(), 5f))
    }
}
