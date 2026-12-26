package io.github.skrtk98.btkeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/** ショートカットのボタンを横に並べた帯。同時に押せるのは1つだけ。 */
class ShortcutBar(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    /** 押したときはそのボタン、離したときは null を渡す。 */
    var onChange: (Shortcut?) -> Unit = {}

    private var pressed: Shortcut? = null
        set(value) {
            if (field == value) return
            field = value
            onChange(value)
            invalidate()
        }

    /** ボタンを押した指。 */
    private var pointer = 0

    private val labels = Shortcut.entries.map { context.getString(it.label) }
    private val density = resources.displayMetrics.density
    private val gap = 2 * density
    private val radius = 6 * density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = context.getColor(R.color.text)
    }

    fun releaseAll() {
        pressed = null
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = excludeSystemGestures()

    @SuppressLint("ClickableViewAccessibility") // 押している間だけキーを押すため、クリックとしては扱わない
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val index = (event.x / width * labels.size).toInt().coerceIn(labels.indices)
                pointer = event.getPointerId(0)
                pressed = Shortcut.entries[index]
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            // 別の指が残っていても、押した指を離したら解放する。
            MotionEvent.ACTION_POINTER_UP -> if (event.getPointerId(event.actionIndex) == pointer) pressed = null
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pressed = null
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val cell = width / labels.size.toFloat()
        labels.forEachIndexed { i, label ->
            fill.color = if (pressed?.ordinal == i) KeyColors.PRESSED else KeyColors.NORMAL
            canvas.drawRoundRect(
                i * cell + gap, gap, (i + 1) * cell - gap, height - gap, radius, radius, fill,
            )
            text.setTextSizeToFit(label, 13 * density, cell - 4 * gap)
            canvas.drawText(label, (i + 0.5f) * cell, height / 2f - (text.ascent() + text.descent()) / 2, text)
        }
    }
}
