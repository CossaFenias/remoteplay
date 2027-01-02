package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class LayoutTest {
    private val live = Ui(network=true,page=Page.SETTINGS,paired=true,permissions=7,firstFrame=true)
    private val sample = Layout("Racing","Game 1",true,45,true,false,
        parts=mapOf(LEFT to Placement(2200,7400,118,80),4096 to Placement(hidden=true)))

    @Test fun profiles() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("profileTest",0)
        prefs.edit().clear().commit()
        val store = LayoutStore(prefs)
        assertTrue(store.save(sample,""))
        assertFalse(store.save(sample.copy(name="RACING"),""))
        assertEquals(sample,LayoutStore(prefs).active())
        val visual = RuntimeEnvironment.getApplication().getSharedPreferences("layoutVisual",0)
        sample.applyTo(live).saveControls(visual)
        val restored = live.restoreControls(visual).copy(layout=LayoutStore(prefs).active()!!)
        assertEquals(sample,restored.startEditor().editor!!.draft)
        val copy = LayoutEdit(sample).tool(Tool.DUPLICATE)
        assertEquals("",copy.original)
        assertTrue(store.save(copy.draft.copy(name="Second"),copy.original))
        assertEquals(2,store.all().size)
        assertTrue(store.save(sample.copy(name="Track"),sample.name))
        assertEquals(listOf("Second","Track"),store.all().map { it.name })
        assertEquals("Game 1",store.active()?.game)
        prefs.edit().putString("layout/track","broken").commit()
        assertNull(store.active())
        assertEquals(1,store.all().size)
    }

    @Test fun files() {
        assertEquals(sample,readProfile(sample.encode().byteInputStream()))
        val json = sample.encode()
        for (bad in listOf("",json+"[]",json.replace("\"version\":1","\"version\":2"),
            json.replace("\"4096\"","\"999\""),json.replace("118","151"),
            json.replace("\"size\":118","\"size\":118,\"size\":90"),
            json.replace("7400","10001"),json.replace("Racing","")," ".repeat(65537)+json)) {
            assertTrue(runCatching { readProfile(bad.byteInputStream()) }.isFailure)
        }
        assertTrue(runCatching { readProfile(byteArrayOf(-1).inputStream()) }.isFailure)
    }

    @Test fun gestures() {
        val session = DemoSession(live)
        session.act(EDIT)
        assertTrue(session.ui.canRender && session.ui.canListen)
        assertFalse(session.ui.playing)
        val zone = listOf(Zone(Area(100,200,40,40),LEFT))
        val g = EditGesture(session)
        g.down(zone,120f,220f)
        g.move(160f,220f)
        g.move(200f,220f)
        g.finish(false)
        val moved = session.ui.editor!!
        assertTrue(moved.part.x in 3600..3700)
        assertEquals(1,moved.past.size)
        session.act(TOOL,Tool.UNDO.ordinal)
        assertEquals(Placement(),session.ui.editor!!.part)
        session.act(TOOL,Tool.REDO.ordinal)
        assertEquals(moved.part,session.ui.editor!!.part)
        g.down(zone,120f,220f)
        g.pinch(100f)
        g.move(100f,200f,118f)
        g.finish(false)
        assertEquals(118,session.ui.editor!!.part.size)
        g.down(zone,140f,240f)
        g.move(150f,250f)
        assertEquals(150,session.ui.editor!!.part.size)
        g.finish(true)
        assertEquals(118,session.ui.editor!!.part.size)
        session.act(SIZE,130)
        assertFalse(session.ui.editor!!.global)
        session.act(TOOL,Tool.GLOBAL.ordinal)
        session.act(OPACITY,45)
        session.act(TOOL,Tool.GLOBAL.ordinal)
        session.act(OPACITY,80)
        val e = session.ui.editor!!
        assertEquals(45,e.draft.opacity)
        assertEquals(80,e.part.opacity)
        assertEquals(130,e.part.size)
        val snapped = e.tool(Tool.SNAP).move(1290f,2300f)
        assertEquals(1250,snapped.part.x)
        assertEquals(2250,snapped.part.y)
        val locked = snapped.tool(Tool.LOCK)
        assertEquals(locked,locked.move(900f,800f))
        assertEquals(e.part,e.tool(Tool.HIDE).tool(Tool.HIDE).part)
        session.act(RESET)
        assertEquals(Layout(),session.ui.editor!!.draft)
        session.act(TRANSFER)
        assertTrue(session.ui.canRender && !session.ui.playing)
        session.act(BACK)
        session.act(BACK)
        assertEquals(live,session.ui)
    }

    @Test fun rotationAndVisibility() {
        val model = sample.applyTo(live.copy(page=Page.VIDEO))
        val fonts = Fonts(RuntimeEnvironment.getApplication().assets)
        for (tablet in listOf(false,true,false)) {
            val board = scene(model,tablet,false,fonts)
            assertTrue(board.zones.none { it.code==4096 })
            val a = board.zones.single { it.code==LEFT }.area
            assertEquals(board.w*.22,a.x+a.w/2.0,1.0)
            assertEquals(board.h*.74,a.y+a.h/2.0,1.0)
            val edge = Placement(10000,0,150).bounds(a,board.w,board.h)
            assertEquals(60,edge.y)
            assertEquals(board.w,edge.x+edge.w)
        }
    }
}
