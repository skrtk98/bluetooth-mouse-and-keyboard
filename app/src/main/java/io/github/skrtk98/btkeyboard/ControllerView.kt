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

/** ゲームパッドとジョイスティックの画面。[controller] に応じて部品を並べ替える。 */
class ControllerView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private sealed class Control(val bounds: RectF)
    private class ButtonControl(bounds: RectF, val label: String, val mask: Int, val round: Boolean = false) :
        Control(bounds)
    private class HatControl(bounds: RectF) : Control(bounds)

    /** 触れた位置を中心とするスティック。[axis] が横、次の軸が縦。 */
    private class StickControl(bounds: RectF, val axis: Int, val label: String) : Control(bounds) {
        var originX = bounds.centerX()
        var originY = bounds.centerY()
    }

    /** [returns] なら、触れた位置を中心とし、指を離すと中央に戻る。 */
    private class SliderControl(
        bounds: RectF, val axis: Int, val label: String, val vertical: Boolean, val returns: Boolean,
    ) : Control(bounds) {
        var origin = 0f
    }

    var controller = Controller.GAMEPAD
        set(value) {
            if (field == value) return
            releaseAll()
            field = value
            axes.fill(0)
            if (value == Controller.JOYSTICK) axes[THROTTLE_AXIS] = throttle
            sent = report()
            layOutControls()
        }

    var onReport: (ControllerReport) -> Unit = {}

    private var controls = emptyList<Control>()
    private val pointers = SparseArray<Control>()
    private var hat = ControllerReport.HAT_CENTER
    private val axes = IntArray(ControllerReport.AXES)

    /** 手を離しても、ほかの画面に切り替えても保つ。実機と同じく、奥（上）が最小値。 */
    private var throttle = ControllerReport.AXIS_MAX
    private var sent = report()

    private val density = resources.displayMetrics.density
    private val gap = 3 * density
    private val radius = 6 * density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
        color = KeyColors.NORMAL
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = context.getColor(R.color.text)
    }

    /** スロットル以外を離した状態に戻す。 */
    fun releaseAll() {
        pointers.clear()
        hat = ControllerReport.HAT_CENTER
        for (i in axes.indices) if (!isThrottle(i)) axes[i] = 0
        sendIfChanged()
        invalidate()
    }

    /** 接続した直後など、PCが現在のスロットル位置を知らないときに送る。 */
    fun sendCurrent() = onReport(sent)

    /**
     * 送信の間隔が空くと Bluetooth の省電力モードが働き、次の操作が200ms前後遅れて届くことがある。
     * 表示中は同じ状態を送り続けて、これを防ぐ。PC側では値が変わらないため入力にはならない。
     */
    private val keepAwake = object : Runnable {
        override fun run() {
            sendCurrent()
            postDelayed(this, KEEP_AWAKE_MS)
        }
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        removeCallbacks(keepAwake)
        if (isVisible) postDelayed(keepAwake, KEEP_AWAKE_MS)
    }

    private fun isThrottle(axis: Int) = controller == Controller.JOYSTICK && axis == THROTTLE_AXIS

    private fun report(): ControllerReport {
        var buttons = 0
        for (i in 0 until pointers.size()) {
            (pointers.valueAt(i) as? ButtonControl)?.let { buttons = buttons or it.mask }
        }
        return ControllerReport(controller, buttons, hat, axes.toList())
    }

    private fun sendIfChanged() {
        val report = report()
        if (report == sent) return
        sent = report
        onReport(report)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        layOutControls()
        excludeSystemGestures()
    }

    private fun layOutControls() {
        releaseAll()
        controls = when {
            width == 0 || height == 0 -> emptyList()
            controller == Controller.GAMEPAD -> gamepadControls()
            else -> joystickControls()
        }
        invalidate()
    }

    /** 画面の幅と高さに対する割合で範囲を指定する。 */
    private fun area(left: Float, top: Float, right: Float, bottom: Float) =
        RectF(left * width, top * height, right * width, bottom * height)

    private fun gamepadControls(): List<Control> {
        val top = listOf(
            "L2" to ControllerReport.L2, "L1" to ControllerReport.L1, "L3" to ControllerReport.L3,
            "Select" to ControllerReport.SELECT, "Home" to ControllerReport.HOME, "Start" to ControllerReport.START,
            "R3" to ControllerReport.R3, "R1" to ControllerReport.R1, "R2" to ControllerReport.R2,
        )
        val buttons = top.mapIndexed { i, (label, mask) ->
            ButtonControl(area(i / 9f, 0f, (i + 1) / 9f, TOP), label, mask)
        }
        val face = area(0.72f, TOP, 1f, 1f)
        val size = minOf(face.width(), face.height()) / 3
        fun faceButton(label: String, mask: Int, dx: Int, dy: Int): ButtonControl {
            val x = face.centerX() + dx * size
            val y = face.centerY() + dy * size
            return ButtonControl(RectF(x - size / 2, y - size / 2, x + size / 2, y + size / 2), label, mask, true)
        }
        return buttons + listOf(
            StickControl(area(0f, TOP, 0.28f, 1f), 0, "L"),
            HatControl(area(0.28f, TOP, 0.5f, 1f)),
            StickControl(area(0.5f, TOP, 0.72f, 1f), 2, "R"),
            faceButton("A", ControllerReport.A, 0, 1),
            faceButton("B", ControllerReport.B, 1, 0),
            faceButton("X", ControllerReport.X, -1, 0),
            faceButton("Y", ControllerReport.Y, 0, -1),
        )
    }

    private fun joystickControls(): List<Control> {
        val buttons = (0 until 12).map { i ->
            val x = 0.34f + i % 4 * 0.07f
            val y = i / 4 * TWIST_TOP / 3
            ButtonControl(area(x, y, x + 0.07f, y + TWIST_TOP / 3), "${i + 1}", 1 shl i)
        }
        return buttons + listOf(
            SliderControl(
                area(0f, 0f, 0.12f, 1f), THROTTLE_AXIS, context.getString(R.string.throttle),
                vertical = true, returns = false,
            ),
            HatControl(area(0.12f, 0f, 0.34f, TWIST_TOP)),
            SliderControl(
                area(0.12f, TWIST_TOP, 0.62f, 1f), 2, context.getString(R.string.twist),
                vertical = false, returns = true,
            ),
            StickControl(area(0.62f, 0f, 1f, 1f), 0, ""),
        )
    }

    @SuppressLint("ClickableViewAccessibility") // 押下と解放を別々に送るため、クリックとしては扱わない
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val id = event.getPointerId(index)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                down(id, event.getX(index), event.getY(index))
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount) {
                pointers.get(event.getPointerId(i))?.let { move(it, event.getX(i), event.getY(i)) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> up(id)
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        sendIfChanged()
        invalidate()
        return true
    }

    private fun down(id: Int, x: Float, y: Float) {
        val control = controls.firstOrNull { it.bounds.contains(x, y) } ?: return
        when (control) {
            is ButtonControl -> performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            // スティックなどは、先に触れた指だけで動かす。
            else -> if (pointers.indexOfValue(control) >= 0) return
        }
        if (control is StickControl) {
            control.originX = x
            control.originY = y
        }
        if (control is SliderControl) control.origin = if (control.vertical) y else x
        pointers.put(id, control)
        move(control, x, y)
    }

    private fun move(control: Control, x: Float, y: Float) {
        when (control) {
            is ButtonControl -> Unit
            is HatControl -> {
                val area = control.bounds
                hat = ControllerReport.hat(x - area.centerX(), y - area.centerY(), area.controlRadius() * 0.25f)
            }
            is StickControl -> {
                val (ax, ay) = ControllerReport.stick(
                    x - control.originX, y - control.originY, control.bounds.controlRadius(),
                )
                axes[control.axis] = ax
                axes[control.axis + 1] = ay
            }
            is SliderControl -> {
                val area = control.bounds
                val position = if (control.vertical) y else x
                val center = when {
                    control.returns -> control.origin
                    control.vertical -> area.centerY()
                    else -> area.centerX()
                }
                axes[control.axis] = ControllerReport.axis((position - center) / control.travel())
                if (isThrottle(control.axis)) throttle = axes[control.axis]
            }
        }
    }

    private fun up(id: Int) {
        val control = pointers.get(id) ?: return
        pointers.remove(id)
        when (control) {
            is ButtonControl -> Unit
            is HatControl -> hat = ControllerReport.HAT_CENTER
            is StickControl -> {
                axes[control.axis] = 0
                axes[control.axis + 1] = 0
            }
            is SliderControl -> if (control.returns) axes[control.axis] = 0
        }
    }

    private fun RectF.controlRadius() = minOf(width(), height()) * 0.36f

    /** 中央から端までつまみが動く距離。 */
    private fun SliderControl.travel() = (if (vertical) bounds.height() else bounds.width()) * 0.38f

    override fun onDraw(canvas: Canvas) {
        for (control in controls) when (control) {
            is ButtonControl -> drawButton(canvas, control)
            is HatControl -> drawHat(canvas, control)
            is StickControl -> drawStick(canvas, control)
            is SliderControl -> drawSlider(canvas, control)
        }
    }

    private fun color(control: Control, normal: Int = KeyColors.NORMAL) =
        if (pointers.indexOfValue(control) >= 0) KeyColors.PRESSED else normal

    private fun drawButton(canvas: Canvas, control: ButtonControl) {
        val area = control.bounds
        fill.color = color(control)
        if (control.round) {
            canvas.drawCircle(area.centerX(), area.centerY(), area.width() / 2 - gap, fill)
        } else {
            drawArea(canvas, area)
        }
        drawLabel(canvas, control.label, area.centerX(), area.centerY(), if (control.round) 20f else 14f)
    }

    private fun drawHat(canvas: Canvas, control: HatControl) {
        val area = control.bounds
        val r = area.controlRadius()
        val arm = r / 3
        val cx = area.centerX()
        val cy = area.centerY()
        fill.color = KeyColors.NORMAL
        canvas.drawRoundRect(cx - r, cy - arm, cx + r, cy + arm, radius, radius, fill)
        canvas.drawRoundRect(cx - arm, cy - r, cx + arm, cy + r, radius, radius, fill)
        if (hat != ControllerReport.HAT_CENTER) {
            val angle = hat * Math.PI / 4
            fill.color = KeyColors.PRESSED
            canvas.drawCircle(
                cx + (Math.sin(angle) * (r - arm)).toFloat(), cy - (Math.cos(angle) * (r - arm)).toFloat(), arm, fill,
            )
        }
    }

    private fun drawStick(canvas: Canvas, control: StickControl) {
        fill.color = KeyColors.SPECIAL
        drawArea(canvas, control.bounds)
        val touched = pointers.indexOfValue(control) >= 0
        val cx = if (touched) control.originX else control.bounds.centerX()
        val cy = if (touched) control.originY else control.bounds.centerY()
        val r = control.bounds.controlRadius()
        canvas.save()
        canvas.clipRect(control.bounds)
        canvas.drawCircle(cx, cy, r, ring)
        val x = cx + r * axes[control.axis] / ControllerReport.AXIS_MAX
        val y = cy + r * axes[control.axis + 1] / ControllerReport.AXIS_MAX
        fill.color = color(control)
        canvas.drawCircle(x, y, r * 0.45f, fill)
        drawLabel(canvas, control.label, x, y, 18f)
        canvas.restore()
    }

    private fun drawSlider(canvas: Canvas, control: SliderControl) {
        val area = control.bounds
        fill.color = KeyColors.SPECIAL
        drawArea(canvas, area)
        val offset = control.travel() * axes[control.axis] / ControllerReport.AXIS_MAX
        val x = area.centerX() + if (control.vertical) 0f else offset
        val y = area.centerY() + if (control.vertical) offset else 0f
        val thickness = 18 * density
        fill.color = color(control)
        if (control.vertical) {
            canvas.drawRoundRect(
                area.left + 3 * gap, y - thickness, area.right - 3 * gap, y + thickness, radius, radius, fill,
            )
        } else {
            canvas.drawRoundRect(
                x - 2 * thickness, area.top + 3 * gap, x + 2 * thickness, area.bottom - 3 * gap, radius, radius, fill,
            )
        }
        drawLabel(canvas, control.label, x, y, 12f)
    }

    private fun drawArea(canvas: Canvas, area: RectF) = canvas.drawRoundRect(
        area.left + gap, area.top + gap, area.right - gap, area.bottom - gap, radius, radius, fill,
    )

    private fun drawLabel(canvas: Canvas, label: String, x: Float, y: Float, sizeDp: Float) {
        text.textSize = sizeDp * density
        canvas.drawText(label, x, y - (text.ascent() + text.descent()) / 2, text)
    }

    private companion object {
        const val THROTTLE_AXIS = 3
        const val KEEP_AWAKE_MS = 40L

        /** ゲームパッド上段のボタンの高さ。 */
        const val TOP = 0.2f

        /** ジョイスティックの「ひねり」の上端。 */
        const val TWIST_TOP = 0.75f
    }
}
