package com.cossa.remoteplay

import android.view.MotionEvent
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.roundToInt

// The canvas transform and the touch region always come from the same rectangle.
internal class Parts(private val board: Board) {
    private var open = false
    fun end() {
        if (open) board.layer { it.restore() }
        open = false
        board.partAlpha=255
    }
    fun begin(a: Area, code: Int) {
        end()
        val layout = board.s.layout
        val part = layout.part(code)
        val b = part.bounds(a,board.w,board.h)
        if (!part.hidden) board.zones += Zone(b,code)
        val alpha = if (part.hidden) 0 else (255*layout.opacity*part.opacity/10000)
        if (board.s.lite) board.partAlpha=alpha
        if (a==b && (alpha==255 || board.s.lite)) return
        open = true
        board.layer { canvas ->
            if (alpha==0) {
                canvas.save()
                canvas.clipRect(0,0,0,0)
            } else {
                if (alpha==255 || board.s.lite) canvas.save() else canvas.saveLayerAlpha(b.x-2f,b.y-2f,b.x+b.w+2f,b.y+b.h+2f,alpha)
                canvas.translate(b.x.toFloat(),b.y.toFloat())
                canvas.scale(b.w.toFloat()/a.w,b.h.toFloat()/a.h)
                canvas.translate(-a.x.toFloat(),-a.y.toFloat())
            }
        }
    }
}

internal val previewArea = Area(24,89,486,237)

internal fun Board.livePreview(e: LayoutEdit) {
    val model = e.draft.applyTo(s).copy(page=Page.VIDEO,firstFrame=true)
    val preview = Board(model.copy(controls=model.controls.copy(sticks=model.controls.sticks.map {
        it.copy(floating=false)
    })),false,false,fonts)
    preview.pad(model.pad,false)
    val a = previewArea
    val sx = a.w.toFloat()/preview.w
    val sy = a.h.toFloat()/preview.h
    layer { c ->
        c.save()
        c.translate(a.x.toFloat(),a.y.toFloat())
        c.clipRect(0,0,a.w,a.h)
        c.scale(sx,sy)
        preview.paint(c)
        c.restore()
    }
    if (e.grid) {
        for (i in 1..39) {
            box(a.x+i*a.w/40,a.y,1,a.h,0x38ffffff,0,0)
            box(a.x,a.y+i*a.h/40,a.w,1,0x38ffffff,0,0)
        }
    }
    for ((rect,code) in preview.zones) {
        val b = Area(a.x+(rect.x*sx).roundToInt(),a.y+(rect.y*sy).roundToInt(),
            (rect.w*sx).roundToInt(),(rect.h*sy).roundToInt())
        zones += Zone(b,code)
        if (code==e.selected) {
            box(b,0,link,4)
            for (x in listOf(b.x,b.x+b.w)) for (y in listOf(b.y,b.y+b.h))
                box(x-3,y-3,7,7,link,0,2)
        }
    }
}

internal class EditGesture(private val session: DemoSession) {
    private var startX = 0f
    private var startY = 0f
    private var originX = 0f
    private var originY = 0f
    private var radius = 0f
    private var initial = 100
    private var handle = false
    private var pinching = false
    private var before: LayoutEdit? = null

    fun down(zones: List<Zone>, x: Float, y: Float) {
        val editor = session.ui.editor ?: return
        fun edge(a: Area) = minOf(kotlin.math.abs(x-a.x),kotlin.math.abs(x-a.x-a.w)) <= 7 &&
            minOf(kotlin.math.abs(y-a.y),kotlin.math.abs(y-a.y-a.h)) <= 7
        val corner = zones.firstOrNull { it.code==editor.selected && edge(it.area) }
        val zone = corner ?: zones.lastOrNull { it.area.contains(x,y) } ?: return
        before = editor
        handle = corner!=null
        pinching = false
        startX=x
        startY=y
        originX=zone.area.x+zone.area.w/2f
        originY=zone.area.y+zone.area.h/2f
        radius=hypot(x-originX,y-originY).coerceAtLeast(1f)
        initial=editor.draft.part(zone.code).size
        session.editLayout { copy(selected=zone.code,baseline=draft,global=false) }
    }
    fun pinch(distance: Float) {
        if (before==null) return
        pinching = true
        radius = distance.coerceAtLeast(1f)
        initial = session.ui.editor?.part?.size ?: 100
    }
    fun move(x: Float,y: Float,distance: Float? = null) {
        if (before==null) return
        if (pinching || handle) {
            val span = if (pinching) distance ?: return else hypot(x-originX,y-originY)
            session.act(Action.SIZE,(initial*span/radius).roundToInt())
        } else {
            val a = previewArea
            session.editLayout { move((originX+x-startX-a.x)*10000/a.w,(originY+y-startY-a.y)*10000/a.h) }
        }
    }
    fun finish(cancel: Boolean) {
        val old = before ?: return
        session.editLayout { if (cancel) old else copy(baseline=null) }
        before=null
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun PreviewTouch(board: Board,session: DemoSession,factor: Float,scale: Float) {
    val a = previewArea
    val gesture = remember(session,scale) { EditGesture(session) }
    DisposableEffect(gesture) { onDispose { gesture.finish(true) } }
    Box(Modifier.offset((a.x*factor).dp,(a.y*factor).dp).size((a.w*factor).dp,(a.h*factor).dp)
        .pointerInteropFilter { event ->
            val x = a.x+event.x/scale
            val y = a.y+event.y/scale
            val span = if (event.pointerCount==2) hypot(event.x-event.getX(1),event.y-event.getY(1))/scale else null
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> gesture.down(board.zones,x,y)
                MotionEvent.ACTION_POINTER_DOWN -> span?.let(gesture::pinch)
                MotionEvent.ACTION_MOVE -> gesture.move(x,y,span)
                MotionEvent.ACTION_CANCEL -> gesture.finish(true)
                MotionEvent.ACTION_UP -> gesture.finish(false)
            }
            true
        })
}
