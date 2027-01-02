package com.cossa.remoteplay

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.*
import kotlin.math.min
import kotlin.math.roundToInt

/** Entry point of the isolated, offline demonstration. */
class DemoActivity : ComponentActivity() {
    internal lateinit var session: DemoSession
    private val audioScope = MainScope()
    private var lastTouch = 0L
    private var touching = false

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        lastTouch=android.os.SystemClock.uptimeMillis()
        touching=event.actionMasked!=android.view.MotionEvent.ACTION_UP &&
            event.actionMasked!=android.view.MotionEvent.ACTION_CANCEL
        if (::session.isInitialized && session.ui.view.dim) {
            session.update(session.ui.copy(view=session.ui.view.copy(dim=false)))
        }
        return super.dispatchTouchEvent(event)
    }
    private val preferences by lazy { getSharedPreferences("visual", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val seen = preferences.getBoolean("seen", false)
        session = DemoSession(Ui(page = if (seen) Page.HOME else Page.GUIDE, seen = seen,
            language = preferences.getInt("language", 0).coerceIn(0, 2),
            contrast = preferences.getBoolean("contrast", false), light = preferences.getBoolean("light", false),
            summary = preferences.getBoolean("summary", false), gesture = preferences.getBoolean("gesture", false),
            desktop = preferences.getBoolean("desktop", false), lastHost = preferences.getBoolean("last", false),
            history = preferences.getBoolean("history", false), profile = preferences.getInt("profile", 1).coerceIn(0, 2)))
        if (packageName.endsWith(".wifi")) session.update(session.ui.copy(
            view=ViewOptions(absolute=preferences.getBoolean("absolute",false),
                shortcut=preferences.getBoolean("modeShortcut",true),
                double=preferences.getBoolean("restoreDouble",false),
                idle=preferences.getInt("idle",0).coerceIn(0,2),
                fit=preferences.getInt("fit",0).coerceIn(0,2)),
            network = true, page = Page.HOME,
            video = Quality(preferences.getInt("preferred",1).coerceIn(0,4),preferences.getInt("videoRate",0).coerceIn(0,30)),
            fallback = preferences.getBoolean("fallback", true), autoSearch = preferences.getBoolean("auto", true),
            profile = 0, lastHost = false, remembered = TicketStore(this).saved,
            guarded = TicketStore(this).guarded, background = preferences.getBoolean("audio", false)).restoreControls(preferences).restoreHud(preferences))
        if (session.ui.network) audioScope.launch { monitorAudio() }
        val fonts = Fonts(assets)
        setContent {
            val state = session.ui
            BackHandler(enabled = state.page != Page.HOME) { session.act(Action.BACK) }
            LaunchedEffect(state.streaming, state.page == Page.VIDEO) {
                val target = if (state.streaming) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                if (requestedOrientation != target) requestedOrientation = target
                val controls = WindowCompat.getInsetsController(window, window.decorView)
                controls.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (state.page == Page.VIDEO) controls.hide(WindowInsetsCompat.Type.systemBars())
                else controls.show(WindowInsetsCompat.Type.systemBars())
            }
            if (state.network) {
                WifiEffects(session)
                HudEffects(session)
                ResourceEffects(session)
                DiagnosticEffects(session)
                LayoutEffects(session)
                LaunchedEffect(state.page,state.tuning,state.view.idle,state.view.hidden,state.view.text,state.cablePrompt) {
                    if (state.page!=Page.VIDEO || state.tuning==7 || state.view.idle==0 || state.view.hidden ||
                        state.view.text || state.cablePrompt) return@LaunchedEffect
                    lastTouch=android.os.SystemClock.uptimeMillis()
                    while (isActive) {
                        delay(500)
                        val u=session.ui
                        val next=u.view.afterIdle(android.os.SystemClock.uptimeMillis()-lastTouch,touching)
                        if (next!=u.view) session.update(u.copy(view=next))
                    }
                }
            }
            LaunchedEffect(state.page) {
                if (state.network) return@LaunchedEffect
                while (session.ui.page == Page.RETRY) {
                    delay(1000)
                    session.tick()
                }
            }
            LaunchedEffect(state.saved) {
                if (state.saved) {
                    delay(2200)
                    session.dismissNotice()
                }
            }
            Prototype(session, fonts)
        }
    }

    override fun onDestroy() {
        audioScope.cancel()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (::session.isInitialized && session.ui.network) session.update(session.ui.copy(focused = hasFocus))
    }

    override fun onStart() {
        super.onStart()
        if (session.ui.network) session.update(session.ui.copy(hidden = false))
    }

    override fun onStop() {
        val s = session.ui
        if (s.network && s.page == Page.PIN) session.update(s.copy(page = Page.HOME, pin = "", operation = null, usb = false))
        else if (s.network && s.streaming) session.update(s.copy(hidden = true, firstFrame = false,
            authorisedPreview = null, permissions = s.permissions and (if (s.background) 2 else 0)))
        else if (s.network && s.page in listOf(Page.SCAN, Page.CONNECT, Page.RETRY)) {
            val screen = getSystemService(POWER_SERVICE) as android.os.PowerManager
            if (s.page == Page.SCAN || screen.isInteractive) session.act(Action.HOME)
            else session.update(s.copy(authorisedPreview = null, permissions = s.permissions and (if (s.background) 2 else 0)))
        }
        if (s.network) {
            s.saveControls(preferences)
            s.saveHud(preferences)
            preferences.edit().putInt("preferred",s.video.preferred).putInt("videoRate",s.video.rate)
                .putBoolean("absolute",s.view.absolute).putInt("fit",s.view.fit)
                .putBoolean("modeShortcut",s.view.shortcut).putBoolean("restoreDouble",s.view.double)
                .putInt("idle",s.view.idle).apply()
        }
        preferences.edit().putBoolean("audio", s.background).putBoolean("fallback", s.fallback).apply()
        preferences.edit().putBoolean("auto", s.autoSearch).putBoolean("seen", s.seen).putInt("language", s.language)
            .putBoolean("light", s.light).putBoolean("contrast", s.contrast)
            .putBoolean("gesture", s.gesture).putBoolean("summary", s.summary)
            .putBoolean("last", s.lastHost).putBoolean("history", s.history)
            .putBoolean("desktop", s.desktop).putInt("profile", s.profile).apply()
        super.onStop()
    }
}

internal fun scene(s: Ui, tablet: Boolean, portrait: Boolean, fonts: Fonts): Board =
    Board(s, s.previewTablet ?: tablet, portrait && !s.streaming, fonts).apply {
        if (s.network && s.page == Page.DATA) accessPanel() else when (s.page) {
            Page.HOME -> home()
            Page.GUIDE, Page.PREFS, Page.DATA, Page.SUMMARY -> extras()
            Page.VIDEO, Page.SHADE, Page.CONFIRM -> stream()
            Page.EDIT, Page.TRANSFER, Page.SETTINGS, Page.HELP -> settings()
            else -> pairing()
        }
    }

@Composable
internal fun Prototype(session: DemoSession, fonts: Fonts) {
    val state = session.ui
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val density = LocalDensity.current
    val video = state.page == Page.VIDEO
    Box(Modifier.fillMaxSize().background(Color(if (state.light) 0xffedf3fb else 0xff10131a))) {
        if (video && !state.network) Canvas(Modifier.fillMaxSize()) {
            drawContext.canvas.nativeCanvas.landscape(0, 0, size.width.toInt(), size.height.toInt())
        }
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center) {
            val portrait = maxWidth < maxHeight
            val board = remember(state, tablet, portrait) { scene(state, tablet, portrait, fonts) }
            val fit = if (board.portrait) maxWidth.value / board.w else
                min(maxWidth.value / board.w, maxHeight.value / board.h)
            val liveEdit = state.network && state.page==Page.EDIT
            val factor = fit * (if (video || liveEdit) 1f else density.fontScale.coerceAtLeast(1f))
            val scale = factor * density.density
            if (state.network && state.canRender) key(state.usb,state.sources.epoch) {
                val frame = if (liveEdit) Modifier.offset((-153*factor).dp,(7.5f*factor).dp)
                    .requiredSize((486*factor).dp,(237*factor).dp) else Modifier.fillMaxSize()
                Box(frame) { VideoSurface(session,if (liveEdit) 0 else state.view.fit) }
            }
            key(state.page, portrait, tablet, state.previewTablet) {
                val fade = remember { Animatable(0.9f) }
                LaunchedEffect(state.lite) { if(state.lite) fade.snapTo(1f) else fade.animateTo(1f, tween(95)) }
                val scrollable = if (video || liveEdit) Modifier else
                    Modifier.verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())
                Box(scrollable.graphicsLayer { alpha = if (video && state.view.dim) .28f else if(state.lite) 1f else fade.value }) {
                    Box(Modifier.requiredSize((board.w * factor).dp, (board.h * factor).dp)) {
                        val gesture = if (video && state.gesture) Modifier.pointerInput(session) {
                            detectTapGestures(onDoubleTap = { session.act(Action.SETTINGS) })
                        } else Modifier
                        Canvas(Modifier.fillMaxSize().then(gesture).semantics {
                            contentDescription = board.descriptions.joinToString(". ")
                        }) {
                            val c = drawContext.canvas.nativeCanvas
                            c.save()
                            c.scale(scale, scale)
                            board.paint(c)
                            c.restore()
                        }
                        if (state.network && state.page == Page.SCAN) Scanner(session, factor, portrait)
                        if (liveEdit) PreviewTouch(board,session,factor,scale)
                        board.targets.forEach { target ->
                            key(target.action, target.value, target.label.takeIf { target.action == Action.EDIT }) {
                                Hotspot(target, factor, session)
                            }
                        }
                    }
                }
            }
            if (video && state.network) {
                key(displayRotation(),state.view.hidden,state.sources.epoch) {
                    if (state.playing) GameLayer(board,session,scale)
                    else if (state.controlling) DesktopLayer(board,session,scale,factor)
                }
                if (state.view.hidden && !state.cablePrompt) RestoreTouch(session,board)
            }
        }
    }
}

@Composable
private fun Hotspot(target: Target, factor: Float, session: DemoSession) {
    val a = target.area
    val action = target.action
    val scale = factor * LocalDensity.current.density
    val slider = action == Action.SIZE || action == Action.OPACITY
    val input = when {
        slider -> Modifier.semantics {
            val isSize = action == Action.SIZE
            val draft = session.ui.draft
            val edit = session.ui.editor
            val value = if (isSize) edit?.part?.size ?: draft.size else edit?.alpha ?: draft.opacity
            progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), if (isSize) 50f..150f else 10f..100f)
            setProgress { session.act(action, it.roundToInt()); true }
        }.pointerInput(action, scale) {
            fun updateSlider(x: Float) {
                val percent = 100 * ((x / scale - 10) / (a.w - 20)).coerceIn(0f, 1f)
                session.act(action, percent.roundToInt() + if (action == Action.SIZE) 50 else 0)
            }
            awaitPointerEventScope {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull() ?: continue
                    if (change.pressed) {
                        if (!change.previousPressed) session.editLayout { copy(baseline=draft) }
                        change.consume()
                        updateSlider(change.position.x)
                    } else session.editLayout { copy(baseline=null) }
                }
            }
        }
        action == Action.HUD && target.value==10 -> Modifier.pointerInput(a,scale) {
            var position = Offset.Zero
            detectDragGestures(onDragStart = {
                val start=session.ui.hudStyle.bounds(a.w,a.h)
                position=Offset(start.x.toFloat(),start.y.toFloat())
            }) { event,delta ->
                event.consume()
                position+=delta/scale
                val u=session.ui
                if (u.tuning==7) session.update(u.copy(hudStyle=u.hudStyle.move(position.x,position.y,a.w,a.h)))
            }
        }
        action == Action.MOVE -> Modifier.pointerInput(target.value, scale) {
            var position = Offset.Zero
            detectDragGestures(onDragStart = {
                val start = session.ui.draft.positions[target.value] ?: (0 to 0)
                position = Offset(start.first.toFloat(), start.second.toFloat())
            }) { event, delta ->
                event.consume()
                position += delta / scale
                session.move(target.value, position.x.roundToInt(), position.y.roundToInt())
            }
        }
        else -> Modifier.clickable(role = Role.Button) { session.act(action, target.value) }
    }
    Box(Modifier.offset((a.x * factor).dp, (a.y * factor).dp)
        .size((a.w * factor).dp, (a.h * factor).dp)
        .semantics { contentDescription = target.label }.then(input))
}
