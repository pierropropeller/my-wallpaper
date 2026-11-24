package com.mollydrop.app.core

import android.graphics.Typeface
import android.icu.util.Calendar
import android.icu.util.ChineseCalendar
import androidx.compose.ui.text.font.FontFamily
import com.mollydrop.app.data.ClockCfg
import com.mollydrop.app.data.FontChoice
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

object DateText {
    private val weekdays = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")

    fun time(now: LocalDateTime, cfg: ClockCfg): Pair<String, String?> {
        val h = if (cfg.use24h) now.hour else (now.hour % 12).let { if (it == 0) 12 else it }
        val main = if (cfg.use24h) "%02d:%02d".format(h, now.minute) else "%d:%02d".format(h, now.minute)
        val sec = if (cfg.showSeconds) "%02d".format(now.second) else null
        return main to sec
    }

    fun ampm(now: LocalDateTime): String = if (now.hour < 12) "上午" else "下午"

    fun date(now: LocalDateTime, cfg: ClockCfg): String {
        val parts = mutableListOf<String>()
        val ymd = buildString {
            if (cfg.showYear) append("${now.year}年")
            if (cfg.showMonthDay) append("${now.monthValue}月${now.dayOfMonth}日")
        }
        if (ymd.isNotEmpty()) parts += ymd
        if (cfg.showWeekday) parts += weekdays[now.dayOfWeek.value - 1]
        if (cfg.showLunar) parts += lunar(now)
        return parts.joinToString(" ")
    }

    private val lunarMonths = listOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "臘")
    private val digits = listOf("", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十")

    fun lunar(now: LocalDateTime): String {
        val cal = ChineseCalendar()
        cal.time = Date.from(now.atZone(ZoneId.systemDefault()).toInstant())
        val month = cal.get(Calendar.MONTH) // 0-based
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val leap = cal.get(Calendar.IS_LEAP_MONTH) == 1
        val dayText = when {
            day <= 10 -> "初" + digits[day]
            day < 20 -> "十" + digits[day - 10]
            day == 20 -> "二十"
            day < 30 -> "廿" + digits[day - 20]
            else -> "三十"
        }
        return "農曆${if (leap) "閏" else ""}${lunarMonths[month]}月$dayText"
    }
}

object Fonts {
    private val cache = HashMap<FontChoice, FontFamily>()
    fun family(f: FontChoice): FontFamily = cache.getOrPut(f) {
        FontFamily(Typeface.create(f.family, Typeface.NORMAL))
    }
}
