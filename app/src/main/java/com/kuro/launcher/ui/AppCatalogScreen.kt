package com.kuro.launcher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kuro.launcher.domain.AppEntry
import com.kuro.launcher.domain.CatalogEngine
import com.kuro.launcher.domain.SemanticGroup

@Composable
fun AppCatalogScreen(
    allEntries: List<AppEntry>,
    groupedMode: Boolean,
    onToggleGroupedMode: () -> Unit,
    onBackHome: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onRenameApp: (AppEntry, String) -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    onSetGroup: (AppEntry, SemanticGroup) -> Unit,
    onToggleHidden: (AppEntry) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showHidden by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<AppEntry?>(null) }

    val hiddenCount = remember(allEntries) { allEntries.count { it.isHidden } }
    val filtered = remember(allEntries, query, showHidden) {
        CatalogEngine.filterCatalog(allEntries, query, includeHidden = showHidden)
    }
    val grouped = remember(filtered, groupedMode, query) {
        if (groupedMode && query.isBlank()) CatalogEngine.groupCatalog(filtered) else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KuroPalette.ObsidianBlack)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "← Home",
                color = KuroPalette.AshMuted,
                fontSize = 14.sp,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onBackHome
                    )
                    .padding(vertical = 6.dp)
            )
            Text(
                text = if (groupedMode) "Grouped" else "A–Z",
                color = KuroPalette.AshMuted,
                fontSize = 13.sp,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleGroupedMode
                    )
                    .padding(vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search",
                        color = KuroPalette.AshDim,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Light
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = KuroPalette.WashiWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(KuroPalette.WashiWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                )
            }
            if (query.isNotEmpty()) {
                Text(
                    text = "×",
                    color = KuroPalette.AshMuted,
                    fontSize = 20.sp,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { query = "" }
                        )
                        .padding(start = 12.dp, bottom = 10.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(KuroPalette.InkHairline)
        )

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (filtered.isEmpty() && query.isNotBlank()) {
                item(key = "empty_search") {
                    Text(
                        text = "No matching apps",
                        color = KuroPalette.AshMuted,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.padding(top = 18.dp)
                    )
                }
            } else if (grouped != null) {
                grouped.forEach { (group, entries) ->
                    item(key = "header_${group.name}") {
                        Text(
                            text = group.title.uppercase(),
                            color = KuroPalette.AshMuted,
                            fontSize = 11.sp,
                            letterSpacing = 2.sp,
                            modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
                        )
                    }
                    items(entries, key = { it.packageName }) { app ->
                        CatalogAppRow(
                            app = app,
                            onTap = { onLaunchApp(app) },
                            onLongPress = { editingApp = app }
                        )
                    }
                }
            } else {
                items(filtered, key = { it.packageName }) { app ->
                    CatalogAppRow(
                        app = app,
                        onTap = { onLaunchApp(app) },
                        onLongPress = { editingApp = app }
                    )
                }
            }

            if (hiddenCount > 0 && query.isBlank()) {
                item(key = "hidden_toggle") {
                    Text(
                        text = if (showHidden) "Hide hidden apps" else "Show hidden ($hiddenCount)",
                        color = KuroPalette.AshDim,
                        fontSize = 13.sp,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier
                            .padding(top = 18.dp, bottom = 12.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { showHidden = !showHidden }
                            )
                    )
                }
            }
        }
    }

    editingApp?.let { target ->
        AppActionsDialog(
            app = target,
            onDismiss = { editingApp = null },
            onSaveAlias = { newAlias ->
                onRenameApp(target, newAlias)
                editingApp = null
            },
            onToggleFavorite = {
                onToggleFavorite(target)
                editingApp = null
            },
            onSelectGroup = { group ->
                onSetGroup(target, group)
                editingApp = null
            },
            onToggleHidden = {
                onToggleHidden(target)
                editingApp = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CatalogAppRow(
    app: AppEntry,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap,
                onLongClick = onLongPress
            )
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = app.displayName,
            color = if (app.isHidden) KuroPalette.AshMuted else KuroPalette.WashiWhite,
            fontSize = 18.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (app.isFavorite) {
            Text(
                text = "Home",
                color = KuroPalette.AshDim,
                fontSize = 11.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppActionsDialog(
    app: AppEntry,
    onDismiss: () -> Unit,
    onSaveAlias: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectGroup: (SemanticGroup) -> Unit,
    onToggleHidden: () -> Unit
) {
    var aliasInput by remember(app.packageName) { mutableStateOf(app.alias) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(KuroPalette.DialogSurface)
                .border(1.dp, KuroPalette.InkHairline)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = app.label,
                color = KuroPalette.AshMuted,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Box(modifier = Modifier.fillMaxWidth()) {
                if (aliasInput.isEmpty()) {
                    Text(
                        text = "Custom name",
                        color = KuroPalette.AshDim,
                        fontSize = 16.sp
                    )
                }
                BasicTextField(
                    value = aliasInput,
                    onValueChange = { aliasInput = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSaveAlias(aliasInput) }),
                    textStyle = TextStyle(
                        color = KuroPalette.WashiWhite,
                        fontSize = 16.sp
                    ),
                    cursorBrush = SolidColor(KuroPalette.WashiWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(KuroPalette.InkHairline)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Save name",
                    color = KuroPalette.WashiWhite,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable { onSaveAlias(aliasInput) }
                        .padding(vertical = 4.dp)
                )
                if (app.alias.isNotBlank()) {
                    Text(
                        text = "Reset",
                        color = KuroPalette.AshMuted,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clickable { onSaveAlias("") }
                            .padding(vertical = 4.dp)
                    )
                }
            }

            Text(
                text = if (app.isFavorite) "Remove from Home" else "Pin to Home",
                color = KuroPalette.WashiWhite,
                fontSize = 14.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleFavorite)
                    .padding(vertical = 4.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "GROUP",
                    color = KuroPalette.AshMuted,
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SemanticGroup.entries.forEach { group ->
                        val selected = group == app.group
                        Text(
                            text = group.title,
                            color = if (selected) KuroPalette.WashiWhite else KuroPalette.AshDim,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (selected) KuroPalette.AshMuted else KuroPalette.InkHairline
                                )
                                .clickable { onSelectGroup(group) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (app.isHidden) "Unhide app" else "Hide app",
                    color = KuroPalette.AshMuted,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(onClick = onToggleHidden)
                        .padding(vertical = 4.dp)
                )
                Text(
                    text = "Close",
                    color = KuroPalette.AshDim,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}
