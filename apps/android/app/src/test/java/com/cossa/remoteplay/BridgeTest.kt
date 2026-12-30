package com.cossa.remoteplay

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Test

class BridgeTest {
    @Test
    fun checkNativeContract() = BridgeChecks.run(64)

    @Test
    fun closeAndReadAreSerialized() {
        val pool = Executors.newFixedThreadPool(2)
        try {
            repeat(100) {
                Bridge.open().use { bridge ->
                    val start = CountDownLatch(1)
                    val reader = pool.submit {
                        start.await()
                        try {
                            check(bridge.probe(-5).sequence == -5)
                        } catch (failure: BridgeException) {
                            check(failure.error == BridgeError.CLOSED)
                        }
                    }
                    val closer = pool.submit {
                        start.await()
                        bridge.close()
                    }
                    start.countDown()
                    reader.get(5, TimeUnit.SECONDS)
                    closer.get(5, TimeUnit.SECONDS)
                }
            }
        } finally {
            pool.shutdownNow()
        }
    }
}
