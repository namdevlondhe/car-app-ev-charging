package dev.namdev.charging.core

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The common subset of OpenStreetMap's `opening_hours`: `24/7`, and weekly rules such as
 * `Mo-Fr 07:00-22:00; Sa,Su 09:00-18:00`, `Mo-Su 00:00-24:00`, `Mo-Fr 08:00-12:00,13:00-17:00`, `Su off`, or
 * hours past midnight (`Fr 18:00-02:00`). Public-holiday and date rules make [parse] return null: "hours unknown"
 * is better than a wrong "open".
 */
public sealed interface OpeningHours {
    public fun isOpen(at: LocalDateTime): Boolean

    /** When the current open period ends, or null if it does not end within a week (or it is closed). */
    public fun closesAt(at: LocalDateTime): LocalDateTime?

    public data object Always : OpeningHours {
        override fun isOpen(at: LocalDateTime): Boolean = true

        override fun closesAt(at: LocalDateTime): LocalDateTime? = null
    }

    /** Opening minutes per day of week; a period past midnight continues into the next day's list. */
    public data class Weekly(val periods: Map<DayOfWeek, List<IntRange>>) : OpeningHours {
        override fun isOpen(at: LocalDateTime): Boolean =
            periods[at.dayOfWeek].orEmpty().any { at.minuteOfDay() in it }

        override fun closesAt(at: LocalDateTime): LocalDateTime? {
            if (!isOpen(at)) return null
            var time = at.withSecond(0).withNano(0)
            // Walk forward through the open periods; they may chain across midnight.
            repeat(DAYS_IN_WEEK + 1) {
                val period = periods[time.dayOfWeek].orEmpty().firstOrNull { time.minuteOfDay() in it } ?: return time
                if (period.last < LAST_MINUTE) return time.toLocalDate().atTime(LocalTime.MIN).plusMinutes(period.last + 1L)
                time = time.toLocalDate().plusDays(1).atStartOfDay()
            }
            return null
        }
    }

    public companion object {
        private val dayNames = mapOf(
            "Mo" to DayOfWeek.MONDAY,
            "Tu" to DayOfWeek.TUESDAY,
            "We" to DayOfWeek.WEDNESDAY,
            "Th" to DayOfWeek.THURSDAY,
            "Fr" to DayOfWeek.FRIDAY,
            "Sa" to DayOfWeek.SATURDAY,
            "Su" to DayOfWeek.SUNDAY,
        )
        private val time = Regex("""(\d{1,2}):(\d{2})""")
        private const val DAYS_IN_WEEK = 7
        private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
        private const val LAST_MINUTE = MINUTES_PER_DAY - 1

        public fun parse(text: String?): OpeningHours? {
            val value = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            if (value == "24/7") return Always
            val periods = mutableMapOf<DayOfWeek, MutableList<IntRange>>()
            for (rule in value.split(';').map { it.trim() }.filter { it.isNotEmpty() }) {
                if (!apply(rule, periods)) return null
            }
            if (periods.isEmpty()) return null
            val week = periods.mapValues { (_, ranges) -> ranges.sortedBy { it.first } }
            return if (DayOfWeek.entries.all { day -> week[day] == listOf(0..LAST_MINUTE) }) Always else Weekly(week)
        }

        /** Applies one `<days> <times>` rule; later rules replace earlier ones for their days, as the spec says. */
        private fun apply(rule: String, periods: MutableMap<DayOfWeek, MutableList<IntRange>>): Boolean {
            val parts = rule.split(' ', limit = 2)
            val days = (if (parts.size == 2) days(parts[0]) else DayOfWeek.entries) ?: return false
            val times = parts.last().trim()
            val spans = if (times == "off" || times == "closed") emptyList() else spans(times) ?: return false
            days.forEach { periods.remove(it) }
            for ((start, end) in spans) days.forEach { add(periods, it, start, end) }
            return true
        }

        /** `08:00-12:00,13:00-18:00` as minute pairs. */
        private fun spans(times: String): List<Pair<Int, Int>>? = times.split(',').map { span ->
            val bounds = span.trim().split('-').takeIf { it.size == 2 } ?: return null
            (minutes(bounds[0]) ?: return null) to (minutes(bounds[1]) ?: return null)
        }

        private fun add(periods: MutableMap<DayOfWeek, MutableList<IntRange>>, day: DayOfWeek, start: Int, end: Int) {
            if (end > start) {
                periods.getOrPut(day) { mutableListOf() } += start until end
            } else {
                // Past midnight: until the end of this day, then into the next one.
                periods.getOrPut(day) { mutableListOf() } += start..LAST_MINUTE
                if (end > 0) periods.getOrPut(day.plus(1)) { mutableListOf() } += 0 until end
            }
        }

        private fun days(text: String): List<DayOfWeek>? = text.split(',').flatMap { part ->
            val range = part.split('-')
            val first = dayNames[range[0]] ?: return null
            val last = if (range.size == 2) dayNames[range[1]] ?: return null else first
            generateSequence(first) { if (it == last) null else it.plus(1) }.toList()
        }

        private fun minutes(text: String): Int? {
            val match = time.matchEntire(text.trim()) ?: return null
            val minutes = match.groupValues[1].toInt() * MINUTES_PER_HOUR + match.groupValues[2].toInt()
            return minutes.takeIf { it <= MINUTES_PER_DAY }
        }
    }
}

private const val MINUTES_PER_HOUR = 60

private fun LocalDateTime.minuteOfDay(): Int = hour * MINUTES_PER_HOUR + minute
