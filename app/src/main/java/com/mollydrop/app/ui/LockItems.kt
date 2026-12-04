package com.mollydrop.app.ui

import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.LockPick
import com.mollydrop.app.data.SaverItem
import com.mollydrop.app.data.SaverProfile
import com.mollydrop.app.data.Slot

/** What a profile can put on the lock screen: the things in its layout, minus the clock. */
fun SaverProfile.lockItems(): List<SaverItem> =
    Slot.entries.map { saver.layout.at(it) }.filter { it != SaverItem.CLOCK && it != SaverItem.NONE }.distinct()

/** One line describing [item] of [p], so the list says which quote / style it is. */
fun lockItemHint(p: SaverProfile, item: SaverItem): String = when (item) {
    SaverItem.QUOTE -> p.quote.quotes.firstOrNull()?.let { "「$it」" + if (p.quote.quotes.size > 1) " 等 ${p.quote.quotes.size} 句" else "" } ?: "還沒有摘錄"
    SaverItem.COUNTDOWN -> "${p.countdown.title} · ${p.countdown.bar.label}"
    SaverItem.DATE -> "日期"
    SaverItem.STRESS -> p.saver.stress.kaos.firstOrNull().orEmpty() + " 點一下換表情"
    SaverItem.MUSIC -> "${p.saver.music.font.label} · 圓角 ${p.saver.music.artRadius}%"
    else -> ""
}

/** Everything any screensaver can put on the lock screen, in profile order. */
fun AppState.allLockPicks(): List<LockPick> =
    syncedProfiles().flatMap { p -> p.lockItems().map { LockPick(p.id, it) } }
