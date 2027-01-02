package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*

internal fun Board.desktopOptions() {
    val v=s.view
    text(24,90,t("right3"),10,2,link)
    text(428,90,t("deskTitle"),10,2,link)
    fun row(index: Int,title: String,value: String,action: Desk) {
        val x=if (index<4) 24 else 428
        val y=112+index%4*49
        val a=Area(x,y,388,44)
        box(a,panel,line,7)
        text(x+12,y+6,t(title),11,1,sub,304)
        text(x+12,y+22,value,13,1,ink,304)
        symbol("more",x+363,y+22,link,.7f)
        hit(a,t(title)+" · "+value,DESK,action.ordinal)
    }
    row(0,"mode",if (s.desktop) "Desktop" else "Gamepad",Desk.MODE)
    row(1,"right3",t(if (v.absolute) "deskTap" else "deskRel"),Desk.POINTER)
    row(2,"deskFrame",t(listOf("deskFit","deskStretch","deskFill")[v.fit]),Desk.FIT)
    row(3,"deskShort",t(if (v.shortcut) "on" else "off"),Desk.SHORTCUT)
    row(4,"deskRestore",t(if (v.double) "padDouble" else "deskOnce"),Desk.RESTORE)
    row(5,"deskIdle",t(listOf("off","deskDim","deskHide")[v.idle]),Desk.IDLE)
    row(6,"deskHide",t("deskBack"),Desk.HIDE)
    row(7,"deskLock",t("deskUnlock"),Desk.LOCK)
    if (s.desktop && s.permissions and 8==0) text(24,332,t("deskDenied"),12,1,sub,572)
    button(627,326,189,t("return"),RESUME,size=12)
}

internal fun Board.desktopBar() {
    val v = s.view
    fun tool(x: Int,width: Int,key: String,op: Desk,active: Boolean=false) {
        button(x,16,width,t(key),DESK,if (active) primary else 0xe6101825.toInt(),40,op.ordinal,size=11)
    }
    if (!s.controlling) {
        if (s.permissions and 8==0 && s.firstFrame) {
            box(w/2-247,116,494,40,panel)
            text(w/2,129,t("deskDenied"),12,1,sub,470,true)
        }
        return
    }
    tool(201,168,if (v.absolute) "deskTap" else "deskRel",Desk.POINTER)
    tool(377,110,"deskKey",Desk.KEYBOARD,v.keyboard)
    tool(495,85,"deskType",Desk.TEXT,v.text)
    if (v.text) return
    fun key(x: Int,y: Int,width: Int,height: Int,label: String,code: Int) {
        val rect = Area(x,y,width,height)
        box(rect,0xe6101825.toInt(),line,6)
        text(x+width/2,y+height/2-6,label,12,2,ink,width-5,true)
        deskKeys += DeskKey(rect,code)
    }
    if (!v.keyboard) {
        key(18,h-62,104,44,t("deskLeft"),MOUSE_LEFT)
        key(130,h-62,104,44,t("deskRight"),MOUSE_RIGHT)
        key(w-136,h-62,54,44,"↑",WHEEL_UP)
        key(w-74,h-62,54,44,"↓",WHEEL_DOWN)
        return
    }
    val rows = listOf(
        listOf("Esc" to 27) + (1..12).map { "F$it" to 111+it },
        listOf("`" to 192) + "1234567890".map { it.toString() to it.code } +
            listOf("-" to 189,"=" to 187,"⌫" to 8),
        listOf("Tab" to 9) + "QWERTYUIOP".map { it.toString() to it.code } +
            listOf("[" to 219,"]" to 221,"\\" to 220),
        "ASDFGHJKL".map { it.toString() to it.code } +
            listOf(";" to 186,"'" to 222,"Enter" to 13),
        listOf("Shift" to 16) + "ZXCVBNM".map { it.toString() to it.code } +
            listOf("," to 188,"." to 190,"/" to 191,"↑" to 38,"Del" to 46),
        listOf("Ctrl" to 17,"Alt" to 18,t("deskSpace") to 32,"Ins" to 45,"Home" to 36,"End" to 35,
            "PgUp" to 33,"PgDn" to 34,"←" to 37,"↓" to 40,"→" to 39)
    )
    rows.forEachIndexed { i, keys ->
        val step = (w-28)/keys.size
        keys.forEachIndexed { j, (label,code) -> key(14+j*step,h-259+i*42,step-4,38,label,code) }
    }
}
