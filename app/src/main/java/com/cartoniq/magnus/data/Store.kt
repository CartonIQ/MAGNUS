package com.cartoniq.magnus.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class HistoryItem(val id: Long, val tool: String, val expr: String, val result: String, val time: Long, val pinned: Boolean = false)
class Note(val id: Long, var title: String, var text: String, var updated: Long)

/** Plain local storage: SharedPreferences for settings, small JSON files for history and notes. Nothing leaves the device. */
class Store(private val ctx: Context) {
    companion object {
        /** Read before the UI exists, so the window never flashes the wrong colour. */
        fun themeModeNow(ctx: Context): Int = ctx.getSharedPreferences("magnus_prefs", Context.MODE_PRIVATE).getInt(PrefsCodec.KEY_THEME, 1).coerceIn(0, 2)
    }

    private val sp = ctx.getSharedPreferences("magnus_prefs", Context.MODE_PRIVATE)
    private val histFile get() = File(ctx.filesDir, "history.json")
    private val notesFile get() = File(ctx.filesDir, "notes.json")

    fun loadPrefs(): Prefs = PrefsCodec.fromMap(sp.all)

    fun savePrefs(p: Prefs) {
        // commit() (not apply()): this runs on a background thread and the theme / onboarding flag must survive a process kill
        val ed = sp.edit()
        for ((k, v) in PrefsCodec.toMap(p)) when (v) {
            is Int -> ed.putInt(k, v)
            is Boolean -> ed.putBoolean(k, v)
            is String -> ed.putString(k, v)
        }
        ed.commit()
    }

    fun getString(k: String): String? = sp.getString(k, null)
    fun putString(k: String, v: String?) { sp.edit().apply { if (v == null) remove(k) else putString(k, v) }.apply() }

    private fun write(f: File, text: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.writeText(text); tmp.delete() }
    }

    fun loadHistory(): List<HistoryItem> = try {
        val a = JSONArray(if (histFile.exists()) histFile.readText() else "[]")
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            HistoryItem(o.getLong("id"), o.getString("tool"), o.getString("expr"), o.getString("result"), o.getLong("time"), o.optBoolean("pin", false))
        }
    } catch (e: Exception) { emptyList() }

    fun saveHistory(items: List<HistoryItem>) {
        val a = JSONArray()
        items.forEach { a.put(JSONObject().put("id", it.id).put("tool", it.tool).put("expr", it.expr).put("result", it.result).put("time", it.time).put("pin", it.pinned)) }
        write(histFile, a.toString())
    }

    fun loadNotes(): List<Note> = try {
        val a = JSONArray(if (notesFile.exists()) notesFile.readText() else "[]")
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Note(o.getLong("id"), o.getString("title"), o.getString("text"), o.getLong("updated"))
        }
    } catch (e: Exception) { emptyList() }

    fun saveNotes(items: List<Note>) {
        val a = JSONArray()
        items.forEach { a.put(JSONObject().put("id", it.id).put("title", it.title).put("text", it.text).put("updated", it.updated)) }
        write(notesFile, a.toString())
    }

    /** Everything MAGNUS ever stored on the device. */
    fun wipeAll() {
        sp.edit().clear().apply()
        ctx.getSharedPreferences("magnus_secure", Context.MODE_PRIVATE).edit().clear().apply()
        histFile.delete(); notesFile.delete()
        File(ctx.cacheDir, "scans").deleteRecursively()
        Secrets.deleteKey() // also purges any key saved by older versions
        ctx.getSharedPreferences("magnus_brain", Context.MODE_PRIVATE).edit().clear().apply()
    }
}
