package io.github.skrtk98.btkeyboard

/** 再接続を試す間隔。最初は短く、だんだん延ばし、[GIVE_UP_AFTER_MS] を過ぎたらやめる。 */
class ReconnectBackoff {
    private var startedAt = 0L
    private var attempts = 0

    fun start(now: Long) {
        startedAt = now
        attempts = 0
    }

    /** 次に試すまでの時間。やめるときは null。 */
    fun nextDelay(now: Long): Long? {
        if (now - startedAt >= GIVE_UP_AFTER_MS) return null
        return DELAYS_MS[attempts.coerceAtMost(DELAYS_MS.lastIndex)].also { attempts++ }
    }

    companion object {
        val DELAYS_MS = listOf(1_000L, 2_000L, 5_000L, 10_000L, 20_000L, 30_000L)
        const val GIVE_UP_AFTER_MS = 10 * 60_000L
    }
}
