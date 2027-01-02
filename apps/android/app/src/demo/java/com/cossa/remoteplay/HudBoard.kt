package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*

internal fun Board.compactHud() {
    val data=s.readings
    val grade=if (s.video.reason==2) maxOf(2,data.grade) else data.grade
    if (!s.hud) {
        if (grade>=2) {
            box(14,62,158,28,0xe6101825.toInt())
            text(93,69,t("hudWarning"),11,2,0xffffce62.toInt(),144,true)
        }
        return
    }
    val style=s.hudStyle
    val a=style.bounds(w,h)
    val light=style.background==1
    fun tint(rgb:Int,percent:Int)=(rgb and 0xffffff) or (((percent*255+50)/100) shl 24)
    val fill=listOf(0x101825,0xf5f8fc,0x000000)[style.background]
    val fg=if (light) listOf(0x101c2d,0x0357a0,0x006445) else listOf(ink,link,good)
    val quality=if (light) listOf(0x006445,0x0357a0,0x865700,0xb51b28)
        else listOf(good,link,0xffce62,0xff777f)
    val color=fg[style.color]
    val edge=tint(if(light) 0xabbfd6 else line,style.opacity)
    box(a,tint(fill,style.opacity),edge,7)
    val labels=listOf(t("capture"),t("received"),"PING p95")
    val values=listOf(data.capture,data.received,data.ping)
    val width=a.w/3
    for (i in 0..2) {
        val x=a.x+i*width
        if (i>0) box(x,a.y+8,1,a.h-17,edge,0)
        text(x+9,a.y+5,labels[i],8,0,tint(if(light) 0x455570 else sub,style.alpha),width-12)
        val value=values[i]?.let { "$it " + if(i==2) "ms" else "fps" } ?: "—"
        val rgb=if(i==2 && grade>=0) quality[grade] else color
        text(x+9,a.y+17,value,style.font,2,tint(rgb,style.alpha),width-14)
    }
    if (s.tuning==7) {
        hit(Area(0,0,w,h),t("hudMove"),HUD,10)
        val y=if (a.y<60 && a.x+a.w>w-162) h-56 else 12
        button(w-158,y,144,t("done"),HUD,primary,40,value=9)
    }
}

internal fun Board.hudOptions() {
    val v=s.hudStyle
    text(24,90,t("visibility"),10,2,link)
    text(428,90,t("hudStyle"),10,2,link)
    val rows=listOf(
        "visibility" to t(if(s.hud) "visible" else "hidden"),
        "hudMove" to t("adjust"),
        "hudFont" to v.font.toString(),
        "hudColor" to t(listOf("hudAuto","hudBlue","hudGreen")[v.color]),
        "hudText" to "${v.alpha}%",
        "hudBg" to t(listOf("dark","light","hudBlack")[v.background]),
        "hudOpacity" to "${v.opacity}%",
        "hudRefresh" to "${v.refresh} ms"
    )
    rows.forEachIndexed { i,(key,value) ->
        val a=Area(if(i<4) 24 else 428,112+i%4*49,388,44)
        box(a,panel,line,7)
        text(a.x+11,a.y+7,t(key),10,1,sub,290)
        text(a.x+11,a.y+21,value,12,1,ink,290)
        text(a.x+354,a.y+16,t("change"),10,1,link,58,true)
        hit(a,t(key)+" · "+value,HUD,i)
    }
    button(24,326,191,t("reset"),HUD,primary,value=8)
    button(627,326,189,t("return"),RESUME,size=12)
}
