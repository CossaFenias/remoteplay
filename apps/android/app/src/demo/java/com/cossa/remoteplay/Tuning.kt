package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*

internal fun Ui.adjust(index: Int): Ui {
    val c = controls
    if (tuning == 0) return when (index) {
        0 -> copy(pad = pad.copy(xbox = !pad.xbox))
        1 -> copy(controls = c.copy(split = if (c.split == 80) 20 else c.split+5))
        2 -> copy(controls = c.copy(dCross = !c.dCross))
        3 -> copy(controls = c.copy(faceCross = !c.faceCross))
        4 -> copy(controls = c.copy(slide = (c.slide+1)%3))
        5 -> copy(desktop = !desktop)
        else -> this
    }
    val side = tuning-1
    val stick = c.sticks.getOrNull(side) ?: return this
    val next = with(stick) {
        when (index) {
            0 -> copy(floating = !floating)
            1 -> copy(click = (click+1)%3)
            2 -> copy(analogue = !analogue)
            3 -> copy(gain = if (gain == 200) 50 else gain+25)
            4 -> copy(inner = (inner+5)%45)
            5 -> copy(outer = (outer+5)%45)
            6 -> copy(invertX = !invertX)
            7 -> copy(invertY = !invertY)
            8 -> copy(curve = (curve+1)%3)
            else -> copy(radius = if (radius == 125) 75 else radius+25)
        }
    }
    return copy(controls = c.copy(sticks = c.sticks.mapIndexed { i, old -> if (i == side) next else old }))
}

internal fun Board.tuning() {
    listOf("pad","padLeft","padRight").forEachIndexed { i, key ->
        button(24+i*266,81,260,t(key),TUNE,if (s.tuning == i) primary else field,36,i,size=12)
    }
    fun row(i: Int, name: String, value: String) {
        val x = 24 + (i%2)*402
        val y = 126 + (i/2)*45
        val area = Area(x,y,390,41)
        box(area,panel,line,7)
        text(x+10,y+5,name,10,1,sub,320)
        text(x+10,y+20,value,12,1,ink,308)
        text(x+350,y+15,t("change"),10,1,link,60,true)
        hit(area,"$name · $value",ADJUST,i)
    }
    fun toggle(v: Boolean) = t(if (v) "on" else "off")
    val c = s.controls
    if (s.tuning == 0) {
        row(0,t("pad"),if (s.pad.xbox) "Xbox Series X/S" else "DualSense")
        row(1,t("padSplit"),"${c.split}% / ${100-c.split}%")
        row(2,"D-pad",t(if (c.dCross) "padCross" else "padSeparate"))
        row(3,if (s.pad.xbox) "ABXY" else "× ○ □ △",t(if (c.faceCross) "padCross" else "padSeparate"))
        row(4,t("padSlide"),t(listOf("padTransfer","padOverlap","padHold")[c.slide]))
        row(5,t("padMode"),toggle(!s.desktop))
    } else with(c.sticks[s.tuning-1]) {
        val left = s.tuning == 1
        row(0,t("stick"),t(if (floating) "floats" else "fixeds"))
        row(1,if (left) "L3 / LS" else "R3 / RS",t(listOf("padClick","padDouble","padLong")[click]))
        row(2,if (left) "LT / L2" else "RT / R2",if (analogue) t("padAnalog") else "Digital")
        row(3,t("padGain"),"$gain%")
        row(4,t("padDead").substringBefore(" /"),"$inner%")
        row(5,t("padDead").substringBefore(" ·") + " · " + t("padDead").substringAfter("/ "),"$outer%")
        row(6,t("padInvert")+" X",toggle(invertX))
        row(7,t("padInvert")+" Y",toggle(invertY))
        row(8,t("padCurve"),listOf("Linear",t("padSlow"),t("padFast"))[curve])
        row(9,t("padRadius"),"$radius%")
    }
    button(627,353,189,t("return"),RESUME,height=36,size=12)
}
