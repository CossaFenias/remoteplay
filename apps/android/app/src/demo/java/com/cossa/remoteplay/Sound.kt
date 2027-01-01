package com.cossa.remoteplay

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaFormat
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** Estimate jitter separately from the absolute offset between the two clocks. */
internal class Playout {
    private var last: Long? = null
    private var jitter = 0L
    var target = 20_000L
        private set

    fun observe(pts: Long, arrival: Long) {
        val offset = arrival - pts
        last?.let {
            jitter = (jitter * 7 + abs(offset - it).coerceAtMost(120_000L)) / 8
            target = (20_000 + jitter * 3).coerceAtMost(70_000L)
        }
        last = offset
    }
}

/** Estimate audio position from submitted PCM minus outstanding AudioTrack frames. */
internal class SessionClock {
    @Volatile private var audio: Pair<Long, Long>? = null
    @Volatile var skewUs: Long? = null
        private set

    fun sound(pts: Long, now: Long, queued: Long) {
        audio = (pts - queued * 1000 / 48) to now
    }

    fun clear() {
        audio = null
        skewUs = null
    }

    fun video(pts: Long, now: Long): Long {
        val anchor = audio ?: return 0
        val age = now - anchor.second
        if (age !in 0L..100_000L) {
            skewUs = null
            return 0
        }
        val delta = pts - anchor.first - age
        skewUs = delta
        return delta.coerceIn(0L, 35_000L)
    }
}

private val soundOwner = Mutex()
private const val OPUS = "audio/opus"

private fun format(): MediaFormat {
    val header = ByteBuffer.allocate(19).order(ByteOrder.LITTLE_ENDIAN)
    header.put("OpusHead".toByteArray(Charsets.US_ASCII))
    header.put(1).put(2).putShort(0).putInt(48000).putShort(0).put(0)
    header.flip()
    return MediaFormat.createAudioFormat(OPUS, 48000, 2).apply {
        setByteBuffer("csd-0", header)
        setByteBuffer("csd-1", ByteBuffer.allocate(8))
        setByteBuffer("csd-2", ByteBuffer.allocate(8))
        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 400)
    }
}

private fun track(): AudioTrack {
    val channels = AudioFormat.CHANNEL_OUT_STEREO
    val encoding = AudioFormat.ENCODING_PCM_16BIT
    val minimum = AudioTrack.getMinBufferSize(48000, channels, encoding)
    check(minimum > 0)
    return AudioTrack(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
        AudioFormat.Builder().setSampleRate(48000).setChannelMask(channels)
            .setEncoding(encoding).build(),
        maxOf(minimum, 480 * 4 * 10), AudioTrack.MODE_STREAM, 0
    )
}

private suspend fun decodeAudio(session: DemoSession, codec: MediaCodec, sink: AudioTrack) {
    val bytes = ByteArray(400)
    val info = MediaCodec.BufferInfo()
    val jitter = Playout()
    var submitted = 0L
    var last = 0L
    var gain = -1
    var playing = false
    var start = 0L
    codec.configure(format(), null, null, 0)
    codec.start()
    check(WifiNative.step(-7, 0, bytes) == 1L)
    withContext(Dispatchers.Main) { session.update(session.ui.copy(soundError = false)) }
    while (currentCoroutineContext().isActive && session.ui.canListen) {
        val result = WifiNative.step(-8, 0, bytes)
        val now = System.nanoTime() / 1000
        check(result >= 0)
        if (!session.ui.canListen) break
        if (gain != session.ui.volume) {
            gain = session.ui.volume
            sink.setVolume(gain / 100f)
        }
        if (result > 0) {
            val pts = result ushr 20
            val count = (result and 0xfffffL).toInt()
            check(count in 1..400)
            jitter.observe(pts, now)
            val slot = codec.dequeueInputBuffer(3000)
            if (slot >= 0) {
                val input = checkNotNull(codec.getInputBuffer(slot))
                input.clear()
                input.put(bytes, 0, count)
                codec.queueInputBuffer(slot, 0, count, pts, 0)
            }
        }
        while (true) {
            val slot = codec.dequeueOutputBuffer(info, 1000)
            if (slot == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                check(codec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) == 48000)
                check(codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) == 2)
                continue
            }
            if (slot < 0) break
            try {
                if (info.size == 0) continue
                val pcm = checkNotNull(codec.getOutputBuffer(slot))
                val pending = submitted - (sink.playbackHeadPosition.toLong() and 0xffffffffL)
                if (playing && (pending <= 0 || info.presentationTimeUs - last > 100_000)) {
                    sink.pause()
                    sink.flush()
                    submitted = 0
                    playing = false
                    session.clock.clear()
                }
                // Keep at most 90 ms of decoded stereo. Never block a cancellation on write.
                if (submitted == 0L) start = now
                if (playing && pending * 1000 / 48 > jitter.target + 15_000) continue
                if (playing && pending * 1000 / 48 < jitter.target - 20_000) {
                    sink.pause()
                    playing = false
                    start = now
                    session.clock.clear()
                }
                val written = sink.write(pcm, info.size, AudioTrack.WRITE_NON_BLOCKING)
                check(written == info.size)
                submitted += written / 4
                last = info.presentationTimeUs + written * 1000L / 192
            } finally {
                codec.releaseOutputBuffer(slot, false)
            }
        }
        val queued = submitted - (sink.playbackHeadPosition.toLong() and 0xffffffffL)
        if (!session.ui.canListen) break
        if (!playing && queued > 0 && (queued * 1000 / 48 >= jitter.target || now - start > 70_000)) {
            sink.play()
            playing = true
        }
        if (playing && queued > 0) session.clock.sound(last, now, queued)
    }
}

internal suspend fun playAudio(session: DemoSession) = withContext(Dispatchers.IO) {
    soundOwner.withLock {
        while (isActive && session.ui.canListen) {
            try {
                val sink = track()
                try {
                    check(sink.state == AudioTrack.STATE_INITIALIZED)
                    val codec = MediaCodec.createDecoderByType(OPUS)
                    try {
                        decodeAudio(session, codec, sink)
                    } finally {
                        codec.release()
                    }
                } finally {
                    runCatching { sink.pause(); sink.flush() }
                    sink.release()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                withContext(Dispatchers.Main) { session.update(session.ui.copy(soundError = true)) }
            } finally {
                session.clock.clear()
                WifiNative.step(-9, 0, ByteArray(0))
            }
            delay(1000)
        }
    }
}
