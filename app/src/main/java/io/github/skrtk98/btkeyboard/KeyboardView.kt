package io.github.skrtk98.btkeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.SparseArray
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/** 複数の指で同時に押せるキーボード。 */
class KeyboardView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private class Cell(val key: Key, val bounds: RectF)

    var layout = KeyLayout.JIS
        set(value) {
            field = value
            releaseAll()
            layOutCells()
        }

    /** PCから通知された LED の状態。 */
    var leds = 0
        set(value) {
            field = value
            invalidate()
        }

    var onReport: (ByteArray) -> Unit = {}

    private val state = KeyboardState { onReport(it) }
    private val pointers = SparseArray<Key>()
    private var cells = emptyList<Cell>()

    private val density = resources.displayMetrics.density
    private val gap = 2 * density
    private val radius = 6 * density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = context.getColor(R.color.text)
    }
    private val drawRect = RectF()

    fun releaseAll() {
        pointers.clear()
        state.releaseAll()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        layOutCells()
        excludeSystemGestures()
    }

    private fun layOutCells() {
        val unit = width / KeyLayout.ROW_WIDTH
        val rowHeight = height / layout.rows.size.toFloat()
        cells = layout.rows.flatMapIndexed { row, keys ->
            var x = 0f
            keys.map { key ->
                val left = x
                x += key.width * unit
                Cell(key, RectF(left, row * rowHeight, x, (row + 1) * rowHeight))
            }
        }
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility") // 押下と解放を別々に送るため、クリックとしては扱わない
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(index)
                val y = event.getY(index)
                val key = cells.firstOrNull { it.bounds.contains(x, y) }?.key ?: return true
                // 既に別の指で押しているキーは、先に押した指だけが解放できる。
                if (!state.isPressed(key.usage)) {
                    pointers.put(event.getPointerId(index), key)
                    state.down(key.usage)
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = event.getPointerId(index)
                pointers.get(id)?.let { state.up(it.usage) }
                pointers.remove(id)
            }
            MotionEvent.ACTION_CANCEL -> releaseAll()
            else -> return true
        }
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        for (cell in cells) {
            val key = cell.key
            val sticky = state.sticky(key.usage)
            val capsOn = key.usage == Usage.CAPS_LOCK && leds and KeyboardReport.LED_CAPS_LOCK != 0
            fill.color = when {
                state.isPressed(key.usage) -> KeyColors.PRESSED
                sticky == KeyboardState.Sticky.LOCKED || capsOn -> KeyColors.LOCKED
                sticky == KeyboardState.Sticky.LATCHED -> KeyColors.LATCHED
                key.label.length > 1 -> KeyColors.SPECIAL
                else -> KeyColors.NORMAL
            }
            drawRect.set(cell.bounds)
            drawRect.inset(gap, gap)
            canvas.drawRoundRect(drawRect, radius, radius, fill)

            val cx = drawRect.centerX()
            val cy = drawRect.centerY()
            if (key.shifted != null) {
                drawLabel(canvas, key.shifted, cx, cy - drawRect.height() * 0.22f, 13f)
                drawLabel(canvas, key.label, cx, cy + drawRect.height() * 0.18f, 17f)
            } else {
                drawLabel(canvas, key.label, cx, cy, if (key.label.length > 1) 12f else 18f)
            }
        }
    }

    private fun drawLabel(canvas: Canvas, label: String, x: Float, y: Float, sizeDp: Float) {
        text.textSize = sizeDp * density
        canvas.drawText(label, x, y - (text.ascent() + text.descent()) / 2, text)
    }
}
