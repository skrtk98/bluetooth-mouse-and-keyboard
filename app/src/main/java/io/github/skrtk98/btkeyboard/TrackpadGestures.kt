package io.github.skrtk98.btkeyboard

import kotlin.math.hypot

/**
 * 指の動きをマウス操作に変換する。座標の単位は dp、時刻の単位はミリ秒。
 *
 * 左クリックのボタンは、タップから [DRAG_WINDOW_MS] の間は押したままにする。その間に
 * 再び触れて動かすとドラッグになり、動かさずに離すとダブルクリックになる。
 */
class TrackpadGestures(private val output: Output, private val timer: Timer) {
    interface Output {
        fun move(dx: Int, dy: Int)
        fun scroll(wheel: Int, pan: Int)
        fun button(button: Int, pressed: Boolean)
    }

    /** 予約できる処理は同時に1つだけ。 */
    interface Timer {
        fun schedule(delayMs: Long, action: () -> Unit)
        fun cancel()
    }

    class Point(val id: Int, val x: Float, val y: Float)

    private val fingers = HashMap<Int, Point>()
    private var maxFingers = 0
    private var startTime = 0L
    private var lastTime = 0L
    private var travelX = 0f
    private var travelY = 0f
    private var moved = false

    /** タップ後、ボタンを離す予約が残っている。 */
    private var releasePending = false

    /** タップに続けて触れているため、左ボタンを押したままにしている。 */
    private var dragging = false

    // 整数に丸めた残り。次の移動に繰り越す。
    private var restX = 0f
    private var restY = 0f
    private var restWheel = 0f
    private var restPan = 0f

    fun down(point: Point, time: Long) {
        if (fingers.isEmpty()) begin(time)
        fingers[point.id] = point
        maxFingers = maxOf(maxFingers, fingers.size)
        if (dragging && maxFingers > 1) {
            dragging = false
            output.button(MouseReport.LEFT, false)
        }
    }

    fun move(points: List<Point>, time: Long) {
        val known = points.filter { it.id in fingers }
        if (known.isEmpty()) return
        val dx = known.map { it.x - fingers.getValue(it.id).x }.average().toFloat()
        val dy = known.map { it.y - fingers.getValue(it.id).y }.average().toFloat()
        known.forEach { fingers[it.id] = it }
        val elapsed = (time - lastTime).coerceAtLeast(1)
        lastTime = time

        if (!moved) {
            travelX += dx
            travelY += dy
            moved = hypot(travelX, travelY) > SLOP || (maxFingers == 1 && time - startTime > TAP_TIMEOUT_MS)
            return
        }
        // 指を1本ずつ離す途中でポインターが動かないよう、最大の本数で判断する。
        when {
            maxFingers == 1 -> movePointer(dx, dy, elapsed)
            maxFingers == 2 && fingers.size == 2 -> scroll(dx, dy)
        }
    }

    fun up(id: Int, time: Long) {
        if (fingers.remove(id) == null || fingers.isNotEmpty()) return
        val tapped = !moved && time - startTime <= TAP_TIMEOUT_MS
        if (dragging) {
            dragging = false
            output.button(MouseReport.LEFT, false)
        }
        if (tapped) click()
    }

    /** 操作を中断し、押しているボタンを離す。 */
    fun cancel() {
        timer.cancel()
        fingers.clear()
        if (releasePending || dragging) output.button(MouseReport.LEFT, false)
        releasePending = false
        dragging = false
    }

    private fun begin(time: Long) {
        maxFingers = 0
        startTime = time
        lastTime = time
        travelX = 0f
        travelY = 0f
        moved = false
        restX = 0f
        restY = 0f
        restWheel = 0f
        restPan = 0f
        if (releasePending) {
            timer.cancel()
            releasePending = false
            dragging = true
        }
    }

    private fun click() {
        when (maxFingers) {
            1 -> {
                output.button(MouseReport.LEFT, true)
                releasePending = true
                timer.schedule(DRAG_WINDOW_MS) {
                    releasePending = false
                    output.button(MouseReport.LEFT, false)
                }
            }
            2 -> clickOnce(MouseReport.RIGHT)
            3 -> clickOnce(MouseReport.MIDDLE)
        }
    }

    private fun clickOnce(button: Int) {
        output.button(button, true)
        output.button(button, false)
    }

    /** ゆっくり動かすと細かく、速く動かすと大きく動く。 */
    private fun movePointer(dx: Float, dy: Float, elapsed: Long) {
        val speed = hypot(dx, dy) / elapsed
        val gain = BASE_GAIN * (1 + (speed * ACCELERATION).coerceAtMost(MAX_ACCELERATION))
        restX += dx * gain
        restY += dy * gain
        val x = restX.toInt()
        val y = restY.toInt()
        if (x == 0 && y == 0) return
        restX -= x
        restY -= y
        output.move(x, y)
    }

    /** 画面の内容が指についてくる向き。 */
    private fun scroll(dx: Float, dy: Float) {
        restWheel += dy / DP_PER_WHEEL_STEP
        restPan -= dx / DP_PER_WHEEL_STEP
        val wheel = restWheel.toInt()
        val pan = restPan.toInt()
        if (wheel == 0 && pan == 0) return
        restWheel -= wheel
        restPan -= pan
        output.scroll(wheel, pan)
    }

    companion object {
        const val TAP_TIMEOUT_MS = 250L
        const val DRAG_WINDOW_MS = 180L
        const val SLOP = 6f
        const val DP_PER_WHEEL_STEP = 16f
        private const val BASE_GAIN = 2f
        private const val ACCELERATION = 2f
        private const val MAX_ACCELERATION = 3f
    }
}
