package com.cossa.remoteplay

import org.junit.Assert.*
import org.junit.Test

class QualityTest {
    @Test fun fiveModesAndRights() {
        val s=Ui(network=true,page=Page.SETTINGS,tuning=4,permissions=7,video=Quality(supported=63))
        assertEquals(s,s.changeVideo(Action.PROFILE,4))
        val allowed=s.copy(permissions=39)
        for (i in 0..4) assertEquals(i,allowed.changeVideo(Action.PROFILE,i).video.preferred)
        assertEquals(allowed,allowed.changeVideo(Action.PROFILE,5))
        val q=allowed.changeVideo(Action.RATE,12).video
        assertEquals(0x40061003,q.word(3,false,false))
        assertEquals("720p30",q.copy(applied=0x640).active)
        assertEquals(1,allowed.changeVideo(Action.PROFILE,-1).video.trial)
    }

    @Test fun hevcSets() {
        val data=byteArrayOf(0,0,1,64,1,0,0,1,66,1,0,0,1,68,1,0,0,1,38,1)
        val csd=headers(data,data.size,true).single()
        assertEquals(18,csd.remaining())
        assertEquals(68,csd.get(16).toInt())
        assertTrue(runCatching { headers(data,10,true) }.isFailure)
    }
}
