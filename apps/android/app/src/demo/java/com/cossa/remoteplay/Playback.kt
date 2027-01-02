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

// Extract complete Annex B SPS/PPS before configuring the API 21 decoder.
internal fun parameters(data: ByteArray, size: Int): Pair<ByteBuffer, ByteBuffer> {
    require(size in 4..data.size)
    var start = -1
    var sps: ByteBuffer? = null
    var pps: ByteBuffer? = null
    fun finish(end: Int) {
        if (start !in 0 until end) return
        val kind = data[start].toInt() and 31
        if (kind != 7 && kind != 8) return
        val value = ByteBuffer.allocate(end - start + 4)
        value.putInt(1)
        value.put(data, start, end - start)
        value.flip()
        if (kind == 7) sps = value else pps = value
    }
    for (i in 2 until size) {
        if (data[i].toInt() == 1 && data[i-1].toInt() == 0 && data[i-2].toInt() == 0) {
            finish(if (i >= 3 && data[i-3].toInt() == 0) i-3 else i-2)
            start = i+1
            if (sps != null && pps != null) break
        }
    }
    finish(if (sps == null || pps == null) size else 0)
    return Pair(checkNotNull(sps), checkNotNull(pps))
}

private suspend fun decode(session: DemoSession, surface: Surface, bytes: ByteArray, presented: suspend () -> Unit) {
    val decoder = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.first { info ->
        !info.isEncoder && info.supportedTypes.contains(AVC) && runCatching {
            info.getCapabilitiesForType(AVC).videoCapabilities.areSizeAndRateSupported(1280, 720, 60.0)
        }.getOrDefault(false)
    }
    val codec = MediaCodec.createByCodecName(decoder.name)
    var started = false
    val info = MediaCodec.BufferInfo()
    try {
        check(WifiNative.step(-4, 0, bytes) == 1L)
        var deadline = SystemClock.elapsedRealtime() + 4500
        while (currentCoroutineContext().isActive && surface.isValid && session.ui.canRender) {
            val packet = WifiNative.step(-5, 0, bytes)
            if (!session.ui.canRender) return
            check(packet >= 0 && SystemClock.elapsedRealtime() < deadline)
            if (packet > 0) {
                val count = (packet and 0xfffffL).toInt()
                if (!started) {
                    val (sps, pps) = parameters(bytes, count)
                    val format = MediaFormat.createVideoFormat(AVC, 1280, 720)
                    format.setByteBuffer("csd-0", sps)
                    format.setByteBuffer("csd-1", pps)
                    format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, bytes.size)
                    codec.configure(format, surface, null, 0)
                    codec.start()
                    started = true
                }
                val index = codec.dequeueInputBuffer(8000)
                check(index >= 0)
                val input = checkNotNull(codec.getInputBuffer(index))
                input.clear()
                input.put(bytes, 0, count)
                codec.queueInputBuffer(index, 0, count, packet ushr 20, 0)
            }
            if (started) {
                while (true) {
                    val output = codec.dequeueOutputBuffer(info, 0)
                    if (output < 0) break
                    val wait = session.clock.video(info.presentationTimeUs, System.nanoTime() / 1000)
                    if (wait == 0L) codec.releaseOutputBuffer(output, true)
                    else codec.releaseOutputBuffer(output, System.nanoTime() + wait * 1000)
                    deadline = SystemClock.elapsedRealtime() + 1200
                    presented()
                }
            }
        }
    } finally {
        if (started) runCatching { codec.stop() }
        codec.release()
    }
}

@Composable
internal fun VideoSurface(session: DemoSession, fit: Int) {
    var surface by remember { mutableStateOf<Surface?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val frame = VideoFrame(constraints.maxWidth,constraints.maxHeight,fit)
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
        withContext(Dispatchers.IO) {
            playback.withLock {
                val bytes = ByteArray(512 * 1024)
                var failures = 0
                var visible = false
                try {
                    while (isActive && target.isValid) {
                        try {
                            decode(session, target, bytes) {
                                failures = 0
                                if (!visible) {
                                    visible = true
                                    withContext(Dispatchers.Main) {
                                        session.update(session.ui.copy(firstFrame = true))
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
                                if (s.streaming) session.update(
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
