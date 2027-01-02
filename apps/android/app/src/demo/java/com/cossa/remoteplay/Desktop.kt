package com.cossa.remoteplay

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

internal enum class Desk {
    OPTIONS, MODE, POINTER, FIT, SHORTCUT, RESTORE, IDLE, HIDE, LOCK, WAKE, KEYBOARD, TEXT
}

internal data class ViewOptions(
    val absolute: Boolean = false, val fit: Int = 0, val shortcut: Boolean = true,
    val double: Boolean = false, val idle: Int = 0,
    val hidden: Boolean = false, val locked: Boolean = false, val dim: Boolean = false,
    val keyboard: Boolean = false, val text: Boolean = false
) {
    fun afterIdle(elapsed: Long, touching: Boolean): ViewOptions {
        if (touching || elapsed<10000 || hidden || text) return this
        return when (idle) {
            1 -> copy(dim=true)
            2 -> clear().copy(hidden=true)
            else -> this
        }
    }
    fun clear() = copy(hidden=false,locked=false,dim=false,keyboard=false,text=false)
}

internal fun Ui.desktopAction(action: Desk): Ui {
    val v = view
    return when (action) {
        Desk.OPTIONS -> copy(tuning=3)
        Desk.MODE -> copy(desktop=!desktop,view=v.clear())
        Desk.POINTER -> copy(view=v.copy(absolute=!v.absolute))
        Desk.FIT -> copy(view=v.copy(fit=(v.fit+1)%3))
        Desk.SHORTCUT -> copy(view=v.copy(shortcut=!v.shortcut))
        Desk.RESTORE -> copy(view=v.copy(double=!v.double))
        Desk.IDLE -> copy(view=v.copy(idle=(v.idle+1)%3))
        Desk.HIDE, Desk.LOCK -> copy(page=Page.VIDEO,tuning=-1,
            view=v.clear().copy(hidden=true,locked=action==Desk.LOCK))
        Desk.WAKE -> copy(view=v.clear())
        Desk.KEYBOARD -> copy(view=v.copy(keyboard=!v.keyboard,text=false))
        Desk.TEXT -> copy(view=v.copy(text=!v.text,keyboard=false))
    }
}

// Same rounded surface dimensions for painting and inverse pointer mapping.
internal data class VideoFrame(val width: Int,val height: Int,val fit: Int,val source:Origin?=null) {
    private val sw=source?.width?.toFloat() ?: 16f
    private val sh=source?.height?.toFloat() ?: 9f
    private val ratio = if (fit==2) max(width/sw,height/sh) else min(width/sw,height/sh)
    val w = if (fit==1) width else (sw*ratio).roundToInt().coerceAtLeast(1)
    val h = if (fit==1) height else (sh*ratio).roundToInt().coerceAtLeast(1)
    fun point(x: Float,y: Float): Pair<Int,Int>? {
        val u = (x-(width-w)/2f)/w
        val v = (y-(height-h)/2f)/h
        if (u !in 0f..1f || v !in 0f..1f) return null
        return (u*65535).roundToInt() to (v*65535).roundToInt()
    }
}

internal data class DeskKey(val area: Area,val code: Int)
internal const val MOUSE_LEFT = -1
internal const val MOUSE_RIGHT = -2
internal const val WHEEL_UP = -3
internal const val WHEEL_DOWN = -4

/** One pointer can move while other IDs hold buttons or modifiers. */
internal class DesktopInput(private val frame: VideoFrame,private val absolute: Boolean,
    private val emit: (ByteArray)->Unit) {
    private val held = mutableMapOf<Int,Int>()
    private var moving = -1
    private var lastX = 0f
    private var lastY = 0f
    private var originX = 0f
    private var originY = 0f
    private var drag = false
    private var start = 0L
    private var point: Pair<Int,Int>? = null
    private var sticky = 0
    private var used = false
    private fun modifier(code: Int) = when (code) { 17 -> 1; 18 -> 2; 16 -> 4; else -> 0 }

    private fun report(kind: Int=0,key: Int=0,x: Int=0,y: Int=0,click: Boolean=false) {
        var buttons = if (click) 1 else 0
        var mods = if (kind==3) sticky else 0
        for (code in held.values) {
            if (code==MOUSE_LEFT) buttons = buttons or 1
            if (code==MOUSE_RIGHT) buttons = buttons or 2
            mods = mods or modifier(code)
        }
        val payload = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        payload.put(kind.toByte()).put(buttons.toByte()).put(mods.toByte()).put(key.toByte())
        emit(payload.putInt(x).putInt(y).array())
    }

    fun snapshot() = report()
    fun reset() {
        held.clear()
        moving = -1
        sticky = 0
        used = false
        point = null
        snapshot()
    }
    fun down(id: Int,x: Float,y: Float,now: Long,code: Int?=null) {
        if (code!=null) {
            val bit = modifier(code)
            when {
                bit!=0 -> {
                    if (held.values.none { modifier(it)!=0 }) used=false
                    held[id]=code
                    snapshot()
                }
                code==MOUSE_LEFT || code==MOUSE_RIGHT -> {
                    held[id]=code
                    snapshot()
                }
                code==WHEEL_UP || code==WHEEL_DOWN -> report(5,x=if (code==WHEEL_UP) 120 else -120)
                else -> {
                    used=true
                    report(3,key=code)
                    sticky=0
                    snapshot()
                }
            }
        } else if (moving<0) {
            point=frame.point(x,y)
            if (absolute && point==null) return
            moving=id
            lastX=x
            lastY=y
            originX=x
            originY=y
            start=now
            drag=false
            if (absolute) point?.let { report(2,x=it.first,y=it.second) }
        }
    }
    fun move(id: Int,x: Float,y: Float) {
        if (moving!=id) return
        if (hypot(x-originX,y-originY)>8f) drag=true
        if (absolute) {
            point=frame.point(x,y)
            point?.let { report(2,x=it.first,y=it.second) }
        } else {
            val dx=(x-lastX).roundToInt().coerceIn(-4096,4096)
            val dy=(y-lastY).roundToInt().coerceIn(-4096,4096)
            if (dx!=0 || dy!=0) report(1,x=dx,y=dy)
            lastX+=dx
            lastY+=dy
        }
    }
    fun up(id: Int,now: Long) {
        val key=held.remove(id)
        if (key!=null) {
            if (!used) sticky=sticky xor modifier(key)
            snapshot()
        }
        if (moving!=id) return
        moving=-1
        if (!drag && now-start<300 && held.values.none { it<0 }) {
            if (absolute) point?.let { report(2,x=it.first,y=it.second,click=true) }
            else report(click=true)
            sticky=0
            snapshot()
        }
    }
    fun sendText(text: String) {
        if (text.length>24) return
        reset()
        var index=0
        while (index<text.length) {
            val cp=Character.codePointAt(text,index)
            if (cp !in 0xd800..0xdfff && !Character.isISOControl(cp)) report(4,x=cp)
            index+=Character.charCount(cp)
        }
    }
}
