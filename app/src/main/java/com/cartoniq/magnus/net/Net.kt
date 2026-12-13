package com.cartoniq.magnus.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class Rates(val base: String, val rates: Map<String, Double>, val updated: String, val fetchedAt: Long) {
    fun toJson(): String = JSONObject().put("base", base).put("updated", updated).put("fetchedAt", fetchedAt)
        .put("rates", JSONObject(rates as Map<*, *>)).toString()

    companion object {
        fun fromJson(s: String): Rates? = try {
            val o = JSONObject(s)
            val r = o.getJSONObject("rates")
            val m = HashMap<String, Double>()
            for (k in r.keys()) m[k] = r.getDouble(k)
            Rates(o.getString("base"), m, o.optString("updated"), o.optLong("fetchedAt"))
        } catch (e: Exception) { null }
    }
}

class NetError(message: String) : Exception(message)

object Net {
    private fun request(url: String, method: String, headers: Map<String, String>, body: String?, readMs: Int): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 10_000
            c.readTimeout = readMs
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) } }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return code to text
        } finally { c.disconnect() }
    }

    /** Daily rates from the free ExchangeRate-API open endpoint (no key, attribution required). */
    suspend fun fetchRates(): Rates = withContext(Dispatchers.IO) {
        try {
            val (code, text) = request("https://open.er-api.com/v6/latest/USD", "GET", mapOf("Accept" to "application/json"), null, 15_000)
            if (code != 200) throw NetError("The rates service answered with error $code. Try again later.")
            val o = JSONObject(text)
            if (o.optString("result") != "success") throw NetError("The rates service had a problem. Try again later.")
            val r = o.getJSONObject("rates")
            val m = HashMap<String, Double>()
            for (k in r.keys()) m[k] = r.getDouble(k)
            Rates("USD", m, o.optString("time_last_update_utc", ""), System.currentTimeMillis())
        } catch (e: NetError) { throw e }
        catch (e: java.io.IOException) { throw NetError("No internet connection. Using the last saved rates.") }
        catch (e: Exception) { throw NetError("Couldn't read the rates. Try again later.") }
    }

    private const val SYSTEM = "You are MAGNUS, a friendly and careful maths tutor inside a calculator app. " +
        "Solve the problem step by step with short clear steps, then give the final answer on its own line starting with 'Answer:'. " +
        "Use plain text only (no LaTeX, no markdown tables). Use symbols like √, ², ×, ÷, π. " +
        "If the question is ambiguous say what you assumed. If you are not sure, say so."
}
