package com.kuro.launcher.domain

object CatalogEngine {

    const val MAX_FAVORITES = 7

    val defaultFavoritesOrder: List<String> = listOf(
        "org.telegram.messenger",
        "com.samsung.android.dialer",
        "com.sec.android.app.camera",
        "com.ftband.mono",
        "com.google.android.calendar",
        "com.kuro.lite"
    )

    private val communicationPackages = setOf(
        "org.telegram.messenger",
        "com.whatsapp",
        "com.viber.voip",
        "org.thoughtcrime.securesms",
        "com.discord",
        "com.samsung.android.dialer",
        "com.samsung.android.messaging",
        "com.google.android.apps.messaging",
        "com.google.android.apps.tachyon",
        "com.google.android.gm",
        "com.microsoft.office.outlook",
        "us.zoom.videomeetings",
        "com.linkedin.android"
    )

    private val financePackages = setOf(
        "com.ftband.mono",
        "ua.privatbank.ap24",
        "com.fuib.android.spot.online",
        "ua.raiffeisen.myraif",
        "ua.otpbank.android",
        "ua.alfabank.mobile.android",
        "com.google.android.apps.walletnfcrel",
        "com.bybit.app",
        "com.moneybookers.skrillpayments",
        "com.luxonpayments.luxonpay",
        "ua.gov.diia.app",
        "ua.gov.reserveplus",
        "ua.mycredit.mycredit",
        "com.floor12apps.creditplus",
        "dev.uastar.egroshi"
    )

    private val toolsPackages = setOf(
        "com.kuro.lite",
        "com.samsung.android.app.notes",
        "com.google.android.apps.docs",
        "com.google.android.apps.docs.editors.docs",
        "com.google.android.apps.docs.editors.sheets",
        "com.google.android.apps.docs.editors.slides",
        "com.google.android.apps.tasks",
        "com.google.android.calendar",
        "com.google.android.calculator",
        "com.google.android.apps.translate",
        "com.google.android.apps.maps",
        "com.x8bit.bitwarden",
        "com.bitwarden.authenticator",
        "com.google.android.apps.authenticator2",
        "com.azure.authenticator",
        "com.sec.android.app.clockpackage",
        "com.sec.android.app.camera",
        "com.sec.android.app.myfiles",
        "com.sec.android.app.voicenote",
        "com.openai.chatgpt",
        "com.anthropic.claude",
        "com.google.android.apps.bard",
        "org.videolan.vlc",
        "com.crisprogrammerstudio.mdreader"
    )

    private val systemPackages = setOf(
        "com.android.settings",
        "com.android.vending",
        "com.samsung.android.app.routines",
        "com.samsung.android.app.contacts",
        "com.sec.android.gallery3d",
        "com.google.android.apps.photos",
        "com.android.stk",
        "com.android.stk2",
        "com.android.chrome"
    )

    fun defaultGroupFor(packageName: String): SemanticGroup = when (packageName) {
        in communicationPackages -> SemanticGroup.COMMUNICATION
        in financePackages -> SemanticGroup.FINANCE
        in toolsPackages -> SemanticGroup.TOOLS
        in systemPackages -> SemanticGroup.SYSTEM
        else -> SemanticGroup.OTHER
    }

    fun buildCatalog(
        rawApps: List<RawApp>,
        aliases: Map<String, String>,
        customGroups: Map<String, SemanticGroup>,
        favoriteOrder: List<String>,
        hiddenPackages: Set<String>,
        useDefaultFavoritesIfUnset: Boolean
    ): List<AppEntry> {
        val activeFavorites = resolveFavoriteOrder(
            rawApps = rawApps,
            favoriteOrder = favoriteOrder,
            useDefaultFavoritesIfUnset = useDefaultFavoritesIfUnset
        ).toSet()

        val mapped = rawApps
            .distinctBy { it.packageName }
            .map { raw ->
                val alias = aliases[raw.packageName].orEmpty().trim()
                val group = customGroups[raw.packageName] ?: defaultGroupFor(raw.packageName)
                AppEntry(
                    packageName = raw.packageName,
                    activityName = raw.activityName,
                    label = raw.label,
                    alias = alias,
                    group = group,
                    isFavorite = raw.packageName in activeFavorites,
                    isHidden = raw.packageName in hiddenPackages
                )
            }

        val duplicateVisibleNames = mapped
            .filter { !it.isHidden }
            .groupingBy { it.displayName.lowercase() }
            .eachCount()
            .filterValues { it > 1 }
            .keys

        return mapped
            .map { entry ->
                if (!entry.isHidden &&
                    entry.alias.isBlank() &&
                    entry.displayName.lowercase() in duplicateVisibleNames
                ) {
                    entry.copy(alias = "${entry.label} · ${vendorTag(entry.packageName)}")
                } else {
                    entry
                }
            }
            .sortedBy { it.displayName.lowercase() }
    }

    private fun vendorTag(packageName: String): String = when {
        packageName.startsWith("com.google.") -> "Google"
        packageName.startsWith("com.samsung.") || packageName.startsWith("com.sec.") -> "Samsung"
        packageName.startsWith("com.android.") -> "System"
        else -> packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }

    fun resolveFavoriteOrder(
        rawApps: List<RawApp>,
        favoriteOrder: List<String>,
        useDefaultFavoritesIfUnset: Boolean
    ): List<String> {
        val installed = rawApps.mapTo(HashSet()) { it.packageName }
        val base = if (favoriteOrder.isEmpty() && useDefaultFavoritesIfUnset) {
            defaultFavoritesOrder
        } else {
            favoriteOrder
        }
        return base.distinct().filter { it in installed }.take(MAX_FAVORITES)
    }

    fun favorites(
        entries: List<AppEntry>,
        favoriteOrder: List<String>,
        useDefaultFavoritesIfUnset: Boolean
    ): List<AppEntry> {
        val byPackage = entries.filter { !it.isHidden }.associateBy { it.packageName }
        val order = if (favoriteOrder.isEmpty() && useDefaultFavoritesIfUnset) {
            defaultFavoritesOrder
        } else {
            favoriteOrder
        }
        return order.distinct().mapNotNull { byPackage[it] }.take(MAX_FAVORITES)
    }

    fun filterCatalog(
        entries: List<AppEntry>,
        query: String,
        includeHidden: Boolean = false
    ): List<AppEntry> {
        val trimmed = query.trim()
        return entries.filter { entry ->
            (includeHidden || !entry.isHidden) &&
                (trimmed.isEmpty() ||
                    entry.displayName.contains(trimmed, ignoreCase = true) ||
                    entry.label.contains(trimmed, ignoreCase = true))
        }
    }

    fun groupCatalog(entries: List<AppEntry>): Map<SemanticGroup, List<AppEntry>> {
        val grouped = LinkedHashMap<SemanticGroup, List<AppEntry>>()
        for (group in SemanticGroup.entries) {
            val items = entries.filter { it.group == group }
            if (items.isNotEmpty()) {
                grouped[group] = items
            }
        }
        return grouped
    }
}
