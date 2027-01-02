package com.cossa.remoteplay

import kotlin.math.roundToInt

internal enum class Tool { UNDO, REDO, TOOLS, PROFILES, SAVE, OPEN, EXPORT, GLOBAL, GRID, SNAP, LOCK, HIDE, DUPLICATE, NEW, CLEAR }
internal data class LayoutEdit(
    val draft: Layout, val original: String = draft.name, val selected: Int = LEFT,
    val global: Boolean = true, val grid: Boolean = false, val snap: Boolean = false,
    val past: List<Layout> = emptyList(), val future: List<Layout> = emptyList(),
    val baseline: Layout? = null, val dialog: Tool? = null
) {
    val part get() = draft.part(selected)
    val alpha get() = if (global) draft.opacity else part.opacity
    fun change(next: Layout): LayoutEdit {
        if (next == draft) return this
        val old = baseline ?: draft
        val history = if (baseline == null || draft == old && past.lastOrNull()!=old)
            (past + old).takeLast(64) else past
        return copy(draft=next,past=history,future=emptyList())
    }
    fun edit(p: Placement) = change(draft.copy(parts=draft.parts+(selected to p)))
    fun stick(floating: Boolean): LayoutEdit = change(when (selected) {
        LEFT -> draft.copy(left=floating)
        RIGHT -> draft.copy(right=floating)
        else -> draft.copy(left=floating,right=floating)
    })
    fun move(x: Float,y: Float): LayoutEdit {
        if (part.locked) return this
        fun pos(value: Float) = (if (snap) (value/250).roundToInt()*250 else value.roundToInt()).coerceIn(0,10000)
        return edit(part.copy(x=pos(x),y=pos(y)))
    }
    fun tool(t: Tool): LayoutEdit = when (t) {
        Tool.UNDO -> if (past.isEmpty()) this else copy(draft=past.last(),past=past.dropLast(1),future=future+draft,baseline=null)
        Tool.REDO -> if (future.isEmpty()) this else copy(draft=future.last(),past=past+draft,future=future.dropLast(1),baseline=null)
        Tool.GLOBAL -> copy(global=!global)
        Tool.GRID -> copy(grid=!grid)
        Tool.SNAP -> copy(snap=!snap,grid=true)
        Tool.LOCK -> edit(part.copy(locked=!part.locked))
        Tool.HIDE -> edit(part.copy(hidden=!part.hidden))
        Tool.CLEAR -> edit(Placement())
        Tool.DUPLICATE -> LayoutEdit(draft.copy(name=""),dialog=Tool.PROFILES)
        Tool.NEW -> LayoutEdit(Layout(),dialog=Tool.PROFILES)
        Tool.SAVE -> copy(dialog=if (draft.name.isBlank()) Tool.PROFILES else Tool.SAVE)
        else -> copy(dialog=t)
    }
}

internal fun Ui.startEditor(): Ui {
    val current = layout.copy(xbox=pad.xbox,left=controls.sticks[0].floating,right=controls.sticks[1].floating,
        directions=controls.dCross,faces=controls.faceCross)
    return copy(page=Page.EDIT,editor=LayoutEdit(current),tuning=-1)
}

internal fun DemoSession.editLayout(block: LayoutEdit.() -> LayoutEdit) {
    val s = ui
    if (s.page == Page.EDIT || s.page == Page.TRANSFER) s.editor?.let { update(s.copy(editor=it.block())) }
}

internal fun Ui.layoutAction(action: Action, value: Int): Ui {
    val e = editor ?: return this
    if (e.dialog==Tool.SAVE) return this
    return when (action) {
        Action.BACK -> if (page == Page.TRANSFER) copy(page=Page.EDIT)
            else copy(page=Page.SETTINGS,editor=null)
        Action.TRANSFER -> copy(page=Page.TRANSFER)
        Action.TOOL -> copy(editor=e.tool(Tool.entries[value]))
        Action.SIZE -> copy(editor=e.edit(e.part.copy(size=value.coerceIn(50,150))))
        Action.OPACITY -> copy(editor=if (e.global) e.change(e.draft.copy(opacity=value.coerceIn(10,100)))
            else e.edit(e.part.copy(opacity=value.coerceIn(10,100))))
        Action.SKIN -> copy(editor=e.change(e.draft.copy(xbox=!e.draft.xbox)))
        Action.FIXED, Action.FLOAT -> copy(editor=e.stick(action==Action.FLOAT))
        Action.RESET -> copy(editor=e.change(Layout(name=e.draft.name,game=e.draft.game)))
        Action.SAVE -> copy(editor=e.tool(Tool.SAVE))
        else -> this
    }
}
