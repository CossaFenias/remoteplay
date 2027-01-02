package com.cossa.remoteplay

import org.junit.Assert.*
import org.junit.Test

class DesktopTest {
    @Test fun barsStretchAndCrop() {
        val fit=VideoFrame(1000,600,0)
        assertNull(fit.point(500f,0f))
        assertEquals(32768 to 32768,fit.point(500f,300f))
        assertNull(VideoFrame(2000,900,0).point(10f,450f))
        assertEquals(0 to 0,VideoFrame(1000,600,1).point(0f,0f))
        assertEquals(65535 to 65535,VideoFrame(1000,600,1).point(1000f,600f))
        assertTrue(VideoFrame(1000,600,2).point(0f,0f)!!.first in 1900..2200)
        assertTrue(VideoFrame(2000,900,2).point(0f,0f)!!.second in 6500..6600)
    }

    @Test fun pointerAndKeyboard() {
        val log=mutableListOf<ByteArray>()
        val input=DesktopInput(VideoFrame(1000,600,0),false) { log.add(it) }
        input.down(0,0f,0f,0,MOUSE_LEFT)
        input.down(1,40f,150f,10)
        input.move(1,65f,160f)
        assertEquals(1,log.last()[0].toInt())
        assertEquals(25,log.last()[4].toInt())
        assertEquals(1,log.last()[1].toInt())
        input.up(1,150)
        input.up(0,151)
        input.down(2,0f,0f,160,17)
        input.down(3,0f,0f,165,18)
        input.down(4,0f,0f,170,16)
        input.down(5,0f,0f,174,123)
        val stroke=log.single { it[0].toInt()==3 }
        assertEquals(7,stroke[2].toInt())
        assertEquals(123,stroke[3].toInt())
        input.reset()
        assertArrayEquals(ByteArray(12),log.last())
        input.sendText("Á🌍")
        assertEquals(2,log.count { it[0].toInt()==4 })
        input.snapshot()
        assertArrayEquals(ByteArray(12),log.last())
    }

    @Test fun absoluteTap() {
        val log=mutableListOf<ByteArray>()
        val input=DesktopInput(VideoFrame(1000,600,0),true) { log.add(it) }
        input.down(1,20f,1f,0)
        input.up(1,40)
        assertTrue(log.isEmpty())
        input.down(1,500f,300f,50)
        input.up(1,100)
        assertEquals(1,log.count { it[1].toInt()==1 })
        assertArrayEquals(ByteArray(12),log.last())
    }

    @Test fun visibilityPolicy() {
        val off=ViewOptions()
        assertEquals(off,off.afterIdle(60000,false))
        val hide=off.copy(idle=2,keyboard=true)
        assertEquals(hide,hide.afterIdle(9999,false))
        assertEquals(hide,hide.afterIdle(10000,true))
        val hidden=hide.afterIdle(10000,false)
        assertTrue(hidden.hidden && !hidden.locked && !hidden.keyboard)
        assertTrue(off.copy(idle=1).afterIdle(10000,false).dim)
        val model=Ui(view=hidden)
        assertFalse(model.desktopAction(Desk.WAKE).view.hidden)
        assertFalse(model.desktopAction(Desk.SHORTCUT).view.shortcut)
        assertTrue(model.desktopAction(Desk.RESTORE).view.double)
    }

    @Test fun isolation() {
        val s=DemoSession(Ui(network=true,page=Page.VIDEO,paired=true,firstFrame=true,permissions=15))
        val layout=s.ui.layout
        fun act(d: Desk) = s.act(Action.DESK,d.ordinal)
        assertTrue(s.ui.playing && !s.ui.controlling && !s.ui.view.hidden)
        act(Desk.MODE)
        assertTrue(s.ui.controlling && !s.ui.playing)
        assertFalse(s.ui.copy(permissions=7).controlling)
        assertFalse(s.ui.copy(focused=false).controlling)
        act(Desk.HIDE)
        assertTrue(s.ui.controlling && s.ui.view.hidden)
        s.act(Action.BACK)
        assertTrue(s.ui.canRender && s.ui.canListen && !s.ui.controlling && !s.ui.playing)
        act(Desk.LOCK)
        assertTrue(!s.ui.controlling && !s.ui.playing && s.ui.view.locked)
        act(Desk.WAKE)
        act(Desk.MODE)
        assertTrue(s.ui.playing && !s.ui.controlling)
        assertEquals(layout,s.ui.layout)
    }
}
