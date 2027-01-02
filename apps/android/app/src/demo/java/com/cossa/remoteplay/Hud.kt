package com.cossa.remoteplay

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

internal data class HudStyle(
    val font:Int=13, val color:Int=0, val alpha:Int=100,
    val background:Int=0, val opacity:Int=90, val refresh:Int=1000,
    val x:Int=-1, val y:Int=-1
) {
    fun bounds(width:Int,height:Int):Area {
        val w=228+(font-13).coerceAtLeast(0)*12
        val h=40+(font-13).coerceAtLeast(0)*2
        fun pos(n:Int,span:Int,initial:Int)=if(n<0) initial else (n*span/10000f).roundToInt()
        return Area(pos(x,width-w,14),pos(y,height-h,62),w,h)
    }

    fun move(left:Float,top:Float,width:Int,height:Int):HudStyle {
        val a=bounds(width,height)
        fun fraction(value:Float,span:Int)=(value*10000/span.coerceAtLeast(1)).roundToInt().coerceIn(0,10000)
        return copy(x=fraction(left,width-a.w),y=fraction(top,height-a.h))
    }
}

internal fun Ui.saveHud(prefs:SharedPreferences) {
    val v=hudStyle
    prefs.edit().putBoolean("hud.visible",hud).putInt("hud.font",v.font)
        .putInt("hud.color",v.color).putInt("hud.alpha",v.alpha)
        .putInt("hud.background",v.background).putInt("hud.opacity",v.opacity)
        .putInt("hud.refresh",v.refresh).putInt("hud.x",v.x).putInt("hud.y",v.y).apply()
}

internal fun Ui.restoreHud(prefs:SharedPreferences):Ui {
    val values=prefs.all
    fun read(key:String,default:Int,range:IntRange)=
        (values["hud.$key"] as? Int)?.takeIf { it in range } ?: default
    return copy(hud=values["hud.visible"] as? Boolean ?: true,
        hudStyle=HudStyle(read("font",13,11..17),read("color",0,0..2),read("alpha",100,50..100),
            read("background",0,0..2),read("opacity",90,0..100),read("refresh",1000,250..5000),
            read("x",-1,-1..10000),read("y",-1,-1..10000)))
}

internal fun Ui.adjustHud(index:Int):Ui {
    val style=hudStyle
    if (index==9 && page==Page.VIDEO && tuning==7) return copy(page=Page.SETTINGS,tuning=6)
    if (page!=Page.SETTINGS || tuning!=6) return this
    fun next(n:Int,step:Int,min:Int,max:Int)=if(n+step>max) min else n+step
    return when(index) {
        0 -> copy(hud=!hud)
        1 -> copy(hud=true,page=Page.VIDEO,tuning=7,view=view.clear())
        2 -> copy(hudStyle=style.copy(font=next(style.font,2,11,17)))
        3 -> copy(hudStyle=style.copy(color=(style.color+1)%3))
        4 -> copy(hudStyle=style.copy(alpha=if(style.alpha<=50) 100 else (style.alpha-10).coerceAtLeast(50)))
        5 -> copy(hudStyle=style.copy(background=(style.background+1)%3))
        6 -> copy(hudStyle=style.copy(opacity=if(style.opacity<=0) 100 else (style.opacity-10).coerceAtLeast(0)))
        7 -> copy(hudStyle=style.copy(refresh=next(style.refresh,250,250,5000)))
        8 -> copy(hud=true,hudStyle=HudStyle())
        else -> this
    }
}

internal data class Readings(val capture:Int?=null,val received:Int?=null,val ping:Int?=null,
                             val stalled:Boolean=false) {
    val grade get()=when {
        stalled -> 3
        ping==null -> -1
        ping<=30 -> 0
        ping<=60 -> 1
        ping<=100 -> 2
        else -> 3
    }
}

// Timestamps only. The decoder never publishes Compose state per packet.
internal class HudMeter {
    private val frames=LongArray(128)
    private var count=0
    private var start=0L
    private var last=0L
    private var heartbeat:Long?=null
    private var capture:Int?=null
    private var ping:Int?=null

    @Synchronized fun reset(now:Long) {
        frames.fill(Long.MIN_VALUE)
        count=0
        start=now
        last=now
        heartbeat=null
        capture=null
        ping=null
    }

    @Synchronized fun received(now:Long) {
        frames[count]=now
        count=(count+1)%frames.size
        last=now
    }

    @Synchronized fun update(bytes:ByteArray,now:Long) {
        fun value(offset:Int):Int? {
            val n=((bytes[offset].toInt() and 255) shl 8) or (bytes[offset+1].toInt() and 255)
            return if(n==0) null else n-1
        }
        capture=value(8)
        ping=value(10)
        heartbeat=now
    }

    @Synchronized fun read(now:Long):Readings {
        val stale=now-(heartbeat ?: start)>=1800
        val fps=if(now-start>=1000) frames.count { it>now-1000 && it<=now } else null
        return Readings(if(stale) null else capture,fps,if(stale) null else ping,
            stale || now-last>=1200)
    }
}

@Composable
internal fun HudEffects(session:DemoSession) {
    val s=session.ui
    LaunchedEffect(s.canRender,s.usb,s.sources.epoch) {
        session.meter.reset(SystemClock.elapsedRealtime())
        session.update(session.ui.copy(readings=Readings()))
    }
    LaunchedEffect(s.canRender,s.usb,s.sources.epoch,s.hudStyle.refresh) {
        if (!s.canRender) return@LaunchedEffect
        while (isActive) {
            delay(s.hudStyle.refresh.coerceIn(250,5000).toLong())
            val latest=session.ui
            if (latest.canRender && latest.sources.epoch==s.sources.epoch && latest.usb==s.usb) {
                session.update(latest.copy(readings=session.meter.read(SystemClock.elapsedRealtime())))
            }
        }
    }
}
