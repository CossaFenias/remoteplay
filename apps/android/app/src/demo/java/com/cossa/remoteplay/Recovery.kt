package com.cossa.remoteplay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

/** Called off the UI thread with a readable, authorised software frame.
 * The caller retains the original. Only the 32 x 18 blurred copy survives.
 */
internal fun recoveryPreview(source: Bitmap, authorised: Boolean): Bitmap? {
    if (!authorised || source.isRecycled) return null
    val small = Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    Canvas(small).drawBitmap(source, null, Rect(0, 0, 32, 18), paint)
    val pixels = IntArray(32 * 18)
    small.getPixels(pixels, 0, 32, 0, 0, 32, 18)
    for (y in 0..17) for (x in 0..31) {
        var r = 0
        var g = 0
        var b = 0
        for (dy in -2..2) for (dx in -2..2) {
            val p = pixels[(y + dy).coerceIn(0, 17) * 32 + (x + dx).coerceIn(0, 31)]
            r += Color.red(p)
            g += Color.green(p)
            b += Color.blue(p)
        }
        small.setPixel(x, y, Color.rgb(r / 25, g / 25, b / 25))
    }
    return small
}

internal fun Board.recoveryBackground(preview: Bitmap) {
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    layer {
        it.drawBitmap(preview, null, Rect(0, 0, w, h), paint)
        it.drawColor(0x99000000.toInt())
    }
}
