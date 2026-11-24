package com.mollydrop.app.core

import android.content.res.Configuration
import android.content.res.Resources
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.ImageSpec
import com.mollydrop.app.data.SaverBg
import com.mollydrop.app.data.WallSet
import java.time.LocalDate
import java.time.LocalDateTime

/** Works out which set applies right now. Shared by the wallpaper worker and the screensaver. */
object Today {
    val dayNames = listOf("週一", "週二", "週三", "週四", "週五", "週六", "週日")

    fun systemIsDark(): Boolean =
        (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    /** Dark schedule is used only when the system is dark AND "follow theme" is on. */
    fun useDark(state: AppState): Boolean = state.toggles.followTheme && systemIsDark()

    /** Before the daily switch time, "today" still counts as the previous day. */
    fun effectiveDate(state: AppState, now: LocalDateTime = LocalDateTime.now()): LocalDate =
        now.minusHours(state.changeHour.toLong()).minusMinutes(state.changeMinute.toLong()).toLocalDate()

    /** 0 = Monday … 6 = Sunday */
    fun dayIndex(state: AppState, now: LocalDateTime = LocalDateTime.now()): Int =
        effectiveDate(state, now).dayOfWeek.value - 1

    /** The set for a given date: a special day wins over the weekly schedule. */
    fun setFor(state: AppState, date: LocalDate, dark: Boolean): WallSet? {
        Specials.on(state, date)?.let { sp -> Specials.asSet(state, sp, dark)?.let { return it } }
        return state.set(state.schedule.forMode(dark)[date.dayOfWeek.value - 1])
    }

    fun currentSet(state: AppState, now: LocalDateTime = LocalDateTime.now()): WallSet? =
        setFor(state, effectiveDate(state, now), useDark(state))

    fun screensaverBackground(state: AppState): ImageSpec? = when (state.saver.bg) {
        SaverBg.LOCK -> currentSet(state)?.let { it.lockImage() ?: it.home }
        SaverBg.HOME -> currentSet(state)?.home
        SaverBg.CUSTOM -> state.saver.custom
        SaverBg.BLACK -> null
    }
}
