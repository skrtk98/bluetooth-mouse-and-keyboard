package io.github.skrtk98.btkeyboard

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import kotlin.math.roundToInt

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

/** ([x], [y]) を中心に、[size] の大きさで描く。 */
fun Drawable.draw(canvas: Canvas, x: Float, y: Float, size: Float) {
    val left = (x - size / 2).roundToInt()
    val top = (y - size / 2).roundToInt()
    setBounds(left, top, left + size.roundToInt(), top + size.roundToInt())
    draw(canvas)
}

/** 画面の端に触れたときに「戻る」ジェスチャーが働かないようにする。 */
fun View.excludeSystemGestures() {
    if (Build.VERSION.SDK_INT >= 29) systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
}

/** setContentView より前に呼ぶ。 */
fun Activity.applyTheme(light: Boolean) = setTheme(if (light) R.style.AppTheme_Light else R.style.AppTheme)

fun Activity.hideSystemBars() {
    if (Build.VERSION.SDK_INT >= 30) {
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.run {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsets.Type.systemBars())
        }
    } else {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
}
