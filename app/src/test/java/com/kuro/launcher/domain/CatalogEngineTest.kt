package com.kuro.launcher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogEngineTest {

    private val sampleRaw = listOf(
        RawApp("org.telegram.messenger", "org.telegram.ui.LaunchActivity", "Telegram"),
        RawApp("com.ftband.mono", "com.ftband.mono.MainActivity", "monobank"),
        RawApp("com.kuro.lite", "com.kuro.lite.MainActivity", "KURO Lite"),
        RawApp("com.android.settings", "com.android.settings.Settings", "Settings"),
        RawApp("com.example.custom", "com.example.custom.Main", "Custom Tool")
    )

    @Test
    fun `buildCatalog applies aliases, semantic defaults, and sorting`() {
        val entries = CatalogEngine.buildCatalog(
            rawApps = sampleRaw,
            aliases = mapOf("com.ftband.mono" to "Bank"),
            customGroups = mapOf("com.example.custom" to SemanticGroup.TOOLS),
            favoriteOrder = emptyList(),
            hiddenPackages = setOf("com.android.settings"),
            useDefaultFavoritesIfUnset = true
        )

        val mono = entries.first { it.packageName == "com.ftband.mono" }
        assertEquals("Bank", mono.displayName)
        assertEquals(SemanticGroup.FINANCE, mono.group)
        assertTrue(mono.isFavorite)

        val custom = entries.first { it.packageName == "com.example.custom" }
        assertEquals(SemanticGroup.TOOLS, custom.group)
        assertFalse(custom.isFavorite)

        val settings = entries.first { it.packageName == "com.android.settings" }
        assertTrue(settings.isHidden)

        // Sorted alphabetically by displayName: Bank, Custom Tool, KURO Lite, Settings, Telegram
        assertEquals(
            listOf("Bank", "Custom Tool", "KURO Lite", "Settings", "Telegram"),
            entries.map { it.displayName }
        )
    }

    @Test
    fun `filterCatalog matches both alias and original label and respects hidden flag`() {
        val entries = CatalogEngine.buildCatalog(
            rawApps = sampleRaw,
            aliases = mapOf("com.ftband.mono" to "Bank"),
            customGroups = emptyMap(),
            favoriteOrder = emptyList(),
            hiddenPackages = setOf("com.android.settings"),
            useDefaultFavoritesIfUnset = true
        )

        val visibleOnly = CatalogEngine.filterCatalog(entries, query = "", includeHidden = false)
        assertFalse(visibleOnly.any { it.packageName == "com.android.settings" })

        val byOriginalLabel = CatalogEngine.filterCatalog(entries, query = "mono", includeHidden = false)
        assertEquals(listOf("com.ftband.mono"), byOriginalLabel.map { it.packageName })

        val byAlias = CatalogEngine.filterCatalog(entries, query = "bank", includeHidden = false)
        assertEquals(listOf("com.ftband.mono"), byAlias.map { it.packageName })

        val withHidden = CatalogEngine.filterCatalog(entries, query = "settings", includeHidden = true)
        assertEquals(listOf("com.android.settings"), withHidden.map { it.packageName })
    }

    @Test
    fun `groupCatalog omits empty groups and preserves semantic order`() {
        val entries = CatalogEngine.buildCatalog(
            rawApps = sampleRaw,
            aliases = emptyMap(),
            customGroups = emptyMap(),
            favoriteOrder = listOf("org.telegram.messenger"),
            hiddenPackages = emptySet(),
            useDefaultFavoritesIfUnset = false
        )

        val grouped = CatalogEngine.groupCatalog(entries)
        assertEquals(
            listOf(
                SemanticGroup.COMMUNICATION,
                SemanticGroup.FINANCE,
                SemanticGroup.TOOLS,
                SemanticGroup.SYSTEM,
                SemanticGroup.OTHER
            ),
            grouped.keys.toList()
        )
    }

    @Test
    fun `favorites preserves custom order and excludes hidden apps`() {
        val entries = CatalogEngine.buildCatalog(
            rawApps = sampleRaw,
            aliases = emptyMap(),
            customGroups = emptyMap(),
            favoriteOrder = listOf("com.kuro.lite", "org.telegram.messenger"),
            hiddenPackages = setOf("org.telegram.messenger"),
            useDefaultFavoritesIfUnset = false
        )

        val favs = CatalogEngine.favorites(
            entries = entries,
            favoriteOrder = listOf("com.kuro.lite", "org.telegram.messenger"),
            useDefaultFavoritesIfUnset = false
        )
        assertEquals(listOf("com.kuro.lite"), favs.map { it.packageName })
    }

    @Test
    fun `disambiguates duplicate labels without overriding custom aliases`() {
        val dupRaw = listOf(
            RawApp("com.google.android.apps.messaging", "Main", "Messages"),
            RawApp("com.samsung.android.messaging", "Main", "Messages"),
            RawApp("com.bitwarden.authenticator", "Main", "Authenticator"),
            RawApp("com.azure.authenticator", "Main", "Authenticator")
        )
        val autoDisambiguated = CatalogEngine.buildCatalog(
            rawApps = dupRaw,
            aliases = emptyMap(),
            customGroups = emptyMap(),
            favoriteOrder = emptyList(),
            hiddenPackages = emptySet(),
            useDefaultFavoritesIfUnset = false
        )
        assertEquals(
            listOf(
                "Authenticator · Bitwarden",
                "Authenticator · Microsoft",
                "Messages · Google",
                "Messages · Samsung"
            ),
            autoDisambiguated.map { it.displayName }
        )

        val withCustomAlias = CatalogEngine.buildCatalog(
            rawApps = dupRaw,
            aliases = mapOf("com.google.android.apps.messaging" to "SMS"),
            customGroups = emptyMap(),
            favoriteOrder = emptyList(),
            hiddenPackages = emptySet(),
            useDefaultFavoritesIfUnset = false
        )
        assertEquals(
            listOf(
                "Authenticator · Bitwarden",
                "Authenticator · Microsoft",
                "Messages",
                "SMS"
            ),
            withCustomAlias.map { it.displayName }
        )
    }

    @Test
    fun `resolveHomeEntries keeps 4 prefix slots, dynamic top 5th, and kuro lite 6th`() {
        val homeRaw = listOf(
            RawApp("org.telegram.messenger", "Main", "Telegram"),
            RawApp("com.openai.chatgpt", "Main", "ChatGPT"),
            RawApp("com.discord", "Main", "Discord"),
            RawApp("com.bitwarden.authenticator", "Main", "Bitwarden Authenticator"),
            RawApp("com.ftband.mono", "Main", "monobank"),
            RawApp("com.bereal.ft", "Main", "BeReal"),
            RawApp("com.kuro.lite", "Main", "KURO Lite")
        )
        val entries = CatalogEngine.buildCatalog(
            rawApps = homeRaw,
            aliases = emptyMap(),
            customGroups = emptyMap(),
            favoriteOrder = emptyList(),
            hiddenPackages = emptySet(),
            useDefaultFavoritesIfUnset = true
        )

        val resolved = CatalogEngine.resolveHomeEntries(
            entries = entries,
            launchCounts = mapOf("org.telegram.messenger" to 50, "com.bereal.ft" to 12, "com.ftband.mono" to 4),
            customFavorites = emptyList(),
            favoritesCustomized = false
        )
        assertEquals(
            listOf(
                "org.telegram.messenger",
                "com.openai.chatgpt",
                "com.discord",
                "com.bitwarden.authenticator",
                "com.bereal.ft",
                "com.kuro.lite"
            ),
            resolved.map { it.packageName }
        )
    }
}
