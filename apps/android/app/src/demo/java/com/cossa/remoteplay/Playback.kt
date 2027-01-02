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
    val names = List(12) { index ->
        val mime = if (index<6) AVC else HEVC
        val i = index%6
        codecs.firstOrNull { info ->
            !info.isEncoder && mime in info.supportedTypes && runCatching {
                info.getCapabilitiesForType(mime).videoCapabilities
                    .areSizeAndRateSupported(widths[i],heights[i],speeds[i].toDouble())
            }.getOrDefault(false)
        }?.name
    }
    private val available = names.indices.sumOf { if (names[it]!=null) 1 shl it else 0 }
    var masks = available
    var limited = false
    var loss = false
    var trial = -1

    fun reject(index: Int) {
        masks = when {
            index>=6 && masks and 63 != 0 -> masks and 63
            index==1 && masks and 1 != 0 -> masks and 0b100001
            else -> masks and (1 shl index).inv()
        }
        limited = true
    }

    suspend fun publish(session: DemoSession, bytes: ByteArray): Int {
        val q = session.ui.video
        if (trial!=q.trial) {
            trial=q.trial
            masks=available
            limited=false
            loss=false
        }
        check(masks!=0)
        val word=q.word(masks,loss,limited)
        check(WifiNative.step(-17,word,bytes)==1L)
        val supported = (masks or (masks shr 6)) and 63
        withContext(Dispatchers.Main) {
            val s=session.ui
            session.update(s.copy(video=s.video.copy(supported=supported)))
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
    val queued = LinkedHashMap<Long,Long>()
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
                if (queued.isNotEmpty() && index>=0) probe.reject(index) else probe.loss=true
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
                        val codec=MediaCodec.createByCodecName(checkNotNull(probe.names[index]))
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
                    if (queued.size>=32) queued.remove(queued.keys.first())
                    queued[pts]=System.nanoTime()
                    codec.queueInputBuffer(slot,0,count,pts,0)
                }
                val codec=decoder ?: continue
                while (true) {
                    val output=codec.dequeueOutputBuffer(info,0)
                    if (output<0) break
                    val now=System.nanoTime()
                    val wait=session.clock.video(info.presentationTimeUs,now/1000)
                    if (wait==0L) codec.releaseOutputBuffer(output,true)
                    else codec.releaseOutputBuffer(output,now+wait*1000)
                    deadline=SystemClock.elapsedRealtime()+1800
                    presented(current)
                    val start=queued.remove(info.presentationTimeUs) ?: continue
                    session.timing=Timing(((now-start)/1000000).toInt(),(wait/1000).toInt())
                    if (now-start>3_000_000_000L/speeds[index%6]) slow++
                    if (++samples>=30) {
                        check(slow<15)
                        samples=0
                        slow=0
                        probe.loss=false
                    }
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
                                        if (s.sources.epoch==epoch) session.update(s.copy(firstFrame=true,video=s.video.copy(applied=tag)))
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
