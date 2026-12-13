package com.ze.bloqueador

import android.telecom.CallScreeningService.CallResponse
import com.ze.bloqueador.core.Reason

/** Lê os campos da resposta (os getters são escondidos no SDK público). */
fun CallResponse.flag(name: String): Boolean =
    CallResponse::class.java.getMethod(name).invoke(this) as Boolean

fun seedLog(store: Store, now: Long) {
    val m = 60_000L
    listOf(
        LogEntry(now - 2 * m, "+5511987650001", false, Reason.UNKNOWN, ""),
        LogEntry(now - 14 * m, "03031234567", false, Reason.PREFIX, "0303"),
        LogEntry(now - 40 * m, "+5521999990000", true, Reason.REPEAT, ""),
        LogEntry(now - 3 * 60 * m, "", false, Reason.HIDDEN, ""),
        LogEntry(now - 26 * 60 * m, "+5531988887777", false, Reason.SPOOFED, ""),
        LogEntry(now - 3 * 24 * 60 * m, "+551140041234", false, Reason.UNKNOWN, ""),
    ).reversed().forEach { store.addLog(it) }
}
