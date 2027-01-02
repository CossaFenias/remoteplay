package com.cossa.remoteplay

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream

internal fun controlLabel(id: Int,xbox: Boolean): String = when (id) {
    LEFT -> "L"
    RIGHT -> "R"
    CROSS -> "D-pad"
    FACE -> if (xbox) "ABXY" else "× ○ □ △"
    else -> {
        val ids = listOf(LT,RT,1,2,4,8,16,32,64,128,256,512,1024,4096,8192,16384,32768)
        val labels = if (xbox) listOf("LT","RT","↑","↓","←","→","Menu","View","LS","RS","LB","RB","Guide","A","B","X","Y")
            else listOf("L2","R2","↑","↓","←","→","Options","Create","L3","R3","L1","R1","PS","×","○","□","△")
        labels[ids.indexOf(id)]
    }
}

internal fun readProfile(input: java.io.InputStream): Layout {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    while (true) {
        val n = input.read(buffer)
        if (n<0) break
        require(n>0 && out.size()+n<=65536)
        out.write(buffer,0,n)
    }
    return parseLayout(out.toByteArray().decodeToString(throwOnInvalidSequence=true))
}

@Composable
internal fun LayoutEffects(session: DemoSession) {
    val context = LocalContext.current
    val store = remember(context) { LayoutStore(context.getSharedPreferences("layouts",Context.MODE_PRIVATE)) }
    val scope = rememberCoroutineScope()
    val s = session.ui
    val e = s.editor
    fun notifyUser(key: String) = Toast.makeText(context,Words.get(key,s.language),Toast.LENGTH_SHORT).show()
    LaunchedEffect(store) {
        val layout = withContext(Dispatchers.IO) { store.active() }
        if (layout!=null && session.ui.editor==null) session.update(session.ui.copy(layout=layout))
    }
    var pending by remember { mutableStateOf<LayoutEdit?>(null) }
    fun exchange(uri: Uri?, export: Boolean) {
        val current = pending ?: return
        pending=null
        if (uri==null || uri.scheme!="content") return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (export) {
                        val bytes = current.draft.encode().encodeToByteArray()
                        checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { it.write(bytes) }
                        current.draft
                    } else checkNotNull(context.contentResolver.openInputStream(uri)).use(::readProfile)
                }
            }
            if (session.ui.page!=Page.TRANSFER || session.ui.editor!=current) return@launch
            val layout = result.getOrNull()
            if (layout==null) notifyUser("layoutFail")
            else {
                if (export) notifyUser("layoutExported")
                session.update(session.ui.copy(page=Page.EDIT,
                    editor=if (export) current else LayoutEdit(layout,original="")))
            }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { exchange(it,false) }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { exchange(it,true) }
    if (e==null || s.page !in listOf(Page.EDIT,Page.TRANSFER)) return
    val tool = e.dialog ?: return
    fun close() = session.editLayout { copy(dialog=null) }
    when (tool) {
        Tool.SAVE -> LaunchedEffect(e) {
            val result = withContext(Dispatchers.IO) { runCatching { store.save(e.draft,e.original) } }
            if (session.ui.editor!=e || session.ui.page!=Page.EDIT) return@LaunchedEffect
            if (result.getOrNull()==true) {
                val next = e.draft.applyTo(session.ui)
                next.saveControls(context.getSharedPreferences("visual",Context.MODE_PRIVATE))
                session.update(next.copy(page=Page.VIDEO,editor=null,saved=true,desktop=false))
            } else {
                notifyUser(if (result.isFailure) "layoutFail" else "layoutConflict")
                session.editLayout { copy(dialog=Tool.PROFILES) }
            }
        }
        Tool.OPEN, Tool.EXPORT -> LaunchedEffect(tool) {
            if (tool==Tool.EXPORT && e.draft.name.isBlank()) {
                session.update(session.ui.copy(page=Page.EDIT,editor=e.copy(dialog=Tool.PROFILES)))
                return@LaunchedEffect
            }
            pending=e.copy(dialog=null)
            close()
            try {
                if (tool==Tool.OPEN) open.launch(arrayOf("application/json","text/plain","application/octet-stream"))
                else create.launch("RemotePlay.json")
            } catch (_: android.content.ActivityNotFoundException) {
                pending=null
                notifyUser("layoutFail")
            }
        }
        else -> LayoutDialog(session,e,store,::close)
    }
}

@Composable
private fun LayoutDialog(session: DemoSession,e: LayoutEdit,store: LayoutStore,close: () -> Unit) {
    val s = session.ui
    val b = remember(s.light,s.contrast) {
        if (s.light) Color(0xffedf3fb) else Color(Tokens.panel)
    }
    val ink = if (s.light) Color(0xff101c2d) else Color(0xfff5f8fc)
    val style = TextStyle(color=ink,fontSize=14.sp)
    val shape = RoundedCornerShape(8.dp)
    fun t(key: String) = Words.get(key,s.language)
    @Composable fun choice(label: String, action: () -> Unit) {
        BasicText(label,Modifier.fillMaxWidth().padding(vertical=2.dp)
            .background(if (s.light) Color.White else Color(Tokens.secondary),shape)
            .clickable(onClick=action).padding(12.dp),style)
    }
    @Composable fun field(label: String,value: String,update: (String)->Unit) {
        BasicText(label,Modifier.padding(top=7.dp),style)
        BasicTextField(value,{ if (it.length<=64) update(it) },Modifier.fillMaxWidth()
            .border(1.dp,Color(Tokens.primary),shape).padding(10.dp),textStyle=style,
            cursorBrush=SolidColor(ink),singleLine=true)
    }
    val profiles = e.dialog==Tool.PROFILES
    var list by remember { mutableStateOf(emptyList<Layout>()) }
    var name by remember(e.original,e.draft.name) { mutableStateOf(e.draft.name) }
    var game by remember(e.original,e.draft.game) { mutableStateOf(e.draft.game) }
    LaunchedEffect(profiles) {
        if (profiles) list=withContext(Dispatchers.IO) { store.all() }
    }
    Dialog(onDismissRequest=close) {
        Column(Modifier.background(b,RoundedCornerShape(14.dp)).padding(14.dp).imePadding()) {
            Row {
                BasicText(t(if (profiles) "layoutProfiles" else "layoutTools"),Modifier.weight(1f).padding(8.dp),style)
                BasicText(t("back"),Modifier.clickable(onClick=close).padding(8.dp),style)
            }
            LazyColumn(Modifier.weight(1f,fill=false)) {
                if (profiles) {
                    item {
                        field(t("layoutName"),name) { name=it }
                        field(t("layoutGame"),game) { game=it }
                        val conflict = !name.trim().equals(e.original,true) && list.any { it.name.equals(name.trim(),true) }
                        if (conflict) BasicText(t("layoutConflict"),style=style)
                        if (!conflict && name.isNotBlank() && validTitle(name.trim()) && validTitle(game.trim())) {
                            choice(t("save")) {
                                session.editLayout { copy(draft=draft.copy(name=name.trim(),game=game.trim()),dialog=Tool.SAVE) }
                            }
                            choice(t("export")) {
                                session.update(session.ui.copy(page=Page.TRANSFER,editor=e.copy(
                                    draft=e.draft.copy(name=name.trim(),game=game.trim()),dialog=Tool.EXPORT)))
                            }
                        }
                        choice(t("layoutDuplicate")) { session.editLayout { tool(Tool.DUPLICATE) }; name="" }
                        choice(t("layoutNew")) { session.editLayout { tool(Tool.NEW) }; name=""; game="" }
                        BasicText(t("layoutChoose"),Modifier.padding(vertical=8.dp),style)
                    }
                    items(list) { layout ->
                        choice(listOf(layout.name,layout.game).filter(String::isNotEmpty).joinToString(" · ")) {
                            session.editLayout { LayoutEdit(layout) }
                        }
                    }
                } else {
                    item {
                        fun toggle(key: String,on: Boolean) = t(key)+" · "+t(if (on) "on" else "off")
                        BasicText(t("layoutControl")+" · "+controlLabel(e.selected,e.draft.xbox),style=style)
                        choice(toggle("layoutGrid",e.grid)) { session.editLayout { tool(Tool.GRID) } }
                        choice(toggle("layoutSnap",e.snap)) { session.editLayout { tool(Tool.SNAP) } }
                        choice(toggle("layoutLock",e.part.locked)) { session.editLayout { tool(Tool.LOCK) } }
                        choice(toggle("layoutHide",e.part.hidden)) { session.editLayout { tool(Tool.HIDE) } }
                        choice(t("layoutReset")) { session.editLayout { tool(Tool.CLEAR) } }
                    }
                    items(controlIds.toList()) { id ->
                        choice(controlLabel(id,e.draft.xbox)+(if (e.draft.part(id).hidden) " · "+t("layoutHide") else "")) {
                            session.editLayout { copy(selected=id,global=false) }
                        }
                    }
                }
            }
        }
    }
}
