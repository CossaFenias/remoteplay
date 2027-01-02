package com.cossa.remoteplay

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer

class SourcesTest {
    @Test fun selectionAndLoss() {
        fun packet(epoch:Int,id:Int)=ByteBuffer.allocate(396).putInt(epoch).putInt(id).putInt(0)
            .putInt(7).putInt(3).putShort(900).putShort(1200).array()
        val s=Ui(network=true,page=Page.SETTINGS,tuning=5,permissions=7,
            sources=Sources().snapshot(packet(0,0),0))
        assertEquals(s,s.chooseSource(7))
        val pending=s.copy(permissions=23).chooseSource(7).sources
        assertEquals(7,pending.pending)
        val changed=pending.snapshot(packet(1,7),7)
        assertEquals(0,changed.pending)
        assertEquals(900,changed.current?.width)
        val lost=changed.snapshot(packet(2,-1),0)
        assertTrue(lost.lost)
        assertEquals(lost,lost.snapshot(packet(1,7),0))
    }

    @Test fun portraitSource() {
        val origin=Origin(2,1,900,1200)
        val fit=VideoFrame(800,600,0,origin)
        assertEquals(450,fit.w)
        assertNull(fit.point(100f,300f))
        assertEquals(800,VideoFrame(800,600,1,origin).w)
        val crop=VideoFrame(800,600,2,origin)
        assertTrue(crop.h>600)
        assertEquals(32768 to 32768,crop.point(400f,300f))
    }
}
