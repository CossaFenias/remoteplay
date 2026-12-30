package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*

internal fun Board.extras() {
    val first = s.page == Page.GUIDE
    val summary = s.page == Page.SUMMARY
    val data = s.page == Page.DATA
    if (portrait) h = 646
    header(false)
    val x = if (portrait) 16 else 128
    val span = w - 2 * x
    box(x, 76, span, h - 92, panel, line, 12)
    val left = x + 20
    val title = when {
        first -> t("guide") + "    " + (s.guide + 1) + " / 6"
        summary -> t("summary")
        data -> t("data")
        else -> t("prefs")
    }
    text(left, 93, title, 20, 3, ink, span - 40)
    rule(left, 128, span - 40)
    val bottom = h - 80
    fun row(i: Int, name: String, value: String, action: Action) {
        val col = if (portrait) 0 else i % 2
        val width = if (portrait) span - 40 else (span - 52) / 2
        val row = if (portrait) i else i / 2
        button(left + col * (width + 12), 142 + row * 55, width, name + "  ·  " + value, action)
    }
    fun enabled(value: Boolean) = t(if (value) "on" else "off")
    when {
        first -> {
            text(left, 157, t("guide" + s.guide), 21, 3, ink, span - 40)
            text(left, 202, t("body" + s.guide), 15, 0, sub, span - 40, leading = 24)
            for (i in 0..5) box(left + 24 * i, 287, 18, 4, if (i == s.guide) link else line, 0)
            button(left, bottom, 134, t("skip"), HOME)
            button(w - left - 164, bottom, 164, t(if (s.guide == 5) "done" else "next"), NEXT, primary)
        }
        summary -> {
            text(left, 151, "ATLAS-PC   ·   " + s.transport + "   ·   " + t("latency") + " 12 ms", 16, 2, ink, span - 40)
            text(left, 190, s.quality + "   ·   Monitor " + (if (s.second) "2" else "1"), 15, 1, sub, span - 40)
            text(left, 224, t(if (s.bluetooth) "bt" else "speaker") + "   ·   " +
                (if (s.pad.xbox) "Xbox" else "PlayStation") + "   ·   " +
                (if (s.desktop) "Desktop" else "Gamepad"), 14, 1, sub, span - 40)
            button(left, bottom, 130, t("skip"), SKIP)
            button(w - left - 183, bottom, 183, t("begin"), RESUME, primary)
        }
        data -> {
            row(0, t("forget"), if (s.lastHost) "ATLAS-PC" else t("empty"), FORGET)
            row(1, t("history"), if (s.history) "ATLAS-PC" else t("empty"), HISTORY)
            button(left, bottom, 155, t("back"), BACK)
        }
        else -> {
            row(0, t("lang"), listOf("English", "PT-PT", "PT-BR")[s.language], CYCLE)
            row(1, t("theme"), t(if (s.light) "light" else "dark"), THEME)
            row(2, t("gesture"), enabled(s.gesture), GESTURE)
            row(3, t("summary"), enabled(s.summary), SUMMARY)
            row(4, t("mode"), if (s.desktop) "Desktop" else "Gamepad", MODE)
            row(5, t("contrast"), enabled(s.contrast), CONTRAST)
            button(left, bottom, 148, t("guide"), GUIDE)
            button(w - left - 182, bottom, 182, t("data"), DATA)
        }
    }
}
