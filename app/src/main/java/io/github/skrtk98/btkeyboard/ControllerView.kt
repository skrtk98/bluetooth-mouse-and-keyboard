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
import android.view.ViewConfiguration
import kotlin.math.hypot

/** ゲームパッドとジョイスティックの画面。[controller] に応じて部品を並べ替える。 */
class ControllerView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    /** [id] は、配置を保存するときの名前。 */
    private sealed class Control(val bounds: RectF, val id: String)
    private class ButtonControl(bounds: RectF, val label: String, val mask: Int, val round: Boolean = false) :
        Control(bounds, label)
    private class HatControl(bounds: RectF) : Control(bounds, "HAT")

    /** 触れた位置を中心とするスティック。[axis] が横、次の軸が縦。 */
    private class StickControl(bounds: RectF, val axis: Int, val label: String) : Control(bounds, label) {
        var originX = bounds.centerX()
        var originY = bounds.centerY()
    }

    /** [returns] なら、触れた位置を中心とし、指を離すと中央に戻る。 */
    private class SliderControl(
        bounds: RectF, val axis: Int, val label: String, val vertical: Boolean, val returns: Boolean,
    ) : Control(bounds, label) {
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

    /** ゲームパッドの部品のうち、標準の配置から変えたもの。 */
    var placements = emptyMap<String, Placement>()
        set(value) {
            if (field == value) return
            field = value
            layOutControls()
        }

    /** 配置を編集する画面で設定する。部品を選んだときと、動かし終えたときに呼ぶ。設定中はPCに入力を送らない。 */
    var onEdit: (() -> Unit)? = null

    /** 編集のために選んでいる部品。 */
    var selected: String? = null
        private set
    private var grabX = 0f
    private var grabY = 0f
    private var startX = 0f
    private var startY = 0f
    private var dragging = false
    private var editPointer = 0
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var controls = emptyList<Control>()
    private val pointers = SparseArray<Control>()
    private var hat = ControllerReport.HAT_CENTER
    private val axes = IntArray(ControllerReport.AXES)

    /** 手を離しても、ほかの画面に切り替えても保つ。実機と同じく、奥（上）が最小値。 */
    var throttle = ControllerReport.AXIS_MAX
    private var sent = report()

    private val colors = KeyColors(context)
    private val density = resources.displayMetrics.density
    private val gap = 3 * density
    private val radius = 6 * density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
        color = colors.normal
    }
    private val outline = Paint(ring).apply { color = colors.pressed }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = colors.text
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

    /**
     * 後のものほど上に重なる。小さいボタンを上にし、透明な部分のある十字キーは、
     * 下の部品が見えているのに触れない、ということがないように一番下にする。
     */
    private fun gamepadControls(): List<Control> {
        val top = listOf(
            "L2" to ControllerReport.L2, "L1" to ControllerReport.L1, "L3" to ControllerReport.L3,
            "Select" to ControllerReport.SELECT, "Home" to ControllerReport.HOME, "Start" to ControllerReport.START,
            "R3" to ControllerReport.R3, "R1" to ControllerReport.R1, "R2" to ControllerReport.R2,
        )
        val buttons = top.mapIndexed { i, (label, mask) ->
            ButtonControl(area(i / 9f, 0f, (i + 1) / 9f, TOP).placed(label), label, mask)
        }
        val face = area(0.72f, TOP, 1f, 1f)
        val size = minOf(face.width(), face.height()) / 3
        fun faceButton(label: String, mask: Int, dx: Int, dy: Int): ButtonControl {
            val x = face.centerX() + dx * size
            val y = face.centerY() + dy * size
            val bounds = RectF(x - size / 2, y - size / 2, x + size / 2, y + size / 2)
            return ButtonControl(bounds.placed(label), label, mask, true)
        }
        return listOf(
            HatControl(area(0.28f, TOP, 0.5f, 1f).placed("HAT", square = true)),
            StickControl(area(0f, TOP, 0.28f, 1f).placed("L", square = true), 0, "L"),
            StickControl(area(0.5f, TOP, 0.72f, 1f).placed("R", square = true), 2, "R"),
            faceButton("A", ControllerReport.A, 0, 1),
            faceButton("B", ControllerReport.B, 1, 0),
            faceButton("X", ControllerReport.X, -1, 0),
            faceButton("Y", ControllerReport.Y, 0, -1),
        ) + buttons
    }

    /**
     * 保存した配置があれば、標準の範囲をそこへ移す。
     * [square] なら、見た目より縦長の余白を除いた正方形にして、画面の端まで動かせるようにする。
     */
    private fun RectF.placed(id: String, square: Boolean = false): RectF {
        val placement = placements[id] ?: return this
        val scale = placement.scale / 100f
        val boxWidth = if (square) minOf(width(), height()) else width()
        val boxHeight = if (square) boxWidth else height()
        val w = this@ControllerView.width.toFloat()
        val h = this@ControllerView.height.toFloat()
        val (left, right) = GamepadLayout.span(placement.x * w / GamepadLayout.UNIT, boxWidth * scale, w)
        val (top, bottom) = GamepadLayout.span(placement.y * h / GamepadLayout.UNIT, boxHeight * scale, h)
        return RectF(left, top, right, bottom)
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
        if (onEdit != null) return edit(event)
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

    /** 最初に触れた指だけで、部品を選んで動かす。 */
    private fun edit(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val control = controlAt(event.x, event.y)
                selected = control?.id
                if (control != null) {
                    grabX = event.x - control.bounds.centerX()
                    grabY = event.y - control.bounds.centerY()
                }
                editPointer = event.getPointerId(0)
                startX = event.x
                startY = event.y
                dragging = false
                onEdit?.invoke()
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(editPointer)
                if (index >= 0) {
                    val x = event.getX(index)
                    val y = event.getY(index)
                    // 選ぶだけのつもりで触れたときに、位置がずれるのを防ぐ。
                    if (hypot(x - startX, y - startY) > touchSlop) dragging = true
                    if (dragging) drag(x - grabX, y - grabY)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> onEdit?.invoke()
        }
        invalidate()
        return true
    }

    private fun drag(x: Float, y: Float) {
        val others = controls.filter { it.id != selected }
        val snapDistance = SNAP_DP * density
        place(
            GamepadLayout.snap(x, others.map { it.bounds.centerX() }, snapDistance),
            GamepadLayout.snap(y, others.map { it.bounds.centerY() }, snapDistance),
            selectedScale,
        )
    }

    val selectedScale get() = placements[selected]?.scale ?: 100

    /** 選んでいる部品の大きさを変える。 */
    fun resizeSelected(scale: Int) {
        val bounds = controls.find { it.id == selected }?.bounds ?: return
        place(bounds.centerX(), bounds.centerY(), scale)
    }

    private fun place(x: Float, y: Float, scale: Int) {
        val id = selected ?: return
        fun put(x: Float, y: Float) {
            placements = placements +
                (id to Placement(GamepadLayout.toUnit(x, width.toFloat()), GamepadLayout.toUnit(y, height.toFloat()), scale))
        }
        put(x, y)
        // 画面の端で止まったときは、止まった位置を保存する。
        val bounds = controls.first { it.id == id }.bounds
        put(bounds.centerX(), bounds.centerY())
    }

    /** 重なっているときは、上に描かれているものを選ぶ。 */
    private fun controlAt(x: Float, y: Float) = controls.lastOrNull { it.bounds.contains(x, y) }

    private fun down(id: Int, x: Float, y: Float) {
        val control = controlAt(x, y) ?: return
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
        controls.find { it.id == selected }?.bounds?.let {
            canvas.drawRoundRect(it.left + gap, it.top + gap, it.right - gap, it.bottom - gap, radius, radius, outline)
        }
    }

    private fun color(control: Control, normal: Int = colors.normal) =
        if (pointers.indexOfValue(control) >= 0) colors.pressed else normal

    private fun drawButton(canvas: Canvas, control: ButtonControl) {
        val area = control.bounds
        fill.color = color(control)
        if (control.round) {
            canvas.drawCircle(area.centerX(), area.centerY(), area.width() / 2 - gap, fill)
        } else {
            drawArea(canvas, area)
        }
        drawLabel(canvas, control.label, area.centerX(), area.centerY(), if (control.round) 20f else 14f, area.width() - 4 * gap)
    }

    private fun drawHat(canvas: Canvas, control: HatControl) {
        val area = control.bounds
        val r = area.controlRadius()
        val arm = r / 3
        val cx = area.centerX()
        val cy = area.centerY()
        fill.color = colors.normal
        canvas.drawRoundRect(cx - r, cy - arm, cx + r, cy + arm, radius, radius, fill)
        canvas.drawRoundRect(cx - arm, cy - r, cx + arm, cy + r, radius, radius, fill)
        if (hat != ControllerReport.HAT_CENTER) {
            val angle = hat * Math.PI / 4
            fill.color = colors.pressed
            canvas.drawCircle(
                cx + (Math.sin(angle) * (r - arm)).toFloat(), cy - (Math.cos(angle) * (r - arm)).toFloat(), arm, fill,
            )
        }
    }

    private fun drawStick(canvas: Canvas, control: StickControl) {
        fill.color = colors.special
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
        fill.color = colors.special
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

    private fun drawLabel(
        canvas: Canvas, label: String, x: Float, y: Float, sizeDp: Float, maxWidth: Float = Float.MAX_VALUE,
    ) {
        text.setTextSizeToFit(label, sizeDp * density, maxWidth)
        canvas.drawText(label, x, y - (text.ascent() + text.descent()) / 2, text)
    }

    private companion object {
        const val THROTTLE_AXIS = 3
        const val KEEP_AWAKE_MS = 40L
        const val SNAP_DP = 5

        /** ゲームパッド上段のボタンの高さ。 */
        const val TOP = 0.2f

        /** ジョイスティックの「ひねり」の上端。 */
        const val TWIST_TOP = 0.75f
    }
}
