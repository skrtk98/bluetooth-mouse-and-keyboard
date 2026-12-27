package io.github.skrtk98.btkeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/** ショートカットのボタンを横に並べた帯。同時に押せるのは1つだけ。 */
class ShortcutBar(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    /** 押したときはそのボタン、離したときは null を渡す。 */
    var onChange: (Keys?) -> Unit = {}

    /** [icon] があれば、[label] の代わりに表示する。 */
    class Button(val label: String, val icon: Drawable?, val keys: Keys)

    var buttons = emptyList<Button>()
        set(value) {
            releaseAll()
            field = value
            invalidate()
        }

    private var pressed: Button? = null
        set(value) {
            if (field == value) return
            field = value
            onChange(value?.keys)
            invalidate()
        }

    /** ボタンを押した指。 */
    private var pointer = 0

    private val colors = KeyColors(context)
    private val density = resources.displayMetrics.density
    private val gap = 2 * density
    private val radius = 6 * density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = colors.text
    }

    fun releaseAll() {
        pressed = null
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = excludeSystemGestures()

    @SuppressLint("ClickableViewAccessibility") // 押している間だけキーを押すため、クリックとしては扱わない
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (buttons.isEmpty()) return true
                val index = (event.x / width * buttons.size).toInt().coerceIn(buttons.indices)
                pointer = event.getPointerId(0)
                pressed = buttons[index]
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            // 別の指が残っていても、押した指を離したら解放する。
            MotionEvent.ACTION_POINTER_UP -> if (event.getPointerId(event.actionIndex) == pointer) pressed = null
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pressed = null
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val cell = width / buttons.size.toFloat()
        buttons.forEachIndexed { i, button ->
            fill.color = if (pressed === button) colors.pressed else colors.normal
            canvas.drawRoundRect(
                i * cell + gap, gap, (i + 1) * cell - gap, height - gap, radius, radius, fill,
            )
            val x = (i + 0.5f) * cell
            if (button.icon != null) {
                button.icon.draw(canvas, x, height / 2f, minOf(ICON_SIZE_DP * density, cell - 4 * gap))
            } else {
                text.setTextSizeToFit(button.label, 13 * density, cell - 4 * gap)
                canvas.drawText(button.label, x, height / 2f - (text.ascent() + text.descent()) / 2, text)
            }
        }
    }

    private companion object {
        const val ICON_SIZE_DP = 22
    }
}
