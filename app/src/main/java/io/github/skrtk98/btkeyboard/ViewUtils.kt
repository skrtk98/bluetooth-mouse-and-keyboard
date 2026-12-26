package io.github.skrtk98.btkeyboard

import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.view.View

object KeyColors {
    const val NORMAL = 0xFF343842.toInt()
    const val SPECIAL = 0xFF252830.toInt()
    const val PRESSED = 0xFF5B9DFF.toInt()
    const val LATCHED = 0xFF3A5F99.toInt()
    const val LOCKED = 0xFFB35C1E.toInt()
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
