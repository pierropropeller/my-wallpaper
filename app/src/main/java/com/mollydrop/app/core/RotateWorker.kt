package com.mollydrop.app.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mollydrop.app.data.Store
import java.util.concurrent.TimeUnit

/**
 * Runs every 15 minutes (the shortest WorkManager allows) and changes the wallpaper only when
 * the day, the light/dark mode or the schedule changed. Cheap when nothing changed.
 */
class RotateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val res = WallpaperApplier.applyIfNeeded(applicationContext)
        if (res is WallpaperApplier.Result.Failed) notifyFailure(applicationContext, res.reason)
        // Look again a little later: around a light/dark switch the system sometimes swaps the
        // lock screen back right after we set it. Stops by itself once nothing changes.
        if (res is WallpaperApplier.Result.Applied && !inputData.getBoolean(VERIFY, false)) verify(applicationContext)
        // Quotes, countdown and the date move on: keep the lock-screen widgets fresh too.
        com.mollydrop.app.widget.LockWidget.updateAll(applicationContext)
        return Result.success()
    }

    companion object {
        private const val PERIODIC = "mollydrop-rotate"
        private const val NOW = "mollydrop-rotate-now"
        private const val CHECK = "mollydrop-rotate-verify"
        private const val VERIFY = "verify"

        /** A second look 20 s after a change, on its own queue so it isn't swallowed by other kicks. */
        private fun verify(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                CHECK, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<RotateWorker>()
                    .setInitialDelay(20, TimeUnit.SECONDS)
                    .setInputData(androidx.work.workDataOf(VERIFY to true))
                    .build(),
            )
        }

        fun schedule(context: Context) {
            Store.init(context)
            val wm = WorkManager.getInstance(context)
            if (!Store.state.value.toggles.autoRotate) {
                wm.cancelUniqueWork(PERIODIC)
                return
            }
            wm.enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<RotateWorker>(15, TimeUnit.MINUTES).build(),
            )
        }

        /** Check right away (e.g. app opened, theme changed, schedule edited). */
        fun kick(context: Context, delayMs: Long = 0) {
            // REPLACE only swaps a check that hasn't started yet (a burst of kicks becomes one);
            // a run already going finishes, and the applier's lock keeps runs from overlapping.
            WorkManager.getInstance(context).enqueueUniqueWork(
                NOW, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<RotateWorker>().setInitialDelay(delayMs, TimeUnit.MILLISECONDS).build(),
            )
        }

        private fun notifyFailure(context: Context, reason: String) {
            if (!Store.state.value.toggles.notifyOnFail) return
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("errors", "換圖失敗", NotificationManager.IMPORTANCE_DEFAULT))
            val n = NotificationCompat.Builder(context, "errors")
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle("MollyDrop 換壁紙失敗")
                .setContentText(reason)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(1, n)
        }
    }
}
