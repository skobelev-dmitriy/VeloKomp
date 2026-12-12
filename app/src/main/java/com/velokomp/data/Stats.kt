package com.velokomp.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Everything ridden on one calendar day. */
data class DayTotal(
    val date: LocalDate,
    val distanceM: Double,
    val movingMs: Long,
    val totalMs: Long,
    val rides: Int,
) {
    val avgKmh: Double get() = if (movingMs > 0) distanceM / (movingMs / 1000.0) * 3.6 else 0.0
}

object Stats {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun dateOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun byDay(rides: List<Ride>): Map<LocalDate, DayTotal> =
        rides.groupBy { dateOf(it.startTime) }.mapValues { (d, list) ->
            DayTotal(d, list.sumOf { it.distanceM }, list.sumOf { it.movingMs }, list.sumOf { it.totalMs }, list.size)
        }

    /** Days in a row with at least one ride, ending today (or yesterday if today is still empty). */
    fun streak(rides: List<Ride>, today: LocalDate = LocalDate.now()): Int {
        val days = rides.map { dateOf(it.startTime) }.toSet()
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    /** Most recent riding day before [day]. */
    fun previousDay(rides: List<Ride>, day: LocalDate): DayTotal? =
        byDay(rides).values.filter { it.date < day }.maxByOrNull { it.date }

    /**
     * Today's goal under the "+1% a day" idea: 1% more distance than the last riding day.
     * Null when there is no history yet.
     */
    fun goalFor(rides: List<Ride>, day: LocalDate = LocalDate.now()): Double? =
        previousDay(rides, day)?.let { it.distanceM * 1.01 }

    fun week(rides: List<Ride>, today: LocalDate = LocalDate.now()): List<DayTotal> {
        val map = byDay(rides)
        return (6 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            map[d] ?: DayTotal(d, 0.0, 0, 0, 0)
        }
    }
}
