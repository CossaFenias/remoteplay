package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*

internal fun Board.diagnosticOptions() {
    val d=s.lab
    val trial=d.trial
    val hw=d.hw
    val timing=d.timing
    fun sample(n:Int?)=n?.toString() ?: "—"
    fun flag(b:Boolean?)=when(b) { null -> "—"; true -> "✓"; false -> "×" }
    val cause=when {
        d.busy -> "diagRunning"
        trial==null -> "diagUnknown"
        trial.loss>0 || (trial.rtt ?: 0)>60 || (trial.kbps ?: 0)<8000 || s.video.reason==2 -> "diagLink"
        (trial.worker ?: 0)>17 || s.video.reason==1 -> "diagHost"
        (timing?.decode ?: 0)>17 || s.video.reason==3 || hw.modes==0 -> "diagPhone"
        s.soundError || hw.audio==false -> "diagAudio"
        timing==null || trial.worker==null -> "diagUnknown"
        else -> "diagReady"
    }
    text(24,88,t("diag"),12,2,link,360)
    text(428,88,t("diagSuggest")+" · "+d.suggested,12,2,link,388)
    val rows=listOf(
        "diagLinkTitle" to "${sample(trial?.rtt)} ms · ${sample(trial?.kbps)} kb/s · ${sample(trial?.loss)}%",
        "diagVideo" to "${sample(s.readings.capture)} / ${sample(s.readings.received)} fps · ${sample(trial?.worker)} ms",
        "diagDecode" to "${sample(timing?.decode)} + ${sample(timing?.wait)} ms · ${s.video.active}",
        "diagEstimate" to "${sample(d.estimate)} ms",
        "diagHardware" to "AVC ${flag(hw.masks?.let { it and 63!=0 })} · HEVC ${flag(hw.masks?.let { it shr 6!=0 })} · ${sample(hw.memory)} MB",
        "diagDevices" to "${flag(hw.audio)} · ${s.skewUs?.div(1000) ?: "—"} ms · ${flag(hw.multi)}",
        "diagTap" to if(d.tapFailed) t("diagError") else "${sample(d.tap)} ms · "+t("diagSignal"),
        "diagCause" to t(cause)
    )
    rows.forEachIndexed { i,(key,value) ->
        val a=Area(if(i<4) 24 else 428,112+i%4*49,388,44)
        box(a,panel,line,7)
        text(a.x+11,a.y+7,t(key),10,1,sub,366)
        text(a.x+11,a.y+21,value,12,1,if(i==6) link else ink,if(i==0) 280 else 366)
        if (i==0) {
            // Only the separate diagnostics panel plots the last bounded probe series.
            val peak=d.series.filterNotNull().maxOrNull()?.coerceAtLeast(1) ?: 1
            d.series.takeLast(8).forEachIndexed { index,ms ->
                val height=if(ms==null) 21 else (ms*21/peak).coerceAtLeast(2)
                box(a.x+304+index*9,a.y+34-height,6,height,if(ms==null) Tokens.danger else link,0,1)
            }
        }
        if(i==6 && !d.busy) hit(a,t(key),DIAG,2)
    }
    if(!d.busy) {
        button(24,326,191,t("diagFull"),DIAG,primary,value=5,size=12)
        button(225,326,187,t("export")+" TXT",DIAG,value=3,size=12)
        button(428,326,187,t("export")+" JSON",DIAG,value=4,size=12)
    }
    button(627,326,189,t("return"),RESUME,size=12)
}
