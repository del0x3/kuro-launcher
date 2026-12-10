package com.kuro.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Process
import com.kuro.launcher.domain.AppEntry
import com.kuro.launcher.domain.RawApp

object InstalledAppsLoader {

    private val ALLOWED_APPS_URI: Uri = Uri.parse("content://com.kuro.lite.allowedapps/allowed")
    private val TOP_APPS_URI: Uri = Uri.parse("content://com.kuro.lite.allowedapps/top")

    fun load(context: Context): List<RawApp> {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return emptyList()
        val ownPackage = context.packageName
        val user = Process.myUserHandle()
        val allowedPackages = loadAllowedPackagesFromKuroLite(context)
        return launcherApps.getActivityList(null, user)
            .asSequence()
            .filter { info ->
                val pkg = info.applicationInfo.packageName
                pkg != ownPackage && (allowedPackages == null || pkg in allowedPackages)
            }
            .map { info ->
                RawApp(
                    packageName = info.applicationInfo.packageName,
                    activityName = info.componentName.className,
                    label = info.label.toString()
                )
            }
            .toList()
    }

    private fun loadAllowedPackagesFromKuroLite(context: Context): Set<String>? {
        return try {
            context.contentResolver.query(ALLOWED_APPS_URI, null, null, null, null)?.use { cursor ->
                val result = HashSet<String>()
                val idx = cursor.getColumnIndex("package_name")
                if (idx >= 0) {
                    while (cursor.moveToNext()) {
                        cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { result.add(it) }
                    }
                }
                result.takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun loadTopAppCountsFromKuroLite(context: Context): Map<String, Int> {
        return try {
            context.contentResolver.query(TOP_APPS_URI, null, null, null, null)?.use { cursor ->
                val result = mutableMapOf<String, Int>()
                val pkgIdx = cursor.getColumnIndex("package_name")
                val countIdx = cursor.getColumnIndex("launch_count")
                if (pkgIdx >= 0 && countIdx >= 0) {
                    while (cursor.moveToNext()) {
                        val pkg = cursor.getString(pkgIdx) ?: continue
                        val count = cursor.getInt(countIdx)
                        if (pkg.isNotBlank() && count > 0) result[pkg] = count
                    }
                }
                result
            } ?: emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun launch(context: Context, entry: AppEntry) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val user = Process.myUserHandle()
        val launched = try {
            if (launcherApps != null) {
                launcherApps.startMainActivity(
                    ComponentName(entry.packageName, entry.activityName),
                    user,
                    null,
                    null
                )
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }

        if (!launched) {
            val fallback = context.packageManager.getLaunchIntentForPackage(entry.packageName)
            if (fallback != null) {
                try {
                    context.startActivity(fallback)
                } catch (_: Exception) {
                }
            }
        }
    }
}
