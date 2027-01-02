package com.cossa.remoteplay

import android.content.SharedPreferences

/** Single local preference set. Named layout profiles belong to the editor. */
internal fun Ui.saveControls(prefs: SharedPreferences) {
    val c = controls
    val editor = prefs.edit().putBoolean("pad.xbox", pad.xbox)
        .putBoolean("pad.d", c.dCross).putBoolean("pad.face", c.faceCross)
        .putInt("pad.split", c.split).putInt("pad.slide", c.slide)
    c.sticks.forEachIndexed { i, s ->
        val key = "pad.$i."
        editor.putBoolean(key+"floating",s.floating).putBoolean(key+"analogue",s.analogue)
            .putBoolean(key+"x",s.invertX).putBoolean(key+"y",s.invertY)
            .putInt(key+"click",s.click).putInt(key+"gain",s.gain)
            .putInt(key+"inner",s.inner).putInt(key+"outer",s.outer)
            .putInt(key+"curve",s.curve).putInt(key+"radius",s.radius)
    }
    editor.apply()
}

internal fun Ui.restoreControls(prefs: SharedPreferences): Ui {
    val values = prefs.all
    fun flag(key: String, fallback: Boolean = false) = values["pad.$key"] as? Boolean ?: fallback
    fun number(key: String, range: IntProgression, fallback: Int = 0) =
        (values["pad.$key"] as? Int)?.takeIf { it in range } ?: fallback
    val sticks = List(2) { i ->
        Stick(flag("$i.floating"),number("$i.click",0..2),flag("$i.analogue"),
            number("$i.gain",50..200 step 25,100),number("$i.inner",0..40 step 5,10),
            number("$i.outer",0..40 step 5),flag("$i.x"),flag("$i.y"),
            number("$i.curve",0..2),number("$i.radius",75..125 step 25,100))
    }
    return copy(pad = pad.copy(xbox = flag("xbox")), controls = Controls(sticks,
        number("split",20..80 step 5,50),number("slide",0..2),flag("d",true),flag("face")))
}
