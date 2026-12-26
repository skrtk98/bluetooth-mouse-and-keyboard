package io.github.skrtk98.btkeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.util.SparseArray
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/** 複数の指で同時に押せるキーボード。 */
class KeyboardView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    /** [lower] は、次の行までつながるキー(JIS の Enter)の下側。 */
    private class Cell(val key: Key, val bounds: RectF, var lower: RectF? = null) {
        val path = Path()

        fun contains(x: Float, y: Float) = bounds.contains(x, y) || lower?.contains(x, y) == true
    }

    /** 指を置いたときに決まる。押している間に Fn が切り替わっても、同じ Usage を離すため。 */
    private class Press(val cell: Cell, val usage: Int)

    var layout = KeyLayout.JIS
        private set
    var compact = false
        private set

    /** PCから通知された LED の状態。 */
    var leds = 0
        set(value) {
            field = value
            invalidate()
        }

    var onReport: (ByteArray) -> Unit = {}

    private val state = KeyboardState { onReport(it) }
    private val pointers = SparseArray<Press>()
    private var cells = emptyList<Cell>()

    private val density = resources.displayMetrics.density
    private val gap = 2 * density
    private val radius = 6 * density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = context.getColor(R.color.text)
    }

    fun setLayout(layout: KeyLayout, compact: Boolean) {
        this.layout = layout
        this.compact = compact
        releaseAll()
        layOutCells()
    }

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
        val rows = layout.rows(compact)
        val unit = width / rows.first().map { it.width }.sum()
        val rowHeight = height / rows.size.toFloat()
        val cells = mutableListOf<Cell>()
        rows.forEachIndexed { row, keys ->
            var x = 0f
            for (key in keys) {
                val bounds = RectF(x, row * rowHeight, x + key.width * unit, (row + 1) * rowHeight)
                x = bounds.right
                if (key.joinsAbove) {
                    cells.last { it.key.usage == key.usage }.lower = bounds
                } else {
                    cells += Cell(key, bounds)
                }
            }
        }
        cells.forEach(::buildPath)
        this.cells = cells
        invalidate()
    }

    private fun buildPath(cell: Cell) {
        cell.path.addKey(cell.bounds, cell.bounds.top)
        // 上端まで伸ばして重ね、行の境目のすき間をなくす。
        cell.lower?.let { lower ->
            cell.path.op(Path().apply { addKey(lower, cell.bounds.top) }, Path.Op.UNION)
        }
    }

    private fun Path.addKey(bounds: RectF, top: Float) = addRoundRect(
        bounds.left + gap, top + gap, bounds.right - gap, bounds.bottom - gap,
        radius, radius, Path.Direction.CW,
    )

    private fun fnKey(key: Key) = if (state.fnActive) layout.fnKey(key.usage) else null

    private fun isTouched(cell: Cell) =
        (0 until pointers.size()).any { pointers.valueAt(it).cell === cell }

    @SuppressLint("ClickableViewAccessibility") // 押下と解放を別々に送るため、クリックとしては扱わない
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(index)
                val y = event.getY(index)
                val cell = cells.firstOrNull { it.contains(x, y) } ?: return true
                val usage = (fnKey(cell.key) ?: cell.key).usage
                // 既に別の指で押しているキーは、先に押した指だけが解放できる。
                // Fn が切り替わると同じキーでも Usage が変わるため、両方を調べる。
                if (!isTouched(cell) && !state.isPressed(usage)) {
                    pointers.put(event.getPointerId(index), Press(cell, usage))
                    state.down(usage)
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
            val key = fnKey(cell.key) ?: cell.key
            val sticky = state.sticky(key.usage)
            val capsOn = key.usage == Usage.CAPS_LOCK && leds and KeyboardReport.LED_CAPS_LOCK != 0
            fill.color = when {
                isTouched(cell) -> KeyColors.PRESSED
                sticky == KeyboardState.Sticky.LOCKED || capsOn -> KeyColors.LOCKED
                sticky == KeyboardState.Sticky.LATCHED -> KeyColors.LATCHED
                key.label.length > 1 -> KeyColors.SPECIAL
                else -> KeyColors.NORMAL
            }
            canvas.drawPath(cell.path, fill)

            // つながったキーの刻印は、上下に共通する幅の中央に置く。
            val lower = cell.lower ?: cell.bounds
            val cx = (maxOf(cell.bounds.left, lower.left) + cell.bounds.right) / 2
            val cy = (cell.bounds.top + lower.bottom) / 2
            val height = cell.bounds.height()
            if (key.shifted != null) {
                drawLabel(canvas, key.shifted, cx, cy - height * 0.22f, 13f)
                drawLabel(canvas, key.label, cx, cy + height * 0.18f, 17f)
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
