package com.mollydrop.app.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat

/** Wi‑Fi names for screensaver rules. Android only gives names with the location permission on. */
object Wifi {
    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun wm(context: Context) = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private fun clean(s: String?): String? =
        s?.removeSurrounding("\"")?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }

    /** Name of the connected network, or null. */
    @Suppress("DEPRECATION")
    fun connected(context: Context): String? =
        if (!hasPermission(context)) null else runCatching { clean(wm(context).connectionInfo?.ssid) }.getOrNull()

    /** Names from the latest scan (Android limits how often scans run, so this can be a little old). Null = unknown. */
    fun nearby(context: Context): Set<String>? {
        if (!hasPermission(context)) return null
        return runCatching {
            @Suppress("DEPRECATION") wm(context).startScan()
            wm(context).scanResults.mapNotNull {
                @Suppress("DEPRECATION") clean(it.SSID)
            }.toSet()
        }.getOrNull()
    }
}
