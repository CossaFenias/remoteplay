package com.cossa.remoteplay

import android.os.SystemClock.uptimeMillis
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlin.math.hypot

private val nextPad = AtomicInteger()

private class PadLink(val pad: TouchPad): InputPipe(-13) {
    var revision by mutableIntStateOf(0)
    private var last = ByteArray(12)
    private var sent = 0L
    fun refresh(now: Long) {
        val bytes = pad.report(now)
        if (last.contentEquals(bytes) && now-sent < 48) return
        if (!offer(bytes)) {
            reset()
            return
        }
        last = bytes
        sent = now
    }
    override fun reset() {
        pad.cancel()
        clear()
        last = ByteArray(12)
        offer(last)
        revision++
    }
}

internal abstract class InputPipe(private val opcode: Int) {
    private val queue = Channel<Pair<Long,ByteArray>>(32)
    protected fun clear() { while (queue.tryReceive().isSuccess) Unit }
    protected fun offer(bytes: ByteArray) = queue.trySend(uptimeMillis() to bytes).isSuccess
    abstract fun reset()

    suspend fun send() = withContext(Dispatchers.IO) {
        val empty = ByteArray(0)
        while (isActive) {
            val id = nextPad.incrementAndGet()
            try {
                if (WifiNative.step(opcode,id,empty) == 1L) {
                    while (isActive) {
                        val (timestamp,state) = queue.receive()
                        if (!isActive || uptimeMillis()-timestamp >= 200) break
                        if (WifiNative.step(-14,id,state) != 1L) break
                    }
                }
            } finally {
                WifiNative.step(-15,id,empty)
            }
            withContext(Dispatchers.Main) { reset() }
            delay(300)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun GameLayer(board: Board, session: DemoSession, scale: Float) {
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val c = board.s.controls
    val link = remember(viewport,scale,board.s.usb,c,board.zones) { PadLink(TouchPad(c,board.zones)) }
    val pad = link.pad
    val menus = remember(link) { mutableMapOf<Long,Target>() }
    val dx = (viewport.width-board.w*scale)/2f
    val dy = (viewport.height-board.h*scale)/2f
    LaunchedEffect(link) {
        launch { link.send() }
        while (isActive) {
            link.refresh(uptimeMillis())
            delay(16)
        }
    }
    Canvas(Modifier.fillMaxSize().onSizeChanged { viewport = it }.pointerInteropFilter { event ->
        val now = uptimeMillis()
        val index = event.actionIndex
        fun x(i: Int) = (event.getX(i)-dx)/scale
        fun y(i: Int) = (event.getY(i)-dy)/scale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val id = event.getPointerId(index).toLong()
                val menu = board.targets.firstOrNull { it.area.contains(x(index),y(index)) }
                if (menu != null) menus[id] = menu
                else pad.down(id,x(index),y(index),(viewport.width*c.split/100f-dx)/scale,now)
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount)
                pad.move(event.getPointerId(i).toLong(),x(i),y(i),now)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = event.getPointerId(index).toLong()
                pad.up(id,now)
                menus.remove(id)?.let {
                    if (it.area.contains(x(index),y(index))) {
                        link.reset()
                        session.act(it.action,it.value)
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> { menus.clear(); link.reset() }
        }
        link.revision++
        link.refresh(now)
        true
    }) {
        // Read the revision in the draw phase only. Video never recomposes per move.
        @Suppress("UNUSED_VARIABLE") val revision = link.revision
        for (f in pad.fingers.values) {
            val layout = board.s.layout
            val alpha = layout.opacity*layout.part(f.start.code).opacity/10000f
            if (f.code < 0) {
                val center = Offset(dx+scale*f.ox,dy+scale*f.oy)
                val radius = f.start.area.w*scale/2f
                val delta = Offset(f.x-f.ox,f.y-f.oy)
                val length = hypot(delta.x,delta.y).coerceAtLeast(f.start.area.w/2f)
                drawCircle(Color(0xb0101c30),radius,center,alpha=alpha)
                if (!board.s.lite) drawCircle(Color(0xff899ab2),radius,center,alpha=alpha,style=Stroke(scale))
                drawCircle(Color(0xff8bb8ff),radius*.4f,center+delta*(radius*.6f/length),alpha=alpha)
            } else if (f.code != 0) {
                drawCircle(Color(0x8099d6ff),14*scale,Offset(dx+scale*f.x,dy+scale*f.y),alpha=alpha)
            }
        }
    }
}
