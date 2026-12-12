package com.cartoniq.magnus.ui.screens

import android.content.Context
import org.json.JSONArray

/** On-device assistant: solves maths with the offline engine, explains MAGNUS tools from the real tool list, and keeps
 *  a small local memory. It does not learn or retrain; it retrieves what the person has taught it. Nothing leaves the phone. */
object Brain {
    private const val FILE = "magnus_brain"
    private val STOP = setOf("the", "and", "how", "what", "does", "can", "you", "for", "with", "this", "that", "use", "tell", "about", "help", "work", "works", "please", "explain", "show", "open", "find", "need", "want", "where", "which")
    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private fun read(c: Context, k: String): List<String> = try { val a = JSONArray(sp(c).getString(k, "[]")); List(a.length()) { a.getString(it) } } catch (e: Exception) { emptyList() }
    private fun write(c: Context, k: String, l: List<String>) { sp(c).edit().putString(k, JSONArray(l).toString()).apply() }
    private fun words(s: String) = s.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in STOP }.toSet()

    fun memories(c: Context) = read(c, "mem")
    fun history(c: Context): List<Pair<String, String>> = read(c, "chat").chunked(2).filter { it.size == 2 }.map { it[0] to it[1] }
    fun addTurn(c: Context, q: String, a: String) = write(c, "chat", (read(c, "chat") + q + a).takeLast(60))
    fun clearChat(c: Context) = write(c, "chat", emptyList())
    fun clearMemories(c: Context) = write(c, "mem", emptyList())
    fun forget(c: Context, m: String) = write(c, "mem", memories(c).filter { it != m })
    private fun remember(c: Context, t: String): Boolean {
        val l = memories(c); if (l.any { it.equals(t, true) }) return false
        write(c, "mem", (l + t).takeLast(100)); return true
    }

    private fun score(q: Set<String>, t: Tool): Int {
        val title = words(t.title); val rest = words(t.tagline + " " + t.keywords)
        return q.sumOf { w -> (if (w in title) 3 else 0) + (if (w in rest) 1 else 0) }
    }

    /** [solve] returns the offline engine's answer text, or null when the text is not a maths problem. */
    fun reply(c: Context, q: String, solve: (String) -> String?): String {
        val t = q.trim(); val low = t.lowercase()
        Regex("^(please )?(remember|note|learn)( that)?[: ]+(.+)", RegexOption.IGNORE_CASE).find(t)?.let {
            val fact = it.groupValues[4].trim()
            return if (remember(c, fact)) "Got it. I'll remember: \"$fact\". You can review or forget it under Memories." else "I already have that saved."
        }
        Regex("^(please )?forget( that)?[: ]+(.+)", RegexOption.IGNORE_CASE).find(t)?.let {
            val key = it.groupValues[3].trim().lowercase()
            val hit = memories(c).filter { m -> m.lowercase().contains(key) }
            hit.forEach { m -> forget(c, m) }
            return if (hit.isEmpty()) "I don't have a memory matching that." else "Forgot ${hit.size} ${if (hit.size == 1) "memory" else "memories"}."
        }
        if (low.startsWith("what do you remember") || low == "memories") {
            val m = memories(c); return if (m.isEmpty()) "I haven't saved anything yet. Try: remember that I prefer radians." else "I remember:\n" + m.joinToString("\n") { "• $it" }
        }
        com.cartoniq.magnus.engine.Convert.parse(t)?.let { return it }
        if (low.contains("formula") || low.contains("equation for") || low.contains("how to calculate") || low.contains("how do i calculate")) {
            val fw = words(t) - setOf("formula", "equation", "calculate")
            val hits = com.cartoniq.magnus.engine.Library.formulas.map { f -> f to fw.count { w -> w in words(f.name + " " + f.category) } }
                .filter { it.second > 0 }.sortedByDescending { it.second }.take(3)
            if (hits.isNotEmpty()) return hits.joinToString("\n") { (f, _) -> "${f.name}: ${f.expr}" + (if (f.note.isNotBlank()) " (${f.note})" else "") } + "\nSee Formulas & Constants on Home for more."
        }
        if (low.any { it.isDigit() } || low.contains("=")) solve(t)?.let { return "Answer: $it" }
        val qw = words(t)
        val ranked = TOOLS.map { it to score(qw, it) }.filter { it.second > 0 }.sortedByDescending { it.second }
        val followUp = qw.isEmpty() || low.startsWith("and ") || low.contains(" it ") || low.endsWith(" it")
        val tool = ranked.firstOrNull()?.first ?: if (followUp) TOOLS.firstOrNull { it.id == sp(c).getString("last", "") } else null
        val related = words(t).let { w -> memories(c).filter { m -> words(m).any { it in w } } }
        if (tool != null) {
            sp(c).edit().putString("last", tool.id).apply()
            val also = ranked.drop(1).take(2).joinToString { it.first.title }
            return buildString {
                append("${tool.title}: ${tool.tagline}.\n")
                append("Find it on Home under \"${GROUPS.getOrElse(tool.group) { "Tools" }}\", then tap ${tool.title}.\n")
                append("Good for: " + tool.keywords.split(" ").take(8).joinToString(", ") + ".")
                if (also.isNotEmpty()) append("\nYou might also like: $also.")
                if (related.isNotEmpty()) append("\nFrom what you told me: " + related.joinToString("; "))
            }
        }
        if (related.isNotEmpty()) return "From what you told me: " + related.joinToString("; ")
        if (low.contains("what can you do") || low.startsWith("hi") || low.startsWith("hello")) return "I can solve maths offline, explain and find any MAGNUS tool, and remember things you teach me (say: remember that ...)."
        return "I'm MAGNUS's offline helper, so I can't answer general-knowledge questions. I can solve maths, point you to the right tool (try naming a feature, like \"loan\" or \"matrix\"), and remember things you teach me."
    }
}
