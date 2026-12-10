package com.kuro.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.kuro.launcher.data.InstalledAppsLoader
import com.kuro.launcher.data.LauncherPrefs
import com.kuro.launcher.domain.AppEntry
import com.kuro.launcher.domain.CatalogEngine
import com.kuro.launcher.domain.RawApp
import com.kuro.launcher.ui.AppCatalogScreen
import com.kuro.launcher.ui.EssentialHomeScreen
import com.kuro.launcher.ui.KuroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private enum class LauncherScreen {
    ESSENTIAL,
    CATALOG
}

class MainActivity : ComponentActivity() {

    private lateinit var prefs: LauncherPrefs
    private var currentScreen by mutableStateOf(LauncherScreen.ESSENTIAL)
    private var rawApps by mutableStateOf<List<RawApp>>(emptyList())
    private var catalogEntries by mutableStateOf<List<AppEntry>>(emptyList())
    private var favoriteEntries by mutableStateOf<List<AppEntry>>(emptyList())
    private var groupedMode by mutableStateOf(true)
    private var clockText by mutableStateOf(formatClock())
    private var kuroTopCounts by mutableStateOf<Map<String, Int>>(emptyMap())
    private var lastReloadAtMs: Long = 0L
    private var reloadJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = LauncherPrefs(this)
        groupedMode = prefs.groupedMode
        reloadCatalogAsync(force = true)

        setContent {
            KuroTheme {
                LauncherRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        clockText = formatClock()
        if (rawApps.isEmpty() || System.currentTimeMillis() - lastReloadAtMs >= RESUME_RELOAD_COOLDOWN_MS) {
            reloadCatalogAsync(force = false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        currentScreen = LauncherScreen.ESSENTIAL
    }

    @Composable
    private fun LauncherRoot() {
        DisposableEffect(Unit) {
            val timeReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    clockText = formatClock()
                }
            }
            val timeFilter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(
                this@MainActivity,
                timeReceiver,
                timeFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            val packageReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    reloadCatalogAsync(force = true)
                }
            }
            val packageFilter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
            }
            ContextCompat.registerReceiver(
                this@MainActivity,
                packageReceiver,
                packageFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            onDispose {
                try {
                    unregisterReceiver(timeReceiver)
                } catch (_: Exception) {
                }
                try {
                    unregisterReceiver(packageReceiver)
                } catch (_: Exception) {
                }
            }
        }

        BackHandler(enabled = currentScreen == LauncherScreen.CATALOG) {
            currentScreen = LauncherScreen.ESSENTIAL
        }

        when (currentScreen) {
            LauncherScreen.ESSENTIAL -> EssentialHomeScreen(
                favorites = favoriteEntries,
                clockText = clockText,
                onLaunchApp = { entry -> launchAndTrack(entry) },
                onOpenCatalog = { currentScreen = LauncherScreen.CATALOG }
            )
            LauncherScreen.CATALOG -> AppCatalogScreen(
                allEntries = catalogEntries,
                groupedMode = groupedMode,
                onToggleGroupedMode = {
                    groupedMode = !groupedMode
                    prefs.groupedMode = groupedMode
                },
                onBackHome = { currentScreen = LauncherScreen.ESSENTIAL },
                onLaunchApp = { entry ->
                    launchAndTrack(entry)
                    currentScreen = LauncherScreen.ESSENTIAL
                },
                onRenameApp = { entry, newAlias ->
                    prefs.setAlias(entry.packageName, newAlias)
                    rebuildFromRaw()
                },
                onToggleFavorite = { entry ->
                    val currentSeed = favoriteEntries.map { it.packageName }
                    prefs.setFavorite(entry.packageName, !entry.isFavorite, currentSeed)
                    rebuildFromRaw()
                },
                onSetGroup = { entry, group ->
                    prefs.setCustomGroup(entry.packageName, group)
                    rebuildFromRaw()
                },
                onToggleHidden = { entry ->
                    prefs.setHidden(entry.packageName, !entry.isHidden)
                    rebuildFromRaw()
                }
            )
        }
    }

    private fun launchAndTrack(entry: AppEntry) {
        prefs.recordLaunch(entry.packageName)
        InstalledAppsLoader.launch(this, entry)
        rebuildFromRaw()
    }

    private fun reloadCatalogAsync(force: Boolean) {
        if (!force && reloadJob?.isActive == true) return
        reloadJob?.cancel()
        val appContext = applicationContext
        reloadJob = lifecycleScope.launch {
            val (loaded, topCounts) = withContext(Dispatchers.IO) {
                InstalledAppsLoader.load(appContext) to InstalledAppsLoader.loadTopAppCountsFromKuroLite(appContext)
            }
            lastReloadAtMs = System.currentTimeMillis()
            rawApps = loaded
            kuroTopCounts = topCounts
            rebuildFromRaw()
        }
    }

    private fun rebuildFromRaw() {
        val packages = rawApps.map { it.packageName }
        val useDefaults = !prefs.favoritesCustomized
        val favoriteOrder = prefs.getFavoriteOrder()
        val entries = CatalogEngine.buildCatalog(
            rawApps = rawApps,
            aliases = prefs.getAliases(packages),
            customGroups = prefs.getCustomGroups(packages),
            favoriteOrder = favoriteOrder,
            hiddenPackages = prefs.getHiddenPackages(),
            useDefaultFavoritesIfUnset = useDefaults
        )
        val mergedCounts = mutableMapOf<String, Int>()
        kuroTopCounts.forEach { (pkg, c) -> mergedCounts[pkg] = (mergedCounts[pkg] ?: 0) + c }
        prefs.getLaunchCounts(packages).forEach { (pkg, c) -> mergedCounts[pkg] = (mergedCounts[pkg] ?: 0) + c }

        catalogEntries = entries
        favoriteEntries = CatalogEngine.resolveHomeEntries(
            entries = entries,
            launchCounts = mergedCounts,
            customFavorites = favoriteOrder,
            favoritesCustomized = prefs.favoritesCustomized
        )
    }

    companion object {
        private const val RESUME_RELOAD_COOLDOWN_MS = 30_000L
        private val CLOCK_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")

        private fun formatClock(): String = LocalTime.now().format(CLOCK_FORMATTER)
    }
}
