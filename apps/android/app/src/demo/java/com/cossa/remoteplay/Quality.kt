package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*

internal val videoNames = listOf("720p30","720p60","1080p30","1080p60","1440p60","480p30")

internal data class Quality(
    val preferred: Int = 1,
    val rate: Int = 0,
    val trial: Int = 0,
    val supported: Int = 0,
    val applied: Int = 0,
    val software:Boolean=false, val avcUs:Int?=null, val hevcUs:Int?=null
) {
    val warning get()=when {
        software -> "softwareWarn"
        applied!=0 && mode==5 -> "auto480"
        reason==3 || (reason==4 && mode==0 && preferred!=0) -> "decodeLoad"
        else -> null
    }
    val mode get() = applied and 7
    val reason get() = applied shr 9
    val active get() = if (applied == 0) "—" else videoNames.getOrNull(mode) ?: "—"
    val description get() = if (applied == 0) "—" else
        active + (if (applied and 8 == 0) " · H.264" else " · HEVC") + " · " + ((applied shr 4) and 31) + " Mb/s"

    fun word(masks: Int, loss: Boolean, limited: Boolean): Int =
        (1 shl 30) or (masks and 4095) or (preferred shl 12) or (rate shl 15) or
            (if (loss) 1 shl 20 else 0) or (if (limited) 1 shl 21 else 0) or (trial shl 22)
}

internal fun Ui.changeVideo(action: Action, value: Int): Ui {
    if (page != Page.SETTINGS || tuning != 4) return this
    if (permissions and 32 == 0 && !(action==PROFILE && value == -1 && video.warning!=null)) return this
    val q = video
    return copy(video=when {
        action == PROFILE && value == -1 -> q.copy(trial=(q.trial+1) and 255)
        action == PROFILE && value in 0..4 && q.supported and (1 shl value) != 0 ->
            q.copy(preferred=value)
        action == RATE && value in 0..30 -> q.copy(rate=value)
        else -> q
    })
}

internal fun Board.videoOptions() {
    val q = s.video
    val edit = s.permissions and 32 != 0
    box(24,76,256,261,panel,line)
    box(294,76,522,261,panel,line)
    cap(308,90,t("current"),link)
    text(308,106,videoNames[q.preferred],13,1)
    listOf("Performance","Balanced","Quality").forEachIndexed { i, name ->
        val y = 131+i*63
        val modes = listOf(listOf(0,1),listOf(2,3),listOf(4))[i]
        box(308,y,494,53,field,if (q.preferred in modes) link else line)
        text(320,y+9,name,14,1)
        text(320,y+29,t(listOf("low","rec","strong")[i]),11,0,sub,242)
        modes.forEach { m ->
            val x = if (m==0 || m==2) 574 else 685
            if (edit && q.supported and (1 shl m) != 0)
                button(x,y+5,105,videoNames[m],PROFILE,if (m==q.preferred) primary else panel,43,m)
            else text(x+52,y+19,videoNames[m],12,1,sub,104,true)
        }
    }
    cap(40,92,t("active"),link)
    text(40,113,q.description,13,1,ink,224)
    text(40,138,t(q.warning ?: when (q.reason) {
        1 -> "localLoad"
        2 -> "linkLoad"
        3 -> "decodeLoad"
        4 -> "modeLimit"
        else -> if (q.applied!=0 && q.mode!=q.preferred) "hostPolicy" else "readyPc"
    }),12,1,sub,224)
    cap(40,178,t("rate"),link)
    if (edit) {
        val rate = q.rate.takeIf { it>0 } ?: 8
        button(40,199,47,"−",RATE,height=42,value=(rate-1).coerceAtLeast(1))
        button(92,199,120,if (q.rate==0) t("automatic") else "$rate Mb/s",RATE,
            if (q.rate==0) primary else field,42,if (q.rate==0) 12 else 0,size=12)
        button(217,199,47,"+",RATE,height=42,value=(rate+1).coerceAtMost(30))
    } else text(40,202,t("hostPolicy"),12,1,sub,224)
    if(edit || q.warning!=null) button(40,273,224,t("testAgain"),PROFILE,value=-1,size=12)
    val mode=t(if(s.lite) "liteMode" else "normalMode")
    val selected=if(s.effort==Effort.AUTO) "Auto · $mode" else mode
    button(24,345,256,selected,TUNE,value=9,size=12)
    val f=s.stats
    text(298,350,"CPU ${f.cpu ?: "—"}% · PSS ${f.pss?.div(1024) ?: "—"} MB",12,1,ink,317)
    text(298,369,"AVC ${q.avcUs ?: "—"} µs · HEVC ${q.hevcUs ?: "—"} µs",11,1,sub,317)
    button(627,345,189,t("return"),RESUME,size=12)
}
