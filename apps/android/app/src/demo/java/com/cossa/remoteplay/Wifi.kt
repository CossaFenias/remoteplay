@file:Suppress("DEPRECATION")

package com.cossa.remoteplay

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.os.SystemClock
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import java.net.*

internal object WifiNative {
    init { System.loadLibrary("remoteplay_jni") }
    external fun step(w: Int, h: Int, y: ByteArray): Long
}

private fun discover(language: Int): List<String> {
    val found = linkedMapOf<String, String>()
    DatagramSocket().use { socket ->
        socket.broadcast = true
        socket.soTimeout = 200
        val targets = mutableSetOf("255.255.255.255")
        NetworkInterface.getNetworkInterfaces()?.asSequence()?.forEach { iface ->
            iface.interfaceAddresses.forEach { it.broadcast?.hostAddress?.let(targets::add) }
        }
        val start = SystemClock.elapsedRealtime()
        for (address in targets) runCatching {
            socket.send(DatagramPacket("RP1?".toByteArray(), 4, InetAddress.getByName(address), 47998))
        }
        while (SystemClock.elapsedRealtime() - start < 1200 && found.size < 8) {
            val packet = DatagramPacket(ByteArray(96), 96)
            try { socket.receive(packet) } catch (_: SocketTimeoutException) { continue }
            val ip = packet.address.hostAddress ?: continue
            val fields = String(packet.data, 0, packet.length, Charsets.US_ASCII).split("/")
            if (packet.port != 47998 || fields.size != 4 || fields[0] != "RP1" || fields[1] != ip ||
                !fields[3].matches(Regex("[A-Za-z0-9-]{1,24}"))) continue
            val status = Words.get(if (fields[2] == "1") "busy" else "readyPc", language)
            val ms = SystemClock.elapsedRealtime() - start
            if (ip !in found) found[ip] = "${fields[3]} · $ip · $status · $ms ms"
        }
    }
    return found.values.toList()
}

@Composable
internal fun WifiEffects(session: DemoSession) {
    val s = session.ui
    val context = LocalContext.current
    val tickets = remember(context) { TicketStore(context) }
    TrustEffects(session, tickets)
    val keyguard = context.getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
    val power = context.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
    LaunchedEffect(s.search, s.autoSearch, s.language) {
        if (s.autoSearch || (s.page == Page.HOSTS && s.search > 0)) {
            val result = withContext(Dispatchers.IO) { runCatching { discover(s.language) }.getOrDefault(emptyList()) }
            session.update(session.ui.copy(machines = result))
        }
    }
    val polling = s.streaming || s.page == Page.CONNECT || s.page == Page.RETRY
    LaunchedEffect(polling) {
        if (!polling) return@LaunchedEffect
        var stored = false
        var lost = 0L
        val empty = ByteArray(0)
        try {
            while (isActive) {
                if (lost != 0L && SystemClock.elapsedRealtime() - lost >= 30_000L) {
                    session.update(session.ui.copy(page = Page.ERROR, paired = false, authorisedPreview = null))
                    break
                }
                val locked = keyguard.isKeyguardLocked || !power.isInteractive || session.ui.hidden || session.ui.interrupted
                val flags = if (!locked) 0 else if (session.ui.background && !session.ui.interrupted) 3 else 1
                val packet = withContext(Dispatchers.IO) { WifiNative.step(0, flags, empty).toInt() }
                val result = if (packet < 0) packet else packet and 255
                val paused = result == 2 && packet and 16384 != 0
                val mask = if (result == 2) (packet shr 8) and 63 else 0
                if (result == 2 && packet and 65536 != 0 && !stored) {
                    stored = withContext(Dispatchers.IO) { runCatching { tickets.remember() }.isSuccess }
                    if (!stored) {
                        session.update(session.ui.copy(page = Page.ERROR, permissions = 0, authorisedPreview = null))
                        break
                    }
                }
                val now = SystemClock.elapsedRealtime()
                if (result < 0 && lost == 0L) lost = now
                if (result >= 0 && now - lost < 30_000L) lost = 0
                val seconds = if (lost == 0L) 30 else 30 - ((now - lost) / 1000).toInt()
                val page = if (seconds <= 0) Page.ERROR else when (result) {
                    2 -> if (session.ui.streaming && (paused || locked || mask and 1 != 0)) session.ui.page else Page.CONNECT
                    1 -> Page.CONNECT
                    3 -> Page.BUSY
                    4 -> Page.EXPIRED
                    else -> if (result < 0 && seconds > 0) Page.RETRY else Page.ERROR
                }
                val preview = if (!locked && (mask and 1 != 0 || (page == Page.RETRY && session.ui.permissions and 1 != 0))) session.ui.authorisedPreview else null
                session.update(session.ui.copy(page = page, paired = result == 2, seconds = seconds,
                    hostPaused = paused, firstFrame = session.ui.firstFrame && !paused && !locked && mask and 1 != 0,
                    skewUs = if (!paused && !locked && mask and 3 == 3) session.clock.skewUs else null,
                    remembered = tickets.saved, permissions = mask, authorisedPreview = preview))
                if (!session.ui.streaming && page != Page.CONNECT && page != Page.RETRY) break
                delay(900)
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { WifiNative.step(-1, 0, empty) }
        }
    }
}

@Composable
internal fun Scanner(session: DemoSession, factor: Float, portrait: Boolean) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(ContextCompat.checkSelfPermission(context,
        Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    fun fail() { session.update(session.ui.copy(page = Page.ERROR)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) allowed = true else if (session.ui.page == Page.SCAN) fail()
    }
    LaunchedEffect(Unit) { if (!allowed) launcher.launch(Manifest.permission.CAMERA) }
    if (!allowed) return
    val scope = rememberCoroutineScope()
    val preview = remember { TextureView(context) }
    DisposableEffect(preview) {
        var camera: Camera? = null
        var busy = false
        fun release() {
            camera?.setPreviewCallback(null)
            camera?.release()
            camera = null
        }
        fun open(texture: SurfaceTexture) {
            try {
                val c = Camera.open()
                camera = c
                val p = c.parameters
                val size = p.supportedPreviewSizes.filter { it.width <= 1280 && it.height <= 960 }
                    .maxByOrNull { it.width * it.height } ?: error("preview")
                p.setPreviewSize(size.width, size.height)
                p.previewFormat = android.graphics.ImageFormat.NV21
                if (Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE in p.supportedFocusModes)
                    p.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
                c.parameters = p
                c.setDisplayOrientation(if (portrait) 90 else 0)
                c.setPreviewTexture(texture)
                c.setPreviewCallback { data, _ ->
                    if (!busy && data != null) {
                        busy = true
                        val y = data.copyOf(size.width * size.height)
                        scope.launch {
                            val result = withContext(Dispatchers.Default) { WifiNative.step(size.width, size.height, y) }
                            if (result == 1L && session.ui.page == Page.SCAN)
                                session.update(session.ui.copy(page = Page.CONNECT))
                            delay(150)
                            busy = false
                        }
                    }
                }
                c.startPreview()
            } catch (_: Exception) { release(); fail() }
        }
        preview.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(t: SurfaceTexture, w: Int, h: Int) = open(t)
            override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, w: Int, h: Int) = Unit
            override fun onSurfaceTextureUpdated(t: SurfaceTexture) = Unit
            override fun onSurfaceTextureDestroyed(t: SurfaceTexture): Boolean { release(); return true }
        }
        if (preview.isAvailable) preview.surfaceTexture?.let { open(it) }
        onDispose { preview.surfaceTextureListener = null; release() }
    }
    val scale = if (portrait) 378f / 522 else 1f
    AndroidView(factory = { preview }, modifier = Modifier
        .offset(((if (portrait) 27f else 309f) * factor).dp, ((if (portrait) 424f else 91f) * factor).dp)
        .size((282 * scale * factor).dp, (231 * scale * factor).dp))
}
