package io.github.skrtk98.btkeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.util.SparseIntArray
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/** トラックパッドと、押し続けられる左・中・右のボタン。 */
class TrackpadView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    var onReport: (MouseReport) -> Unit = {}

    private val colors = KeyColors(context)
    private val density = resources.displayMetrics.density
    private val gap = 2 * density
    private val radius = 6 * density

    private val pad = RectF()
    private val left = RectF()
    private val middle = RectF()
    private val right = RectF()

    /** 画面のボタンを押している指。値はボタン。 */
    private val buttonPointers = SparseIntArray()

    /** ジェスチャーによって押しているボタン。 */
    private var gestureButtons = 0
    private var sentButtons = 0

    private val gestures = TrackpadGestures(
        object : TrackpadGestures.Output {
            override fun move(dx: Int, dy: Int) = onReport(MouseReport(sentButtons, dx = dx, dy = dy))

            override fun scroll(wheel: Int, pan: Int) =
                onReport(MouseReport(sentButtons, wheel = wheel, pan = pan))

            override fun button(button: Int, pressed: Boolean) {
                if (pressed) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                gestureButtons = if (pressed) gestureButtons or button else gestureButtons and button.inv()
                sendButtons()
            }
        },
        object : TrackpadGestures.Timer {
            private var pending: Runnable? = null

            override fun schedule(delayMs: Long, action: () -> Unit) {
                cancel()
                pending = Runnable(action).also { postDelayed(it, delayMs) }
            }

            override fun cancel() {
                pending?.let(::removeCallbacks)
                pending = null
            }
        },
    )

    var options
        get() = gestures.options
        set(value) {
            releaseAll()
            gestures.options = value
            hints = buildList {
                addAll(resources.getStringArray(R.array.trackpad_hints))
                if (value.edgeScroll) add(context.getString(R.string.edge_scroll_hint))
                if (value.circularScroll) add(context.getString(R.string.circular_scroll_hint))
            }
            invalidate()
        }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = colors.text
        alpha = 0x70
    }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density
        color = colors.text
        alpha = 0x40
    }
    private var hints = emptyList<String>()
    private val leftIcon = context.getDrawable(R.drawable.ic_mouse_left)!!
    private val middleIcon = context.getDrawable(R.drawable.ic_mouse_middle)!!
    private val rightIcon = context.getDrawable(R.drawable.ic_mouse_right)!!

    fun releaseAll() {
        gestures.cancel()
        buttonPointers.clear()
        gestureButtons = 0
        sendButtons()
        invalidate()
    }

    private fun sendButtons() {
        gestures.buttonHeld = buttonPointers.size() > 0
        var buttons = gestureButtons
        for (i in 0 until buttonPointers.size()) buttons = buttons or buttonPointers.valueAt(i)
        if (buttons == sentButtons) return
        sentButtons = buttons
        onReport(MouseReport(buttons))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val top = h - BUTTON_HEIGHT_DP * density
        pad.set(0f, 0f, w.toFloat(), top)
        val middleWidth = maxOf(w * 0.2f, minOf(MIN_MIDDLE_WIDTH_DP * density, w / 3f))
        left.set(0f, top, (w - middleWidth) / 2, h.toFloat())
        middle.set(left.right, top, left.right + middleWidth, h.toFloat())
        right.set(middle.right, top, w.toFloat(), h.toFloat())
        gestures.width = pad.width() / density
        gestures.height = pad.height() / density
        excludeSystemGestures()
    }

    @SuppressLint("ClickableViewAccessibility") // マウス操作に変換するため、クリックとしては扱わない
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val id = event.getPointerId(index)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val button = buttonAt(event.getX(index), event.getY(index))
                if (button == 0) {
                    gestures.down(event.point(index), event.eventTime)
                } else {
                    buttonPointers.put(id, button)
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    sendButtons()
                    invalidate()
                }
            }
            MotionEvent.ACTION_MOVE ->
                gestures.move((0 until event.pointerCount).map { event.point(it) }, event.eventTime)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (buttonPointers.indexOfKey(id) >= 0) {
                    buttonPointers.delete(id)
                    sendButtons()
                    invalidate()
                } else {
                    gestures.up(id, event.eventTime)
                }
            }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    private fun buttonAt(x: Float, y: Float) = when {
        y < pad.bottom -> 0
        x < left.right -> MouseReport.LEFT
        x < middle.right -> MouseReport.MIDDLE
        else -> MouseReport.RIGHT
    }

    private fun MotionEvent.point(index: Int) =
        TrackpadGestures.Point(getPointerId(index), getX(index) / density, getY(index) / density)

    override fun onDraw(canvas: Canvas) {
        drawArea(canvas, pad, colors.special)
        if (options.edgeScroll || options.circularScroll) drawEdge(canvas)
        drawArea(canvas, left, buttonColor(MouseReport.LEFT))
        drawArea(canvas, middle, buttonColor(MouseReport.MIDDLE))
        drawArea(canvas, right, buttonColor(MouseReport.RIGHT))

        drawIcon(canvas, leftIcon, left)
        drawIcon(canvas, middleIcon, middle)
        drawIcon(canvas, rightIcon, right)

        text.setTextSizeToFit(hints.maxBy(text::measureText), TEXT_SIZE_DP * density, pad.width() - 8 * gap)
        val lineHeight = 22 * density
        val first = pad.textBaseline() - (hints.size - 1) * lineHeight / 2
        hints.forEachIndexed { i, hint -> canvas.drawText(hint, pad.centerX(), first + i * lineHeight, text) }
    }

    /** スクロールになる端の範囲を示す。 */
    private fun drawEdge(canvas: Canvas) {
        val edge = TrackpadGestures.EDGE_WIDTH * density
        canvas.drawRoundRect(
            pad.left + edge, pad.top + edge, pad.right - edge, pad.bottom - edge, radius, radius, outline,
        )
    }

    private fun drawArea(canvas: Canvas, area: RectF, color: Int) {
        fill.color = color
        canvas.drawRoundRect(
            area.left + gap, area.top + gap, area.right - gap, area.bottom - gap, radius, radius, fill,
        )
    }

    /** 狭い画面でボタンが細くなったときは、記号をボタンに収まる大きさに縮める。 */
    private fun drawIcon(canvas: Canvas, icon: Drawable, area: RectF) =
        icon.draw(canvas, area.centerX(), area.centerY(), minOf(ICON_SIZE_DP * density, area.width() - 4 * gap))

    private fun buttonColor(button: Int) =
        if (buttonPointers.indexOfValue(button) >= 0) colors.pressed else colors.normal

    private fun RectF.textBaseline() = centerY() - (text.ascent() + text.descent()) / 2

    private companion object {
        const val TEXT_SIZE_DP = 14
        const val ICON_SIZE_DP = 30
        const val BUTTON_HEIGHT_DP = 64
        const val MIN_MIDDLE_WIDTH_DP = 80
    }
}
