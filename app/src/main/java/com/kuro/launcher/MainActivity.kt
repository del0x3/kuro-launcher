package com.kuro.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.kuro.launcher.data.InstalledAppsLoader
import com.kuro.launcher.data.LauncherPrefs
import com.kuro.launcher.domain.AppEntry
import com.kuro.launcher.domain.CatalogEngine
import com.kuro.launcher.domain.RawApp
import com.kuro.launcher.domain.SemanticGroup
import com.kuro.launcher.ui.AppCatalogScreen
import com.kuro.launcher.ui.EssentialHomeScreen
import com.kuro.launcher.ui.KuroTheme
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
    private var batteryPercent by mutableIntStateOf(-1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = LauncherPrefs(this)
        groupedMode = prefs.groupedMode
        batteryPercent = readBatteryPercent()
        reloadCatalog()

        setContent {
            KuroTheme {
                LauncherRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        clockText = formatClock()
        batteryPercent = readBatteryPercent()
        reloadCatalog()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        currentScreen = LauncherScreen.ESSENTIAL
    }

    @Composable
    private fun LauncherRoot() {
        val receiverState = remember { mutableStateOf(0) }
        DisposableEffect(Unit) {
            val systemReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    when (intent?.action) {
                        Intent.ACTION_BATTERY_CHANGED -> {
                            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                            if (level >= 0 && scale > 0) {
                                batteryPercent = (level * 100) / scale
                            }
                        }
                        Intent.ACTION_TIME_TICK,
                        Intent.ACTION_TIME_CHANGED,
                        Intent.ACTION_TIMEZONE_CHANGED -> {
                            clockText = formatClock()
                        }
                    }
                    receiverState.value++
                }
            }
            val systemFilter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(
                this@MainActivity,
                systemReceiver,
                systemFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            val packageReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    reloadCatalog()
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
                runCatching { unregisterReceiver(systemReceiver) }
                runCatching { unregisterReceiver(packageReceiver) }
            }
        }

        BackHandler(enabled = true) {
            if (currentScreen == LauncherScreen.CATALOG) {
                currentScreen = LauncherScreen.ESSENTIAL
            }
        }

        when (currentScreen) {
            LauncherScreen.ESSENTIAL -> EssentialHomeScreen(
                favorites = favoriteEntries,
                batteryPercent = batteryPercent,
                clockText = clockText,
                onLaunchApp = { entry -> InstalledAppsLoader.launch(this, entry) },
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
                    InstalledAppsLoader.launch(this, entry)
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

    private fun reloadCatalog() {
        rawApps = InstalledAppsLoader.load(this)
        rebuildFromRaw()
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
        catalogEntries = entries
        favoriteEntries = CatalogEngine.favorites(
            entries = entries,
            favoriteOrder = favoriteOrder,
            useDefaultFavoritesIfUnset = useDefaults
        )
    }

    private fun readBatteryPercent(): Int {
        val manager = getSystemService(BATTERY_SERVICE) as? BatteryManager ?: return -1
        val prop = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return prop.takeIf { it in 0..100 } ?: -1
    }

    companion object {
        private val CLOCK_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")

        private fun formatClock(): String = LocalTime.now().format(CLOCK_FORMATTER)
    }
}
