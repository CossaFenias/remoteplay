package com.cossa.remoteplay

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.media.AudioTrack
import android.media.AudioFormat
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.JSONObject

internal data class Hardware(val masks:Int?=null,val memory:Int?=null,val audio:Boolean?=null,val multi:Boolean?=null) {
    val modes get()=masks?.let { (it or (it shr 6)) and 63 }
}

private fun inspect(context:Context)=Hardware(
    runCatching { Probe().masks }.getOrNull(),
    runCatching { (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).memoryClass }.getOrNull(),
    runCatching { AudioTrack.getMinBufferSize(48000,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT)>0 }.getOrNull(),
    runCatching { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH) }.getOrNull()
)

internal data class Trial(val rtt:Int?,val kbps:Int?,val loss:Int,val worker:Int?) {
    fun recommendation(hw:Hardware,decode:Int?):Int? {
        val modes=hw.modes ?: return null
        if (rtt==null || kbps==null) return null
        val slow=loss>0 || rtt>60 || kbps<8000 || (worker ?: 0)>17 || (decode ?: 0)>17
        val choices=if(slow) listOf(0) else listOf(1,0)
        return choices.firstOrNull { modes and (1 shl it)!=0 }
    }
}

internal fun summarize(samples:List<Long>):Trial {
    require(samples.isNotEmpty())
    val valid=samples.filter { it>0 && it and 65535L != 0L }
    fun median(values:List<Int>)=values.sorted().getOrNull(values.size/2)
    return Trial(median(valid.map { (it and 65535L).toInt()-1 }),
        median(valid.map { (it ushr 16).toInt() and 0xffffff }),
        100*(samples.size-valid.size)/samples.size,
        median(valid.map { (it ushr 40).toInt()-1 }.filter { it>=0 }))
}

internal data class Timing(val decode:Int,val wait:Int)
internal data class Lab(val hw:Hardware=Hardware(),val trial:Trial?=null,val timing:Timing?=null,
    val tap:Int?=null,val busy:Boolean=false,val request:Int=0,val tapFailed:Boolean=false,
    val series:List<Int?> = emptyList()) {
    val estimate get():Int? {
        val t=trial ?: return null
        val d=timing ?: return null
        return (t.worker ?: return null)+((t.rtt ?: return null)+1)/2+d.decode+d.wait
    }
    val suggested get()=trial?.recommendation(hw,timing?.decode)?.let { videoNames[it] } ?: "—"
}

internal fun Ui.diagnosticReport(json:Boolean):String {
    val d=lab
    val trial=d.trial
    // No free-form strings from the session, platform, user or exceptions.
    val fields=linkedMapOf<String,Any?>("version" to "0.1.0-dev","api" to Build.VERSION.SDK_INT,
        "arm64" to Build.SUPPORTED_ABIS.contains("arm64-v8a"),"memory_class_mb" to d.hw.memory,
        "effort" to effort.name,"lite" to lite,"process_cpu_pct" to stats.cpu,
        "pss_kib" to stats.pss,"peak_pss_kib" to stats.peak,"tail_pss_kib" to stats.tail,
        "pss_samples" to stats.count,"render_submissions" to stats.outputs,"skipped_outputs" to stats.skipped,
        "software_decoder" to video.software,"avc_p95_us" to video.avcUs,"hevc_p95_us" to video.hevcUs,
        "decoder_masks" to d.hw.masks,"multitouch" to d.hw.multi,"audio_output" to d.hw.audio,
        "usb" to usb,"preferred_mode" to video.preferred,"applied_tag" to video.applied,
        "audio_error" to soundError,"video_error" to videoError,"debug" to false,
        "capture_fps" to readings.capture,"received_fps" to readings.received,"p95_ms" to readings.ping,
        "probe_count" to d.series.size,"probe_rtt_ms" to trial?.rtt,"probe_kbps" to trial?.kbps,"probe_failure_pct" to trial?.loss,
        "host_ms" to trial?.worker,"decode_ms" to d.timing?.decode,"scheduled_wait_ms" to d.timing?.wait,
        "estimated_ms" to d.estimate,"tap_rtt_ms" to d.tap,"tap_error" to d.tapFailed)
    if (!json) return fields.entries.joinToString("\n") { "${it.key}=${it.value}" }
    return JSONObject().apply { fields.forEach { (key,value) -> put(key,value ?: JSONObject.NULL) } }.toString()
}

internal fun keepReports(context:Context,now:Long,report:String?=null):Int {
    val path=context.noBackupFilesDir.resolve("diagnostics.db")
    return SQLiteDatabase.openOrCreateDatabase(path,null).use { db ->
        db.execSQL("CREATE TABLE IF NOT EXISTS reports(at INTEGER, body TEXT)")
        db.delete("reports","at<=? OR at>?",arrayOf((now-2592000000L).toString(),now.toString()))
        if (report!=null) db.execSQL("INSERT INTO reports VALUES(?,?)",arrayOf<Any>(now,report))
        db.execSQL("DELETE FROM reports WHERE rowid NOT IN (SELECT rowid FROM reports ORDER BY at DESC,rowid DESC LIMIT 100)")
        android.database.DatabaseUtils.queryNumEntries(db,"reports").toInt()
    }
}

@Composable
internal fun DiagnosticEffects(session:DemoSession) {
    val context=LocalContext.current
    val s=session.ui
    val scope=rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
    fun notice(key:String)=Toast.makeText(context,Words.get(key,session.ui.language),Toast.LENGTH_SHORT).show()
    fun write(uri:android.net.Uri?) {
        val data=pending
        pending=null
        if (uri?.scheme=="content" && data!=null) scope.launch {
            val ok=withContext(Dispatchers.IO) { runCatching {
                checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { it.write(data.toByteArray()) }
            }.isSuccess }
            notice(if(ok) "diagSaved" else "diagError")
        }
    }
    val textFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { write(it) }
    val jsonFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { write(it) }
    LaunchedEffect(Unit) {
        val hw=withContext(Dispatchers.IO) { inspect(context) }
        session.update(session.ui.copy(lab=session.ui.lab.copy(hw=hw)))
        while(isActive) {
            withContext(Dispatchers.IO) { runCatching { keepReports(context,System.currentTimeMillis()) } }
            delay(60000)
        }
    }
    val allowed=s.paired && !s.hidden && !s.hostPaused && s.permissions and 1!=0
    LaunchedEffect(allowed,s.usb,s.sources.epoch) {
        session.timing=null
        session.update(session.ui.copy(lab=Lab(hw=session.ui.lab.hw,request=if(allowed) 1 else 0)))
    }
    // Take one follow-up with the actual video path after the preflight.
    LaunchedEffect(allowed,s.firstFrame,s.usb,s.sources.epoch) {
        if (allowed && s.firstFrame) {
            delay(1800)
            val current=session.ui
            if (current.lab.request==0 && current.lab.trial?.worker==null && current.canRender)
                session.update(current.copy(lab=current.lab.copy(request=1)))
        }
    }
    LaunchedEffect(s.lab.request,allowed,s.usb,s.sources.epoch) {
        val request=s.lab.request
        if (request==0 || !allowed) return@LaunchedEffect
        if (request in 3..4) {
            val json=request==4
            pending=s.copy(stats=session.footprint).diagnosticReport(json)
            session.update(session.ui.copy(lab=session.ui.lab.copy(request=0)))
            runCatching { if(json) jsonFile.launch("diagnostics.json") else textFile.launch("diagnostics.txt") }
                .onFailure { pending=null; notice("diagError") }
            return@LaunchedEffect
        }
        val tap=request==2
        session.update(session.ui.copy(lab=session.ui.lab.copy(busy=true)))
        val samples=mutableListOf<Long>()
        repeat(if(tap) 1 else if(request==5) 8 else 3) {
            ensureActive()
            samples+=withContext(Dispatchers.IO) {
                runCatching { WifiNative.step(-20,if(tap) 1 else 0,ByteArray(0)) }.getOrDefault(0L)
            }
            if(!tap) delay(70)
        }
        val result=summarize(samples)
        val current=session.ui
        val lab=current.lab.copy(busy=false,request=0)
        val updated=if(tap) lab.copy(tap=result.rtt,tapFailed=result.rtt==null)
            else lab.copy(trial=result,timing=session.timing.takeIf { current.firstFrame && current.canRender },
                series=samples.map { value -> if(value<=0) null else (value and 65535L).toInt()-1 })
        val snapshot=current.copy(lab=updated,stats=session.footprint)
        session.update(snapshot)
        // Publishing clears request and cancels this effect. Persist in the activity scope.
        scope.launch {
            val saved=withContext(Dispatchers.IO) {
                runCatching { keepReports(context,System.currentTimeMillis(),snapshot.diagnosticReport(true)) }.isSuccess
            }
            if (!saved) notice("diagError")
        }
    }
}
