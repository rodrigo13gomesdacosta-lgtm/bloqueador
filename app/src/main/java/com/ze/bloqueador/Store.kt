package com.ze.bloqueador

import android.content.Context
import android.content.SharedPreferences
import com.ze.bloqueador.core.PhoneNumbers
import com.ze.bloqueador.core.Reason
import com.ze.bloqueador.core.Settings
import org.json.JSONArray
import org.json.JSONObject

data class LogEntry(val time: Long, val number: String, val allowed: Boolean, val reason: Reason, val detail: String)

/** Configurações e histórico, salvos só no celular (nada vai pra internet). */
class Store(ctx: Context) {
    companion object {
        const val PREFS = "bloqueador"
        const val MAX_LOG = 500
    }

    val prefs: SharedPreferences = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun bool(k: String, def: Boolean) = prefs.getBoolean(k, def)
    private fun setBool(k: String, v: Boolean) = prefs.edit().putBoolean(k, v).apply()

    var silenceOnly get() = bool("silenceOnly", false); set(v) = setBool("silenceOnly", v)
    var blockHidden get() = bool("blockHidden", true); set(v) = setBool("blockHidden", v)
    var blockSpoofed get() = bool("blockSpoofed", true); set(v) = setBool("blockSpoofed", v)
    var allowRepeat get() = bool("allowRepeat", true); set(v) = setBool("allowRepeat", v)
    var allowUnknownUntil: Long
        get() = prefs.getLong("allowUntil", 0L)
        set(v) = prefs.edit().putLong("allowUntil", v).apply()

    var whitelist: List<String>
        get() = lines("whitelist", "")
        set(v) = prefs.edit().putString("whitelist", v.joinToString("\n")).apply()
    var blockedPrefixes: List<String>
        get() = lines("prefixes", "0303")
        set(v) = prefs.edit().putString("prefixes", v.joinToString("\n")).apply()

    private fun lines(k: String, def: String) =
        (prefs.getString(k, def) ?: def).lines().map { it.trim() }.filter { it.isNotEmpty() }

    fun settings() = Settings(silenceOnly, blockHidden, blockSpoofed, allowRepeat, allowUnknownUntil, whitelist, blockedPrefixes)

    /** @return false se já estava na lista */
    fun addWhitelist(n: String): Boolean {
        val l = whitelist
        if (n.isBlank() || l.any { PhoneNumbers.same(it, n) }) return false
        whitelist = l + n.trim(); return true
    }
    fun removeWhitelist(n: String) { whitelist = whitelist.filter { it != n } }

    fun addPrefix(p: String): Boolean {
        val d = p.filter { it.isDigit() }
        if (d.isEmpty() || d in blockedPrefixes) return false
        blockedPrefixes = blockedPrefixes + d; return true
    }
    fun removePrefix(p: String) { blockedPrefixes = blockedPrefixes.filter { it != p } }

    // ---- tentativas (para a regra "ligou 2x em 3 min") ----
    fun lastAttempt(n: String): Long? = prefs.getLong("last:" + PhoneNumbers.key(n), -1L).takeIf { it >= 0 }
    fun recordAttempt(n: String, t: Long) = prefs.edit().putLong("last:" + PhoneNumbers.key(n), t).apply()

    // ---- histórico ----
    fun log(): List<LogEntry> {
        val arr = try { JSONArray(prefs.getString("log", "[]")) } catch (e: Exception) { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            try {
                val o = arr.getJSONObject(i)
                LogEntry(o.getLong("t"), o.getString("n"), o.getBoolean("a"),
                    Reason.valueOf(o.getString("r")), o.optString("d"))
            } catch (e: Exception) { null }
        }
    }

    @Synchronized
    fun addLog(e: LogEntry) {
        val old = try { JSONArray(prefs.getString("log", "[]")) } catch (x: Exception) { JSONArray() }
        val out = JSONArray().put(JSONObject().put("t", e.time).put("n", e.number)
            .put("a", e.allowed).put("r", e.reason.name).put("d", e.detail))
        for (i in 0 until minOf(old.length(), MAX_LOG - 1)) out.put(old.get(i))
        prefs.edit().putString("log", out.toString()).apply()
    }

    fun clearLog() = prefs.edit().putString("log", "[]").apply()
}
