package com.ze.bloqueador

import java.text.SimpleDateFormat
import java.util.*

object TimeText {
    private val hm get() = SimpleDateFormat("HH:mm", Locale("pt", "BR"))
    private val dm get() = SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR"))

    fun relative(t: Long, now: Long = System.currentTimeMillis()): String {
        val diff = now - t
        val min = diff / 60_000
        return when {
            diff < 60_000 -> "agora"
            min < 60 -> "há $min min"
            isSameDay(t, now) -> "hoje ${hm.format(Date(t))}"
            isSameDay(t, now - 86_400_000) -> "ontem ${hm.format(Date(t))}"
            else -> dm.format(Date(t))
        }
    }

    fun countdown(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return if (h > 0) "%dh %02dmin".format(h, m) else "%d:%02d".format(m, sec)
    }

    fun startOfDay(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun isSameDay(a: Long, b: Long) = startOfDay(a) == startOfDay(b)
}
