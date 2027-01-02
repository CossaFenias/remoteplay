package com.cossa.remoteplay

import android.content.res.AssetManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.min

internal data class Area(val x: Int, val y: Int, val w: Int, val h: Int)
internal data class Target(val area: Area, val label: String, val action: Action, val value: Int)
internal class Fonts(assets: AssetManager) {
    val faces = listOf("Regular", "Medium", "SemiBold", "Bold").map {
        Typeface.createFromAsset(assets, "Inter-$it.ttf")
    }
}

/** Scene primitives used by the Compose canvas. Targets become accessible Compose controls. */
internal class Board(val s: Ui, val tablet: Boolean, val portrait: Boolean, val fonts: Fonts) {
    val wide = tablet && s.page in listOf(Page.HOME, Page.VIDEO)
    val w = if (portrait) 410 else if (wide) Tokens.tabletWidth else Tokens.phoneWidth
    var h = if (wide) Tokens.tabletHeight else Tokens.phoneHeight
    val dark = !s.light || s.page in listOf(Page.VIDEO, Page.SHADE, Page.CONFIRM)
    val bg = if (dark) Tokens.surface else 0xffedf3fb.toInt()
    val panel = if (dark) Tokens.panel else Color.WHITE
    val field = if (dark) Tokens.secondary else 0xffdce8f7.toInt()
    val ink = if (dark) 0xfff5f8fc.toInt() else 0xff101c2d.toInt()
    val sub = if (s.contrast) ink else if (dark) 0xffb2bfd2.toInt() else 0xff455570.toInt()
    val line = if (s.contrast && dark) Tokens.contrastSeparator else if (s.contrast) ink
        else if (dark) Tokens.separator else 0xffabbfd6.toInt()
    val link = if (dark) 0xff86caff.toInt() else 0xff0357a0.toInt()
    val good = if (dark) 0xff75e1be.toInt() else 0xff006445.toInt()
    val plain = if (dark) Tokens.settings else bg
    val primary = Tokens.primary
    val zones = mutableListOf<Zone>()
    val deskKeys = mutableListOf<DeskKey>()
    val targets = mutableListOf<Target>()
    val descriptions = mutableListOf<String>()
    private val layers = mutableListOf<(Canvas) -> Unit>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    var partAlpha=255
    fun tintPart(color:Int)=(color and 0xffffff) or (((color ushr 24)*partAlpha/255) shl 24)
    private var tx = 0
    private var ty = 0
    private var scale = 1f
    fun t(key: String) = Words.get(key, s.language)
    fun layer(draw: (Canvas) -> Unit) { layers.add(draw) }
    // Invisible controls retain their touch zones until the user locks input.
    fun hideControls() {
        layers.clear()
        descriptions.clear()
        targets.clear()
        deskKeys.clear()
    }

    fun paint(canvas: Canvas) {
        if (!s.network || !s.streaming || !s.firstFrame) canvas.drawColor(bg)
        layers.forEach { it(canvas) }
    }

    // Stack landscape panels in portrait while keeping their local coordinates and hit regions.
    fun section(source: Area, top: Int, width: Int = 378, block: Board.() -> Unit) {
        if (!portrait) { block(); return }
        val factor = width.toFloat() / source.w
        scale = factor
        tx = ((w - width) / 2 - source.x * factor).toInt()
        ty = (top - source.y * factor).toInt()
        val x = tx.toFloat()
        val y = ty.toFloat()
        layer { it.save(); it.translate(x, y); it.scale(factor, factor) }
        block()
        layer { it.restore() }
        tx = 0
        ty = 0
        scale = 1f
    }

    fun hit(a: Area, label: String, action: Action, value: Int = 0) {
        targets += Target(Area(tx + (a.x * scale).toInt(), ty + (a.y * scale).toInt(),
            (a.w * scale).toInt(), (a.h * scale).toInt()), label, action, value)
    }

    fun box(a: Area, fill: Int = panel, stroke: Int = line, radius: Int = 10) =
        box(a.x, a.y, a.w, a.h, fill, stroke, radius)

    fun box(x: Int, y: Int, width: Int, height: Int, fill: Int = panel, stroke: Int = line, radius: Int = 7) {
        val inside=tintPart(fill)
        val border=tintPart(stroke)
        val bounds = RectF(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat())
        layer { c ->
            val r = radius.toFloat()
            paint.style = Paint.Style.FILL
            paint.color = inside
            c.drawRoundRect(bounds, r, r, paint)
            if (stroke != 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f
                paint.color = border
                bounds.inset(.5f, .5f)
                c.drawRoundRect(bounds, r, r, paint)
                bounds.inset(-.5f, -.5f)
            }
        }
    }

    fun rule(x: Int, y: Int, width: Int, color: Int = line) = box(x, y, width, 1, color, 0, 0)

    fun text(x: Int, y: Int, value: String, size: Int = 13, weight: Int = 0, color: Int = ink,
             width: Int = 0, center: Boolean = false, spacing: Float = 0f, leading: Int = size + 3) {
        if (value.isBlank()) return
        descriptions.add(value)
        val foreground=tintPart(color)
        val rows = value.split('\n')
        layer { c ->
            paint.style = Paint.Style.FILL
            paint.typeface = fonts.faces[weight]
            paint.textSize = size.toFloat()
            paint.letterSpacing = spacing
            paint.color = foreground
            paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
            paint.textScaleX = 1f
            if (width > 0) paint.textScaleX = min(1f, width / rows.maxOf { paint.measureText(it) })
            val baseline = y + size * .5f - (paint.ascent() + paint.descent()) / 2 + if (size > 11) 1 else 0
            rows.forEachIndexed { i, row -> c.drawText(row, x.toFloat(), baseline + i * leading, paint) }
        }
    }

    fun cap(x: Int, y: Int, label: String, color: Int = sub, width: Int = 210) =
        text(x, y, label, 10, 2, color, width, spacing = .09f)

    fun button(x: Int, y: Int, width: Int, label: String, action: Action, fill: Int = field,
               height: Int = 44, value: Int = 0, icon: String = "", size: Int = 13) {
        val a = Area(x, y, width, height)
        val fg = when (fill) {
            0 -> link
            primary, Tokens.danger -> Color.WHITE
            else -> ink
        }
        if (fill != 0) box(a, fill, if (fill == primary) 0xff3081c4.toInt() else line, 7)
        val middle = x + width / 2
        val row = y + height / 2
        val offset = if (icon.isEmpty()) 0 else 10
        if (offset != 0) {
            val measure = Paint().apply { textSize = size.toFloat(); typeface = fonts.faces[1] }
            val start = middle - (measure.measureText(label) / 2).toInt() - 10
            symbol(icon, maxOf(x + 15, start), row, if (fill == primary) fg else link, .7f)
        }
        text(middle + offset, row - size / 2, label, size, 1, fg, width - 14 - 2 * offset, true)
        hit(a, label, action, value)
    }

    fun symbol(kind: String, x: Int, y: Int, color: Int = link, zoom: Float = 1f) {
        layer { c ->
            c.save()
            c.translate(x.toFloat(), y.toFloat())
            c.scale(zoom, zoom)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.6f
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = color
            fun path(vararg v: Int) {
                val p = Path()
                p.moveTo(v[0].toFloat(), v[1].toFloat())
                for (i in 2 until v.size step 2) p.lineTo(v[i].toFloat(), v[i + 1].toFloat())
                c.drawPath(p, paint)
            }
            fun ring(r: Float) = c.drawCircle(0f, 0f, r, paint)
            when (kind) {
                "monitor", "screen" -> {
                    path(-9,-7,9,-7,9,5,-9,5,-9,-7)
                    path(0,5,0,8,-4,8,4,8)
                    if (kind == "monitor") path(-2,-4,3,-1,-2,2,-2,-4)
                }
                "usb" -> {
                    path(0,10,0,-9,-3,-6,3,-6,0,-9)
                    path(0,5,-6,1,-6,-4,-3,-4,-3,-1,-7,-1)
                    path(0,0,6,-5,6,-8,8,-6,6,-4,4,-6,6,-8)
                }
                "scan" -> {
                    for (i in listOf(-1, 1)) for (j in listOf(-1, 1))
                        path(i*3,j*9,i*9,j*9,i*9,j*4)
                    path(-10,0,10,0)
                    path(-5,-4,3,-4)
                    path(-5,4,-2,4)
                    path(3,4,5,4)
                }
                "save" -> { path(-9,-9,9,-9,9,9,-9,9,-9,-9); path(-5,-9,-5,-3,5,-3,5,-9); path(-5,9,-5,2,5,2,5,9) }
                "quality" -> for (i in -1..1) {
                    path(i*7,-9,i*7,9)
                    path(i*7-3,i*4,i*7+3,i*4)
                }
                "camera" -> { path(-10,8,10,8,10,-5,5,-5,3,-8,-3,-8,-5,-5,-10,-5,-10,8); ring(4f) }
                "warn" -> { path(-10,8,0,-10,10,8,-10,8); path(0,-4,0,2); path(0,4,0,6) }
                "clock" -> { ring(10f); path(0,-6,0,0,4,3) }
                "shield" -> { path(0,-9,8,-6,8,2,0,9,-8,2,-8,-6,0,-9); path(-4,0,-1,3,4,-3) }
                "wifi" -> for (r in listOf(3f,8f,13f)) c.drawArc(-r,7-r,r,7+r,220f,100f,false,paint)
                "gear" -> {
                    ring(4f)
                    repeat(8) { path(-3,-8,-2,-10,2,-10,3,-8,4,-7); c.rotate(45f) }
                }
                "back" -> { path(8,0,-7,0); path(0,-7,-7,0,0,7) }
                "next" -> { path(-7,0,7,0); path(0,-7,7,0,0,7) }
                "check" -> path(-6,0,-2,4,6,-4)
                "more" -> path(-3,-6,3,0,-3,6)
            }
            c.restore()
        }
    }

    fun tile(x: Int, y: Int, kind: String, side: Int = 42, color: Int = link) {
        box(x, y, side, side, bg, line, 9)
        symbol(kind, x + side / 2, y + side / 2, color)
    }
}
