package io.github.skrtk98.btkeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HidDescriptorTest {
    @Test fun descriptorFitsInSdpRecord() {
        assertTrue("${HidDescriptor.BYTES.size}", HidDescriptor.BYTES.size <= HidDescriptor.MAX_SIZE)
    }

    @Test fun reportIdsAreUnique() {
        val d = HidDescriptor.BYTES.map { it.toInt() and 0xFF }
        val ids = mutableListOf<Int>()
        var i = 0
        while (i < d.size) {
            if (d[i] == 0x85) ids += d[i + 1]
            i += 1 + d[i] % 4
        }
        // キーボード、音量とメディア、マウスと、コントローラーの数だけある。
        assertEquals("$ids", 3 + Controller.entries.size, ids.size)
        assertEquals(ids.distinct(), ids)
    }
}
