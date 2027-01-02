package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*
import kotlin.math.roundToInt

internal fun Board.stream() {
    if (s.page == Page.SHADE) {
        box(0, 0, w, h, 0xff121e32.toInt(), 0, 0)
        text(37, 32, "10:42", 35, 3)
        text(39, 77, t("date"), 12, 1, sub)
        symbol("wifi", 761, 56, ink, .85f)
        text(780, 50, "84%", 13, 2)
        box(105, 114, 630, 202, panel, line, 20)
        tile(124, 132, "monitor", 40)
        text(177, 135, "RemotePlay-RS", 13, 1)
        text(177, 155, t("notification"), 11, 0, sub)
        text(125, 187, t("from"), 21, 3)
        text(125, 218, s.transport + " · " + t("active") + " · " + t("background") + " " +
            t(if (s.background) "on" else "off"), 12, 1, good)
        button(125, 257, 180, t("resume"), RESUME, primary, 40, size = 12)
        button(319, 257, 154, t("disconnect") + "…", CONFIRM, field, 40, size = 12)
        text(108, 343, t("shade"), 10, 1, sub)
        return
    }
    if (!s.network) layer { it.landscape(0, 0, w, h) }
    if (s.network && s.sources.lost && !s.hostPaused) {
        box(0,0,w,h,plain,0,0)
        text(w/2,133,t("sourceLost"),18,2,ink,w-56,true)
        button(w/2-144,190,288,t("settings"),SETTINGS,primary)
        return
    }
    if (s.network && s.cablePrompt) {
        box(0, 0, w, h, 0xaa050911.toInt(), 0, 0)
        box(214, 94, 412, 215, panel, line, 16)
        text(238, 119, t("usbAsk"), 22, 3, ink, 366)
        text(238, 165, t("usbKeep"), 14, 0, sub, 366)
        button(238, 245, 168, t("stayWifi"), BACK, size = 12)
        button(421, 245, 181, t("via"), PAIR, primary, size = 12)
        return
    }
    if (s.page == Page.CONFIRM) {
        box(0, 0, w, h, 0xaa050911.toInt(), 0, 0)
        if (!s.network) badge(24, 22)
        box(214, 94, 412, 215, panel, line, 16)
        text(238, 119, t(if (s.network) "disconnect" else "stop"), 23, 3, ink, 366)
        text(238, 165, t(if (s.network) "stopLive" else "stopinfo"), 14, 0, sub, 366)
        button(238, 245, 168, t("keep"), RESUME, size = 12)
        button(421, 245, 181, t("disconnect"), HOME, Tokens.danger, size = 12)
        return
    }
    if (s.network && s.firstFrame && s.tuning==7) {
        compactHud()
        return
    }
    val glass = 0xe6101825.toInt()
    fun control(x: Int, name: String, label: String, action: Action) {
        box(x, 16, 40, 40, glass)
        symbol(name, x + 20, 36, ink, .8f)
        hit(Area(x, 16, 40, 40), label, action)
    }
    control(14, "back", t("settings"), SETTINGS)
    if (!s.network) control(w - 108, "screen", t("shade"), SHADE)
    control(w - 56, "gear", t("settings"), SETTINGS)
    box(65, 21, 123, 30, glass, line, 5)
    if (s.network) {
        val warning=s.video.warning
        if(warning==null) text(75,29,"•  "+s.transport+" · "+s.video.active,11,1,good)
        else text(74,29,s.video.active+" · "+t("reducedShort"),11,2,0xffffce62.toInt(),106)
        if(warning!=null && !s.desktop) {
            box(200,21,224,30,glass,line,5)
            text(211,29,t(warning),11,1,0xffffce62.toInt(),202)
        }
        if (s.view.shortcut) hit(Area(65,16,123,40),t("mode"),DESK,Desk.MODE.ordinal)
        if (s.playing) pad(s.pad, false)
        if (s.desktop) desktopBar()
        if (s.view.hidden) hideControls()
        if (s.firstFrame) compactHud()
        if (s.saved && !s.view.hidden) {
            box(w/2-77,67,154,31,Tokens.confirmation)
            text(w/2,75,t("stored"),12,1,good,142,true)
        }
        if (!s.firstFrame || s.hostPaused || s.interrupted) text(w / 2, h / 2 - 8, t(if (s.hostPaused) "hostPause" else if (s.interrupted) "interruption" else "firstFrame"), 16, 2, ink, w, true)
        return
    }
    text(75, 29, "•  DEMO · " + s.transport.uppercase(), 11, 1, good)
    hit(Area(65, 16, 123, 40), t("mode"), MODE)
    if (s.hud) {
        val x = 14
        box(x, 62, 228, 40, glass)
        for (i in 0..2) {
            val l = x + i * 76
            if (i > 0) box(l, 70, 1, 23, line, 0)
            text(l + 9, 67, listOf(t("capture"), t("received"), "PING")[i], 8, 0, sub, 64)
            text(l + 9, 79, listOf("60 fps", "59 fps", "12 ms")[i], 13, 2, if (i == 2) good else ink)
        }
    }
    if (!s.desktop) pad(s.pad, false)
    if (s.saved) {
        box(w / 2 - 77, 67, 154, 31, Tokens.confirmation)
        symbol("check", w / 2 - 48, 82, good, .7f)
        text(w / 2 + 7, 75, t("stored"), 12, 1, good, 112, true)
    }
    text(17, h - 17, "ATLAS-PC · " + s.resolution, 9, 2)
    if (wide) text(w - 116, h - 17, t("tablet").uppercase(), 9, 2, ink, 102)
}

internal fun Board.pad(pad: Pad, preview: Boolean) {
    val parts = Parts(this)
    val large = wide && !preview
    val factor = pad.size / 100f
    val tint = if (s.network) 0xff101c30.toInt() else ((pad.opacity * 255 / 100) shl 24) or 0x101c30
    val edge = 0xff899ab2.toInt()
    val white = 0xfff5f8fc.toInt()
    fun place(index: Int, cx: Int, cy: Int, diameter: Int, group: Boolean = false): Area {
        val delta = pad.positions[index] ?: (0 to 0)
        val d = (diameter * factor).roundToInt()
        val margin = if (group) d else 0
        val dx = (delta.first * (if (preview) 1f else w / 486f)).roundToInt()
        val dy = (delta.second * (if (preview) 1f else h / 237f)).roundToInt()
        val x = (cx + dx - d/2).coerceIn((if (preview) 24 else 0) + margin, (if (preview) 510 else w) - d - margin)
        val y = (cy + dy - d/2).coerceIn((if (preview) 89 else 0) + margin, (if (preview) 326 else h) - d - margin)
        if (preview) hit(Area(x-margin, y-margin, d+2*margin, d+2*margin), t("shift") + " " + (index+1), MOVE, index)
        return Area(x, y, d, d)
    }
    if (!preview) {
        val labels = if (pad.xbox) listOf("LB","LT","RT","RB") else listOf("L1","L2","R2","R1")
        val xs = if (large) listOf(48,138,775,865) else listOf(30,101,670,741)
        val width = if (large) 86 else 69
        for (i in xs.indices) {
            val y = if (i < 2 && (s.hud || s.network)) 110 else 78
            if (s.network) parts.begin(Area(xs[i], y, width, if (large) 43 else 34), listOf(256,LT,RT,512)[i])
            box(xs[i], y, width, if (large) 43 else 34, tint, edge)
            text(xs[i] + width/2, y + if (large) 15 else 10, labels[i], 12, 2, white, center = true)
        }
        val widthOpt = if (large) 98 else 78
        val heightOpt = if (large) 35 else 28
        val oy = h - heightOpt - if (large) 22 else 17
        if (s.network) parts.begin(Area((w - widthOpt)/2, oy, widthOpt, heightOpt),16)
        box((w - widthOpt)/2, oy, widthOpt, heightOpt, tint, edge)
        text(w/2, oy + heightOpt/2 - 5, t("options"), 9, 1, white, center = true)
        val options = Area((w - widthOpt)/2, oy, widthOpt, heightOpt)
        if (!s.network) hit(options, t("options"), SETTINGS)
        else {
            fun aux(offset: Int, label: String, code: Int) {
                val a = Area(w/2+offset-29, oy, 58, heightOpt)
                parts.begin(a,code)
                box(a, tint, edge)
                text(a.x+29, oy+heightOpt/2-5, label, 9, 1, white, 53, true)
            }
            aux(-82, if (pad.xbox) t("padView") else t("padCreate"),32)
            aux(82, if (pad.xbox) t("padGuide") else "PS",1024)
            if (s.controls.sticks[0].click == 0) aux(-147, if (pad.xbox) "LS" else "L3",64)
            if (s.controls.sticks[1].click == 0) aux(147, if (pad.xbox) "RS" else "R3",128)
        }
    }
    val cross = when {
        preview -> place(0, 71, 264, 62)
        large -> place(0, 102, 468, 108)
        else -> place(0, 73, 323, 86)
    }
    if (s.network && !s.controls.dCross) {
        val d = cross.w/3
        for (i in 0..3) {
            val a = Area(cross.x + listOf(1,1,0,2)[i]*d, cross.y + listOf(0,2,1,1)[i]*d,d,d)
            parts.begin(a,1 shl i)
            box(a,tint,edge,6)
            text(a.x+d/2,a.y+d/4,"↑↓←→"[i].toString(),d/2,2,white,center=true)
        }
    } else {
        if (s.network) parts.begin(cross,CROSS)
        box(cross, tint, edge, cross.w/4)
        val m = cross.w/2
        val q = cross.w/9
        val arm = cross.w*31/100
        val plus = 0xff445976.toInt()
        val outline = 0xffc4d9f7.toInt()
        box(cross.x + m-q, cross.y + m-arm, 2*q, 2*arm, plus, outline, 0)
        box(cross.x + m-arm, cross.y + m-q, 2*arm, 2*q, plus, outline, 0)
        box(cross.x + m-q+1, cross.y + m-q, 2*q-2, 2*q, plus, 0, 0)
    }
    for (i in 1..2) {
        val a = when {
            preview -> place(i, if (i == 1) 141 else 365, 280, 49)
            large -> place(i, if (i == 1) 222 else 731, 494, 85)
            else -> place(i, if (i == 1) 168 else 634, 344, 68)
        }
        if (s.network) {
            val stick = s.controls.sticks[i-1]
            val d = a.w*stick.radius/100
            val area = Area(a.x+(a.w-d)/2,a.y+(a.h-d)/2,d,d)
            parts.begin(area,-i)
            if (stick.floating) continue
            box(area,tint,edge,d)
            box(area.x+d*3/10,area.y+d*3/10,d*4/10,d*4/10,0xbb6b85a5.toInt(),0,d)
            continue
        }
        box(a, tint, edge, a.w)
        box(a.x + a.w*3/10, a.y + a.w*3/10, a.w*4/10, a.w*4/10, 0xbb6b85a5.toInt(), 0, a.w)
    }
    val group = when {
        preview -> place(3, 444, 264, 30, true)
        large -> place(3, 865, 467, 53, true)
        else -> place(3, 741, 322, 42, true)
    }
    if (s.network && s.controls.faceCross) {
        val d = group.w
        parts.begin(Area(group.x-d,group.y-d,3*d,3*d),FACE)
        box(group.x,group.y-d,d,3*d,tint,edge,8)
        box(group.x-d,group.y,3*d,d,tint,edge,8)
    }
    val colors = listOf(0xff75ddc7.toInt(),0xffefb0df.toInt(),0xffffa5b2.toInt(),0xff8bb8ff.toInt())
    for (i in 0..3) {
        val d = group.w
        val x = group.x + listOf(0,-d,d,0)[i]
        val y = group.y + listOf(-d*93/100,0,0,d*93/100)[i]
        if (!s.network || !s.controls.faceCross) {
            if (s.network) parts.begin(Area(x,y,d,d),listOf(32768,16384,8192,4096)[i])
            box(x, y, d, d, tint, edge, d)
        }
        if (pad.xbox) text(x+d/2, y+d/4, "YXBA"[i].toString(), d/2, 3, colors[i], center = true)
        else if(s.lite) text(x+d/2,y+d/4,"△□○×"[i].toString(),d/2,2,colors[i],center=true)
        else layer { c ->
            val p = android.graphics.Paint(1).apply {
                color = colors[i]
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = d * .06f
                strokeJoin = android.graphics.Paint.Join.ROUND
            }
            val r = d * .17f
            c.save()
            c.translate(x+d/2f, y+d/2f)
            when (i) {
                0 -> c.drawPath(android.graphics.Path().apply { moveTo(0f,-r); lineTo(r,r); lineTo(-r,r); close() }, p)
                1 -> c.drawRect(-r,-r,r,r,p)
                2 -> c.drawCircle(0f,0f,r,p)
                else -> { c.drawLine(-r,-r,r,r,p); c.drawLine(-r,r,r,-r,p) }
            }
            c.restore()
        }
    }
    parts.end()
}
