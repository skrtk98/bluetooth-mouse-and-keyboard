package io.github.skrtk98.btkeyboard

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup

/**
 * 2つの子を横に並べる。1つ目を縮めずには1行に収まらないときは、2つ目を次の行の端に送る。
 * 狭い画面や大きな文字で、1つ目（名前）が潰れないようにするため。
 */
class WrapRow(context: Context, attrs: AttributeSet?) : ViewGroup(context, attrs) {
    /** 2段に分けているか。 */
    private var wrapped = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        check(childCount == 2) { "WrapRow には子を2つ置く" }
        val (start, end) = getChildAt(0) to getChildAt(1)
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val padding = paddingLeft + paddingRight
        val width: Int
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            // 幅に制約がなければ、1行に並べたときの幅にする。
            end.measure(unspecified, unspecified)
            start.measure(unspecified, unspecified)
            wrapped = false
            width = start.measuredWidth + end.measuredWidth + padding
        } else {
            width = MeasureSpec.getSize(widthMeasureSpec)
            val inner = (width - padding).coerceAtLeast(0)
            end.measure(MeasureSpec.makeMeasureSpec(inner, MeasureSpec.AT_MOST), unspecified)
            start.measure(unspecified, unspecified)
            wrapped = start.measuredWidth + end.measuredWidth > inner
            val startWidth = if (wrapped) inner else inner - end.measuredWidth
            start.measure(MeasureSpec.makeMeasureSpec(startWidth, MeasureSpec.EXACTLY), unspecified)
        }

        val content = if (wrapped) {
            start.measuredHeight + end.measuredHeight
        } else {
            maxOf(start.measuredHeight, end.measuredHeight)
        }
        val height = maxOf(content + paddingTop + paddingBottom, suggestedMinimumHeight)
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val (start, end) = getChildAt(0) to getChildAt(1)
        val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
        val inner = (r - l - paddingLeft - paddingRight).coerceAtLeast(0)
        val lineTop = paddingTop
        if (wrapped) {
            start.place(0, lineTop, rtl, inner)
            end.place(inner - end.measuredWidth, lineTop + start.measuredHeight, rtl, inner)
        } else {
            // 1行のときは、行の高さの中で上下中央にそろえる。
            val lineHeight = b - t - paddingTop - paddingBottom
            start.place(0, lineTop + (lineHeight - start.measuredHeight) / 2, rtl, inner)
            end.place(
                inner - end.measuredWidth, lineTop + (lineHeight - end.measuredHeight) / 2, rtl, inner,
            )
        }
    }

    /** 行の始まりから [offset] の位置に置く。右から左へ書く言語では左右を反転する。 */
    private fun View.place(offset: Int, top: Int, rtl: Boolean, inner: Int) {
        val left = this@WrapRow.paddingLeft + if (rtl) inner - offset - measuredWidth else offset
        layout(left, top, left + measuredWidth, top + measuredHeight)
    }
}
