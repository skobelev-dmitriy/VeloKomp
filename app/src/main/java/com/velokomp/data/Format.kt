package com.velokomp.data

import java.util.Locale

object Fmt {
    private val ru = Locale("ru")

    fun duration(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(ru, "%d:%02d:%02d", h, m, sec) else String.format(ru, "%02d:%02d", m, sec)
    }

    fun km(meters: Double): String = String.format(ru, "%.2f", meters / 1000.0)
    fun km1(meters: Double): String = String.format(ru, "%.1f", meters / 1000.0)
    fun kmh(kmh: Double): String = String.format(ru, "%.1f", kmh)
    fun kmhFromMps(mps: Float): String = kmh(mps * 3.6)

    fun pace(secPerKm: Long): String =
        if (secPerKm <= 0 || secPerKm > 3600) "--:--" else String.format(ru, "%d:%02d", secPerKm / 60, secPerKm % 60)

    fun percent(p: Double): String = String.format(ru, "%+.0f%%", p)
}
