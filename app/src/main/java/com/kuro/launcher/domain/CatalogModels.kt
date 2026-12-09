package com.kuro.launcher.domain

enum class SemanticGroup(val title: String) {
    COMMUNICATION("Communication"),
    FINANCE("Finance"),
    TOOLS("Tools"),
    SYSTEM("System"),
    OTHER("Other")
}

data class RawApp(
    val packageName: String,
    val activityName: String,
    val label: String
)

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val alias: String = "",
    val group: SemanticGroup = SemanticGroup.OTHER,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false
) {
    val displayName: String
        get() = alias.ifBlank { label }
}
