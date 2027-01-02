package com.cossa.remoteplay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.compose.ui.platform.ComposeView
import com.cossa.remoteplay.Action.*
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w840dp-h400dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisualTest {
    @Test fun hudPreferences() {
        val prefs=org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("hudTest",0)
        val u=Ui(hud=false,hudStyle=HudStyle(15,1,80,2,40,5000,6400,120))
        u.saveHud(prefs)
        assertEquals(u,Ui().restoreHud(prefs))
        prefs.edit().putInt("hud.refresh",0).putInt("hud.color",99).apply()
        val safe=Ui().restoreHud(prefs)
        assertEquals(1000,safe.hudStyle.refresh)
        assertEquals(0,safe.hudStyle.color)
    }

    @Test fun controlPreferences() {
        val prefs = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("padTest",0)
        val state = Ui(tuning=0).adjust(0).adjust(1).copy(tuning=2).adjust(0).adjust(9)
        state.saveControls(prefs)
        val restored = Ui().restoreControls(prefs)
        assertEquals(state.controls,restored.controls)
        assertTrue(restored.pad.xbox)
        prefs.edit().putInt("pad.split",1000).putInt("pad.1.inner",100).apply()
        val fallback = Ui().restoreControls(prefs).controls
        assertEquals(50,fallback.split)
        assertEquals(10,fallback.sticks[1].inner)
    }

    @Test fun usbContinuity() {
        val session = DemoSession(Ui(network = true, page = Page.HOME))
        session.act(PIN)
        session.act(DIGIT, 0)
        session.act(PAIR)
        assertNull(session.ui.operation)
        repeat(6) { session.act(DIGIT, it) }
        assertEquals(6, session.ui.pin.length)
        session.act(CLEAR)
        assertTrue(session.ui.pin.isEmpty())
        repeat(6) { session.act(DIGIT, it) }
        session.act(PAIR)
        assertEquals(PAIR, session.ui.operation)
        val live = Ui(network = true, page = Page.VIDEO, permissions = 3, paired = true,
            cablePrompt = true, volume = 30, profile = 0)
        session.update(live)
        session.act(BACK)
        assertTrue(session.ui.canRender)
        assertFalse(session.ui.usb || session.ui.switchRequested)
        session.update(live)
        session.act(PAIR)
        assertTrue(session.ui.switchRequested)
        assertEquals(30, session.ui.volume)
        assertTrue(session.ui.fallback)
        session.act(AUTO_ROUTE)
        assertFalse(session.ui.fallback)
        val timer = Recovery()
        timer.start(100)
        timer.start(25_000)
        assertEquals(1, timer.remaining(30_099))
        assertEquals(0, timer.remaining(30_100))
    }

    @Test fun liveVideo() {
        val s = DemoSession(Ui(network = true, page = Page.CONNECT, paired = true))
        s.act(START)
        assertFalse(s.ui.streaming)
        s.update(s.ui.copy(permissions = 1))
        s.act(START)
        assertFalse(s.ui.canRender)
        s.update(s.ui.copy(interrupted = false))
        assertTrue(s.ui.canRender)
        s.update(s.ui.copy(hostPaused = true, permissions = 0))
        assertTrue(s.ui.streaming)
        assertFalse(s.ui.canRender)
        s.update(s.ui.copy(hostPaused = false, permissions = 1))
        assertTrue(s.ui.canRender)
        s.act(BACK)
        assertEquals(Page.CONFIRM, s.ui.page)
        s.act(RESUME)
        assertEquals(Page.VIDEO, s.ui.page)
        s.act(HOME)
        assertFalse(s.ui.streaming)
        assertFalse(s.ui.paired)
        val frame = byteArrayOf(0,0,0,1,103,66,0,0,1,104,12,0,0,1,101)
        val (sps, pps) = parameters(frame, frame.size)
        assertEquals(6, sps.remaining())
        assertEquals(6, pps.remaining())
        assertTrue(runCatching { parameters(frame, 7) }.isFailure)
    }

    @Test fun soundPolicyAndClock() {
        val s = DemoSession(Ui(network = true, page = Page.VIDEO, paired = true, permissions = 3))
        assertTrue(s.ui.canListen)
        assertFalse(s.ui.copy(hidden = true).canListen)
        s.act(SETTINGS)
        assertEquals(Page.SETTINGS, s.ui.page)
        s.act(VOLUME)
        assertEquals(80, s.ui.volume)
        assertEquals(3, s.ui.permissions)
        s.act(BACKGROUND)
        val background = s.ui.copy(hidden = true, permissions = 2)
        assertEquals(3, background.mobileFlags(true))
        assertEquals(1, background.copy(interrupted = true).mobileFlags(true))
        assertEquals(0, s.ui.copy(interrupted = true, page = Page.CONNECT).mobileFlags(false))
        assertEquals(1, s.ui.copy(background = false).mobileFlags(true))
        assertTrue(background.canListen)
        assertFalse(background.canRender)
        assertFalse(background.copy(interrupted = true).canListen)
        assertFalse(background.copy(hostPaused = true).canListen)
        assertFalse(s.ui.copy(permissions = 1).canListen)
        assertFalse(s.ui.copy(paired = false).canListen)
        s.act(RESUME)
        assertEquals(Page.VIDEO, s.ui.page)
        val jitter = Playout()
        jitter.observe(0, 1000)
        jitter.observe(10000, 71000)
        assertTrue(jitter.target in 20001L..70000L)
        repeat(100) { jitter.observe(it * 10000L, it * 10000L + 61000) }
        assertEquals(20000L, jitter.target)
        s.clock.sound(100000, 200000, 960)
        assertEquals(15000L, s.clock.video(100000, 205000))
        assertEquals(35000L, s.clock.video(200000, 205000))
        assertEquals(0L, s.clock.video(200000, 310000))
        assertNull(s.clock.skewUs)
    }

    @Test fun privateAccess() {
        val session = DemoSession(Ui(network = true, remembered = true, guarded = true))
        session.act(PREFS)
        assertEquals(Page.DATA, session.ui.page)
        session.act(BACKGROUND)
        assertTrue(session.ui.background)
        session.act(BACK)
        session.act(RESUME)
        assertEquals(Action.RESUME, session.ui.operation)
        assertFalse(session.ui.paired)
        session.update(session.ui.copy(operation = null, guarded = false))
        session.act(RESUME)
        assertEquals(Action.START, session.ui.operation)
    }

    @Test fun authorisedRecoveryOnly() {
        val source = Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888)
        source.eraseColor(android.graphics.Color.BLACK)
        source.setPixel(16, 9, android.graphics.Color.WHITE)
        assertNull(recoveryPreview(source, false))
        val preview = checkNotNull(recoveryPreview(source, true))
        assertTrue(android.graphics.Color.red(preview.getPixel(16, 9)) in 1..254)
        assertEquals(preview.getPixel(16, 9), preview.getPixel(15, 9))
        val session = DemoSession(Ui(network = true, page = Page.RETRY, authorisedPreview = preview))
        session.act(HOME)
        assertNull(session.ui.authorisedPreview)
    }

    @Test fun localChoicesAndCancellation() {
        for (tablet in listOf(false, true)) {
            val demo = DemoSession(Ui(page = Page.GUIDE, previewTablet = tablet))
            demo.act(HOME)
            assertTrue(demo.ui.seen)
            assertFalse(demo.ui.gesture)
            demo.act(PREFS)
            demo.act(GESTURE)
            demo.act(BACK)
            assertTrue(demo.ui.gesture)
            demo.act(PIN)
            demo.act(PAIR)
            assertEquals(Page.PIN, demo.ui.page)
            repeat(6) { demo.act(DIGIT, 1) }
            demo.act(PAIR)
            assertEquals(Page.ERROR, demo.ui.page)
            demo.act(PIN)
            demo.act(SAMPLE)
            demo.act(PAIR)
            demo.act(START)
            assertEquals("USB", demo.ui.transport)
            demo.act(BACK)
            demo.act(EDIT)
            demo.move(0, 24, -18)
            demo.act(SKIN)
            demo.act(FLOAT)
            demo.act(SIZE, 118)
            demo.act(OPACITY, 45)
            assertEquals(24 to -18, demo.ui.draft.positions[0])
            assertTrue(demo.ui.draft.xbox && demo.ui.draft.floating)
            demo.act(BACK)
            assertEquals(Pad(), demo.ui.pad)
            demo.act(EDIT)
            assertEquals(Pad(), demo.ui.draft)
            demo.act(SKIN)
            demo.act(SAVE)
            assertTrue(demo.ui.pad.xbox)
            demo.act(BACK)
            demo.act(CONFIRM)
            demo.act(RESUME)
            assertEquals(Page.VIDEO, demo.ui.page)
            demo.act(BACK)
            demo.act(CONFIRM)
            demo.act(HOME)
            assertTrue(demo.ui.lastHost)
            assertEquals(Page.HOME, demo.ui.page)
            demo.act(WIFI)
            assertEquals(Page.CONNECT, demo.ui.page)
            assertFalse(demo.ui.usb)
        }
    }

    @Test fun captureAndNavigate() {
        val controller = Robolectric.buildActivity(DemoActivity::class.java).setup()
        val activity = controller.get()
        val fonts = Fonts(activity.assets)
        val root = ComposeView(activity)
        activity.setContentView(root)
        val session = DemoSession(Ui(page = Page.GUIDE))
        root.setContent { Prototype(session, fonts) }
        fun layout(w: Int, h: Int) {
            fun exact(n: Int) = View.MeasureSpec.makeMeasureSpec(n, View.MeasureSpec.EXACTLY)
            shadowOf(Looper.getMainLooper()).idleFor(200, TimeUnit.MILLISECONDS)
            root.measure(exact(w), exact(h))
            root.layout(0, 0, w, h)
        }
        val out = File("build/review").also { it.mkdirs() }
        fun snap(key: String, w: Int = 840, h: Int = 400) {
            layout(w, h)
            val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(image))
            File(out, "$key.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            image.recycle()
        }
        fun tap(action: Action, value: Int = 0) {
            val board = scene(session.ui, false, false, fonts)
            val target = board.targets.firstOrNull { it.action == action && it.value == value }
                ?: error("No $action/$value on ${session.ui.page}")
            session.act(target.action, target.value)
        }
        fun back() = session.act(BACK)
        repeat(6) { tap(NEXT) }
        assertTrue(session.ui.seen)
        snap("2-13")
        tap(LANGUAGE)
        snap("2-35")
        tap(LANGUAGE)
        tap(CONTRAST)
        snap("2-36")
        tap(CONTRAST)
        tap(QUALITY)
        snap("2-18")
        tap(SELECT, 1)
        tap(CAMERA)
        snap("2-14")
        tap(SCAN)
        snap("2-15")
        tap(EXPIRED)
        snap("2-22")
        tap(CAMERA)
        tap(SCAN)
        tap(WIFI)
        snap("2-19")
        tap(ERROR)
        snap("2-20")
        tap(PIN)
        snap("2-16")
        tap(SAMPLE)
        snap("2-37")
        tap(PAIR)
        assertTrue(session.ui.usb)
        snap("2-19-usb")
        tap(BUSY)
        snap("2-21")
        tap(HOSTS)
        snap("2-17")
        tap(WIFI)
        tap(START)
        snap("2-24")
        snap("2-25")
        back()
        assertEquals(Page.SETTINGS, session.ui.page)
        snap("2-26")
        tap(HELP)
        snap("2-32")
        tap(BACK)
        val changes = listOf(PROFILE, RATE, MONITOR, HUD, AUDIO, VOLUME)
        changes.forEach { tap(it) }
        snap("2-26-alt")
        changes.filter { it != HUD }.forEach { tap(it) }
        tap(RETRY)
        snap("2-23")
        tap(RESUME)
        snap("2-24-hidden")
        tap(SETTINGS)
        tap(HUD)
        tap(EDIT)
        snap("2-27")
        tap(TRANSFER)
        snap("2-29")
        tap(IMPORT)
        snap("2-28")
        tap(SAVE)
        assertEquals(118, session.ui.pad.size)
        assertEquals(45, session.ui.pad.opacity)
        assertTrue(session.ui.pad.floating)
        // The confirmation reference shows the original size and a 28 px shift of the left pair.
        tap(SETTINGS)
        tap(EDIT)
        tap(RESET)
        session.move(0, 16, 0)
        session.move(1, 16, 0)
        tap(SAVE)
        snap("2-38")
        tap(SHADE)
        snap("2-31")
        tap(CONFIRM)
        snap("2-30")
        tap(HOME)
        tap(PREFS)
        tap(DATA)
        tap(FORGET)
        assertTrue(session.ui.history)
        tap(HISTORY)
        back()
        back()
        tap(TABLET, 1)
        snap("2-33", 1000, 560)
        tap(WIFI)
        tap(START)
        tap(SETTINGS)
        tap(EDIT)
        tap(RESET)
        tap(SAVE)
        session.dismissNotice()
        snap("2-34", 1000, 560)
        tap(SETTINGS)
        tap(CONFIRM)
        tap(HOME)
        tap(PREFS)
        tap(DATA)
        tap(FORGET)
        back()
        back()
        for (device in 0..1) {
            tap(TABLET, device)
            val width = if (device == 0) 840 else 1000
            val height = if (device == 0) 400 else 560
            repeat(3) { locale ->
                repeat(2) { theme ->
                    assertEquals(locale, session.ui.language)
                    assertEquals(theme == 1, session.ui.light)
                    snap("variant-$device-$locale-$theme-land", width, height)
                    snap("variant-$device-$locale-$theme-port", height, width)
                    tap(PIN)
                    tap(DIGIT, 4)
                    layout(height, width)
                    layout(width, height)
                    assertEquals("4", session.ui.pin)
                    back()
                    tap(PREFS)
                    tap(THEME)
                    back()
                }
                tap(PREFS)
                tap(CYCLE)
                back()
            }
        }
        tap(PREFS)
        tap(SUMMARY)
        back()
        tap(HOSTS)
        tap(WIFI)
        tap(START)
        assertEquals(Page.SUMMARY, session.ui.page)
        tap(SKIP)
        back()
        tap(RETRY)
        repeat(30) { session.tick() }
        assertEquals(Page.HOME, session.ui.page)
        for (language in 0..2) for (light in listOf(false, true)) {
            for (page in listOf(Page.HOME, Page.PIN, Page.CAMERA, Page.SCAN, Page.HOSTS, Page.CONNECT,
                    Page.RETRY, Page.BUSY, Page.ERROR, Page.EXPIRED, Page.DATA, Page.VIDEO, Page.SETTINGS, Page.CONFIRM)) {
                val state = Ui(network = true, language = language, light = light, page = page,
                    remembered = page == Page.DATA, guarded = true, permissions = if (page == Page.SETTINGS) 3 else 0,
                    profile = 0, usb = page == Page.PIN,
                    machines = listOf("RemotePlay-PC · 192.0.2.1 · ${Words.get("readyPc", language)} · 8 ms"))
                val board = scene(state, false, false, fonts)
                if (page == Page.SETTINGS) {
                    val sourceRow = board.targets.single { it.action == TUNE && it.value == 5 }
                    assertEquals(210, sourceRow.area.y)
                    val notice = Words.get("notice", language)
                    assertTrue(board.descriptions.none { notice in it })
                    val enabled = scene(state.copy(background = true), false, false, fonts)
                    assertTrue(enabled.descriptions.any { notice in it })
                }
                assertEquals(page == Page.HOME, board.targets.any { it.action == PIN })
                assertTrue(board.targets.none { it.action == SAMPLE || it.action == START })
                if (page == Page.PIN) {
                    assertEquals(10, board.targets.count { it.action == DIGIT })
                    assertTrue(board.descriptions.none { "624981" in it })
                    for ((name, screen) in listOf(
                        "USB" to state.copy(page = Page.CONNECT),
                        "USBREADY" to state.copy(page = Page.CONNECT, paired = true, permissions = 3),
                        "BADPIN" to state.copy(page = Page.ERROR),
                        "OFFER" to state.copy(page = Page.VIDEO, usb = false, cablePrompt = true)
                    )) {
                        val variant = scene(screen, false, false, fonts)
                        assertEquals(name == "USBREADY", variant.targets.any { it.action == START })
                        val bitmap = Bitmap.createBitmap(variant.w, variant.h, Bitmap.Config.ARGB_8888)
                        variant.paint(Canvas(bitmap))
                        File(out, "wifi-$language-$light-$name.png").outputStream().use {
                            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                        bitmap.recycle()
                    }
                }
                if (page == Page.CONFIRM || page == Page.CONNECT) assertTrue(board.descriptions.none { "ATLAS" in it })
                val image = Bitmap.createBitmap(board.w, board.h, Bitmap.Config.ARGB_8888)
                board.paint(Canvas(image))
                if (page == Page.VIDEO) {
                    val live = state.copy(paired=true,permissions=7,firstFrame=true)
                    val desktop = live.copy(permissions=15,desktop=true)
                    for ((tag,model) in listOf("DESKTOP" to desktop,
                        "HUD" to live.copy(permissions=3,readings=Readings(60,59,12)),
                        "HUDTABLET" to live.copy(permissions=3,readings=Readings(60,59,12)),
                        "WARNING" to live.copy(permissions=3,hud=false,readings=Readings(60,34,135)),
                        "DIAGNOSTICS" to live.copy(page=Page.SETTINGS,tuning=8,
                            lab=Lab(Hardware(3,128,true,true),Trial(12,16500,0,10),Timing(9,2),12,series=listOf(10,12,9,18,13,12,11,12)),
                            readings=Readings(60,59,12)),
                        "HUDOPTIONS" to live.copy(page=Page.SETTINGS,tuning=6),
                        "KEYS" to desktop.desktopAction(Desk.KEYBOARD),
                        "SOURCES" to live.copy(page=Page.SETTINGS,tuning=5,permissions=23,
                            sources=Sources(1,2,listOf(Origin(1,2,1920,1080),Origin(2,3,900,1200)))),
                        "LOST" to live.copy(sources=Sources(2,-1),firstFrame=false),
                        "LITE" to live.copy(page=Page.SETTINGS,tuning=4,permissions=39,
                            automaticLite=true,stats=Footprint(86016,91000,85000,36,15),
                            video=Quality(preferred=1,supported=32,applied=0x625,software=true)),
                        "QUALITY" to live.copy(page=Page.SETTINGS,tuning=4,permissions=39,
                            video=Quality(preferred=3,rate=12,supported=63,applied=0x640)),
                        "INPUT" to desktop.copy(page=Page.SETTINGS,tuning=3))) {
                        val screen=scene(model,tag=="HUDTABLET",false,fonts)
                        if (tag=="LITE") {
                            assertTrue(screen.t("softwareWarn") in screen.descriptions)
                            assertTrue(screen.targets.any { it.action==PROFILE && it.value == -1 })
                            assertFalse(screen.targets.any { it.action==PROFILE && it.value==5 })
                        }
                        if (tag=="DIAGNOSTICS") {
                            assertTrue("27 ms" in screen.descriptions)
                            assertEquals(4,screen.targets.count { it.action==DIAG })
                        }
                        if (tag=="WARNING") assertTrue(screen.t("hudWarning") in screen.descriptions)
                        if (tag.startsWith("HUD") && tag!="HUDOPTIONS") {
                            assertTrue("12 ms" in screen.descriptions)
                            assertTrue(screen.t("hudWarning") !in screen.descriptions)
                        }
                        assertTrue(screen.zones.isEmpty())
                        if (tag=="KEYS") {
                            val codes=screen.deskKeys.map { it.code }
                            assertTrue(codes.containsAll((112..123).toList()+listOf(16,17,18)))
                        }
                        val shot = Bitmap.createBitmap(screen.w,screen.h,Bitmap.Config.ARGB_8888)
                        val canvas=Canvas(shot)
                        canvas.landscape(0,0,screen.w,screen.h)
                        screen.paint(canvas)
                        File(out,"wifi-$language-$light-$tag.png").outputStream().use {
                            check(shot.compress(Bitmap.CompressFormat.PNG,100,it))
                        }
                        shot.recycle()
                    }
                    val lightPad=scene(live.copy(automaticLite=true),false,false,fonts)
                    assertEquals(scene(live,false,false,fonts).zones,lightPad.zones)
                    val invisible=scene(live.desktopAction(Desk.HIDE),false,false,fonts)
                    assertEquals(scene(live,false,false,fonts).zones,invisible.zones)
                    assertTrue(invisible.targets.isEmpty())
                    val quiet=scene(live.copy(hud=false,readings=Readings(60,59,12)),false,false,fonts)
                    assertFalse(quiet.t("hudWarning") in quiet.descriptions)
                    assertFalse(quiet.t("capture") in quiet.descriptions)
                    val hidden=scene(desktop.desktopAction(Desk.HIDE),false,false,fonts)
                    assertTrue(hidden.t("capture") in hidden.descriptions)
                    assertTrue(hidden.deskKeys.isEmpty() && hidden.targets.isEmpty())
                    val edit = live.startEditor()
                    val changed = edit.copy(editor=LayoutEdit(Layout(name="Layout",left=true,opacity=45,
                        parts=mapOf(LEFT to Placement(2300,7500,118)))))
                    for ((tag,model) in listOf("EDITOR" to edit, "CHANGED" to changed,
                        "FILES" to edit.copy(page=Page.TRANSFER))) {
                        val screen = scene(model,false,false,fonts)
                        assertTrue(model.canRender && !model.playing)
                        val shot = Bitmap.createBitmap(screen.w,screen.h,Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(shot)
                        canvas.landscape(24,89,486,237)
                        screen.paint(canvas)
                        File(out,"wifi-$language-$light-$tag.png").outputStream().use {
                            check(shot.compress(Bitmap.CompressFormat.PNG,100,it))
                        }
                        shot.recycle()
                    }
                    for ((name,model) in listOf("DUAL" to live, "XBOX" to live.copy(pad=Pad(xbox=true)),
                        "TUNE" to live.copy(page=Page.SETTINGS,tuning=1))) {
                        val pad = scene(model,false,false,fonts)
                        if (model.playing) {
                            assertEquals(listOf(256,LT,RT,512,16,32,1024,64,128,CROSS,LEFT,RIGHT,32768,16384,8192,4096),
                                pad.zones.map { it.code })
                            assertTrue(scene(model.copy(focused=false),false,false,fonts).zones.isEmpty())
                            assertTrue(scene(model.copy(permissions=3),false,false,fonts).zones.isEmpty())
                        } else assertEquals(10,pad.targets.count { it.action == ADJUST })
                        val image = Bitmap.createBitmap(pad.w,pad.h,Bitmap.Config.ARGB_8888)
                        val liveCanvas = Canvas(image)
                        if (model.playing) liveCanvas.landscape(0,0,pad.w,pad.h)
                        pad.paint(liveCanvas)
                        File(out,"wifi-$language-$light-$name.png").outputStream().use {
                            check(image.compress(Bitmap.CompressFormat.PNG,100,it))
                        }
                        image.recycle()
                    }
                    val paused = scene(state.copy(hostPaused = true, paired = true), false, false, fonts)
                    assertTrue(Words.get("hostPause", language) in paused.descriptions)
                    val still = Bitmap.createBitmap(board.w, board.h, Bitmap.Config.ARGB_8888)
                    paused.paint(Canvas(still))
                    File(out, "wifi-$language-$light-PAUSE.png").outputStream().use {
                        check(still.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                    still.recycle()
                    val bg = image.getPixel(0, 0)
                    assertTrue((360..480).any { x -> (190..210).any { y -> image.getPixel(x, y) != bg } })
                }
                if (page == Page.CONNECT) {
                    val approved = scene(state.copy(paired = true, permissions = 3), false, false, fonts)
                    assertTrue(approved.targets.any { it.action == START })
                    val sample = Bitmap.createBitmap(board.w, board.h, Bitmap.Config.ARGB_8888)
                    approved.paint(Canvas(sample))
                    File(out, "wifi-$language-$light-APPROVED.png").outputStream().use {
                        check(sample.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                    sample.recycle()
                }
                File(out, "wifi-$language-$light-$page.png").outputStream().use {
                    check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                image.recycle()
            }
        }
        controller.pause().stop().destroy()
    }
}
