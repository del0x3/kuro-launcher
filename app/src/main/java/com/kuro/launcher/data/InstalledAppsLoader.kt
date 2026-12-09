package com.kuro.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import com.kuro.launcher.domain.AppEntry
import com.kuro.launcher.domain.RawApp

object InstalledAppsLoader {

    fun load(context: Context): List<RawApp> {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return emptyList()
        val ownPackage = context.packageName
        val user = Process.myUserHandle()
        return launcherApps.getActivityList(null, user)
            .asSequence()
            .filter { it.applicationInfo.packageName != ownPackage }
            .map { info ->
                RawApp(
                    packageName = info.applicationInfo.packageName,
                    activityName = info.componentName.className,
                    label = info.label.toString()
                )
            }
            .toList()
    }

    fun launch(context: Context, entry: AppEntry) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val user = Process.myUserHandle()
        val launched = runCatching {
            launcherApps?.startMainActivity(
                ComponentName(entry.packageName, entry.activityName),
                user,
                null,
                null
            )
            launcherApps != null
        }.getOrDefault(false)

        if (!launched) {
            val fallback = context.packageManager.getLaunchIntentForPackage(entry.packageName)
            if (fallback != null) {
                runCatching { context.startActivity(fallback) }
            }
        }
    }
}
