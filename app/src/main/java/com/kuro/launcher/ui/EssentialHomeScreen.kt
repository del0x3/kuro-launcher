package com.kuro.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kuro.launcher.domain.AppEntry

@Composable
fun EssentialHomeScreen(
    favorites: List<AppEntry>,
    batteryPercent: Int,
    clockText: String,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenCatalog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KuroPalette.ObsidianBlack)
            .systemBarsPadding()
            .padding(horizontal = 32.dp, vertical = 28.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "KURO 黒",
                color = KuroPalette.WashiWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 4.sp
            )
            Text(
                text = if (batteryPercent >= 0) "$batteryPercent%" else "",
                color = KuroPalette.AshMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 1.sp
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.CenterStart
        ) {
            if (favorites.isEmpty()) {
                Text(
                    text = "Open Catalog to pin apps",
                    color = KuroPalette.AshMuted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Light
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    favorites.forEach { app ->
                        Text(
                            text = app.displayName,
                            color = KuroPalette.WashiWhite,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onLaunchApp(app) }
                                )
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = clockText,
                color = KuroPalette.AshMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 1.sp
            )
            Text(
                text = "Catalog",
                color = KuroPalette.WashiWhite,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 1.5.sp,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenCatalog
                    )
                    .padding(vertical = 6.dp, horizontal = 4.dp)
            )
        }
    }
}
