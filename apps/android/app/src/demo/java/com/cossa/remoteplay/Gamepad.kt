package com.cossa.remoteplay

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

internal data class Stick(
    val floating: Boolean = false, val click: Int = 0, val analogue: Boolean = false,
    val gain: Int = 100, val inner: Int = 10, val outer: Int = 0,
    val invertX: Boolean = false, val invertY: Boolean = false,
    val curve: Int = 0, val radius: Int = 100
)
internal data class Controls(
    val sticks: List<Stick> = listOf(Stick(), Stick()), val split: Int = 50,
    val slide: Int = 0, val dCross: Boolean = true, val faceCross: Boolean = false
)

internal const val LT = 65536
internal const val RT = 131072
internal const val LEFT = -1
internal const val RIGHT = -2
internal const val CROSS = -3
internal const val FACE = -4
internal data class Zone(val area: Area, val code: Int)
internal fun Area.contains(xp: Float, yp: Float) = xp >= x && xp < x+w && yp >= y && yp < y+h

private fun Zone.button(x: Float, y: Float): Int {
    if (code != CROSS && code != FACE) return code
    val dx = x - area.x - area.w/2f
    val dy = y - area.y - area.h/2f
    if (max(abs(dx), abs(dy)) < area.w/10f) return 0
    return if (code == FACE) {
        if (abs(dx) > abs(dy)) (if (dx < 0) 16384 else 8192) else if (dy < 0) 32768 else 4096
    } else {
        val h = if (abs(dx)*2 < abs(dy)) 0 else if (dx < 0) 4 else 8
        val v = if (abs(dy)*2 < abs(dx)) 0 else if (dy < 0) 1 else 2
        h or v
    }
}

internal class TouchPad(val config: Controls, val zones: List<Zone>) {
    class Finger(val start: Zone, val ox: Float, val oy: Float, val time: Long,
        var x: Float, var y: Float, var code: Int, var click: Boolean = false,
        var previous: Int = 0, var until: Long = 0, var moved: Boolean = false)
    val fingers = mutableMapOf<Long, Finger>()
    private val taps = longArrayOf(-1000, -1000)
    private fun button(x: Float, y: Float) = zones.firstOrNull {
        it.code != LEFT && it.code != RIGHT && it.area.contains(x,y)
    }
    fun down(id: Long, x: Float, y: Float, split: Float, now: Long) {
        if (id in fingers || fingers.size >= 16) return
        val key = button(x,y)
        if (key != null) {
            fingers[id] = Finger(key,x,y,now,x,y,key.button(x,y))
            return
        }
        val fixed = zones.firstOrNull {
            it.code in RIGHT..LEFT && !config.sticks[-it.code-1].floating && it.area.contains(x,y)
        }
        val i = if (fixed != null) -fixed.code-1 else if (x < split) 0 else 1
        val stick = config.sticks[i]
        if (fixed == null && !stick.floating) return
        val zone = zones.firstOrNull { it.code == -1-i } ?: return
        if (fingers.values.any { it.start == zone }) return
        val a = zone.area
        fingers[id] = Finger(zone, if (stick.floating) x else a.x+a.w/2f,
            if (stick.floating) y else a.y+a.h/2f, now,x,y,zone.code,
            stick.click == 1 && now - taps[i] in 0L..300L)
        taps[i] = -1000
    }
    fun move(id: Long, x: Float, y: Float, now: Long) {
        val f = fingers[id] ?: return
        f.x = x
        f.y = y
        if (f.code < 0) {
            if (hypot(x-f.ox,y-f.oy) > 10) f.moved = true
            return
        }
        if (config.slide == 2 || f.start.code in LT..RT) return
        val target = button(x,y)
        val next = if (target == null || target.code >= LT) 0 else target.button(x,y)
        if (next != f.code) {
            f.previous = if (config.slide == 1 && next != 0) f.code else 0
            f.until = now + 60
            f.code = next
        }
    }
    fun up(id: Long, now: Long) {
        val f = fingers.remove(id) ?: return
        if (f.code < 0 && !f.click && !f.moved && now-f.time < 240) taps[-f.code-1] = now
    }
    fun cancel() { fingers.clear(); taps.fill(-1000) }

    fun report(now: Long): ByteArray {
        var mask = 0
        val triggers = IntArray(2)
        val axes = IntArray(4)
        for (f in fingers.values) {
            when (f.code) {
                LEFT, RIGHT -> {
                    val i = -f.code-1
                    val s = config.sticks[i]
                    val dx = f.x-f.ox
                    val dy = f.oy-f.y
                    val distance = hypot(dx,dy)
                    val radius = f.start.area.w/2f
                    val normal = ((distance/radius*100-s.inner)/(100-s.inner-s.outer)).coerceIn(0f,1f)
                    val strength = when (s.curve) { 1 -> normal*normal; 2 -> sqrt(normal); else -> normal }
                    val scale = (strength*s.gain/100).coerceAtMost(1f)*32767/distance.coerceAtLeast(.001f)
                    axes[i*2] = (dx*scale*(if (s.invertX) -1 else 1)).roundToInt()
                    axes[i*2+1] = (dy*scale*(if (s.invertY) -1 else 1)).roundToInt()
                    if (f.click || (s.click == 2 && now-f.time >= 450)) mask = mask or (64 shl i)
                }
                LT, RT -> {
                    val i = if (f.code == LT) 0 else 1
                    val pressure = if (!config.sticks[i].analogue) 255 else ((f.y-f.oy)*255/80).roundToInt().coerceIn(0,255)
                    triggers[i] = max(triggers[i],pressure)
                }
                else -> {
                    mask = mask or f.code
                    if (now < f.until) mask = mask or f.previous
                }
            }
        }
        if (mask and 3 == 3) mask = mask and 3.inv()
        if (mask and 12 == 12) mask = mask and 12.inv()
        val bytes = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        bytes.putShort(mask.toShort()).put(triggers[0].toByte()).put(triggers[1].toByte())
        axes.forEach { bytes.putShort(it.toShort()) }
        return bytes.array()
    }
}
