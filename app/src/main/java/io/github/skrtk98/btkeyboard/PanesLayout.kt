package io.github.skrtk98.btkeyboard

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout

/** 並べて表示するときの、キーボードの位置。[DIVIDED] は左右に分け、中央にトラックパッドを置く。 */
enum class KeyboardPosition { LEFT, RIGHT, DIVIDED }

/**
 * キーボードとトラックパッドを並べる。片方だけを表示しているときは、全体に広げる。
 *
 * 左右に分けるときも、修飾キーの状態を共有するためキーボードは1つのままにし、
 * 中央に空けたすき間にトラックパッドを重ねる。
 */
class PanesLayout(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    private val keyboard by lazy { findViewById<KeyboardView>(R.id.keyboard) }
    private val trackpad by lazy { findViewById<TrackpadView>(R.id.trackpad) }
    private var position = KeyboardPosition.LEFT
    private var keyboardWidth = 100

    /** [keyboardWidth] は、キーの部分の幅の割合(%)。 */
    fun arrange(position: KeyboardPosition, keyboardWidth: Int) {
        this.position = position
        this.keyboardWidth = keyboardWidth
        keyboard.dividedGap = (100 - keyboardWidth) / 100f
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val keys = width * keyboardWidth / 100
        val pad = width - keys
        when {
            keyboard.visibility == View.GONE || trackpad.visibility == View.GONE -> {
                keyboard.place(0, width)
                trackpad.place(0, width)
            }
            position == KeyboardPosition.LEFT -> {
                keyboard.place(0, keys)
                trackpad.place(keys, pad)
            }
            position == KeyboardPosition.RIGHT -> {
                keyboard.place(pad, keys)
                trackpad.place(0, pad)
            }
            else -> {
                keyboard.place(0, width)
                trackpad.place((keys * KeyLayout.DIVIDED_LEFT / KeyLayout.DIVIDED_WIDTH).toInt(), pad)
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun View.place(left: Int, width: Int) {
        val params = layoutParams as LayoutParams
        params.gravity = Gravity.TOP or Gravity.LEFT
        params.leftMargin = left
        params.width = width
    }
}
