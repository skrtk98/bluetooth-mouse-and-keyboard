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
    private class Press(val key: Key, val usage: Int)

    var layout = KeyLayout.JIS
        private set
    private var size = KeySize.FULL

    /** [KeySize.DIVIDED] のとき、左右の間に空ける幅の割合。 */
    var dividedGap = 0f
        set(value) {
            if (value == field) return
            field = value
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
    private val pointers = SparseArray<Press>()
    private var cells = emptyList<Cell>()

    /** 刻印の代わりに表示する記号。 */
    private val icons = mapOf(
        Usage.BACKSPACE to R.drawable.ic_backspace,
        Usage.ENTER to R.drawable.ic_keyboard_return,
        Usage.TAB to R.drawable.ic_keyboard_tab,
        Usage.SPACE to R.drawable.ic_space_bar,
    ).mapValues { (_, id) -> context.getDrawable(id)!! }

    private val colors = KeyColors(context)
    private val density = resources.displayMetrics.density
    private val gap = 2 * density
    private val radius = 6 * density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = colors.text
    }

    /** 配列が変わるときは、固定した修飾キーも含めてすべて離す。 */
    fun setLayout(layout: KeyLayout, size: KeySize) {
        if (layout == this.layout && size == this.size) return
        this.layout = layout
        this.size = size
        releaseAll()
        layOutCells()
    }

    /** 表示していなくても使える。null で離す。 */
    fun setShortcut(keys: Keys?) {
        if (keys != null) state.shortcutDown(keys.modifiers, keys.usage) else state.shortcutUp()
        invalidate()
    }

    /** 修飾キーを押したままクリックやスクロールをしたとき、離した後に修飾キーを残さない。 */
    fun onMouseUsed() = state.onMouseUsed()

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
        val rows = layout.rows(size)
        val space = if (size == KeySize.DIVIDED) width * dividedGap else 0f
        val unit = (width - space) / rows.first().map { it.width }.sum()
        val rowHeight = height / rows.size.toFloat()
        val cells = mutableListOf<Cell>()
        rows.forEachIndexed { row, keys ->
            var x = 0f
            var units = 0f
            for (key in keys) {
                if (units == KeyLayout.DIVIDED_LEFT) x += space
                units += key.width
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

    private fun isTouched(key: Key) =
        (0 until pointers.size()).any { pointers.valueAt(it).key === key }

    private fun isHeld(usage: Int) =
        (0 until pointers.size()).any { pointers.valueAt(it).usage == usage }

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
                // 左右の Space のように Usage が同じ別のキーは、最後の指を離すまで押し続ける。
                val held = isHeld(usage)
                if (!isTouched(cell.key) && (held || !state.isPressed(usage))) {
                    pointers.put(event.getPointerId(index), Press(cell.key, usage))
                    if (!held) state.down(usage)
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = event.getPointerId(index)
                val press = pointers.get(id)
                pointers.remove(id)
                if (press != null && !isHeld(press.usage)) state.up(press.usage)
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
                isTouched(cell.key) -> colors.pressed
                sticky == KeyboardState.Sticky.LOCKED || capsOn -> colors.locked
                sticky == KeyboardState.Sticky.LATCHED -> colors.latched
                key.label.length > 1 -> colors.special
                else -> colors.normal
            }
            canvas.drawPath(cell.path, fill)

            // つながったキーの刻印は、上下に共通する幅の中央に置く。
            val lower = cell.lower ?: cell.bounds
            val cx = (maxOf(cell.bounds.left, lower.left) + cell.bounds.right) / 2
            val cy = (cell.bounds.top + lower.bottom) / 2
            val height = cell.bounds.height()
            val maxWidth = minOf(cell.bounds.width(), lower.width()) - 3 * gap
            val icon = icons[key.usage]
            if (icon != null) {
                icon.draw(canvas, cx, cy, minOf(ICON_SIZE_DP * density, maxWidth))
            } else if (key.shifted != null) {
                drawLabel(canvas, key.shifted, cx, cy - height * 0.22f, 13f, maxWidth)
                drawLabel(canvas, key.label, cx, cy + height * 0.18f, 17f, maxWidth)
            } else {
                drawLabel(canvas, key.label, cx, cy, if (key.label.length > 1) 12f else 18f, maxWidth)
            }
        }
    }

    private fun drawLabel(canvas: Canvas, label: String, x: Float, y: Float, sizeDp: Float, maxWidth: Float) {
        text.setTextSizeToFit(label, sizeDp * density, maxWidth)
        canvas.drawText(label, x, y - (text.ascent() + text.descent()) / 2, text)
    }

    private companion object {
        const val ICON_SIZE_DP = 22
    }
}
