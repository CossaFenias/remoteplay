package com.cossa.remoteplay

import android.content.Context
import android.hardware.display.DisplayManager
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// A half-turn in landscape may change neither width nor height.
@Composable
internal fun displayRotation(): Int {
    val view = LocalView.current
    var angle by remember { mutableIntStateOf(view.display?.rotation ?: 0) }
    DisposableEffect(view) {
        val manager = view.context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayChanged(id: Int) { angle=view.display?.rotation ?: 0 }
            override fun onDisplayAdded(id: Int) = Unit
            override fun onDisplayRemoved(id: Int) = Unit
        }
        manager.registerDisplayListener(listener,null)
        onDispose { manager.unregisterDisplayListener(listener) }
    }
    return angle
}

@Composable
internal fun BoxScope.RestoreTouch(session: DemoSession,board: Board) {
    val v = board.s.view
    val area = if (v.locked) Modifier.fillMaxSize() else Modifier.align(Alignment.TopStart).size(96.dp,72.dp)
    val label = board.t(if (v.locked) "deskUnlock" else "deskRestore")
    Box(area.semantics { contentDescription=label }.pointerInput(v.locked,v.double) {
        fun wake() = session.act(Action.DESK,Desk.WAKE.ordinal)
        when {
            v.locked -> detectTapGestures(onLongPress={ wake() })
            v.double -> detectTapGestures(onDoubleTap={ wake() })
            else -> detectTapGestures(onTap={ wake() })
        }
    })
}
