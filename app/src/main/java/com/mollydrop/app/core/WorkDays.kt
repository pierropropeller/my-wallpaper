package com.mollydrop.app.core

import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.CountdownCfg
import com.mollydrop.app.data.WorkText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

data class WorkStats(
    /** Working days between start and end (weekdays − HK holidays − extra days off). */
    val workdaysInContract: Int,
    /** Weekdays already passed (before subtracting leave). */
    val passedRaw: Int,
    /** Weekdays still ahead (before subtracting remaining leave). */
    val aheadRaw: Int,
    val worked: Float,
    val left: Float,
    val total: Float,
    val fraction: Float,
    val calendarLeft: Long,
    val remainingAl: Float,
    val remainingMc: Float,
    val holidaysOnWeekdays: List<Holiday>,
    val finished: Boolean,
)

object WorkDays {

    fun compute(cfg: CountdownCfg, state: AppState, now: LocalDateTime = LocalDateTime.now()): WorkStats? {
        val start = cfg.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        val end = cfg.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        if (end.isBefore(start)) return null

        val holidays = (start.year..end.year).flatMap { HkHolidays.forYear(it, state) }
        val holidayDates = holidays.map { it.date }.toSet()
        val extra = cfg.extraOff.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()

        fun isWorkday(d: LocalDate) =
            d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY && d !in holidayDates && d !in extra

        val today = now.toLocalDate()
        // Last day that already counts as worked.
        val countedThrough = if (now.hour >= cfg.countTodayFromHour) today else today.minusDays(1)

        var passed = 0
        var ahead = 0
        var d = start
        while (!d.isAfter(end)) {
            if (isWorkday(d)) { if (d.isAfter(countedThrough)) ahead++ else passed++ }
            d = d.plusDays(1)
        }

        val remainingAl = if (cfg.assumeAlUsed) max(0f, cfg.alTotal - cfg.alTaken) else 0f
        val remainingMc = if (cfg.assumeMcUsed) max(0f, cfg.mcTotal - cfg.mcTaken) else 0f
        val worked = max(0f, passed - cfg.alTaken - cfg.mcTaken)
        val left = max(0f, ahead - remainingAl - remainingMc)
        val total = worked + left
        return WorkStats(
            workdaysInContract = passed + ahead,
            passedRaw = passed,
            aheadRaw = ahead,
            worked = worked,
            left = left,
            total = total,
            fraction = if (total > 0f) (worked / total).coerceIn(0f, 1f) else 1f,
            calendarLeft = max(0L, ChronoUnit.DAYS.between(today, end)),
            remainingAl = remainingAl,
            remainingMc = remainingMc,
            holidaysOnWeekdays = holidays.filter {
                !it.date.isBefore(start) && !it.date.isAfter(end) &&
                    it.date.dayOfWeek != DayOfWeek.SATURDAY && it.date.dayOfWeek != DayOfWeek.SUNDAY
            },
            finished = ahead == 0,
        )
    }

    /** 3 -> "3", 2.5 -> "2.5" */
    fun num(f: Float): String = if (f == f.roundToInt().toFloat()) f.roundToInt().toString() else "%.1f".format(f)

    fun percent(s: WorkStats) = "${(s.fraction * 100).roundToInt()}%"

    fun text(t: WorkText, s: WorkStats): String = when {
        s.finished && t == WorkText.LEFT -> "自由了！"
        else -> when (t) {
            WorkText.PERCENT -> percent(s)
            WorkText.WORKED -> "已上班 ${num(s.worked)}/${num(s.total)}"
            WorkText.LEFT -> "還有 ${num(s.left)} 天"
            WorkText.CALENDAR -> "日曆上還有 ${s.calendarLeft} 天"
        }
    }
}
