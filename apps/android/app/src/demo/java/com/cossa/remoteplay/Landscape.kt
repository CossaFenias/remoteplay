package com.cossa.remoteplay

import android.graphics.*
import kotlin.random.Random

/** Original offline illustration for the video slot. No prototype media is packaged. */
internal fun Canvas.landscape(x: Int, y: Int, width: Int, height: Int) {
    save()
    translate(x.toFloat(), y.toFloat())
    scale(width / 840f, height / 400f)
    clipRect(0, 0, 840, 400)
    val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    val random = Random(73)
    fun gradient(top: Float, bottom: Float, vararg colours: Int) {
        brush.shader = LinearGradient(0f, top, 0f, bottom, colours, null, Shader.TileMode.CLAMP)
    }
    fun polygon(color: Long, vararg pts: Int) {
        if (color != 0L) { brush.shader = null; brush.color = color.toInt() }
        val shape = Path()
        shape.moveTo(pts[0].toFloat(), pts[1].toFloat())
        for (i in 2 until pts.size step 2) shape.lineTo(pts[i].toFloat(), pts[i + 1].toFloat())
        shape.close()
        drawPath(shape, brush)
    }
    gradient(0f, 192f, 0xff405a78.toInt(), 0xff9f8890.toInt(), 0xfff5985b.toInt(), 0xffffd58f.toInt())
    drawRect(0f, 0f, 840f, 400f, brush)
    brush.shader = RadialGradient(523f, 128f, 216f, 0xffffce68.toInt(), 0x00ff7f45, Shader.TileMode.CLAMP)
    drawCircle(523f, 128f, 216f, brush)
    repeat(60) {
        val cx = random.nextInt(840)
        val cy = random.nextInt(102)
        polygon(0x33445570, cx-80,cy, cx,cy-9, cx+56,cy+3, cx+22,cy+5)
    }
    brush.color = 0xfffff6b8.toInt()
    drawCircle(523f, 128f, 12f, brush)
    polygon(0xff596077, 0,100,260,94,305,123,350,99,415,140,479,121,524,139,695,69,840,180,840,250,0,250)
    polygon(0xff273649, 0,20,48,55,93,29,166,101,217,74,308,131,353,116,507,223,0,252)
    polygon(0xff899cb0, 0,24,49,55,93,29,166,101,102,55,115,80,79,56,22,102,40,66)
    polygon(0xff738ba7, 145,117,217,74,308,131,234,101,239,119,205,92)
    polygon(0xff344050, 0,132,115,94,195,156,263,139,345,186,477,206,0,264)
    polygon(0xff1c222a, 491,204,640,112,710,96,840,9,840,260)
    gradient(190f, 380f, 0xff68839c.toInt(), 0xff111827.toInt())
    drawRect(0f, 196f, 840f, 400f, brush)
    repeat(80) {
        val cx = random.nextInt(840)
        if (cx !in 394..560) {
            val cy = if (cx > 560) 197 - (cx-560)/4 else 198
            val size = random.nextInt(30, if (cx > 560 || cx < 65) 170 else 79)
            for (j in 0..4) {
                val r = size * (j+2)/39
                val b = cy - size * (4-j)/7
                polygon(0xff131d26, cx-r,b, cx, b-size*3/7, cx+r,b, cx,b-4)
            }
        }
    }
    gradient(190f, 410f, 0xffb58568.toInt(), 0xff58525a.toInt(), 0xff252936.toInt(), 0xff151b24.toInt())
    val road = Path().apply {
        moveTo(492f, 190f)
        cubicTo(515f, 212f, 126f, 228f, -166f, 399f)
        lineTo(1000f, 420f)
        cubicTo(930f, 290f, 458f, 240f, 548f, 190f)
        close()
    }
    drawPath(road, brush)
    save()
    clipPath(road)
    repeat(1100) {
        val cx = random.nextInt(840)
        val cy = random.nextInt(190, 400)
        val length = random.nextInt(1, 40)
        brush.color = if (cx in 504..565 && random.nextBoolean()) 0x55ffaa5a else 0x163c5065
        drawLine(cx.toFloat(), cy.toFloat(), cx+(cx-490)*length/125f, (cy+length).toFloat(), brush)
    }
    polygon(0x88fff3d2, 575,249,598,252,823,400,797,400)
    polygon(0xbba7bed0, 0,327,275,227,0,313)
    restore()
    // Car silhouette and wet-road reflections.
    gradient(291f, 398f, 0xafdc3825.toInt(), 0x00d11919)
    polygon(0, 344,296,357,296,368,400,319,400)
    gradient(291f, 398f, 0xafdc3825.toInt(), 0x00d11919)
    polygon(0, 451,296,469,296,510,400,445,400)
    brush.shader = null
    brush.color = 0xaa050609.toInt()
    drawOval(300f, 293f, 520f, 340f, brush)
    polygon(0xff10131a, 326,268,350,221,383,208,445,206,465,219,500,271,497,325,473,325,463,312,362,312,351,326,324,326)
    gradient(205f, 312f, 0xffffab5e.toInt(), 0xff60311f.toInt(), 0xffc86524.toInt(), 0xff381e18.toInt())
    polygon(0, 324,269,354,226,375,211,444,207,466,222,497,264,496,301,480,312,343,312,325,305)
    polygon(0xff151b23, 344,252,366,221,451,217,477,251)
    polygon(0xff3f4a59, 354,244,370,223,450,220,458,230,393,228)
    polygon(0xff15151a, 330,227,486,224,476,231,335,233)
    polygon(0xff11131b, 335,294,480,294,467,310,348,310)
    polygon(0xff191a20, 383,273,439,273,430,289,391,289)
    polygon(0xffff3b18, 338,259,376,267,377,274,341,270)
    polygon(0xffff4722, 441,267,479,258,475,270,439,274)
    polygon(0xffffd481, 339,260,375,268,342,264)
    polygon(0xffffd481, 443,268,478,260,472,265)
    restore()
}
