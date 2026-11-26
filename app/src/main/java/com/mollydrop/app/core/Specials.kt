package com.mollydrop.app.core

import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.SpecialDay
import com.mollydrop.app.data.SpecialLook
import com.mollydrop.app.data.SpecialSource
import com.mollydrop.app.data.Store
import com.mollydrop.app.data.WallSet
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Date logic for special days. */
object Specials {

    /** Start date of the occurrence that could cover [date] (this year's or, for spans over New Year, last year's). */
    private fun startFor(sp: SpecialDay, year: Int): LocalDate? =
        runCatching { LocalDate.of(year, sp.month, sp.day) }.getOrNull()

    /** Start of a monthly day in the given month (day 0 or past the month's end = last day). */
    private fun monthlyStart(sp: SpecialDay, ym: YearMonth): LocalDate =
        ym.atDay(if (sp.day <= 0) ym.lengthOfMonth() else sp.day.coerceAtMost(ym.lengthOfMonth()))

    fun covers(sp: SpecialDay, date: LocalDate): Boolean {
        if (sp.monthly) {
            val ym = YearMonth.from(date)
            return listOf(ym, ym.minusMonths(1)).any { m ->
                val start = monthlyStart(sp, m)
                !date.isBefore(start) && date.isBefore(start.plusDays(sp.days.coerceAtLeast(1).toLong()))
            }
        }
        val years = if (sp.year != null) listOf(sp.year) else listOf(date.year, date.year - 1)
        return years.any { y ->
            val start = startFor(sp, y) ?: return@any false
            !date.isBefore(start) && date.isBefore(start.plusDays(sp.days.coerceAtLeast(1).toLong()))
        }
    }

    /** The special day covering [date], first in the list wins. */
    fun on(state: AppState, date: LocalDate): SpecialDay? = state.specials.firstOrNull { covers(it, date) }

    fun endDate(sp: SpecialDay, start: LocalDate): LocalDate = start.plusDays(sp.days.coerceAtLeast(1) - 1L)

    /** Next start date on or after [from] (or the running occurrence's start). */
    fun nextStart(sp: SpecialDay, from: LocalDate): LocalDate? {
        if (sp.monthly) {
            val ym = YearMonth.from(from)
            for (i in -1L..13L) {
                val s = monthlyStart(sp, ym.plusMonths(i))
                if (!endDate(sp, s).isBefore(from)) return s
            }
            return null
        }
        if (sp.year != null) return startFor(sp, sp.year)
        for (y in from.year - 1..from.year + 8) {
            val s = startFor(sp, y) ?: continue
            if (!endDate(sp, s).isBefore(from)) return s
        }
        return null
    }

    fun daysUntil(sp: SpecialDay, from: LocalDate): Long? = nextStart(sp, from)?.let { ChronoUnit.DAYS.between(from, it) }

    /** One-time days that are completely over. */
    fun isExpired(sp: SpecialDay, today: LocalDate): Boolean {
        if (sp.monthly) return false
        val y = sp.year ?: return false
        val s = startFor(sp, y) ?: return true
        return endDate(sp, s).isBefore(today)
    }

    fun look(sp: SpecialDay, dark: Boolean): SpecialLook =
        if (dark && sp.dark.source != SpecialSource.SAME_AS_LIGHT) sp.dark else sp.light

    /** Turns a special day into a set that the applier and the UI can use. */
    fun asSet(state: AppState, sp: SpecialDay, dark: Boolean): WallSet? {
        val l = look(sp, dark)
        return when (l.source) {
            SpecialSource.SET, SpecialSource.SAME_AS_LIGHT -> state.set(l.setId)?.copy(name = sp.name)
            SpecialSource.UPLOAD ->
                if (l.home == null && l.lock == null) null
                else WallSet(id = "special-${sp.id}-${if (dark) "d" else "l"}", name = sp.name, home = l.home, lock = l.lock)
        }
    }

    /** Removes one-time days that have passed. Returns true if anything was removed. */
    fun purgeExpired(today: LocalDate): Boolean {
        val gone = Store.state.value.specials.filter { isExpired(it, today) }
        if (gone.isEmpty()) return false
        val ids = gone.map { it.id }.toSet()
        Store.update { s -> s.copy(specials = s.specials.filterNot { it.id in ids }) }
        Store.cleanupImages()
        gone.forEach { Store.log("已過期，刪除特別日子「${it.name}」") }
        return true
    }
}
