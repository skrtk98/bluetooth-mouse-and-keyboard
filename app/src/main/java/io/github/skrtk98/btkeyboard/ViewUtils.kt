package io.github.skrtk98.btkeyboard

import android.app.Activity
import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.view.View

/** 画面のテーマから取り出した、キーやボタンの色。 */
class KeyColors(context: Context) {
    val text = context.themeColor(android.R.attr.textColorPrimary)
    val normal = context.themeColor(R.attr.keyNormal)
    val special = context.themeColor(R.attr.keySpecial)
    val pressed = context.themeColor(R.attr.keyPressed)
    val latched = context.themeColor(R.attr.keyLatched)
    val locked = context.themeColor(R.attr.keyLocked)

    private fun Context.themeColor(attr: Int): Int {
        val values = obtainStyledAttributes(intArrayOf(attr))
        return values.getColor(0, 0).also { values.recycle() }
    }
}

/** 文字の大きさを [size] にする。[maxWidth] に収まらないときは縮める。 */
fun Paint.setTextSizeToFit(label: String, size: Float, maxWidth: Float) {
    textSize = size
    val width = measureText(label)
    if (width > maxWidth) textSize = size * maxWidth / width
}

/** 画面の端に触れたときに「戻る」ジェスチャーが働かないようにする。 */
fun View.excludeSystemGestures() {
    if (Build.VERSION.SDK_INT >= 29) systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
}

/** setContentView より前に呼ぶ。 */
fun Activity.applyTheme(light: Boolean) = setTheme(if (light) R.style.AppTheme_Light else R.style.AppTheme)
