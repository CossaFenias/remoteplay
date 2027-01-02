package com.cossa.remoteplay

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal enum class Page {
    HOME, CAMERA, SCAN, PIN, HOSTS, QUALITY, CONNECT, ERROR, BUSY, EXPIRED, RETRY,
    VIDEO, SETTINGS, EDIT, TRANSFER, CONFIRM, SHADE, HELP, GUIDE, PREFS, SUMMARY, DATA
}

internal enum class Action {
    BACK, HOME, CAMERA, SCAN, PIN, SAMPLE, CLEAR, PAIR, HOSTS, QUALITY, WIFI, START, SKIP,
    ERROR, BUSY, EXPIRED, RETRY, RESUME, SETTINGS, EDIT, TRANSFER, IMPORT, SAVE, RESET,
    CONFIRM, SHADE, HELP, GUIDE, PREFS, SUMMARY, DATA, FORGET, HISTORY, TABLET,
    LANGUAGE, CYCLE, CONTRAST, THEME, GESTURE, MODE, SKIN, FIXED, FLOAT, SIZE, OPACITY, MOVE,
    PROFILE, RATE, MONITOR, HUD, AUDIO, VOLUME, BACKGROUND, REPEAT, NEXT, DIGIT, SELECT, AUTO_ROUTE, TUNE, ADJUST, TOOL, DESK, DIAG
}

internal data class Pad(
    val xbox: Boolean = false,
    val floating: Boolean = false,
    val size: Int = 100,
    val opacity: Int = 65,
    val positions: Map<Int, Pair<Int, Int>> = emptyMap()
)

internal data class Ui(
    val page: Page = Page.HOME,
    val language: Int = 0,
    val light: Boolean = false,
    val contrast: Boolean = false,
    val previewTablet: Boolean? = null,
    val guide: Int = 0,
    val seen: Boolean = false,
    val summary: Boolean = false,
    val gesture: Boolean = false,
    val lastHost: Boolean = false,
    val history: Boolean = false,
    val usb: Boolean = false,
    val pin: String = "",
    val profile: Int = 1,
    val reduced: Boolean = false,
    val manual: Boolean = false,
    val second: Boolean = false,
    val effort: Effort = Effort.AUTO,
    val automaticLite:Boolean=false,
    val stats:Footprint=Footprint(),
    val lab: Lab = Lab(),
    val hudStyle: HudStyle = HudStyle(),
    val readings: Readings = Readings(),
    val hud: Boolean = true,
    val bluetooth: Boolean = false,
    val quiet: Boolean = false,
    val background: Boolean = false,
    val desktop: Boolean = false,
    val view: ViewOptions = ViewOptions(),
    val layout: Layout = Layout(),
    val editor: LayoutEdit? = null,
    val pad: Pad = Pad(),
    val controls: Controls = Controls(),
    val sources: Sources = Sources(),
    val video: Quality = Quality(),
    val tuning: Int = -1,
    val focused: Boolean = true,
    val draft: Pad = pad,
    val saved: Boolean = false,
    val network: Boolean = false,
    val remembered: Boolean = false,
    val guarded: Boolean = false,
    val operation: Action? = null,
    val permissions: Int = 0,
    val autoSearch: Boolean = true,
    val search: Int = 0,
    val machines: List<String> = emptyList(),
    val fallback: Boolean = true,
    val cablePrompt: Boolean = false,
    val switchRequested: Boolean = false,
    val volume: Int = 70,
    val interrupted: Boolean = false,
    val hidden: Boolean = false,
    val soundError: Boolean = false,
    val skewUs: Long? = null,
    val hostPaused: Boolean = false,
    val videoError: Boolean = false,
    val firstFrame: Boolean = false,
    val paired: Boolean = false,
    val authorisedPreview: android.graphics.Bitmap? = null,
    val seconds: Int = 30
) {
    // Focus loss belongs to the running stream. Never carry it into a new pairing.
    fun mobileFlags(screenLocked: Boolean): Int = when {
        streaming && interrupted -> 1
        hidden || screenLocked -> if (streaming && background) 3 else 1
        else -> 0
    }

    val interactive get() = tuning!=7 && network && canRender && firstFrame && focused && !view.locked &&
        page == Page.VIDEO && !cablePrompt && !switchRequested
    val controlling get() = interactive && desktop && permissions and 8 != 0
    val playing get() = interactive && !desktop && permissions and 4 != 0
    val canListen get() = streaming && paired && !hostPaused && !interrupted &&
        (!hidden || background) && permissions and 2 != 0
    val canRender get() = !sources.lost && streaming && paired && !hostPaused && !interrupted && !hidden && permissions and 1 != 0
    val streaming get() = if (network) page == Page.EDIT || page == Page.TRANSFER || page == Page.VIDEO || page == Page.CONFIRM || page == Page.SETTINGS else page in setOf(Page.VIDEO, Page.SETTINGS, Page.EDIT, Page.TRANSFER,
        Page.CONFIRM, Page.SHADE, Page.HELP, Page.RETRY)
    val transport get() = if (usb) "USB" else "Wi-Fi"
    val resolution get() = if (reduced) "720p30" else listOf("720p60", "1080p60", "1440p60")[profile]
    val quality get() = if (network) videoNames[video.preferred] else listOf("Performance", "Balanced", "Quality")[profile] + " · " + resolution
}

/** Local navigation only. No camera, network, real pairing data or native session. */
internal class DemoSession(initial: Ui) {
    @Volatile var timing: Timing? = null
    val outputs=java.util.concurrent.atomic.AtomicInteger()
    val skipped=java.util.concurrent.atomic.AtomicInteger()
    @Volatile var footprint=Footprint()
    val meter = HudMeter()
    val clock = SessionClock()
    var ui by mutableStateOf(initial)
        private set

    fun update(value: Ui) { ui = value }

    fun act(action: Action, value: Int = 0) {
        val s = ui
        if (s.network) {
            if (s.operation != null) return
            if (s.page == Page.EDIT || s.page == Page.TRANSFER) {
                ui = s.layoutAction(action,value)
                return
            }
            if (s.cablePrompt) {
                ui = s.copy(cablePrompt = false, switchRequested = action == Action.PAIR)
                return
            }
            ui = when (action) {
                Action.PIN -> s.copy(page = Page.PIN, pin = "", usb = true, videoError = false, paired = false)
                Action.DIGIT -> if (s.page == Page.PIN && value in 0..9) s.copy(pin = (s.pin + value).take(6)) else s
                Action.CLEAR -> s.copy(pin = "")
                Action.PAIR -> if (s.page == Page.PIN && s.pin.length == 6) s.copy(operation = Action.PAIR) else s
                Action.DESK -> s.desktopAction(Desk.entries[value])
                Action.EDIT -> if (s.page == Page.SETTINGS) s.startEditor() else s
                Action.MONITOR -> s.chooseSource(value)
                Action.PROFILE, Action.RATE -> s.changeVideo(action,value)
                Action.DIAG -> if (s.lab.busy || s.lab.request!=0) s else s.copy(lab=s.lab.copy(request=value))
                Action.HUD -> s.adjustHud(value)
                Action.TUNE -> if (s.page==Page.SETTINGS && s.tuning==4 && value==9)
                    s.copy(effort=Effort.entries[(s.effort.ordinal+1)%3],stats=Footprint())
                else s.copy(tuning = value,stats=footprint)
                Action.ADJUST -> s.adjust(value)
                Action.SETTINGS -> if (s.streaming) s.copy(page = Page.SETTINGS, tuning = -1, view=s.view.clear()) else s
                Action.AUTO_ROUTE -> s.copy(fallback = !s.fallback)
                Action.START -> if (s.paired && s.permissions and 1 != 0 && s.page == Page.CONNECT)
                    s.copy(page = Page.VIDEO, view=s.view.clear(), firstFrame = false, interrupted = true, soundError = false) else s
                Action.VOLUME -> s.copy(volume = (s.volume + 10) % 110)
                Action.CONFIRM -> s.copy(page = Page.CONFIRM)
                Action.BACK -> if (s.page==Page.VIDEO && s.tuning==7) s.adjustHud(9)
                else if (s.view.hidden || s.view.keyboard || s.view.text) s.copy(page=Page.SETTINGS,tuning=-1,view=s.view.clear())
                else if (s.tuning >= 0 && s.page == Page.SETTINGS) s.copy(tuning = -1) else when (s.page) {
                    Page.VIDEO -> s.copy(page = Page.CONFIRM)
                    Page.CONFIRM, Page.SETTINGS -> s.copy(page = Page.VIDEO)
                    else -> s.copy(page = Page.HOME, paired = false, permissions = 0, videoError = false, authorisedPreview = null, pin = "", usb = false, switchRequested = false)
                }
                Action.RESUME -> if (s.streaming) s.copy(page = Page.VIDEO, tuning = -1) else s.copy(operation = if (s.guarded) Action.RESUME else Action.START)
                Action.FORGET, Action.MODE -> s.copy(operation = action)
                Action.BACKGROUND -> s.copy(background = !s.background)
                Action.CAMERA -> s.copy(page = Page.CAMERA, videoError = false, usb = false, pin = "")
                Action.SCAN -> s.copy(page = Page.SCAN)
                Action.REPEAT -> s.copy(search = s.search + 1)
                Action.HOSTS -> s.copy(page = Page.HOSTS, search = s.search + 1)
                Action.LANGUAGE -> s.copy(language = (s.language + 1) % 3)
                Action.CONTRAST -> s.copy(contrast = !s.contrast)
                Action.PREFS -> s.copy(page = Page.DATA)
                Action.THEME -> s.copy(light = !s.light)
                Action.TABLET -> s.copy(autoSearch = !s.autoSearch)
                else -> s.copy(page = Page.HOME, paired = false, permissions = 0, videoError = false, authorisedPreview = null, pin = "", usb = false, switchRequested = false)
            }
            return
        }
        val d = s.draft
        fun home() = s.copy(page = Page.HOME, seen = true, pin = "", saved = false, reduced = false)
        fun video() = s.copy(page = Page.VIDEO, history = true, lastHost = true, pin = "", saved = false)
        fun route(page: Page) = s.copy(page = page, saved = false)
        fun edit(pad: Pad) = s.copy(page = Page.EDIT, draft = pad)
        ui = when (action) {
            Action.BACK -> when (s.page) {
                Page.VIDEO -> route(Page.SETTINGS)
                Page.CONFIRM, Page.SETTINGS, Page.SHADE, Page.RETRY -> video()
                Page.TRANSFER -> edit(d)
                Page.EDIT, Page.HELP -> route(Page.SETTINGS)
                Page.SCAN -> route(Page.CAMERA)
                Page.SUMMARY -> route(Page.CONNECT)
                Page.DATA -> route(Page.PREFS)
                else -> home()
            }
            Action.HOME -> home()
            Action.CAMERA -> route(Page.CAMERA)
            Action.SCAN -> route(Page.SCAN)
            Action.PIN -> s.copy(page = Page.PIN, pin = "")
            Action.DIGIT -> s.copy(pin = (s.pin + value.coerceIn(0, 9)).take(6))
            Action.SAMPLE -> s.copy(pin = "624981")
            Action.CLEAR -> s.copy(pin = "")
            Action.PAIR -> when {
                s.pin.length != 6 -> s
                s.pin != "624981" -> s.copy(page = Page.ERROR, pin = "", usb = true)
                else -> s.copy(page = Page.CONNECT, usb = true, pin = "")
            }
            Action.HOSTS -> route(Page.HOSTS)
            Action.QUALITY -> route(Page.QUALITY)
            Action.SELECT -> home().copy(profile = value.coerceIn(0, 2))
            Action.WIFI -> s.copy(page = Page.CONNECT, usb = false)
            Action.START -> if (s.summary) route(Page.SUMMARY) else video()
            Action.SKIP, Action.RESUME -> video()
            Action.ERROR -> route(Page.ERROR)
            Action.BUSY -> route(Page.BUSY)
            Action.REPEAT -> route(Page.CONNECT)
            Action.EXPIRED -> route(Page.EXPIRED)
            Action.RETRY -> s.copy(page = Page.RETRY, seconds = 30)
            Action.SETTINGS -> route(Page.SETTINGS)
            Action.EDIT -> edit(s.pad)
            Action.TRANSFER -> route(Page.TRANSFER)
            Action.IMPORT -> edit(Pad(floating = true, size = 118, opacity = 45,
                positions = mapOf(0 to (50 to -7), 1 to (62 to -5), 2 to (-23 to -5), 3 to (-10 to -7))))
            Action.SAVE -> video().copy(pad = d, saved = true)
            Action.RESET -> edit(Pad())
            Action.CONFIRM -> route(Page.CONFIRM)
            Action.SHADE -> route(Page.SHADE)
            Action.HELP -> route(Page.HELP)
            Action.GUIDE -> s.copy(page = Page.GUIDE, guide = 0)
            Action.NEXT -> if (s.guide == 5) home() else s.copy(guide = s.guide + 1)
            Action.PREFS -> route(Page.PREFS)
            Action.SUMMARY -> s.copy(summary = !s.summary)
            Action.DATA -> route(Page.DATA)
            Action.FORGET -> s.copy(lastHost = false)
            Action.HISTORY -> s.copy(history = false)
            Action.TABLET -> s.copy(previewTablet = value != 0)
            Action.LANGUAGE -> s.copy(language = if (s.language == 0) 2 else 0)
            Action.CYCLE -> s.copy(language = (s.language + 1) % 3)
            Action.CONTRAST -> s.copy(contrast = !s.contrast)
            Action.THEME -> s.copy(light = !s.light)
            Action.GESTURE -> s.copy(gesture = !s.gesture)
            Action.MODE -> s.copy(desktop = !s.desktop)
            Action.SKIN -> edit(d.copy(xbox = !d.xbox))
            Action.FIXED -> edit(d.copy(floating = false))
            Action.FLOAT -> edit(d.copy(floating = true))
            Action.SIZE -> edit(d.copy(size = value.coerceIn(50, 150)))
            Action.OPACITY -> edit(d.copy(opacity = value.coerceIn(10, 100)))
            Action.MOVE, Action.AUTO_ROUTE, Action.TUNE, Action.ADJUST, Action.TOOL, Action.DESK, Action.DIAG -> s
            Action.PROFILE -> s.copy(reduced = !s.reduced)
            Action.RATE -> s.copy(manual = !s.manual)
            Action.MONITOR -> s.copy(second = !s.second)
            Action.HUD -> s.copy(hud = !s.hud)
            Action.AUDIO -> s.copy(bluetooth = !s.bluetooth)
            Action.VOLUME -> s.copy(quiet = !s.quiet)
            Action.BACKGROUND -> s.copy(background = !s.background)
        }
    }

    fun move(index: Int, dx: Int, dy: Int) {
        if (ui.page != Page.EDIT || index !in 0..3) return
        val draft = ui.draft
        ui = ui.copy(draft = draft.copy(positions = draft.positions + (index to (dx to dy))))
    }

    fun tick() {
        if (ui.page != Page.RETRY) return
        if (ui.seconds <= 1) act(Action.HOME) else ui = ui.copy(seconds = ui.seconds - 1)
    }

    fun dismissNotice() { ui = ui.copy(saved = false) }
}
