package com.example.domain.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

object DateUtils {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
    private val compactDateFormatter = DateTimeFormatter.ofPattern("dd MMM")
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
    private val shortMonthFormatter = DateTimeFormatter.ofPattern("MMM")
    private val monthKeyFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun currentMonthKey(): String = YearMonth.now().format(monthKeyFormatter)

    fun monthKey(yearMonth: YearMonth): String = yearMonth.format(monthKeyFormatter)

    fun parseMonthKey(monthKey: String): YearMonth =
        runCatching { YearMonth.parse(monthKey, monthKeyFormatter) }.getOrElse { YearMonth.now() }

    fun formatEpochDay(epochDay: Long): String {
        val date = LocalDate.ofEpochDay(epochDay)
        val today = LocalDate.now()
        return when (date) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> date.format(shortDateFormatter)
        }
    }

    fun formatFullDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(shortDateFormatter)

    fun formatIsoDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).toString()

    fun formatCompactDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(compactDateFormatter)

    fun formatMonthYear(yearMonth: YearMonth): String =
        yearMonth.format(monthYearFormatter)

    fun formatShortMonth(yearMonth: YearMonth): String =
        yearMonth.format(shortMonthFormatter)

    fun epochMillisToEpochDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

    fun epochDayToMillis(epochDay: Long): Long =
        LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun monthRange(yearMonth: YearMonth): Pair<Long, Long> =
        yearMonth.atDay(1).toEpochDay() to yearMonth.atEndOfMonth().toEpochDay()

    fun weekRange(anchorDate: LocalDate): Pair<Long, Long> {
        val start = anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val end = start.plusDays(6)
        return start.toEpochDay() to end.toEpochDay()
    }

    fun yearRange(year: Int): Pair<Long, Long> {
        val start = LocalDate.of(year, 1, 1)
        val end = LocalDate.of(year, 12, 31)
        return start.toEpochDay() to end.toEpochDay()
    }
}
