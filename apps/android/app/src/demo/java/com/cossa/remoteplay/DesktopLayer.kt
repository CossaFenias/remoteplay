package com.cossa.remoteplay

import android.os.SystemClock.uptimeMillis
import android.view.MotionEvent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*

private class DesktopLink(frame: VideoFrame, absolute: Boolean): InputPipe(-16) {
    val input: DesktopInput = DesktopInput(frame,absolute) {
        if (!offer(it)) reset()
    }
    override fun reset() {
        clear()
        input.reset()
    }
}

@Composable
private fun TextEntry(board: Board, input: DesktopInput, factor: Float) {
    var text by remember(input) { mutableStateOf("") }
    val style = TextStyle(color=Color.White,fontSize=(14*factor).sp)
    Row(Modifier.offset((24*factor).dp,(68*factor).dp).background(Color(Tokens.panel),RoundedCornerShape(8.dp))) {
        BasicTextField(text,{ if (it.length<=24) text=it },Modifier.width((500*factor).dp)
            .padding(12.dp),textStyle=style,singleLine=true,cursorBrush=SolidColor(Color.White),
            decorationBox={ inner ->
                if (text.isEmpty()) BasicText(board.t("deskTextHint"),style=style.copy(color=Color.LightGray))
                inner()
            })
        BasicText(board.t("deskSend"),Modifier.background(Color(Tokens.primary)).clickable {
            input.sendText(text)
            text=""
        }.padding(12.dp),style)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopLayer(board: Board, session: DemoSession, scale: Float, factor: Float) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val v = board.s.view
    val link = remember(size,scale,v.absolute,v.fit,board.s.usb,board.s.sources.current) {
        DesktopLink(VideoFrame(size.width,size.height,v.fit,board.s.sources.current),v.absolute)
    }
    val input = link.input
    val menus = remember(link) { mutableMapOf<Int,Target>() }
    val dx = (size.width-board.w*scale)/2f
    val dy = (size.height-board.h*scale)/2f
    LaunchedEffect(link) {
        launch { link.send() }
        while (isActive) {
            input.snapshot()
            delay(48)
        }
    }
    Box(Modifier.fillMaxSize().onSizeChanged { size=it }.pointerInteropFilter { event ->
        val i = event.actionIndex
        val id = event.getPointerId(i)
        val x = event.getX(i)
        val y = event.getY(i)
        val bx = (x-dx)/scale
        val by = (y-dy)/scale
        val now = uptimeMillis()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val target = board.targets.firstOrNull { it.area.contains(bx,by) }
                if (target!=null) menus[id]=target
                else if (!v.text) {
                    val code = board.deskKeys.firstOrNull { it.area.contains(bx,by) }?.code
                    if (!v.keyboard || code!=null) input.down(id,x,y,now,code)
                }
            }
            MotionEvent.ACTION_MOVE -> for (n in 0 until event.pointerCount)
                input.move(event.getPointerId(n),event.getX(n),event.getY(n))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                input.up(id,now)
                menus.remove(id)?.let {
                    if (it.area.contains(bx,by)) {
                        link.reset()
                        menus.clear()
                        session.act(it.action,it.value)
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> { menus.clear(); link.reset() }
        }
        true
    })
    if (v.text) Box(Modifier.fillMaxSize()) { TextEntry(board,input,factor) }
}
