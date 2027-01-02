package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*

internal fun Board.settings() {
    val (title, info) = when (s.page) {
        Page.EDIT -> "editor" to t("editinfo")
        Page.TRANSFER -> "transfer" to t(if (s.network) "layoutFile" else "transferinfo")
        Page.HELP -> "privacy" to t("helpinfo")
        else -> "settings" to if (s.network) s.transport + " · " + s.video.description else (s.transport + " · 192.168.1.42 · " + s.resolution)
    }
    if (s.network && s.page==Page.EDIT) {
        box(0,0,w,89,plain,0,0)
        box(0,326,w,h-326,plain,0,0)
        box(0,89,24,237,plain,0,0)
        box(510,89,w-510,237,plain,0,0)
        if (!s.firstFrame || !s.canRender) box(previewArea,bg,0,0)
    } else box(0, 0, w, h, plain, 0, 0)
    box(24, 19, 40, 40, field)
    symbol("back", 44, 39, ink, .8f)
    hit(Area(20, 15, 48, 48), t("back"), BACK)
    text(77, 19, t(title), 22, 3)
    text(78, 48, info, 11, 1, sub, 550)
    if (s.network) {
        box(643, 25, 173, 30, panel, line, 5)
        val enabled = !s.hostPaused && !s.interrupted && !s.soundError && s.permissions and 2 != 0
        text(653, 33, t(if (enabled) "pcMix" else "noSound"), 11, 1, if (enabled) good else sub, 153)
    } else badge(643, 25)
    rule(24, 71, 792)
    when (s.page) {
        Page.EDIT -> editor()
        Page.TRANSFER -> transfer()
        Page.HELP -> help()
        else -> options()
    }
}

internal fun Board.badge(x: Int, y: Int) {
    box(x, y, 173, 30, if (dark) 0xdd101823.toInt() else panel, line, 5)
    text(x + 10, y + 8, "•  " + t("active") + " · ATLAS-PC", 11, 1, good)
}

private fun Board.options() {
    if (s.network && s.tuning == 8) return diagnosticOptions()
    if (s.network && s.tuning == 6) return hudOptions()
    if (s.network && s.tuning == 5) return sourceOptions()
    if (s.network && s.tuning == 4) return videoOptions()
    if (s.network && s.tuning == 3) return desktopOptions()
    if (s.network && s.tuning >= 0) return tuning()
    text(24, 90, t("video"), 10, 2, link)
    text(428, 90, t("sound"), 10, 2, link)
    fun row(i: Int, label: String, value: String, action: Action?, arrow: Boolean = false) {
        val x = if (i < 4) 24 else 428
        val y = 112 + i % 4 * 49
        val a = Area(x, y, 388, 44)
        box(a, panel, line, 7)
        text(x + 11, y + 7, label, 10, 1, sub)
        text(x + 11, y + 21, value, 12, 1, ink, 290)
        if (action == null) return
        if (arrow) symbol("more", x + 365, y + 22, link, .7f)
        else text(x + 354, y + 16, t("change"), 10, 1, link, 58, true)
        hit(a, "$label · $value", action, if (action==TUNE) (if (i==3) 6 else if (i==2) 5 else 4) else 0)
    }
    if (s.network) {
        row(0, t("quality"), s.video.active + (s.video.warning?.let { " · "+t(it) } ?: when (s.video.reason) {
            3 -> " · " + t("decodeLoad")
            0 -> ""
            else -> " · " + t("reduced")
        }), TUNE)
        row(1, t("deskTitle"), t(if (s.view.absolute) "deskTap" else "deskRel"), DESK, true)
        row(2, t("sourceMenu"), if (s.sources.pending!=0) t("sourcePending") else originLabel(s.sources.current), TUNE)
        row(3, t("visibility"), t(if (s.hud) "visible" else "hidden"), TUNE, true)
        row(4, t("route"), t(if (s.soundError || s.permissions and 2 == 0) "noSound" else "systemRoute"), null)
        row(5, "Volume", "${s.volume}%", VOLUME)
        val skew = s.skewUs
        row(6, "A/V", if (skew == null) "—" else "${skew / 1000} ms", null)
        row(7, t("background"), if (s.background) t("on") + " · " + t("notice") else t("off"), BACKGROUND, true)
        button(24, 326, 191, t("edit"), EDIT, primary, size = 12)
        button(428, 326, 187, t("pad"), TUNE, size = 12)
        button(225, 326, 187, t("fallback") + " · " + t(if (s.fallback) "on" else "off"), AUTO_ROUTE, size = 12)
        button(627, 326, 189, t("return"), RESUME, size = 12)
        button(221, 73, 187, t("diag"), TUNE, field, 36, value=8, size=11)
        button(636, 73, 180, t("disconnect"), CONFIRM, 0, 36, size = 11)
        return
    }
    row(0, t("quality"), if (s.reduced) t("reduced") + " · 720p30" else s.quality, PROFILE)
    row(1, t("rate"), if (s.manual) "Manual · 12 Mb/s" else t("automatic") + " · 16 Mb/s", RATE)
    row(2, "Monitor", "Monitor " + (if (s.second) 2 else 1) + " · 1920 × 1080", MONITOR)
    row(3, t("visibility"), t(if (s.hud) "visible" else "hidden"), HUD, true)
    row(4, t("route"), t(if (s.bluetooth) "bt" else "speaker"), AUDIO)
    row(5, "Volume", if (s.quiet) "40%" else "70%", VOLUME)
    row(6, t("stick"), t(if (s.pad.floating) "floats" else "fixeds"), EDIT, true)
    row(7, t("background"), t(if (s.background) "on" else "off") + " · " + t("notice"), BACKGROUND, true)
    button(24, 326, 191, t("edit"), EDIT, primary, size = 12)
    button(225, 326, 187, t("privacy"), HELP, size = 12)
    button(428, 326, 187, t("reconnect"), RETRY, size = 12)
    button(627, 326, 189, t("return"), RESUME, size = 12)
    button(636, 73, 180, t("disconnect"), CONFIRM, 0, 36, size = 11)
}

private fun Board.editor() {
    val e = s.editor.takeIf { s.network }
    val d = if (e==null) s.draft else Pad(xbox=e.draft.xbox,size=e.part.size,opacity=e.alpha,
        floating=if (e.selected==RIGHT) e.draft.right else e.draft.left)
    if (e==null) layer { it.landscape(24, 89, 486, 237) } else {
        livePreview(e)
        button(420,345,104,t("layoutProfiles"),TOOL,height=40,value=Tool.PROFILES.ordinal,size=11)
        button(534,345,102,t("layoutTools"),TOOL,height=40,value=Tool.TOOLS.ordinal,size=11)
        button(422,19,98,t("layoutUndo"),TOOL,height=32,value=Tool.UNDO.ordinal,size=11)
        button(530,19,98,t("layoutRedo"),TOOL,height=32,value=Tool.REDO.ordinal,size=11)
    }
    box(37, 101, 112, 25, 0xee101823.toInt(), 0, 5)
    text(45, 108, if (d.xbox) "XBOX" else t("previewpad"), 9, 1, 0xff99d6ff.toInt(), 99)
    hit(Area(34, 92, 126, 44), t("pad"), SKIN)
    if (e==null) {
        pad(d, true)
        text(37, 302, t(if (d.positions.isEmpty()) "drag" else "moved"), 10, 1, -1)
    }
    box(528, 89, 288, 237, panel, line, 11)
    text(542, 101, if (e==null) t("adjust") else t("adjust")+" · "+controlLabel(e.selected,d.xbox), 15, 3, ink, 260)
    fun slider(y: Int, value: Int, offset: Int, label: String, action: Action) {
        text(542, y - 15, label, 11, 1, sub)
        text(752, y - 15, "$value%", 11, 1)
        box(542, y, 260, 31, plain)
        val span = (value - offset) * 240 / 100
        box(552, y + 14, 240, 3, line, 0)
        box(552, y + 14, span, 3, link, 0)
        box(547 + span, y + 10, 11, 11, ink, 0)
        hit(Area(542, y, 260, 31), "$label $value%", action)
    }
    slider(149, d.size, 50, t("size"), SIZE)
    val opacity = t("opacity") + if (e==null) "" else " · "+t(if (e.global) "layoutGlobal" else "layoutOne")+" ⇄"
    slider(202, d.opacity, 0, opacity, OPACITY)
    if (e!=null) hit(Area(542,181,260,21),opacity,TOOL,Tool.GLOBAL.ordinal)
    text(542, 247, t("stick"), 11, 1, sub)
    button(542, 268, 125, t("fixed"), FIXED, if (!d.floating) primary else field, 38, size = 12)
    button(677, 268, 125, t("floating"), FLOAT, if (d.floating) primary else field, 38, size = 12)
    button(24, 345, 94, t("cancel"), BACK, height = 40, size = 12)
    button(128, 345, 84, t("reset"), RESET, height = 40, size = 12)
    button(229, 345, 86, t("import"), TRANSFER, height = 40, size = 12)
    button(324, 345, 86, t("export"), TRANSFER, height = 40, size = 12)
    button(646, 345, 170, t("save"), SAVE, primary, 40, size = 12)
}

private fun Board.transfer() {
    for (i in 0..1) {
        val x = 24 + 402 * i
        box(x, 110, 390, 203, panel, line, 12)
        text(x + 18, 129, t(if (i == 0) "importhead" else "exporthead"), 18, 3)
        text(x + 18, 168, t(if (i == 0) "importinfo" else "exportinfo"), 14, 0, sub, 353)
        if (s.network) button(x+18,246,353,t(if (i==0) "import" else "export"),TOOL,primary,value=if (i==0) Tool.OPEN.ordinal else Tool.EXPORT.ordinal)
        else button(x + 18, 246, 353, t(if (i == 0) "preset" else "exportdemo"), if (i == 0) IMPORT else SAVE, primary, size = 12)
    }
    text(24, 349, t(if (s.network) "layoutFile" else "files"), 11, 1, sub)
}

private fun Board.help() {
    box(24, 94, 382, 245, panel, line, 11)
    box(426, 94, 390, 245, panel, line, 11)
    text(42, 112, t("private"), 18, 3)
    text(444, 112, t("offline"), 18, 3)
    text(42, 147, t("localinfo"), 13, 0, sub, 348)
    text(42, 209, t("permission"), 13, 0, sub, 348)
    text(42, 279, t("storage"), 13, 1, ink, 348)
    text(444, 147, t("wifihelp"), 13, 0, sub, 354)
    text(444, 213, t("usbhelp"), 13, 0, sub, 354)
    button(444, 277, 354, t("toSettings"), BACK, primary, 42, size = 12)
}
