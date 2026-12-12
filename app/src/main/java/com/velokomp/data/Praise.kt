package com.velokomp.data

import java.time.LocalDate

data class Praise(
    val title: String,
    val lines: List<String>,
    val good: Boolean,
) {
    val speech: String get() = (listOf(title) + lines).joinToString(". ")
}

/**
 * Turns numbers into a few warm words. The idea is habit first, records later:
 * showing up counts, and the daily target is just +1% over the last riding day.
 */
object PraiseMaker {

    fun forRide(ride: Ride, allRides: List<Ride>): Praise {
        val day = Stats.dateOf(ride.startTime)
        val today = Stats.byDay(allRides)[day]
        val prev = Stats.previousDay(allRides, day)
        val goal = prev?.let { it.distanceM * 1.01 }
        val streak = Stats.streak(allRides, day)
        val lines = mutableListOf<String>()

        if (prev == null) {
            return Praise(
                title = pick("Первый заезд в копилке!", "Старт положен!", "Поехали! Первый есть."),
                lines = listOf(
                    "${Fmt.km1(ride.distanceM)} км за ${Fmt.duration(ride.movingMs)}.",
                    "Завтра цель — на 1% больше. Маленькими шагами.",
                ),
                good = true,
            )
        }

        val dayDist = today?.distanceM ?: ride.distanceM
        val goalMet = goal != null && dayDist >= goal
        val diffPct = if (prev.distanceM > 0) (dayDist / prev.distanceM - 1) * 100 else 0.0

        val title = when {
            goalMet && diffPct >= 10 -> pick("Мощно! Ты сегодня в ударе", "Вот это прогресс!", "Огонь! Далеко за целью")
            goalMet -> pick("Цель +1% взята. Молодец!", "Есть +1%! Так и растут", "Сегодня лучше, чем вчера")
            else -> pick("Ты выехал — это главное", "Засчитано! Привычка крепнет", "Хорошая тренировка")
        }

        if (goalMet) {
            lines += "${Fmt.km1(dayDist)} км — это ${Fmt.percent(diffPct)} к прошлому разу."
        } else if (goal != null) {
            val left = goal - dayDist
            lines += "До цели не хватило ${Fmt.km1(left)} км. Не страшно, сегодня тоже в зачёт."
        }

        if (today != null && prev.avgKmh > 0 && today.avgKmh > prev.avgKmh * 1.01) {
            lines += "Средняя ${Fmt.kmh(today.avgKmh)} км/ч — быстрее, чем в прошлый раз."
        }

        when {
            streak >= 2 && streak in setOf(3, 7, 14, 21, 30, 50, 100) -> lines += "Серия $streak дн. подряд! Это уже привычка."
            streak >= 2 -> lines += "Серия: $streak дн. подряд."
        }

        val nextGoal = dayDist * 1.01
        lines += "Завтрашняя цель: ${Fmt.km1(nextGoal)} км."

        return Praise(title, lines, goalMet)
    }

    /** Short line for the home screen widget when no ride is running. */
    fun widgetLine(allRides: List<Ride>, today: LocalDate = LocalDate.now()): Pair<String, String> {
        val day = Stats.byDay(allRides)[today]
        val streak = Stats.streak(allRides, today)
        val goal = Stats.goalFor(allRides, today)
        return when {
            day != null && goal != null && day.distanceM >= goal ->
                "${Fmt.km1(day.distanceM)} км" to "Сегодня ты молодец! Цель взята"
            day != null ->
                "${Fmt.km1(day.distanceM)} км" to "Сегодня ты молодец! Привычка в деле"
            streak > 0 ->
                "Серия $streak дн." to "Не прерывай! Цель: ${goal?.let { Fmt.km1(it) } ?: "-"} км"
            else -> "0,0 км" to "Сегодня ещё не катался. Поехали?"
        }
    }

    private fun pick(vararg options: String): String = options.random()
}
