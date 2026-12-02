package com.mollydrop.app.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Single source of truth. Everything lives in one JSON file in app storage;
 * images are byte-for-byte copies of what the user picked (never cropped).
 */
object Store {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()

    private lateinit var appContext: Context
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private val stateFile get() = File(appContext.filesDir, "state.json")
    private val logFile get() = File(appContext.filesDir, "log.txt")
    private val imageDir get() = File(appContext.filesDir, "images").apply { mkdirs() }

    @Volatile private var loaded = false

    /** True when state.json existed but couldn't be read: never delete images in that case. */
    @Volatile private var loadFailed = false

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            appContext = context.applicationContext
            _state.value = runCatching {
                if (stateFile.exists()) {
                    val text = stateFile.readText()
                    val st = json.decodeFromString(AppState.serializer(), text)
                    if ("\"layout\"" in text) st else migrateLayout(st)
                } else AppState()
            }.getOrElse {
                loadFailed = true
                val backup = File(appContext.filesDir, "state.broken-${System.currentTimeMillis()}.json")
                runCatching { stateFile.copyTo(backup, overwrite = true) }
                log("讀取設定失敗，已備份到 ${backup.name}，改用預設值：${it.message}")
                AppState()
            }.ensureProfiles(::newId)
            loaded = true
        }
    }

    fun update(transform: (AppState) -> AppState) {
        _state.update(transform)
        val snapshot = _state.value
        scope.launch {
            writeLock.withLock {
                val tmp = File(appContext.filesDir, "state.json.tmp")
                tmp.writeText(json.encodeToString(AppState.serializer(), snapshot))
                tmp.renameTo(stateFile)
            }
        }
    }

    /** Copies the picked image into app storage, untouched. Returns the absolute path. */
    fun importImage(uri: Uri): String {
        val cr = appContext.contentResolver
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(cr.getType(uri)) ?: "jpg"
        val out = File(imageDir, "${UUID.randomUUID()}.$ext")
        cr.openInputStream(uri).use { input ->
            requireNotNull(input) { "打不開這張圖" }
            out.outputStream().use { input.copyTo(it) }
        }
        return out.absolutePath
    }

    /** Deletes image files that no set references any more. */
    fun cleanupImages() {
        if (loadFailed) return
        val s = _state.value
        val used = (
            s.sets.flatMap { listOfNotNull(it.home?.path, it.lock?.path) } +
                s.specials.flatMap { sp -> listOf(sp.light, sp.dark).flatMap { listOfNotNull(it.home?.path, it.lock?.path) } } +
                listOfNotNull(s.saver.custom?.path) + s.profiles.mapNotNull { it.saver.custom?.path }
            ).toSet()
        imageDir.listFiles()?.forEach { if (it.absolutePath !in used) it.delete() }
    }

    fun readText(uri: Uri): String =
        appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""

    // ---- tiny log for the "錯誤紀錄" screen ----

    fun log(msg: String) {
        if (!::appContext.isInitialized) return
        val line = "${LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM/dd HH:mm:ss"))}  $msg"
        synchronized(this) {
            val lines = (if (logFile.exists()) logFile.readLines() else emptyList()) + line
            logFile.writeText(lines.takeLast(50).joinToString("\n"))
        }
    }

    fun readLog(): List<String> =
        if (::appContext.isInitialized && logFile.exists()) logFile.readLines().reversed() else emptyList()

    fun clearLog() {
        if (::appContext.isInitialized) logFile.delete()
    }

    // ---- runtime bookkeeping (not part of user settings) ----

    private val prefs get() = appContext.getSharedPreferences("runtime", Context.MODE_PRIVATE)

    var lastAppliedKey: String?
        get() = prefs.getString("lastAppliedKey", null)
        set(v) { prefs.edit().putString("lastAppliedKey", v).apply() }

    var lastAppliedAt: String?
        get() = prefs.getString("lastAppliedAt", null)
        set(v) { prefs.edit().putString("lastAppliedAt", v).apply() }

    /** Wallpaper ids the system gave back when we last set them (-1 = unknown / not set by us). */
    var lastHomeId: Int
        get() = prefs.getInt("lastHomeId", -1)
        set(v) { prefs.edit().putInt("lastHomeId", v).apply() }

    var lastLockId: Int
        get() = prefs.getInt("lastLockId", -1)
        set(v) { prefs.edit().putInt("lastLockId", v).apply() }

    fun newId(): String = UUID.randomUUID().toString().take(8)

    /** Older versions had on/off switches instead of the five-slot layout. */
    private fun migrateLayout(st: AppState): AppState {
        var l = SaverLayout()
        if (!st.countdown.enabled) l = l.put(Slot.TOP, SaverItem.NONE)
        if (!st.clock.enabled) l = l.put(Slot.CENTER, SaverItem.NONE)
        if (!st.quote.enabled) l = l.put(Slot.BOTTOM, SaverItem.NONE)
        if (st.countdown.enabled && st.countdown.style != CountdownStyle.PILL) l = l.put(Slot.TOP, SaverItem.NONE).put(Slot.UPPER, SaverItem.COUNTDOWN)
        return st.copy(saver = st.saver.copy(layout = l, date = DateCfg(font = st.clock.font)))
    }
}
