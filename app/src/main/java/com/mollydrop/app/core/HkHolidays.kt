package com.mollydrop.app.core

import android.icu.util.Calendar
import android.icu.util.ChineseCalendar
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.Store
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

data class Holiday(val date: LocalDate, val name: String)

/**
 * Hong Kong general holidays.
 * Computed from the rules (lunar dates, Easter, Ching Ming, Sunday substitution) for any year,
 * and replaced by the government's published list for years that were downloaded.
 */
object HkHolidays {
    private const val GOV_URL = "https://www.1823.gov.hk/common/ical/tc.json"

    private val cache = HashMap<Int, List<Holiday>>()

    fun forYear(year: Int, state: AppState): List<Holiday> {
        state.hkHolidays[year.toString()]?.let { list ->
            return list.mapNotNull { row ->
                val parts = row.split("|", limit = 2)
                runCatching { Holiday(LocalDate.parse(parts[0]), parts.getOrElse(1) { "公眾假期" }) }.getOrNull()
            }
        }
        BUILTIN[year]?.let { rows -> return rows.map { (d, n) -> Holiday(LocalDate.parse(d), n) } }
        return synchronized(cache) { cache.getOrPut(year) { compute(year) } }
    }

    /**
     * Published lists bundled for the contract years. The rule-based calculation can be a day off
     * when a new moon falls right around midnight (e.g. Lunar New Year 2027), so known years win.
     */
    private val BUILTIN: Map<Int, List<Pair<String, String>>> = mapOf(
        2026 to listOf(
            "2026-01-01" to "一月一日", "2026-02-17" to "農曆年初一", "2026-02-18" to "農曆年初二",
            "2026-02-19" to "農曆年初三", "2026-04-03" to "耶穌受難節", "2026-04-04" to "耶穌受難節翌日",
            "2026-04-06" to "復活節星期一", "2026-04-07" to "清明節翌日", "2026-05-01" to "勞動節",
            "2026-05-25" to "佛誕翌日", "2026-06-19" to "端午節", "2026-07-01" to "香港特別行政區成立紀念日",
            "2026-09-26" to "中秋節翌日", "2026-10-01" to "國慶日", "2026-10-19" to "重陽節翌日",
            "2026-12-25" to "聖誕節", "2026-12-26" to "聖誕節後第一個周日",
        ),
        2027 to listOf(
            "2027-01-01" to "一月一日", "2027-02-06" to "農曆年初一", "2027-02-08" to "農曆年初三",
            "2027-02-09" to "農曆年初四", "2027-03-26" to "耶穌受難節", "2027-03-27" to "耶穌受難節翌日",
            "2027-03-29" to "復活節星期一", "2027-04-05" to "清明節", "2027-05-01" to "勞動節",
            "2027-05-13" to "佛誕", "2027-06-09" to "端午節", "2027-07-01" to "香港特別行政區成立紀念日",
            "2027-09-16" to "中秋節翌日", "2027-10-01" to "國慶日", "2027-10-08" to "重陽節",
            "2027-12-25" to "聖誕節", "2027-12-27" to "聖誕節後第一個周日",
        ),
    )

    fun isDownloaded(year: Int, state: AppState) = state.hkHolidays.containsKey(year.toString())

    // ---------- rules ----------

    fun compute(year: Int): List<Holiday> {
        val lunar = lunarIndex(year)
        fun l(m: Int, d: Int) = lunar[m * 100 + d]
        val easter = easterSunday(year)
        val base = mutableListOf<Holiday>()
        base += Holiday(LocalDate.of(year, 1, 1), "一月一日")
        l(1, 1)?.let {
            base += Holiday(it, "農曆年初一")
            base += Holiday(it.plusDays(1), "農曆年初二")
            base += Holiday(it.plusDays(2), "農曆年初三")
        }
        base += Holiday(easter.minusDays(2), "耶穌受難節")
        base += Holiday(easter.minusDays(1), "耶穌受難節翌日")
        base += Holiday(easter.plusDays(1), "復活節星期一")
        base += Holiday(chingMing(year), "清明節")
        base += Holiday(LocalDate.of(year, 5, 1), "勞動節")
        l(4, 8)?.let { base += Holiday(it, "佛誕") }
        l(5, 5)?.let { base += Holiday(it, "端午節") }
        base += Holiday(LocalDate.of(year, 7, 1), "香港特別行政區成立紀念日")
        l(8, 16)?.let { base += Holiday(it, "中秋節翌日") }
        base += Holiday(LocalDate.of(year, 10, 1), "國慶日")
        l(9, 9)?.let { base += Holiday(it, "重陽節") }
        base += Holiday(LocalDate.of(year, 12, 25), "聖誕節")
        base += Holiday(LocalDate.of(year, 12, 26), "聖誕節後第一個周日")

        // A holiday on a Sunday (or clashing with an earlier one) moves to the next free weekday.
        val baseDates = base.map { it.date }.toSet()
        val used = mutableSetOf<LocalDate>()
        val result = mutableListOf<Holiday>()
        for (h in base.sortedBy { it.date }) {
            if (h.date.dayOfWeek != DayOfWeek.SUNDAY && h.date !in used) {
                used += h.date
                result += h
            } else {
                var d = h.date.plusDays(1)
                while (d in used || d in baseDates || d.dayOfWeek == DayOfWeek.SUNDAY) d = d.plusDays(1)
                used += d
                result += Holiday(d, "${h.name}（補假）")
            }
        }
        return result.filter { it.date.year == year }.sortedBy { it.date }
    }

    /** Map of lunar (month*100+day) -> Gregorian date, for non-leap months, within one Gregorian year. */
    private fun lunarIndex(year: Int): Map<Int, LocalDate> {
        val out = HashMap<Int, LocalDate>()
        val cal = ChineseCalendar()
        var d = LocalDate.of(year, 1, 1)
        while (d.year == year) {
            cal.time = Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant())
            if (cal.get(Calendar.IS_LEAP_MONTH) == 0) {
                val key = (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)
                // Lunar month 12 / 11 also occur in January; keep the first (or later for months 1–10 is unique anyway).
                if (key !in out) out[key] = d
            }
            d = d.plusDays(1)
        }
        return out
    }

    /** Anonymous Gregorian algorithm. */
    private fun easterSunday(y: Int): LocalDate {
        val a = y % 19
        val b = y / 100
        val c = y % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(y, month, day)
    }

    /** Qingming solar term, valid for 2000–2099. */
    private fun chingMing(year: Int): LocalDate {
        val y = year % 100
        val day = (y * 0.2422 + 4.81).toInt() - y / 4
        return LocalDate.of(year, 4, day)
    }

    // ---------- download ----------

    /** Downloads the government list and stores it. Returns the years that were updated. */
    fun download(): List<Int> {
        val conn = URL(GOV_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        val text = conn.inputStream.bufferedReader().use { it.readText() }.trimStart('﻿')
        conn.disconnect()
        val root = Json.parseToJsonElement(text).jsonObject
        val events = (root["vcalendar"] as JsonArray).first().jsonObject["vevent"]!!.jsonArray
        val byYear = HashMap<String, MutableList<String>>()
        for (e in events) {
            val obj = e as JsonObject
            val raw = obj["dtstart"]!!.jsonArray.first().jsonPrimitive.content // 20270101
            val date = LocalDate.of(raw.substring(0, 4).toInt(), raw.substring(4, 6).toInt(), raw.substring(6, 8).toInt())
            val name = obj["summary"]?.jsonPrimitive?.content ?: "公眾假期"
            byYear.getOrPut(date.year.toString()) { mutableListOf() } += "$date|$name"
        }
        require(byYear.isNotEmpty()) { "政府網站沒有回傳假期" }
        Store.update { it.copy(hkHolidays = it.hkHolidays + byYear) }
        Store.log("已從政府網站更新公眾假期：${byYear.keys.sorted().joinToString()}")
        return byYear.keys.map { it.toInt() }.sorted()
    }
}
