package com.cossa.remoteplay

import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.SystemClock
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.ByteBuffer

private val playback = Mutex()
private const val AVC = "video/avc"

private const val HEVC = "video/hevc"
private val widths = intArrayOf(1280,1280,1920,1920,2560,854)
private val heights = intArrayOf(720,720,1080,1080,1440,480)
private val speeds = intArrayOf(30,60,30,60,60,30)

// Retain only complete Annex B parameter sets, in decoder order.
internal fun headers(data: ByteArray, size: Int, hevc: Boolean): List<ByteBuffer> {
    require(size in 4..data.size)
    val parts = arrayOfNulls<ByteBuffer>(if (hevc) 3 else 2)
    var start = -1
    fun finish(end: Int) {
        if (start !in 0 until end) return
        val header = data[start].toInt()
        val kind = if (hevc) ((header shr 1) and 63)-32 else (header and 31)-7
        if (kind !in parts.indices || parts[kind]!=null) return
        val value = ByteBuffer.allocate(end-start+4)
        value.putInt(1)
        value.put(data,start,end-start)
        value.flip()
        parts[kind] = value
    }
    for (i in 2 until size) {
        if (data[i].toInt()==1 && data[i-1].toInt()==0 && data[i-2].toInt()==0) {
            finish(if (i>=3 && data[i-3].toInt()==0) i-3 else i-2)
            start = i+1
            if (parts.all { it!=null }) break
        }
    }
    finish(size)
    val ordered = parts.map { checkNotNull(it) }
    if (!hevc) return ordered
    val combined = ByteBuffer.allocate(ordered.sumOf { it.remaining() })
    ordered.forEach { combined.put(it) }
    combined.flip()
    return listOf(combined)
}

internal fun parameters(data: ByteArray, size: Int): Pair<ByteBuffer,ByteBuffer> =
    headers(data,size,false).let { it[0] to it[1] }

internal class Probe {
    private val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
    private fun software(info:android.media.MediaCodecInfo):Boolean {
        if (android.os.Build.VERSION.SDK_INT>=29) return info.isSoftwareOnly || !info.isHardwareAccelerated
        val name=info.name.lowercase()
        return name.startsWith("omx.google.") || name.startsWith("c2.android.") ||
            name.startsWith("c2.google.") || name.contains(".sw.") || name.startsWith("omx.ffmpeg.")
    }
    private val options=List(12) { index ->
        val mime=if(index<6) AVC else HEVC
        val i=index%6
        codecs.filter { info ->
            !info.isEncoder && mime in info.supportedTypes && runCatching {
                info.getCapabilitiesForType(mime).videoCapabilities
                    .areSizeAndRateSupported(widths[i],heights[i],speeds[i].toDouble())
            }.getOrDefault(false)
        }
    }
    private val hardware=options.map { list -> list.firstOrNull { !software(it) }?.name }
    private val backup=options.mapIndexed { i,list ->
        if(i%6==5) list.firstOrNull { software(it) }?.name else null
    }
    private val plan=DecoderPlan(hardware,backup)
    val masks get()=plan.mask
    val limited get()=plan.limited
    val contest get()=plan.contest
    fun reject(index:Int)=plan.reject(index)
    fun name(index:Int)=plan.name(index)
    fun soft(index:Int)=plan.soft(index)
    var loss=false

    suspend fun publish(session: DemoSession, bytes: ByteArray): Int {
        val q = session.ui.video
        if(plan.reset(q.trial)) loss=false
        check(masks!=0)
        val word=q.word(masks,loss,limited)
        check(WifiNative.step(-17,word,bytes)==1L)
        val supported = (masks or (masks shr 6)) and 63
        withContext(Dispatchers.Main) {
            val s=session.ui
            session.update(s.copy(video=s.video.copy(supported=supported,avcUs=contest.avc,hevcUs=contest.hevc)))
        }
        return word
    }
}

private suspend fun decode(session: DemoSession, surface: Surface, bytes: ByteArray, probe: Probe,
                           presented: suspend (Int) -> Unit) {
    var word=probe.publish(session,bytes)
    check(WifiNative.step(-4,0,bytes)==1L)
    var decoder: MediaCodec? = null
    var current = -1
    var index = -1
    val info = MediaCodec.BufferInfo()
    val queued = FrameTimes()
    var slow = 0
    var samples = 0
    fun close() {
        val old=decoder ?: return
        decoder=null
        runCatching { old.stop() }
        old.release()
        queued.clear()
        slow=0
        samples=0
    }
    try {
        var deadline = SystemClock.elapsedRealtime()+4500
        while (currentCoroutineContext().isActive && surface.isValid && session.ui.canRender) {
            if (session.ui.video.word(probe.masks,probe.loss,probe.limited)!=word)
                word=probe.publish(session,bytes)
            val packet=WifiNative.step(-5,0,bytes)
            if (!session.ui.canRender) return
            if (packet<0) {
                probe.loss=true
                error("Video attachment lost")
            }
            if (SystemClock.elapsedRealtime()>=deadline) {
                if (queued.pending && index>=0) probe.reject(index) else probe.loss=true
                error("Video timeout")
            }
            try {
                if (packet>0) {
                    session.meter.received(SystemClock.elapsedRealtime())
                    val raw=WifiNative.step(-18,0,bytes).toInt()
                    val tag=if (raw==0) 0x81 else raw
                    val mode=tag and 7
                    require(tag in 1..4095 && mode in widths.indices)
                    val hevc=tag and 8 != 0
                    val count=(packet and 0xfffffL).toInt()
                    if (current<0 || (tag and 511)!=(current and 511)) {
                        close()
                        index=mode+if (hevc) 6 else 0
                        val codec=MediaCodec.createByCodecName(checkNotNull(probe.name(index)))
                        decoder=codec
                        val format=MediaFormat.createVideoFormat(if (hevc) HEVC else AVC,widths[mode],heights[mode])
                        headers(bytes,count,hevc).forEachIndexed { i, buffer ->
                            format.setByteBuffer("csd-$i",buffer)
                        }
                        format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE,bytes.size)
                        codec.configure(format,surface,null,0)
                        codec.start()
                        deadline=SystemClock.elapsedRealtime()+1800
                    }
                    current=tag
                    val codec=checkNotNull(decoder)
                    val slot=codec.dequeueInputBuffer(16000)
                    check(slot>=0)
                    val input=checkNotNull(codec.getInputBuffer(slot))
                    input.clear()
                    input.put(bytes,0,count)
                    val pts=packet ushr 20
                    queued.add(pts,System.nanoTime())
                    codec.queueInputBuffer(slot,0,count,pts,0)
                }
                val codec=decoder ?: continue
                // Drain decoded output only. Compressed reference units always enter MediaCodec.
                val game=session.ui.lowDelay
                var latest=-1
                var pts=Long.MIN_VALUE
                while (true) {
                    val output=codec.dequeueOutputBuffer(info,0)
                    if (output<0) break
                    val next=info.presentationTimeUs
                    if (latest>=0) {
                        val replace=next>=pts
                        codec.releaseOutputBuffer(if(replace) latest else output,false)
                        queued.remove(if(replace) pts else next)
                        session.skipped.incrementAndGet()
                        if (!replace) continue
                    }
                    latest=output
                    pts=next
                    if (!game) break
                }
                if (latest>=0) {
                    val now=System.nanoTime()
                    val sync=session.clock.video(pts,now/1000)
                    val wait=if(game) 0L else sync
                    if (wait==0L) codec.releaseOutputBuffer(latest,true)
                    else codec.releaseOutputBuffer(latest,now+wait*1000)
                    val rendered=session.outputs.incrementAndGet()
                    deadline=SystemClock.elapsedRealtime()+1800
                    presented(current)
                    val start=queued.remove(pts) ?: continue
                    val elapsed=now-start
                    if (session.timing==null || rendered%10==0)
                        session.timing=Timing((elapsed/1000000).toInt(),(wait/1000).toInt())
                    if (elapsed>3_000_000_000L/speeds[index%6]) slow++
                    if (++samples>=30) {
                        check(slow<15)
                        samples=0
                        slow=0
                        probe.loss=false
                    }
                    if (probe.contest.observe(index,elapsed,probe.masks))
                        word=probe.publish(session,bytes)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (index>=0 && surface.isValid && session.ui.canRender) probe.reject(index)
                throw e
            }
        }
    } finally {
        close()
    }
}

@Composable
internal fun VideoSurface(session: DemoSession, fit: Int) {
    var surface by remember { mutableStateOf<Surface?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val frame = VideoFrame(constraints.maxWidth,constraints.maxHeight,fit,session.ui.sources.current)
        val surfaceSize = with(LocalDensity.current) { Modifier.requiredSize(frame.w.toDp(),frame.h.toDp()) }
        AndroidView(modifier = surfaceSize, factory = { context ->
            SurfaceView(context).apply {
                setSecure(true)
                keepScreenOn = true
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) { surface = holder.surface }
                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) = Unit
                    override fun surfaceDestroyed(holder: SurfaceHolder) { surface = null }
                })
            }
        })
    }
    LaunchedEffect(surface) {
        val target = surface ?: return@LaunchedEffect
        val epoch=session.ui.sources.epoch
        withContext(Dispatchers.IO) {
            playback.withLock {
                val bytes = ByteArray(512 * 1024)
                val probe = Probe()
                var failures = 0
                var visible = false
                try {
                    while (isActive && target.isValid && session.ui.sources.epoch==epoch) {
                        try {
                            decode(session, target, bytes, probe) { tag ->
                                failures = 0
                                if (!visible || session.ui.video.applied != tag) {
                                    visible = true
                                    withContext(Dispatchers.Main) {
                                        val s=session.ui
                                        if (s.sources.epoch==epoch) session.update(s.copy(firstFrame=true,video=s.video.copy(applied=tag,
                                            software=probe.soft((tag and 7)+if(tag and 8!=0) 6 else 0))))
                                    }
                                }
                            }
                            break
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) {
                            visible = false
                            failures++
                            withContext(Dispatchers.Main) {
                                val s = session.ui
                                if (s.streaming && s.sources.epoch==epoch) session.update(
                                    if (failures >= 3) s.copy(page = Page.ERROR, paired = false,
                                        permissions = 0, firstFrame = false, videoError = true)
                                    else s.copy(firstFrame = false)
                                )
                            }
                            if (failures >= 3) break
                            // Give the heartbeat time to retire a disconnected USB tunnel.
                            delay(if (session.ui.usb) 900 else 250)
                        }
                    }
                } finally {
                    WifiNative.step(-6, 0, bytes)
                    bytes.fill(0)
                }
            }
        }
    }
}
