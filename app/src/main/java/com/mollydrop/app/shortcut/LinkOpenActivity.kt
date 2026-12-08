package com.mollydrop.app.shortcut

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast

/**
 * Invisible hop for link shortcuts: the launcher opens this, and it hands the link to the target app
 * exactly like Tasker's "Browse URL" does (plain VIEW + NEW_TASK, no BROWSABLE: custom-scheme deep links
 * such as grokbot:// often don't declare it). Because the shortcut only stores url/pkg extras,
 * how the link is opened can change in later versions without re-adding the shortcut.
 */
class LinkOpenActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra(EXTRA_URL)
        val pkg = intent.getStringExtra(EXTRA_PKG)?.takeIf { it.isNotBlank() }
        if (url != null) open(url, pkg)
        finish()
        overridePendingTransition(0, 0)
    }

    private fun open(url: String, pkg: String?) {
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return
        fun view(p: String?) = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (p != null) setPackage(p)
        }
        val tries = listOfNotNull(pkg?.let { view(it) }, view(null))
        for (i in tries) {
            try { startActivity(i); return } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
        }
        Toast.makeText(this, "沒有 app 打得開這個連結", Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val ACTION = "com.mollydrop.app.OPEN_LINK"
        const val EXTRA_URL = "url"
        const val EXTRA_PKG = "pkg"
    }
}
