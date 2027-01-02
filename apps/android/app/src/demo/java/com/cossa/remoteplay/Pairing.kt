package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*
import com.cossa.remoteplay.Page

internal fun Board.header(home: Boolean) {
    box(24, 13, 34, 34, bg, link)
    symbol("monitor", 41, 30, link, .88f)
    text(70, 14, "RemotePlay-RS", 16, 3)
    cap(71, 35, t("brand"))
    hit(Area(18, 6, 200, 48), t("prefs"), if (home) PREFS else BACK)
    if (home) {
        box(w - 165, 17, 141, 26, panel, line, 5)
        text(w - 153, 25, if (s.network) "Wi-Fi · USB" else "◦   " + t("demo"), 10, 1, link, 122)
        hit(Area(w - 166, 8, 142, 44), t("prefs"), PREFS)
    } else button(w - 116, 8, 96, t("back"), BACK, 0, icon = "back")
    rule(24, 59, w - 48)
}

private fun Board.footer(home: Boolean) {
    val y = h - if (portrait && home) 96 else 51
    rule(24, y, w - 48)
    symbol("shield", 32, y + 25, good, .68f)
    text(47, y + 18, t("local"), 12, 0, sub, 222)
    if (home) {
        val row = h - 47
        button(w - 382, row, 78, if (s.network) listOf("EN","PT","BR")[s.language] else if (s.language == 0) "PT-BR" else "English", LANGUAGE, 0)
        button(w - 304, row, 132, t(if (s.contrast) "normal" else "contrast"), CONTRAST, 0)
        if (!s.network) button(w - 168, row, 144, t(if (wide) "phone" else "tablet"), TABLET, 0, value = if (wide) 0 else 1)
    } else if (!s.network) text(w - if (portrait) 147 else 214, y + 19, t("fake"), 10, 1, sub, 128 + if (portrait) 0 else 53)
}

internal fun Board.home() {
    if (portrait) h = 833
    header(true)
    val big = wide && !portrait
    cap(24, if (big) 82 else 76, t("step"), link)
    text(24, if (big) 141 else 103, t("title"), if (big) 38 else 32, 3, ink, w - 48)
    if (s.network && s.remembered) {
        button(24, if (big) 184 else 138, 266, t("lastPc"), RESUME, 0, 32)
    } else if (s.lastHost) {
        button(24, if (big) 184 else 138, 266, "ATLAS-PC  ·  " + t("connect") + "  →", WIFI, 0, 32)
    } else text(24, if (big) 192 else 145, t("open"), 14, 0, sub, w - 48)
    val cards = when {
        portrait -> List(3) { Area(24, 171 + 178 * it, 362, 166) }
        big -> listOf(Tokens.wifi33, Tokens.usb33, Tokens.preferences33)
        else -> listOf(Tokens.wifi13, Tokens.usb13, Tokens.preferences13)
    }
    for ((i, a) in cards.withIndex()) {
        box(a, panel, if (i == 0) link else line)
        val x = a.x + 14
        val y = a.y
        val span = a.w - 28
        if (s.network && i == 2) {
            cap(x, y + 15, t("prefs"))
            button(x, y + 38, span, t("privacyLocal"), PREFS)
            button(x, y + 89, span, t("found"), HOSTS)
            button(x, y + 134, span, t(if (s.autoSearch) "onAuto" else "offAuto"), TABLET, 0, 30, size = 11)
        } else if (i < 2) {
            val qr = i == 0
            tile(x, y + 14, if (qr) "scan" else "usb", 40)
            cap(x + 51, y + 24, if (qr) "WI-FI" else "USB / ADB", if (qr) link else sub)
            text(x, y + if (big) 68 else 56, t(if (qr) "qr" else "pin"), 22, 3, ink, span)
            text(x, y + if (big) 102 else 84, t(if (qr) "qrd" else "pind"), 13, 0, sub, span)
            button(x, y + a.h - 58, span, t(if (qr) "scanner" else "enter"),
                if (qr) CAMERA else PIN, if (qr) primary else field, icon = "next")
        } else {
            cap(x, y + 15, t("prefs"))
            hit(Area(x, y + 1, span, 36), t("prefs"), PREFS)
            button(x, y + 38, span, t("hosts"), HOSTS, icon = "save")
            button(x, y + 89, span, t("stream"), QUALITY, icon = "quality")
            text(x + 1, y + 141, s.quality, 11, 0, sub)
            if (big) button(x, y + 167, span, t("preview"), WIFI, 0, icon = "next")
        }
    }
    footer(true)
}

private data class Rail(val icon: String, val tag: String, val title: String, val info: String)

internal fun Board.pairing() {
    val p = s.page
    val r = when (p) {
        Page.CAMERA -> Rail("camera", "WI-FI / 01", "camera", if (s.network) "scand" else "camd")
        Page.SCAN -> Rail("scan", "WI-FI / 02", "scan", "scand")
        Page.PIN -> Rail("usb", "USB / ADB", "pinhead", "pininfo")
        Page.HOSTS -> if (s.network) Rail("monitor", "Wi-Fi", "found", "qrd") else Rail("save", t("hosts").uppercase(), "saved", "savedd")
        Page.QUALITY -> Rail("quality", t("profile"), "choose", "choosed")
        Page.CONNECT -> if (s.network) Rail("monitor", s.transport, if (s.paired) "paired" else if (s.usb) "usbWait" else "connectingLive", "local") else Rail("monitor", t("hs"), "connecting", "connectingd")
        Page.ERROR -> if (s.network && s.videoError) Rail("warn", s.transport, "videoUnavailable", "local")
            else if (s.network) Rail("warn", s.transport, "err", if (s.usb) "cableError" else "failedWifi") else Rail("warn", t("errtag"), "err", "errd")
        Page.BUSY -> Rail("warn", t("busytag"), if (s.network) "busy" else "busyhead", "busyd")
        Page.EXPIRED -> Rail("clock", t("latetag"), "late", "lated")
        else -> Rail("wifi", t("retrytag"), "retry", if (s.network) "local" else "retryd")
    }
    val recovery = p in listOf(Page.ERROR, Page.BUSY, Page.EXPIRED, Page.RETRY)
    val tint = if (!recovery) link else if (!dark) Tokens.danger else
        if (p == Page.ERROR) 0xffffadc1.toInt() else 0xffffdb90.toInt()
    if (portrait) h = 675
    if (s.network && p == Page.RETRY && !s.lite) s.authorisedPreview?.let { recoveryBackground(it) }
    header(false)
    val aside = Area(24, 76, 256, 261)
    section(aside, 75, 316) {
        box(aside)
        tile(40, 90, r.icon, 43, tint)
        cap(40, 148, r.tag, tint)
        text(40, 168, t(r.title), 25, 3, ink, 224, leading = 30)
        text(40, 234, t(r.info), 13, 0, sub, 224)
        rule(40, 290, 224)
        text(40, 303, if (s.network) (if (s.usb) "USB  /  ADB" else "WI-FI  /  TCP") else t(if (recovery) "recovery" else "localpair"), 10, 1, sub, 220)
    }
    val main = Area(294, 76, 522, 261)
    section(main, 413) {
        box(main)
        val usbStatus = s.usb && !s.videoError && p in listOf(Page.CONNECT, Page.ERROR, Page.EXPIRED)
        if (s.network && !usbStatus && p != Page.CAMERA && p != Page.PIN) {
            when (p) {
                Page.HOSTS -> {
                    if (s.machines.isEmpty()) text(320, 120, t("none"), 16, 1)
                    s.machines.take(2).forEachIndexed { index, name ->
                        val y = 91 + 83 * index
                        box(308, y, 494, 76, field, link)
                        text(320, y + 13, name.substringBefore(" · "), 16, 2, ink, 310)
                        text(320, y + 41, name.substringAfter(" · "), 12, 1, sub, 310)
                        button(640, y + 14, 150, t("scanner"), CAMERA, primary)
                    }
                    button(309, 267, 220, t("find"), REPEAT)
                }
                Page.SCAN -> {
                    text(607, 129, t("scan"), 19, 3, ink, 190)
                    button(607, 265, 193, t("cancel"), HOME)
                }
                else -> {
                    val title = when (p) {
                        Page.CONNECT -> if (s.paired) "paired" else if (s.usb) "usbWait" else "approval"
                        Page.BUSY -> "busy"
                        Page.EXPIRED -> "late"
                        Page.RETRY -> "retry"
                        else -> if (s.videoError) "videoRecovery" else if (s.usb) "cableError" else "failedWifi"
                    }
                    text(309, 125, t(title), 20, 3, ink, 480)
                    if (s.paired && p == Page.CONNECT) {
                        if (s.permissions and 1 != 0) {
                            if (!s.lab.busy && s.lab.request==0) button(309, 265, 210, t("playLive"), START, primary)
                            text(309,235,t(if(s.lab.busy) "diagRunning" else "diagSuggest")+" · "+s.lab.suggested,12,1,link,480)
                        }
                        val rights = (0..5).filter { s.permissions and (1 shl it) != 0 }
                            .joinToString(" · ") { t("right$it") }
                        if (s.permissions and 2 != 0) text(309, 210, t("pcMix"), 13, 1, sub, 480)
                        text(309, 184, rights.ifEmpty { t(if (s.hostPaused) "hostPause" else "suspended") }, 13, 1, sub, 480)
                    }
                    if (p == Page.RETRY) text(309, 199, "${s.seconds} s", 18, 2, tint)
                    if (p !in listOf(Page.CONNECT, Page.RETRY)) {
                        if (s.usb) {
                            button(309, 265, 210, t("solve0"), PIN, primary)
                            button(544, 265, 257, t("alt0"), CAMERA)
                            return@section
                        }
                        button(309, 265, 210, t("scanner"), CAMERA, primary)
                    }
                    button(544, 265, 257, t(if (s.paired && p == Page.CONNECT) "disconnect" else "cancel"), HOME)
                }
            }
            return@section
        }
        when (p) {
            Page.CAMERA -> {
                box(348, 96, 414, 221, bg, line, 11)
                tile(365, 109, "camera", 38)
                text(413, 114, t("allow"), 21, 3, ink, 332)
                text(365, 167, t("allowd"), 14, 0, sub, 380)
                button(365, 218, 380, t("using"), SCAN, primary)
                button(365, 266, 380, t("deny"), HOME, 0)
            }
            Page.SCAN -> {
                box(309, 91, 282, 231, bg)
                cap(321, 105, t("previewcam"))
                for (x in listOf(392, 506)) for (y in listOf(147, 261)) {
                    box(x, if (y < 200) y else y - 24, 3, 27, link, 0, 0)
                    box(if (x < 450) x else x - 24, y, 27, 3, link, 0, 0)
                }
                for (i in 0..2) box(421 + (i % 2) * 37, 176 + (i / 2) * 37, 21, 21, bg, sub, 0)
                for (i in 0..3) box(459 + (i % 2) * 11, 213 + (i / 2) * 11, 8, 8, bg, sub, 0)
                rule(404, 205, 92, link)
                cap(607, 109, t("example"), link)
                text(607, 129, "ATLAS-PC", 22, 3)
                text(607, 161, "192.168.1.42", 13, 0, sub)
                button(607, 214, 193, t("demoqr"), WIFI, primary, icon = "scan")
                button(607, 265, 193, t("expired"), EXPIRED, 0)
            }
            Page.PIN -> pin()
            Page.HOSTS -> {
                box(308, 91, 494, 87, field, link)
                tile(320, 111, "monitor")
                text(377, 108, "ATLAS-PC", 17, 3)
                text(377, 137, "192.168.1.42  ·  Wi-Fi  ·  " + t("today"), 12, 0, sub, 286)
                button(679, 112, 108, t("connect"), WIFI, primary)
                box(308, 190, 494, 76, bg)
                tile(320, 206, "usb")
                text(377, 207, "ATLAS-PC via USB", 14, 1)
                text(377, 230, t("newpin"), 12, 0, sub, 286)
                button(679, 206, 108, t("enter"), PIN)
                text(309, 290, t("single"), 13, 0, sub, 490)
            }
            Page.QUALITY -> {
                cap(308, 90, t("current"), link)
                text(308, 106, s.quality, 13, 1)
                listOf("Performance", "Balanced", "Quality").forEachIndexed { i, name ->
                    val y = 131 + i * 63
                    val active = s.profile == i
                    box(308, y, 494, 53, field, if (active) link else line)
                    text(320, y + 9, name, 14, 1)
                    text(320, y + 29, listOf("720p60", "1080p60", "1440p60")[i] + " · " +
                        t(listOf("low", "rec", "strong")[i]), 11, 0, sub, 304)
                    button(634, y + 5, 156, t("select") + " " + name, SELECT,
                        if (active) primary else field, 43, i)
                }
            }
            Page.CONNECT -> {
                cap(309, 92, t(if (s.network && s.paired) "paired" else "progress"), link)
                text(309, 110, if (s.network) "Windows  →  Android" else "ATLAS-PC  →  Pixel 8", 21, 3)
                text(309, 145, if (s.usb) "USB / ADB" else "Wi-Fi QR", 13, 0, sub)
                text(546, 145, s.quality, 13, 0, sub)
                box(309, 172, 492, 4, line, 0)
                box(309, 172, if (!s.network) 302 else if (s.paired) 492 else 246, 4, link, 0)
                if (!s.network || (s.paired && s.permissions and 1 != 0)) {
                    button(309, 192, 312, t(if (s.network) "playLive" else "start"), START, primary, icon = "next")
                } else {
                    text(309, 207, t(if (s.hostPaused) "hostPause" else if (s.paired) "suspended" else "usbWait"), 13, 1, sub, 306)
                }
                button(634, 192, 167, t(if (s.network && s.paired) "disconnect" else "cancel"), HOME)
                rule(309, 252, 492)
                if (s.network) {
                    cap(309, 265, t("local"), link)
                    val rights = (0..5).filter { s.permissions and (1 shl it) != 0 }
                        .joinToString(" · ") { t(if (it == 1) "pcMix" else "right$it") }
                    text(309, 288, rights, 12, 1, sub, 484)
                    return@section
                }
                cap(309, 265, t("other"))
                button(309, 285, 170, t("auth"), ERROR, 0)
                button(480, 285, 146, t("busy"), BUSY, 0)
                button(627, 285, 170, t("late"), EXPIRED, 0)
            }
            else -> {
                val i = listOf(Page.ERROR, Page.BUSY, Page.EXPIRED, Page.RETRY).indexOf(p)
                box(309, 91, listOf(140,217,163,207)[i], 26, panel, line, 5)
                text(321, 99, "◦   " + t("badge" + i), 10, 1, tint, listOf(119,196,142,186)[i])
                text(309, 133, t("fix" + i), 21, 3, ink, 489)
                text(309, 167, t("hint" + i), 14, 0, sub, 491)
                if (p == Page.RETRY) text(309, 213, s.seconds.toString() + " s", 15, 2, tint)
                rule(309, 247, 492)
                button(309, 265, 223, t("solve" + i), listOf(PIN, REPEAT, CAMERA, RESUME)[i], primary, icon = "next")
                button(544, 265, 257, t("alt" + i), listOf(CAMERA, HOSTS, PIN, HOME)[i])
            }
        }
    }
    footer(false)
}

private fun Board.pin() {
    cap(308, 92, t("pairpin"), link)
    box(308, 109, 230, 62, bg, link)
    if (s.pin.isEmpty()) text(431, 129, "– – – – – –", 17, 0, sub)
    else text(320, 125, s.pin, 25, 3)
    text(308, 186, if (s.network) t(if (s.operation == PAIR) "usbWait" else "pcMix") else t("sample") + " 624981", 12, 0, sub)
    button(308, 216, 230, t(if (s.pin.length == 6) "via" else "connect"), PAIR, primary, icon = "next")
    val empty = !s.network && s.pin.isEmpty()
    button(308, 267, 230, if (empty) t("usepin") else t("clear") + " PIN", if (empty) SAMPLE else CLEAR, 0)
    for (i in 0..11) {
        val digit = (i + 1) % 11
        val label = when (i) { 9 -> t("clear"); 11 -> t("cancel"); else -> digit.toString() }
        val key = when (i) { 9 -> CLEAR; 11 -> HOME; else -> DIGIT }
        button(558 + i % 3 * 81, 91 + i / 3 * 58, 75, label, key, field, 49, digit)
    }
}

internal fun Board.accessPanel() {
    if (portrait) h = 675
    header(false)
    val rail = Area(24, 76, 256, 261)
    section(rail, 75, 316) {
        box(rail)
        tile(40, 90, "shield", 43)
        text(40, 168, t("privacyLocal"), 21, 3, ink, 224)
        text(40, 234, t("local"), 13, 0, sub, 224)
    }
    val panelArea = Area(294, 76, 522, 261)
    section(panelArea, 413) {
        box(panelArea)
        fun label(key: String, enabled: Boolean) = t(key) + " · " + t(if (enabled) "on" else "off")
        button(309, 90, 490, label("guard", s.guarded), MODE)
        button(309, 149, 490, label("background", s.background), BACKGROUND)
        button(309, 207, 490, t("theme"), THEME)
        if (s.remembered) button(309, 265, 490, t("removePc"), FORGET)
    }
    footer(false)
}
