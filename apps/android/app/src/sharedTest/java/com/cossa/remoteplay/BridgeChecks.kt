package com.cossa.remoteplay

/** The same contract runs on the hosted JVM and on the installed ARM APK. */
internal object BridgeChecks {
    fun run(bits: Int) {
        val expected = ProbeReply(0, bits, "RemotePlay-RS", "0.1.0-dev")
        repeat(1_000) { index ->
            val bridge = Bridge.open()
            bridge.use {
                check(it.probe(index) == expected.copy(sequence = index))
                check(it.probe(Int.MIN_VALUE) == expected.copy(sequence = Int.MIN_VALUE))
                check(it.probe(Int.MAX_VALUE) == expected.copy(sequence = Int.MAX_VALUE))
                expect(BridgeError.BUSY) { Bridge.open().close() }
            }
            bridge.close()
            expect(BridgeError.CLOSED) { bridge.probe(0) }
        }

        val owner = NativeBridge.open()
        check(owner > 0)
        try {
            val token = NativeBridge.probe(owner, -1)
            check(token > 0)
            check(NativeBridge.probe(owner, 2) == -1L)
            check(NativeBridge.read(owner, token, ByteArray(2)) == -4L)
            check(NativeBridge.release(owner, token) == 0L)
            check(NativeBridge.release(owner, token) == 0L)
            check(NativeBridge.read(owner, token, ByteArray(128)) == -3L)
            check(NativeBridge.probe(owner, 42) > 0) // Close must reclaim this buffer.
        } finally {
            NativeBridge.close(owner)
        }
        Bridge.open().use {
            check(NativeBridge.close(owner) == 0L)
            check(NativeBridge.probe(owner, 1) == -2L)
            check(it.probe(0) == expected)
        }
    }

    private fun expect(error: BridgeError, call: () -> Unit) {
        try {
            call()
            error("Expected $error")
        } catch (failure: BridgeException) {
            check(failure.error == error)
        }
    }
}
