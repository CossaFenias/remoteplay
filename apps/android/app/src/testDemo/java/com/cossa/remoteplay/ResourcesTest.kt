package com.cossa.remoteplay

import org.junit.Assert.*
import org.junit.Test

class ResourcesTest {
    @Test fun pressureAndRestoration() {
        val meter=Sampler()
        repeat(2) { meter.sample(100,90,false,false,false) }
        assertFalse(meter.automatic)
        meter.sample(120,90,false,false,false)
        assertTrue(meter.automatic)
        repeat(5) { meter.sample(100,10,false,false,false) }
        assertTrue(meter.automatic)
        meter.sample(100,10,false,false,false)
        assertFalse(meter.automatic)
        repeat(2) { meter.sample(100,10,false,false,false) }
        val sample=meter.sample(110,10,true,false,false)
        assertTrue(meter.automatic)
        assertEquals(120,sample.peak)
        assertEquals(100,sample.tail)
        val s=Ui(network=true,automaticLite=true,hudStyle=HudStyle(refresh=250))
        assertTrue(s.lowDelay)
        assertFalse(s.copy(desktop=true).lowDelay)
        assertEquals(2000,s.metricDelay)
        assertEquals(250,s.copy(effort=Effort.NORMAL).metricDelay)
        assertEquals(5000,s.copy(hudStyle=HudStyle(refresh=5000)).metricDelay)
    }

    @Test fun boundedTimes() {
        val q=FrameTimes()
        repeat(33) { q.add(it.toLong(),it*1000L) }
        assertNull(q.remove(0))
        assertEquals(32000L,q.remove(32))
        assertNull(q.remove(32))
        q.clear()
        assertFalse(q.pending)
    }

    @Test fun decodeFailureAndRetry() {
        val names=List(12) { if(it==1 || it==0 || it==7) "device" else null }
        val plan=DecoderPlan(names,List(12) { "cpu" })
        plan.reset(0)
        assertNull(plan.name(3))
        plan.reject(7)
        assertEquals(2,plan.mask and 2)
        plan.reject(1)
        assertEquals(33,plan.mask)
        plan.reject(0)
        assertEquals(32,plan.mask)
        assertTrue(plan.soft(5))
        assertFalse(plan.reset(0))
        assertTrue(plan.reset(1))
        assertEquals(2,plan.mask and 2)
        assertFalse(plan.limited)
        assertEquals("softwareWarn",Quality(applied=0x625,software=true).warning)
        val s=Ui(page=Page.SETTINGS,tuning=4,permissions=1,video=Quality(applied=0x640))
        assertEquals(1,s.changeVideo(Action.PROFILE,-1).video.trial)
        assertEquals(s,s.changeVideo(Action.PROFILE,5))
    }

    @Test fun measuredCodecChoice() {
        for (delay in listOf(9,19)) {
            val contest=CodecTrial()
            repeat(74) { assertFalse(contest.observe(7,15_000_000,130)) }
            assertTrue(contest.observe(7,15_000_000,130))
            assertEquals(128,contest.excluded)
            repeat(75) { contest.observe(1,delay*1_000_000L,2) }
            assertEquals(delay*1000,contest.avc)
            assertEquals(15000,contest.hevc)
            assertEquals(if(delay==9) 128 else 0,contest.excluded)
        }
    }
}
