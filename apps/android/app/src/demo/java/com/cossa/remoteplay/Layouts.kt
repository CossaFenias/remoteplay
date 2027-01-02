package com.cossa.remoteplay

import android.content.SharedPreferences
import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONObject
import java.io.StringReader
import kotlin.math.roundToInt

internal val controlIds = setOf(LEFT, RIGHT, CROSS, FACE, LT, RT, 1,2,4,8,16,32,64,128,256,512,1024,4096,8192,16384,32768)

internal data class Placement(val x: Int = -1, val y: Int = -1, val size: Int = 100,
    val opacity: Int = 100, val hidden: Boolean = false, val locked: Boolean = false) {
    // Centres are in ten-thousandths of the landscape board. Keep the top menu accessible.
    fun bounds(a: Area, w: Int, h: Int): Area {
        val width = (a.w*size/100f).roundToInt().coerceIn(1,w)
        val height = (a.h*size/100f).roundToInt().coerceIn(1,h-60)
        val cx = if (x < 0) a.x+a.w/2f else w*x/10000f
        val cy = if (y < 0) a.y+a.h/2f else h*y/10000f
        return Area((cx-width/2f).roundToInt().coerceIn(0,w-width),
            (cy-height/2f).roundToInt().coerceIn(60,h-height),width,height)
    }
}

internal data class Layout(val name: String = "", val game: String = "", val xbox: Boolean = false,
    val opacity: Int = 65, val left: Boolean = false, val right: Boolean = false,
    val directions: Boolean = true, val faces: Boolean = false,
    val parts: Map<Int,Placement> = emptyMap()) {
    fun part(id: Int) = parts[id] ?: Placement()
    fun applyTo(s: Ui): Ui = s.copy(layout=this, pad=s.pad.copy(xbox=xbox),
        controls=s.controls.copy(dCross=directions, faceCross=faces,
            sticks=s.controls.sticks.mapIndexed { i, stick -> stick.copy(floating=if (i==0) left else right) }))

    fun encode(): String {
        val items = JSONObject()
        for ((id,p) in parts) items.put(id.toString(),JSONObject().put("x",p.x).put("y",p.y)
            .put("size",p.size).put("opacity",p.opacity).put("hidden",p.hidden).put("locked",p.locked))
        return JSONObject().put("version",1).put("name",name).put("game",game).put("xbox",xbox)
            .put("opacity",opacity).put("left",left).put("right",right).put("directions",directions)
            .put("faces",faces).put("parts",items).toString()
    }
}

internal fun validTitle(value: String) = value.length <= 64 && value == value.trim() &&
    value.none { it.isISOControl() } && value.encodeToByteArray().decodeToString() == value

// Strict, bounded schema. Reject unknown and repeated keys before accepting any changes.
internal fun parseLayout(text: String): Layout {
    require(text.length <= 65536)
    JsonReader(StringReader(text)).use { r ->
        fun fields(block: (String) -> Unit) {
            val seen = mutableSetOf<String>()
            r.beginObject()
            while (r.hasNext()) {
                val key = r.nextName()
                require(seen.add(key))
                block(key)
            }
            r.endObject()
        }
        fun number(range: IntRange): Int {
            require(r.peek() == JsonToken.NUMBER)
            return r.nextString().toInt().also { require(it in range) }
        }
        fun title(): String {
            require(r.peek() == JsonToken.STRING)
            return r.nextString().also { require(validTitle(it)) }
        }
        val parts = mutableMapOf<Int,Placement>()
        var layout = Layout()
        var version = 0
        var count = 0
        fields { key ->
            count++
            when (key) {
                "version" -> version = number(1..1)
                "name" -> layout = layout.copy(name=title())
                "game" -> layout = layout.copy(game=title())
                "xbox" -> layout = layout.copy(xbox=r.nextBoolean())
                "left" -> layout = layout.copy(left=r.nextBoolean())
                "right" -> layout = layout.copy(right=r.nextBoolean())
                "directions" -> layout = layout.copy(directions=r.nextBoolean())
                "faces" -> layout = layout.copy(faces=r.nextBoolean())
                "opacity" -> layout = layout.copy(opacity=number(10..100))
                "parts" -> fields { code ->
                    val id = code.toInt()
                    require(id in controlIds && code == id.toString())
                    var p = Placement()
                    var n = 0
                    fields { field ->
                        n++
                        p = when (field) {
                            "x" -> p.copy(x=number(-1..10000))
                            "y" -> p.copy(y=number(-1..10000))
                            "size" -> p.copy(size=number(50..150))
                            "opacity" -> p.copy(opacity=number(10..100))
                            "locked" -> p.copy(locked=r.nextBoolean())
                            "hidden" -> p.copy(hidden=r.nextBoolean())
                            else -> error("field")
                        }
                    }
                    require(n==6 && (p.x<0)==(p.y<0))
                    parts[id] = p
                }
                else -> error("layout")
            }
        }
        require(count==10 && version==1 && layout.name.isNotBlank() && r.peek()==JsonToken.END_DOCUMENT)
        return layout.copy(parts=parts)
    }
}

internal class LayoutStore(private val prefs: SharedPreferences) {
    fun all(): List<Layout> = prefs.all.mapNotNull { (key,value) ->
        if (!key.startsWith("layout/") || value !is String) null
        else runCatching { parseLayout(value) }.getOrNull()?.takeIf { key=="layout/"+it.name.lowercase() }
    }.sortedBy { it.name.lowercase() }
    fun active(): Layout? = (prefs.all["active"] as? String)?.let { key ->
        (prefs.all["layout/$key"] as? String)?.let { runCatching { parseLayout(it) }.getOrNull() }
    }
    fun save(layout: Layout, original: String): Boolean {
        val key = layout.name.lowercase()
        val json = layout.encode()
        require(parseLayout(json)==layout)
        if (original.lowercase()!=key && prefs.contains("layout/$key")) return false
        val edit = prefs.edit()
        if (original.isNotEmpty() && original.lowercase()!=key) edit.remove("layout/"+original.lowercase())
        check(edit.putString("active",key).putString("layout/$key",json).commit())
        return true
    }
}
