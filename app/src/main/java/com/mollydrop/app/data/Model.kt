package com.mollydrop.app.data

import kotlinx.serialization.Serializable

/** 3×3 anchor used to decide which part of an image is shown. The original file is never modified. */
@Serializable
enum class Align(val label: String, val hx: Float, val vy: Float) {
    TOP_START("靠上靠左", -1f, -1f),
    TOP_CENTER("靠上置中", 0f, -1f),
    TOP_END("靠上靠右", 1f, -1f),
    CENTER_START("靠左置中", -1f, 0f),
    CENTER("置中", 0f, 0f),
    CENTER_END("靠右置中", 1f, 0f),
    BOTTOM_START("靠下靠左", -1f, 1f),
    BOTTOM_CENTER("靠下置中", 0f, 1f),
    BOTTOM_END("靠下靠右", 1f, 1f),
}

@Serializable
enum class FitMode(val label: String) { FILL("填滿"), FIT("完整顯示") }

@Serializable
data class ImageSpec(
    /** Absolute path of the copy stored in app files. */
    val path: String,
    val align: Align = Align.CENTER,
    val fit: FitMode = FitMode.FILL,
)

/** A set = home-screen wallpaper + lock-screen wallpaper (both portrait). */
@Serializable
data class WallSet(
    val id: String,
    val name: String,
    val home: ImageSpec? = null,
    val lock: ImageSpec? = null,
    val lockSameAsHome: Boolean = false,
) {
    fun lockImage(): ImageSpec? = if (lockSameAsHome) home else lock
}

/** Where a special day's look for one mode comes from. */
@Serializable
enum class SpecialSource(val label: String) { SET("用現有套組"), UPLOAD("單獨上載"), SAME_AS_LIGHT("同淺色") }

@Serializable
data class SpecialLook(
    val source: SpecialSource = SpecialSource.SET,
    val setId: String? = null,
    val home: ImageSpec? = null,
    val lock: ImageSpec? = null,
)

/**
 * A dated override of the weekly schedule (birthday, Christmas…).
 * [year] null = every year; otherwise it happens once and is deleted after it has passed.
 * [monthly] = every month on [day] (0 = last day; a day the month doesn't have falls on its last day).
 */
@Serializable
data class SpecialDay(
    val id: String,
    val name: String,
    val month: Int,
    val day: Int,
    val year: Int? = null,
    val monthly: Boolean = false,
    /** How many days in a row, starting at month/day. */
    val days: Int = 1,
    val light: SpecialLook = SpecialLook(),
    val dark: SpecialLook = SpecialLook(source = SpecialSource.SAME_AS_LIGHT),
) {
    val yearly get() = year == null && !monthly
}

/** What one of the five screensaver slots shows. */
@Serializable
enum class SaverItem(val label: String) {
    CLOCK("時鐘"), DATE("日期"), QUOTE("摘錄"), COUNTDOWN("倒數"), STRESS("解壓"), MUSIC("正在播"), NONE("留空"),
}

/** The five rows of the screensaver. 頂部 / 底部 only hold one line of text. */
@Serializable
enum class Slot(val label: String, val textOnly: Boolean) {
    TOP("頂部", true), UPPER("上方", false), CENTER("正中", false), LOWER("下方", false), BOTTOM("底部", true),
}

@Serializable
data class SaverLayout(
    val items: Map<Slot, SaverItem> = mapOf(
        Slot.TOP to SaverItem.COUNTDOWN,
        Slot.UPPER to SaverItem.NONE,
        Slot.CENTER to SaverItem.CLOCK,
        Slot.LOWER to SaverItem.DATE,
        Slot.BOTTOM to SaverItem.QUOTE,
    ),
    /** 0..1: where 上方 / 下方 sit in the free space between their neighbours. */
    val upperPos: Float = 0.5f,
    val lowerPos: Float = 0.5f,
) {
    fun at(slot: Slot): SaverItem = items[slot] ?: SaverItem.NONE

    /** Each thing shows once: putting it here empties the slot it was in. */
    fun put(slot: Slot, item: SaverItem): SaverLayout {
        val next = items.toMutableMap()
        if (item != SaverItem.NONE) next.keys.toList().forEach { if (next[it] == item) next[it] = SaverItem.NONE }
        next[slot] = item
        return copy(items = next)
    }
}

@Serializable
enum class TextSize(val label: String, val sp: Int) { S("小", 14), M("中", 18), L("大", 24);
    /** Multiplier relative to 中. */
    val k: Float get() = sp / 18f
}

@Serializable
data class DateCfg(
    val size: TextSize = TextSize.M,
    val font: FontChoice = FontChoice.THIN,
)

@Serializable
enum class StressLook(val label: String) { FACE("圓臉"), KAO("顏文字") }

@Serializable
enum class Speed(val label: String, val stepMs: Long) { SLOW("慢", 3200), MID("中", 1800), FAST("快", 900) }

/** The stress-relief button: tap it to cheer it up, it slowly gets sad again. */
@Serializable
data class StressCfg(
    val look: StressLook = StressLook.FACE,
    /** Normal / after a few taps / after many taps. */
    val kaos: List<String> = listOf("(´・ω・`)", "(・ω・)", "(*≧艸≦)"),
    val size: TextSize = TextSize.M,
    val decay: Speed = Speed.MID,
)

/** What the countdown progress bar shows. */
@Serializable
enum class BarMode(val label: String) { YEAR("全年"), DAY("本日"), MAX("取大的"), TOGGLE("點擊切換") }

/** Where the charging screensaver gets its background from. */
@Serializable
enum class SaverBg(val label: String) {
    LOCK("跟今天的鎖屏一樣"),
    HOME("跟今天的主畫面一樣"),
    CUSTOM("固定用一張自訂圖"),
    BLACK("純黑（最省電）"),
}

@Serializable
data class SaverCfg(
    val bg: SaverBg = SaverBg.BLACK,
    val custom: ImageSpec? = null,
    /** 0f..0.8f black overlay on the background so widgets stay readable. */
    val dim: Float = 0.3f,
    val layout: SaverLayout = SaverLayout(),
    val date: DateCfg = DateCfg(),
    val stress: StressCfg = StressCfg(),
    val music: MusicCfg = MusicCfg(),
)

@Serializable
enum class MusicLook(val label: String) { LINE("一行文字"), CARD("卡片") }

/** 正在播: what the phone is playing. [fallback] shows when nothing is playing. */
@Serializable
data class MusicCfg(
    val look: MusicLook = MusicLook.CARD,
    val showArt: Boolean = true,
    val controls: Boolean = true,
    val size: TextSize = TextSize.M,
    val fallback: SaverItem = SaverItem.STRESS,
    val font: FontChoice = FontChoice.DEFAULT,
    val artSize: TextSize = TextSize.M,
    /** Cover corner radius, 0..50 (% of the cover's side; 50 = circle). */
    val artRadius: Int = 22,
)

/** One thing ticked for the lock screen: [item] as set up in screensaver [profileId]. At most [LockPick.MAX]. */
@Serializable
data class LockPick(val profileId: String, val item: SaverItem) {
    val key get() = "$profileId:${item.name}"
    companion object { const val MAX = 3 }
}

/** Index 0 = Monday … 6 = Sunday. Value = set id or null (keep current wallpaper). */
@Serializable
data class Schedule(
    val light: List<String?> = List(7) { null },
    val dark: List<String?> = List(7) { null },
) {
    fun forMode(dark: Boolean) = if (dark) this.dark else light
    fun with(dark: Boolean, day: Int, setId: String?): Schedule {
        val list = forMode(dark).toMutableList().also { it[day] = setId }
        return if (dark) copy(dark = list) else copy(light = list)
    }
}

@Serializable
enum class FontChoice(val label: String, val family: String) {
    DEFAULT("系統預設", "sans-serif"),
    THIN("纖細", "sans-serif-thin"),
    LIGHT("細", "sans-serif-light"),
    MEDIUM("中粗", "sans-serif-medium"),
    CONDENSED("窄體", "sans-serif-condensed"),
    SERIF("襯線（明體）", "serif"),
    MONO("等寬", "monospace"),
    CURSIVE("手寫", "cursive"),
}

@Serializable
enum class ClockSize(val label: String, val textSp: Int) { S("小", 64), M("中", 96), L("大", 132) }

@Serializable
data class ClockCfg(
    val enabled: Boolean = true,
    val size: ClockSize = ClockSize.M,
    val showSeconds: Boolean = false,
    val use24h: Boolean = true,
    val font: FontChoice = FontChoice.THIN,
    val showYear: Boolean = true,
    val showMonthDay: Boolean = true,
    val showWeekday: Boolean = true,
    val showLunar: Boolean = false,
)

@Serializable
enum class QuoteMode(val label: String) { SHUFFLE("隨機輪播"), PINNED("固定一句") }

@Serializable
data class QuoteCfg(
    val enabled: Boolean = true,
    val size: TextSize = TextSize.M,
    val quotes: List<String> = listOf("慢慢來，比較快。"),
    val mode: QuoteMode = QuoteMode.SHUFFLE,
    val pinnedIndex: Int = 0,
    /** 0 = new quote every time the screensaver starts; 1440 = once a day. */
    val intervalMinutes: Int = 30,
    val font: FontChoice = FontChoice.SERIF,
)

/**
 * Countdown styles. Kept as a plain enum + one composable per style so new looks are easy to add.
 */
@Serializable
enum class CountdownStyle(val label: String) { PILL("A 小膠囊"), BIG("B 大數字"), PROGRESS("C 進度條") }

/** Which pieces of text the countdown shows. */
@Serializable
enum class WorkText(val label: String) {
    PERCENT("百分比"),
    WORKED("已上班 X/總數"),
    LEFT("還有 X 天"),
    CALENDAR("日曆上還有 X 天"),
}

/**
 * The resignation countdown: counts real working days of a contract.
 * Working day = Mon–Fri, not a Hong Kong general holiday, not in [extraOff].
 */
@Serializable
data class CountdownCfg(
    val enabled: Boolean = true,
    val textSize: TextSize = TextSize.M,
    val title: String = "辭職倒數",
    /** ISO dates, e.g. 2026-08-03 */
    val startDate: String? = null,
    val endDate: String? = null,
    val alTotal: Float = 0f,
    val alTaken: Float = 0f,
    val mcTotal: Float = 0f,
    val mcTaken: Float = 0f,
    /** Remaining AL is assumed to be taken before the end, so it is not "still to work". */
    val assumeAlUsed: Boolean = true,
    val assumeMcUsed: Boolean = false,
    /** Extra days off (company holidays etc.), ISO dates. */
    val extraOff: List<String> = emptyList(),
    /** Today counts as worked only from this hour (0 = right away). */
    val countTodayFromHour: Int = 18,
    val texts: List<WorkText> = listOf(WorkText.PERCENT, WorkText.WORKED, WorkText.LEFT),
    val style: CountdownStyle = CountdownStyle.PROGRESS,
    val font: FontChoice = FontChoice.DEFAULT,
    val bar: BarMode = BarMode.YEAR,
    /** 0.4..1 of the screen width. */
    val barWidth: Float = 1f,
    /** Daily progress runs from this minute of the day to [dayEndMin]. */
    val dayStartMin: Int = 9 * 60,
    val dayEndMin: Int = 18 * 60,
)

/** Kill switches. */
@Serializable
data class Toggles(
    val autoRotate: Boolean = true,
    val applyHome: Boolean = true,
    val applyLock: Boolean = true,
    val followTheme: Boolean = true,
    val dreamEnabled: Boolean = true,
    val burnInShift: Boolean = true,
    val notifyOnFail: Boolean = false,
)

@Serializable
data class AppState(
    val sets: List<WallSet> = emptyList(),
    val schedule: Schedule = Schedule(),
    /** Special days; earlier in the list wins when two fall on the same date. */
    val specials: List<SpecialDay> = emptyList(),
    val saver: SaverCfg = SaverCfg(),
    val clock: ClockCfg = ClockCfg(),
    val quote: QuoteCfg = QuoteCfg(),
    val countdown: CountdownCfg = CountdownCfg(),
    /** HK holidays downloaded from the government, by year ("2027" -> ["2027-01-01|一月一日", …]). */
    val hkHolidays: Map<String, List<String>> = emptyMap(),
    /** App UI theme: null = follow system. (Only the app's own look; wallpapers still follow the system.) */
    val appDark: Boolean? = null,
    val toggles: Toggles = Toggles(),
    /** Daily switch time; before this time "today" still counts as yesterday. */
    val changeHour: Int = 0,
    val changeMinute: Int = 0,
    // ---- old two-profile fields (v0.4.14–0.4.15); only read once to migrate ----
    val curIsB: Boolean = false,
    val curName: String = "上班",
    val otherProfile: SaverProfile? = null,
    val aStartMin: Int = 540,
    val aEndMin: Int = 1080,
    /**
     * Screensavers in priority order (first = 1 = highest). The one being edited ([editId]) lives in
     * [saver]/[clock]/[quote]/[countdown] so every editor keeps working unchanged; its list entry is stale.
     */
    val profiles: List<SaverProfile> = emptyList(),
    val editId: String = "",
    /** Used when no rule matches. null = don't show a screensaver. */
    val fallbackId: String? = null,
    /** 鎖屏小工具: what the MollyDrop lock-screen widgets can show, in the order ticked. */
    val lockPicks: List<LockPick> = emptyList(),
) {
    fun set(id: String?): WallSet? = id?.let { i -> sets.firstOrNull { it.id == i } }

    /** A profile with live content for the one being edited. */
    fun profile(id: String): SaverProfile? = profiles.firstOrNull { it.id == id }?.let {
        if (it.id == editId) it.copy(saver = saver, clock = clock, quote = quote, countdown = countdown) else it
    }

    /** This state showing profile [id]'s screensaver. */
    fun showing(id: String): AppState {
        if (id == editId) return this
        val p = profiles.firstOrNull { it.id == id } ?: return this
        return copy(saver = p.saver, clock = p.clock, quote = p.quote, countdown = p.countdown)
    }

    /** Start editing [id]: park the current one in the list, load [id] at the top level. */
    fun editProfile(id: String): AppState {
        if (id == editId) return this
        val target = profiles.firstOrNull { it.id == id } ?: return this
        val parked = profiles.map { if (it.id == editId) it.copy(saver = saver, clock = clock, quote = quote, countdown = countdown) else it }
        return copy(profiles = parked, editId = id, saver = target.saver, clock = target.clock, quote = target.quote, countdown = target.countdown)
    }

    /** Ticks / unticks [item] of profile [id] for the lock screen. Ticking past the limit does nothing. */
    fun toggleLock(id: String, item: SaverItem): AppState {
        val p = LockPick(id, item)
        return when {
            lockPicks.any { it.key == p.key } -> copy(lockPicks = lockPicks.filter { it.key != p.key })
            lockPicks.size >= LockPick.MAX -> this
            else -> copy(lockPicks = lockPicks + p)
        }
    }

    fun updateProfile(id: String, f: (SaverProfile) -> SaverProfile): AppState =
        copy(profiles = profiles.map { if (it.id == id) f(it) else it })

    /** Moves the edited content back into the list so the list is complete (for saving a copy etc.). */
    fun syncedProfiles(): List<SaverProfile> = profiles.map { profile(it.id)!! }

    /** First profile (by priority) whose rule matches; else the fallback; null = no screensaver. */
    fun pickProfile(ctx: RuleContext): String? =
        profiles.firstOrNull { it.rule.matches(ctx) }?.id ?: fallbackId?.takeIf { f -> profiles.any { it.id == f } }

    /** Older versions had one or two fixed screensavers. Turns them into the profile list. */
    fun ensureProfiles(newId: () -> String): AppState {
        if (profiles.isNotEmpty()) return if (profiles.any { it.id == editId }) this else copy(editId = profiles.first().id).let { st ->
            val p = profiles.first(); st.copy(saver = p.saver, clock = p.clock, quote = p.quote, countdown = p.countdown)
        }
        val cur = SaverProfile(newId(), curName, saver, clock, quote, countdown)
        val list = if (otherProfile == null) {
            listOf(cur)
        } else {
            val other = otherProfile.copy(id = newId())
            // ☀ (A) had the time window; ☾ (B) was "the rest of the time".
            val a = (if (curIsB) other else cur).copy(rule = ProfileRule(useTime = true, startMin = aStartMin, endMin = aEndMin))
            val b = if (curIsB) cur else other
            listOf(a, b)
        }
        val fb = if (list.size == 2) list[1].id else list[0].id
        return copy(profiles = list, editId = cur.id, fallbackId = fb, otherProfile = null)
    }
}

/** What the phone looks like right now, for matching rules. */
data class RuleContext(val dayOfWeek: Int, val minuteOfDay: Int, val connectedSsid: String?, val nearbySsids: Set<String>?)

@Serializable
enum class WifiMode(val label: String) { CONNECTED("連著"), NEARBY("附近有"), NOT_NEARBY("附近沒有") }

/** When a screensaver applies. With both parts on, [needBoth] decides AND vs OR. No part on = never. */
@Serializable
data class ProfileRule(
    val useTime: Boolean = false,
    /** 1 = Monday … 7 = Sunday */
    val days: Set<Int> = (1..7).toSet(),
    val allDay: Boolean = false,
    val startMin: Int = 540,
    val endMin: Int = 1080,
    val useWifi: Boolean = false,
    val wifiMode: WifiMode = WifiMode.CONNECTED,
    val ssids: List<String> = emptyList(),
    val needBoth: Boolean = true,
) {
    fun timeMatches(c: RuleContext): Boolean {
        if (allDay) return c.dayOfWeek in days
        return if (startMin <= endMin) {
            c.dayOfWeek in days && c.minuteOfDay in startMin until endMin
        } else {
            // Overnight (e.g. 23:00–08:00): the early-morning part belongs to the day it started on.
            (c.dayOfWeek in days && c.minuteOfDay >= startMin) ||
                (((c.dayOfWeek + 5) % 7 + 1) in days && c.minuteOfDay < endMin)
        }
    }

    fun wifiMatches(c: RuleContext): Boolean {
        if (ssids.isEmpty()) return false
        return when (wifiMode) {
            WifiMode.CONNECTED -> c.connectedSsid != null && c.connectedSsid in ssids
            WifiMode.NEARBY -> (c.nearbySsids.orEmpty() + listOfNotNull(c.connectedSsid)).any { it in ssids }
            // Unknown scan results count as "not nearby" only if we're also not connected to one of them.
            WifiMode.NOT_NEARBY -> (c.nearbySsids.orEmpty() + listOfNotNull(c.connectedSsid)).none { it in ssids }
        }
    }

    fun matches(c: RuleContext): Boolean = when {
        useTime && useWifi -> if (needBoth) timeMatches(c) && wifiMatches(c) else timeMatches(c) || wifiMatches(c)
        useTime -> timeMatches(c)
        useWifi -> wifiMatches(c)
        else -> false
    }
}

/** One screensaver: everything it shows is its own, plus when it applies. */
@Serializable
data class SaverProfile(
    val id: String = "",
    val name: String,
    val saver: SaverCfg = SaverCfg(),
    val clock: ClockCfg = ClockCfg(),
    val quote: QuoteCfg = QuoteCfg(),
    val countdown: CountdownCfg = CountdownCfg(),
    val rule: ProfileRule = ProfileRule(),
)
