package com.cossa.remoteplay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/** Own the bridge for one composition lifetime, including failed initialisation. */
@Composable
internal fun BridgeEffect(onOpen: (Bridge) -> Unit, onError: (BridgeError) -> Unit) {
    DisposableEffect(Unit) {
        val bridge = try {
            Bridge.open()
        } catch (failure: BridgeException) {
            onError(failure.error)
            return@DisposableEffect onDispose { }
        }
        try {
            onOpen(bridge)
        } catch (failure: Throwable) {
            bridge.close()
            throw failure
        }
        onDispose { bridge.close() }
    }
}
