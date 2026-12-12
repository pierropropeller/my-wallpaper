package com.mollydrop.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.core.content.ContextCompat
import com.mollydrop.app.core.RotateWorker
import com.mollydrop.app.data.Store
import com.mollydrop.app.dream.MollyDream

class MollyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        RotateWorker.schedule(this)
        // While our process is alive, react to light/dark switches soon (otherwise the 15-minute
        // worker catches it). Only a real light/dark change counts, not rotation etc., and a short
        // wait lets a quick back-and-forth settle into one change.
        var night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        ContextCompat.registerReceiver(
            this,
            object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    val now = Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                    if (now != night) { night = now; RotateWorker.kick(c, 3_000) }
                }
            },
            IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        // Unlocking, or the wallpaper changing under us: check soon whether ours got replaced
        // (cheap when it didn't), instead of waiting up to 15 minutes.
        ContextCompat.registerReceiver(
            this,
            object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) = RotateWorker.kick(c, 2_000)
            },
            IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                @Suppress("DEPRECATION") addAction(Intent.ACTION_WALLPAPER_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    companion object {
        /** Kill switch for the screensaver: disabling the component removes it from system settings. */
        fun setDreamEnabled(context: Context, enabled: Boolean) {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, MollyDream::class.java),
                if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
