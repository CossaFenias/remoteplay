package com.cossa.remoteplay

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

internal enum class Effort { AUTO, NORMAL, LITE }

internal data class Footprint(
    val pss:Int?=null, val peak:Int?=null, val tail:Int?=null,
    val cpu:Int?=null, val count:Int=0, val outputs:Int=0, val skipped:Int=0
)

// A rolling minute is a measurement, not an assertion that memory has stabilized.
internal class Sampler {
    private val recent=IntArray(12)
    private var peak=0
    private var count=0
    private var pressure=0
    private var calm=0
    var automatic=false
        private set

    fun sample(pss:Int,cpu:Int?,lowRam:Boolean,lowMemory:Boolean,decoderBusy:Boolean):Footprint {
        val busy=decoderBusy || (cpu ?: 0)>=85
        pressure=if(busy) pressure+1 else 0
        calm=if(!lowMemory && !busy && cpu!=null && cpu<60) calm+1 else 0
        if(lowRam || lowMemory || pressure>=3) automatic=true
        else if(calm>=6) automatic=false
        if(pss>0) {
            recent[count%recent.size]=pss
            peak=maxOf(peak,pss)
            count++
        }
        return Footprint(pss.takeIf { it>0 },peak.takeIf { it>0 },
            if(count>=recent.size) recent.sortedArray()[recent.size/2] else null,cpu,count)
    }
}

internal val Ui.lite get()=network && (effort==Effort.LITE || (effort==Effort.AUTO && automaticLite))
internal val Ui.metricDelay get()=hudStyle.refresh.coerceIn(if(lite) 2000 else 250,5000)
internal val Ui.lowDelay get()=network && !desktop

@Composable
internal fun ResourceEffects(session:DemoSession) {
    val context=LocalContext.current
    val state=session.ui
    LaunchedEffect(state.streaming,state.effort) {
        val am=context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val meter=Sampler()
        var time=SystemClock.elapsedRealtime()
        var used=Process.getElapsedCpuTime()
        val initialOutputs=session.outputs.get()
        val initialSkipped=session.skipped.get()
        while(isActive) {
            val now=SystemClock.elapsedRealtime()
            val elapsed=now-time
            val total=Process.getElapsedCpuTime()
            val cpu=if(elapsed<1000) null else ((total-used)*100/elapsed).toInt().coerceAtLeast(0)
            used=total
            time=now
            val busy=session.ui.video.reason==3
            val stats=withContext(Dispatchers.IO) {
                val info=ActivityManager.MemoryInfo()
                am.getMemoryInfo(info)
                meter.sample(runCatching { Debug.getPss().toInt() }.getOrDefault(0),
                    cpu,am.isLowRamDevice,info.lowMemory,busy)
            }.copy(outputs=session.outputs.get()-initialOutputs,skipped=session.skipped.get()-initialSkipped)
            val u=session.ui
            session.footprint=stats
            if (u.automaticLite!=meter.automatic || u.page==Page.SETTINGS || u.stats.count==0) {
                session.update(u.copy(automaticLite=meter.automatic,stats=stats,
                    authorisedPreview=if(meter.automatic || u.lite) null else u.authorisedPreview))
            }
            delay(5000)
        }
    }
}
