package com.mollydrop.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.mollydrop.app.core.RotateWorker
import com.mollydrop.app.data.Store
import com.mollydrop.app.dream.MollyDream

class MollyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        RotateWorker.schedule(this)
        // While our process is alive, react to light/dark switches immediately
        // (otherwise the 15-minute worker catches it).
        ContextCompat.registerReceiver(
            this,
            object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) = RotateWorker.kick(c)
            },
            IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED),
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
