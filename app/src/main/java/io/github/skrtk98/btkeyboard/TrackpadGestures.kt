package io.github.skrtk98.btkeyboard

import kotlin.math.abs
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

    class Options(
        val reverseScroll: Boolean = false,
        val edgeScroll: Boolean = false,
        val circularScroll: Boolean = false,
        val reverseEdgeScroll: Boolean = false,
        // 標準を1とした倍率。
        val pointerSpeed: Float = 1f,
        val acceleration: Float = 1f,
        val scrollSpeed: Float = 1f,
    )

    class Point(val id: Int, val x: Float, val y: Float)

    var options = Options()

    /** トラックパッドの大きさ。端から始めた動きかどうかの判定に使う。 */
    var width = 0f
    var height = 0f

    /** 画面のボタンを押している間は true。ドラッグのため、端から始めた動きもスクロールにしない。 */
    var buttonHeld = false
        set(value) {
            field = value
            if (value) leaveEdge()
        }

    private val fingers = HashMap<Int, Point>()
    private var maxFingers = 0
    private var startTime = 0L
    private var lastTime = 0L
    private var travelX = 0f
    private var travelY = 0f
    private var moved = false

    // 最初の指が置かれた端。角では両方が true になる。
    private var onSideEdge = false
    private var onHorizontalEdge = false
    private var edgeScroll: EdgeScroll? = null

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
        if (fingers.isEmpty()) {
            begin(time)
            if (!dragging && !buttonHeld && (options.edgeScroll || options.circularScroll)) findEdge(point)
        }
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
            val beyondSlop = hypot(travelX, travelY) > SLOP
            // 端から始めたときは、動く向きが決まるまで待つ。
            val onEdge = onSideEdge || onHorizontalEdge
            moved = beyondSlop || (maxFingers == 1 && !onEdge && time - startTime > TAP_TIMEOUT_MS)
            if (moved && maxFingers == 1) edgeScroll = startEdgeScroll()
            return
        }
        // 指を1本ずつ離す途中でポインターが動かないよう、最大の本数で判断する。
        when {
            maxFingers == 1 -> edgeScroll?.let { scrollAlongEdge(it, dx, dy) } ?: movePointer(dx, dy, elapsed)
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
        leaveEdge()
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

    private fun leaveEdge() {
        onSideEdge = false
        onHorizontalEdge = false
        edgeScroll = null
    }

    private fun findEdge(point: Point) {
        onSideEdge = point.x < EDGE_WIDTH || point.x > width - EDGE_WIDTH
        onHorizontalEdge = point.y < EDGE_WIDTH || point.y > height - EDGE_WIDTH
    }

    /** 端に沿って動き始めたときだけスクロールにする。端から内側へ向かう動きは、ポインターの移動とする。 */
    private fun startEdgeScroll(): EdgeScroll? {
        val vertical = abs(travelY) > abs(travelX)
        if (!(if (vertical) onSideEdge else onHorizontalEdge)) return null
        val along = if (vertical) travelY else travelX
        val across = if (vertical) travelX else travelY
        // 角から斜めに動かしたときは、どちらの端にも沿っていないとみなす。
        if (onSideEdge && onHorizontalEdge && abs(along) < 2 * abs(across)) return null
        return EdgeScroll(vertical, travelX, travelY, options.edgeScroll, options.circularScroll)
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
        val boost = (speed * ACCELERATION).coerceAtMost(MAX_ACCELERATION) * options.acceleration
        val gain = BASE_GAIN * options.pointerSpeed * (1 + boost)
        restX += dx * gain
        restY += dy * gain
        val x = restX.toInt()
        val y = restY.toInt()
        if (x == 0 && y == 0) return
        restX -= x
        restY -= y
        output.move(x, y)
    }

    /** 標準は、画面の内容が指についてくる向き。 */
    private fun scroll(dx: Float, dy: Float) =
        addScroll(dy / DP_PER_WHEEL_STEP * if (options.reverseScroll) -1 else 1, -dx / DP_PER_WHEEL_STEP)

    /** 標準は、スクロールバーと同じく指の向きに進む。円では右回りで下に進む。 */
    private fun scrollAlongEdge(edge: EdgeScroll, dx: Float, dy: Float) {
        val steps = edge.move(dx, dy) / DP_PER_EDGE_STEP
        // 円だけを使うときは、どの端から始めても上下にスクロールする。
        if (edge.vertical || !options.edgeScroll) {
            addScroll(if (options.reverseEdgeScroll) steps else -steps, 0f)
        } else {
            addScroll(0f, steps)
        }
    }

    /** [wheel] は上、[pan] は右が正。 */
    private fun addScroll(wheel: Float, pan: Float) {
        restWheel += wheel * options.scrollSpeed
        restPan += pan * options.scrollSpeed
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
        const val DP_PER_EDGE_STEP = 24f

        /** 端とみなす幅。 */
        const val EDGE_WIDTH = 32f
        private const val BASE_GAIN = 2f
        private const val ACCELERATION = 2f
        private const val MAX_ACCELERATION = 3f
    }
}
