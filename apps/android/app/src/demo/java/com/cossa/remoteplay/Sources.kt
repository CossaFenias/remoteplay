package com.cossa.remoteplay

import com.cossa.remoteplay.Action.*
import java.nio.ByteBuffer

internal data class Origin(val id:Int,val kind:Int,val width:Int,val height:Int)

internal data class Sources(
    val epoch:Int=0,
    val active:Int=0,
    val rows:List<Origin> = emptyList(),
    val pending:Int=0,
    val offset:Int=0
) {
    val lost get() = active == -1
    val current get() = rows.firstOrNull { it.id==active }
    fun snapshot(bytes:ByteArray,sent:Int): Sources {
        if (bytes.size!=396) return this
        val data=ByteBuffer.wrap(bytes)
        val serial=data.int
        val selected=data.int
        if (serial<epoch || selected < -1 || (serial==epoch && selected!=active)) return this
        data.int
        val list=buildList {
            repeat(32) {
                val row=Origin(data.int,data.int,data.short.toInt() and 65535,data.short.toInt() and 65535)
                if (row.id>0 && row.kind in 1..3 && row.width in 1..32768 && row.height in 1..32768) add(row)
            }
        }
        if (selected>0 && list.none { it.id==selected }) return this
        return Sources(serial,selected,list,if (sent==pending || serial!=epoch) 0 else pending,
            if (offset<list.size) offset else 0)
    }
}

internal fun Ui.chooseSource(id:Int):Ui {
    if (page!=Page.SETTINGS || tuning!=5 || sources.pending!=0) return this
    if (id==0) return copy(sources=sources.copy(offset=if (sources.offset+4<sources.rows.size) sources.offset+4 else 0))
    if (permissions and 17!=17 || id==sources.active || sources.rows.none { it.id==id }) return this
    return copy(sources=sources.copy(pending=id))
}

internal fun Board.originLabel(row:Origin?):String {
    if (row==null) return t(if (s.sources.lost) "sourceLost" else "sourcePattern")
    val name=t(when(row.kind) {3->"sourceWindow";2->"sourcePrimary";else->"sourceDisplay"})
    return "$name ${row.id} · ${row.width} × ${row.height}"
}

internal fun Board.sourceOptions() {
    val list=s.sources
    text(24,90,t("sourceMenu"),10,2,link)
    text(428,90,t("active"),10,2,link)
    fun row(i:Int,title:String,value:String,action:Action?=null,arg:Int=0) {
        val x=if(i<4) 24 else 428
        val y=112+i%4*49
        val a=Area(x,y,388,44)
        box(a,panel,if (arg==list.active && i<4 && arg>0) link else line,7)
        text(x+11,y+7,title,10,1,sub,310)
        text(x+11,y+21,value,12,1,ink,332)
        if (action!=null) {
            symbol("more",x+363,y+22,link,.7f)
            hit(a,"$title · $value",action,arg)
        }
    }
    for(i in 0..3) {
        val item=list.rows.getOrNull(list.offset+i)
        if(item==null) row(i,t("sourceMenu"),"—") else {
            val enabled=s.permissions and 17==17 && item.id!=list.active && list.pending==0
            row(i,t(when(item.id){list.pending->"sourcePending";list.active->"active";else->"select"}),
                originLabel(item),if(enabled) MONITOR else null,item.id)
        }
    }
    row(4,t("sourceMenu"),if (list.pending!=0 || (!s.firstFrame && !list.lost)) t("sourcePending") else originLabel(list.current))
    row(5,t("deskFrame"),t(listOf("deskFit","deskStretch","deskFill")[s.view.fit]),DESK,Desk.FIT.ordinal)
    row(6,t("sound"),t("pcMix"))
    row(7,t("sourceMenu"),t(if(s.permissions and 16==0) "hostPolicy" else "sourceAccess"))
    if(list.rows.size>4) button(24,326,191,t("sourceNext"),MONITOR,size=12)
    button(627,326,189,t("return"),RESUME,size=12)
}
