package com.cossa.remoteplay

import org.junit.Assert.*
import org.junit.Test

class HudTest {
    @Test fun boundedRatesAndStaleSamples() {
        val meter=HudMeter()
        meter.reset(0)
        assertEquals(Readings(),meter.read(999))
        val catalog=ByteArray(12)
        catalog[9]=61
        catalog[11]=13
        meter.update(catalog,900)
        repeat(59) { meter.received(10L+16*it) }
        assertEquals(Readings(60,59,12),meter.read(1000))
        assertEquals(Readings(null,0,null,true),meter.read(2700))
        meter.reset(3000)
        meter.update(ByteArray(12),3000)
        assertEquals(Readings(),meter.read(3000))
        assertEquals(listOf(0,1,1,2,2,3),listOf(30,31,60,61,100,101).map { Readings(ping=it).grade })
    }

    @Test fun independentControlsAndTiming() {
        val start=Ui(network=true,page=Page.SETTINGS,tuning=6,paired=true,permissions=7,firstFrame=true)
        assertTrue(start.hud)
        assertEquals(Area(14,62,228,40),start.hudStyle.bounds(840,400))
        assertFalse(start.adjustHud(0).hud)
        val intervals=generateSequence(start) { it.adjustHud(7) }.take(20).map { it.hudStyle.refresh }.toSet()
        assertEquals((250..5000 step 250).toSet(),intervals)
        val moving=start.adjustHud(1)
        assertFalse(moving.interactive)
        assertEquals(start,moving.adjustHud(9))
        val style=start.hudStyle.move(1000f,-10f,840,400)
        assertEquals(Area(772,0,228,40),style.bounds(1000,560))
        var changed=start
        for (i in 2..7) {
            val next=changed.adjustHud(i)
            assertNotEquals(changed.hudStyle,next.hudStyle)
            changed=next
        }
        assertEquals(start,changed.adjustHud(8))
    }
}
