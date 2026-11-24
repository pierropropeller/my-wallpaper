package com.mollydrop.app.core

import com.mollydrop.app.data.AfterMode
import com.mollydrop.app.data.CountUnits
import com.mollydrop.app.data.Countdown
import com.mollydrop.app.data.Repeat
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** What a countdown should display right now. null = hidden. */
data class CountdownView(
    val name: String,
    /** Big number, e.g. "23" */
    val number: String,
    /** Unit after the number, e.g. "天" */
    val unit: String,
    /** Full sentence, e.g. "還有 23 天" / "就是今天" / "已經 3 天" */
    val sentence: String,
    /** Detailed remaining text, e.g. "23天04時33分" */
    val detail: String,
    /** 0..1 for the progress style, null when no start date */
    val progress: Float?,
    val targetLabel: String,
    val startLabel: String?,
)

object Countdowns {

    fun parse(s: String): LocalDateTime = LocalDateTime.parse(s)

    /** For repeating countdowns, roll the target forward to the next occurrence (today counts). */
    fun nextTarget(c: Countdown, now: LocalDateTime): LocalDateTime {
        var t = parse(c.target)
        if (c.repeat == Repeat.NONE) return t
        val today = now.toLocalDate()
        var guard = 0
        while (t.toLocalDate().isBefore(today) && guard++ < 10000) {
            t = when (c.repeat) {
                Repeat.WEEKLY -> t.plusWeeks(1)
                Repeat.MONTHLY -> t.plusMonths(1)
                Repeat.YEARLY -> t.plusYears(1)
                Repeat.NONE -> t
            }
        }
        return t
    }

    fun view(c: Countdown, now: LocalDateTime = LocalDateTime.now()): CountdownView? {
        val target = nextTarget(c, now)
        val today = now.toLocalDate()
        val targetDay = target.toLocalDate()
        val label = "${target.monthValue}/${target.dayOfMonth}" +
            if (c.hasTime) " ${"%02d:%02d".format(target.hour, target.minute)}" else ""
        val start = c.start?.let { parse(it) }
        val startLabel = start?.let { "${it.monthValue}/${it.dayOfMonth}" }

        val progress = start?.let {
            val total = Duration.between(it, target).toMillis().toFloat()
            if (total <= 0f) null else (Duration.between(it, now).toMillis() / total).coerceIn(0f, 1f)
        }

        val reached = if (c.hasTime) !now.isBefore(target) else !today.isBefore(targetDay)
        if (reached) {
            val full = 1f.takeIf { start != null }
            return when {
                c.after == AfterMode.HIDE -> null
                targetDay == today -> CountdownView(c.name, "0", "天", "就是今天", "就是今天", full, label, startLabel)
                c.after == AfterMode.TODAY -> null
                else -> {
                    val d = ChronoUnit.DAYS.between(targetDay, today)
                    CountdownView(c.name, d.toString(), "天", "已經 $d 天", "已經 $d 天", full, label, startLabel)
                }
            }
        }

        val remaining = Duration.between(now, if (c.hasTime) target else targetDay.atStartOfDay())
        val days = if (c.hasTime) remaining.toDays() else ChronoUnit.DAYS.between(today, targetDay)
        val hours = remaining.toHours() % 24
        val minutes = remaining.toMinutes() % 60
        val detail = when (c.units) {
            CountUnits.DAYS -> "${days}天"
            CountUnits.DAYS_HOURS -> "${days}天%02d時".format(hours)
            CountUnits.DAYS_HOURS_MINUTES -> "${days}天%02d時%02d分".format(hours, minutes)
        }
        return CountdownView(
            name = c.name,
            number = days.toString(),
            unit = "天",
            sentence = if (c.units == CountUnits.DAYS) "還有 $days 天" else "還有 $detail",
            detail = detail,
            progress = progress,
            targetLabel = label,
            startLabel = startLabel,
        )
    }
}
