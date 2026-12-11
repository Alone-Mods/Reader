package com.readerv1.app.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.readerv1.app.core.data.HistoryEntry
import com.readerv1.app.core.designsystem.ReaderColors
import com.readerv1.app.core.designsystem.liquidGlass
import com.readerv1.app.core.local.CbzPageRequest
import com.readerv1.app.core.local.ReaderImageLoader
import dev.chrisbanes.haze.HazeState
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(
    history: List<HistoryEntry>,
    fourthWallEnabled: Boolean,
    onFourthWallToggle: (Boolean) -> Unit,
    onOpenHistoryEntry: (HistoryEntry) -> Unit,
    hazeState: HazeState,
    bottomContentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val imageLoader = remember(context) { ReaderImageLoader.get(context) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ReaderColors.PitchBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Reading History",
                color = ReaderColors.GlowWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(14.dp))

            // ORV-inspired "Fourth Wall" incognito mode toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(18.dp), glowElevation = 8.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Fourth Wall (Incognito)",
                        color = ReaderColors.GlowWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Pause reading history & hide chapter footprint",
                        color = ReaderColors.MutedWhite,
                        fontSize = 12.sp,
                    )
                }
                Switch(
                    checked = fourthWallEnabled,
                    onCheckedChange = onFourthWallToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ReaderColors.PitchBlack,
                        checkedTrackColor = ReaderColors.GlowWhite,
                        uncheckedThumbColor = ReaderColors.SoftWhite,
                        uncheckedTrackColor = ReaderColors.ObsidianSurface,
                    ),
                )
            }
        }

        if (fourthWallEnabled) {
            item {
                Text(
                    text = "[ The Fourth Wall is active. History is paused. ]",
                    color = ReaderColors.SoftWhite,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        if (history.isEmpty()) {
            item {
                Text(
                    text = "Chapters you read will appear here automatically.",
                    color = ReaderColors.MutedWhite,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else {
            items(history, key = { it.id }) { entry ->
                val coverModel = entry.coverUri?.let { CbzPageRequest.fromKeyOrNull(it) ?: it }
                val dateText = remember(entry.readAt) {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(Date(entry.readAt))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(16.dp), glowElevation = 6.dp)
                        .clickable { onOpenHistoryEntry(entry) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(
                        model = coverModel,
                        imageLoader = imageLoader,
                        contentDescription = entry.seriesTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 48.dp, height = 68.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.seriesTitle,
                            color = ReaderColors.GlowWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = entry.chapterTitle,
                            color = ReaderColors.SoftWhite,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = dateText,
                            color = ReaderColors.MutedWhite,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}
