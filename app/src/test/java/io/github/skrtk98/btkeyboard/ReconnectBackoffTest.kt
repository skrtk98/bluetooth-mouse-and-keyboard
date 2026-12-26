package io.github.skrtk98.btkeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReconnectBackoffTest {
    private val backoff = ReconnectBackoff()

    @Test fun delaysGrowThenStayConstant() {
        backoff.start(0)
        val delays = List(8) { backoff.nextDelay(0) }
        assertEquals(ReconnectBackoff.DELAYS_MS + List(2) { 30_000L }, delays)
    }

    @Test fun givesUpAndCanStartAgain() {
        backoff.start(1_000)
        backoff.nextDelay(1_000)
        assertNull(backoff.nextDelay(1_000 + ReconnectBackoff.GIVE_UP_AFTER_MS))
        backoff.start(5_000_000)
        assertEquals(1_000L, backoff.nextDelay(5_000_000))
    }
}
