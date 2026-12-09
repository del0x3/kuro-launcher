package com.kuro.launcher

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.util.concurrent.Executors

class KuroWallpaperReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_APPLY_IDENTITY_WALLPAPERS) return
        val pending = goAsync()
        val appContext = context.applicationContext
        EXECUTOR.execute {
            try {
                val manager = WallpaperManager.getInstance(appContext)
                appContext.assets.open("kuro_home_black.png").use { stream ->
                    manager.setStream(stream, null, true, WallpaperManager.FLAG_SYSTEM)
                }
                appContext.assets.open("kuro_lock_silence.png").use { stream ->
                    manager.setStream(stream, null, true, WallpaperManager.FLAG_LOCK)
                }
                Log.i(TAG, "APPLIED_IDENTITY_WALLPAPERS: system+lock ok")
            } catch (t: Throwable) {
                Log.e(TAG, "APPLY_FAILED: ${t.message}", t)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_APPLY_IDENTITY_WALLPAPERS =
            "com.kuro.launcher.action.APPLY_IDENTITY_WALLPAPERS"
        private const val TAG = "KuroWallpaper"
        private val EXECUTOR = Executors.newSingleThreadExecutor()
    }
}
