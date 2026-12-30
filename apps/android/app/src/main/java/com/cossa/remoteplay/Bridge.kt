package com.cossa.remoteplay

import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Native ABI. Never pass pointers as IDs or retain Java arrays across calls. */
internal object NativeBridge {
    init {
        System.loadLibrary("remoteplay_jni")
    }

    external fun open(): Long
    external fun probe(owner: Long, sequence: Int): Long
    external fun read(owner: Long, token: Long, output: ByteArray): Long
    external fun release(owner: Long, token: Long): Long
    external fun close(owner: Long): Long
}

internal enum class BridgeError { BUSY, CLOSED, STALE_BUFFER, INVALID_SIZE, UNAVAILABLE }

internal class BridgeException(val error: BridgeError, cause: Throwable? = null) :
    IllegalStateException(error.name, cause)

private fun Long.checked(): Long {
    if (this >= 0) return this
    throw BridgeException(
        when (this) {
            -1L -> BridgeError.BUSY
            -2L -> BridgeError.CLOSED
            -3L -> BridgeError.STALE_BUFFER
            -4L -> BridgeError.INVALID_SIZE
            else -> BridgeError.UNAVAILABLE
        }
    )
}

/** Local identity response. The sequence is a signed caller-supplied challenge. */
internal data class ProbeReply(
    val sequence: Int,
    val nativeBits: Int,
    val product: String,
    val version: String,
)

/** One client per process. A probe and its cleanup are atomic relative to close. */
internal class Bridge private constructor(private val owner: Long) : Closeable {
    private var closed = false

    companion object {
        fun open(): Bridge = try {
            Bridge(NativeBridge.open().checked())
        } catch (error: LinkageError) {
            throw BridgeException(BridgeError.UNAVAILABLE, error)
        }
    }

    @Synchronized
    fun probe(sequence: Int): ProbeReply {
        if (closed) throw BridgeException(BridgeError.CLOSED)
        val token = NativeBridge.probe(owner, sequence).checked()
        try {
            val output = ByteArray(128)
            val length = NativeBridge.read(owner, token, output).checked().toInt()
            if (length !in 8..output.size) throw BridgeException(BridgeError.INVALID_SIZE)
            val separator = (6 until length - 1).firstOrNull { output[it] == 0.toByte() }
                ?: throw BridgeException(BridgeError.INVALID_SIZE)
            return ProbeReply(
                ByteBuffer.wrap(output).order(ByteOrder.LITTLE_ENDIAN).int,
                output[4].toInt(),
                output.decodeToString(5, separator),
                output.decodeToString(separator + 1, length),
            )
        } finally {
            NativeBridge.release(owner, token).checked()
        }
    }

    @Synchronized
    override fun close() {
        if (!closed) {
            NativeBridge.close(owner).checked()
            closed = true
        }
    }
}
