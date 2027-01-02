package com.cossa.remoteplay

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class GamepadTest {
    private val zones = listOf(Zone(Area(10,10,60,60),LEFT),Zone(Area(140,10,60,60),RIGHT),
        Zone(Area(0,100,30,30),LT), Zone(Area(50,100,30,30),RT),
        Zone(Area(100,100,30,30),4096),Zone(Area(130,100,30,30),8192),
        Zone(Area(180,100,60,60),CROSS))
    private val floating = Stick(floating=true,analogue=true)
    private fun TouchPad.press(id: Int,x: Int,y: Int,now: Long = 0) =
        down(id.toLong(),x.toFloat(),y.toFloat(),120f,now)
    private fun TouchPad.value(offset: Int, now: Long = 0) =
        ByteBuffer.wrap(report(now)).order(ByteOrder.LITTLE_ENDIAN).getShort(offset).toInt()

    @Test fun fiveFingers() {
        val p = TouchPad(Controls(listOf(floating,floating),split=60),zones)
        p.press(9,-15,5)
        p.press(2,120,5)
        p.press(30,110,115)
        p.press(4,145,115)
        p.press(7,15,115)
        p.press(0,90,50)
        assertEquals(5,p.fingers.size)
        assertEquals(0,p.value(4))
        p.move(9,300f,5f,2)
        p.move(2,-10f,5f,2)
        p.move(7,15f,155f,2)
        assertEquals(32767,p.value(4))
        assertEquals(-32767,p.value(8))
        assertEquals(12288,p.value(0))
        assertEquals(128,p.report(2)[2].toInt() and 255)
        p.move(9,0f,5f,3)
        assertTrue(p.value(4) in 13000..16000)
        p.up(2,5)
        assertEquals(0,p.value(8))
        assertNotEquals(0,p.value(4))
        p.cancel()
        assertArrayEquals(ByteArray(12),p.report(6))
    }

    @Test fun fixedAndMixed() {
        val p = TouchPad(Controls(listOf(Stick(click=1),floating.copy(click=2,invertX=true))),zones)
        p.press(0,90,20)
        assertTrue(p.fingers.isEmpty())
        p.press(1,40,40)
        p.up(1,30)
        p.press(3,40,40,100)
        p.press(4,130,80,100)
        p.move(4,250f,80f,102)
        assertEquals(-32767,p.value(8))
        assertEquals(64,p.value(0,549))
        assertEquals(192,p.value(0,550))
        p.press(5,12,110)
        assertEquals(255,p.report(551)[2].toInt() and 255)
        p.move(3,110f,110f,552)
        assertEquals(192,p.value(0,552))
        assertTrue(p.value(6)<0)
    }

    @Test fun tuningAndSticks() {
        var model = Ui(tuning=1)
        for (i in 0..9) model = model.adjust(i)
        val s = model.controls.sticks.first()
        assertEquals(Stick(),model.controls.sticks.last())
        assertTrue(s.floating && s.invertX && s.invertY && s.analogue)
        assertEquals(125,s.radius)
        val p = TouchPad(model.controls,zones)
        p.press(8,2,3)
        p.move(8,5f,3f,1)
        assertEquals(0,p.value(4))
        p.move(8,18.5f,3f,2)
        assertTrue(p.value(4) in -10241..-10239)
        p.move(8,2f,32f,3)
        assertEquals(32767,p.value(6))
        val face = TouchPad(Controls(),listOf(Zone(Area(0,0,90,90),FACE)))
        face.press(1,45,80)
        assertEquals(4096,face.value(0))
        face.move(1,45f,5f,2)
        assertEquals(-32768,face.value(0))
    }

    @Test fun slidesAndDirections() {
        for (mode in 0..2) {
            val p = TouchPad(Controls(slide=mode),zones)
            p.press(4,116,110)
            assertEquals(4096,p.value(0))
            p.move(4,145f,115f,10)
            assertEquals(listOf(8192,12288,4096)[mode],p.value(0,11))
            assertEquals(if (mode==2) 4096 else 8192,p.value(0,71))
            p.up(4,72)
            p.press(5,235,102)
            assertEquals(9,p.value(0,73))
            p.up(5,74)
            assertArrayEquals(ByteArray(12),p.report(75))
        }
    }
}
