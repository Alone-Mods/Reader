package com.readerv1.app.feature.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.readerv1.app.core.data.ChapterRecord
import com.readerv1.app.core.data.SeriesRecord
import com.readerv1.app.core.designsystem.CircularProgressMeter
import com.readerv1.app.core.designsystem.ReaderColors
import com.readerv1.app.core.designsystem.liquidGlass
import com.readerv1.app.core.local.CbzPageRequest
import com.readerv1.app.core.local.ReaderImageLoader
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun SeriesDetailScreen(
    series: SeriesRecord,
    chapters: List<ChapterRecord>,
    onBack: () -> Unit,
    onOpenChapter: (ChapterRecord) -> Unit,
    onToggleBookmark: (ChapterRecord) -> Unit,
    onCycleCategory: () -> Unit,
    onDeleteSeries: () -> Unit,
) {
    val context = LocalContext.current
    val imageLoader = remember(context) { ReaderImageLoader.get(context) }
    val hazeState = remember { HazeState() }
    var sortDescending by remember { mutableStateOf(false) }
    var descExpanded by remember { mutableStateOf(false) }

    val displayedChapters = remember(chapters, sortDescending) {
        if (sortDescending) chapters.reversed() else chapters
    }
    val resumeChapter = remember(chapters) {
        chapters.firstOrNull { !it.isRead } ?: chapters.lastOrNull()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ReaderColors.PitchBlack),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(50), glowElevation = 6.dp)
                                .clickable(onClick = onBack)
                                .padding(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = ReaderColors.GlowWhite,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(50), glowElevation = 6.dp)
                                .clickable(onClick = onDeleteSeries)
                                .padding(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove from library",
                                tint = ReaderColors.SoftWhite,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val coverModel = series.coverUri?.let { raw ->
                            CbzPageRequest.fromKeyOrNull(raw) ?: raw
                        }
                        Box(
                            modifier = Modifier
                                .width(118.dp)
                                .aspectRatio(0.68f)
                                .liquidGlass(shape = RoundedCornerShape(16.dp), glowElevation = 10.dp),
                        ) {
                            AsyncImage(
                                model = coverModel,
                                imageLoader = imageLoader,
                                contentDescription = series.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp)),
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = series.title,
                                color = ReaderColors.GlowWhite,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .liquidGlass(shape = RoundedCornerShape(50), glowElevation = 2.dp)
                                        .clickable(onClick = onCycleCategory)
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = series.category,
                                        color = ReaderColors.GlowWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .liquidGlass(shape = RoundedCornerShape(50), glowElevation = 0.dp)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = series.readerMode.label,
                                        color = ReaderColors.MutedWhite,
                                        fontSize = 11.sp,
                                    )
                                }
                            }

                            val metaLine = buildList {
                                add("${chapters.size} ch")
                                add(series.sourceType)
                                if (series.status.isNotBlank()) add(series.status)
                                if (series.rating.isNotBlank()) add(series.rating)
                            }.joinToString(" • ")
                            Text(
                                text = metaLine,
                                color = ReaderColors.MutedWhite,
                                fontSize = 12.sp,
                            )
                            if (series.author.isNotBlank()) {
                                Text(
                                    text = "By ${series.author}",
                                    color = ReaderColors.MutedWhite,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            val readCount = remember(chapters) { chapters.count { it.isRead } }
                            val progress = if (chapters.isNotEmpty()) readCount.toFloat() / chapters.size else 0f

                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (resumeChapter != null) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(ReaderColors.GlowWhite)
                                            .clickable { onOpenChapter(resumeChapter) }
                                            .padding(horizontal = 16.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = ReaderColors.PitchBlack,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = if (resumeChapter.lastReadPage > 0) "Resume" else "Read Ch. 1",
                                            color = ReaderColors.PitchBlack,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                CircularProgressMeter(
                                    progress = progress,
                                    size = 38.dp,
                                    strokeWidth = 3.dp,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                    }

                    val genreList = remember(series.genres) {
                        series.genres.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    }
                    if (genreList.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            genreList.forEach { genre ->
                                Box(
                                    modifier = Modifier
                                        .liquidGlass(shape = RoundedCornerShape(50))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = genre,
                                        color = ReaderColors.SoftWhite,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                    }

                    if (series.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = series.description,
                            color = ReaderColors.SoftWhite,
                            fontSize = 12.sp,
                            maxLines = if (descExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 17.sp,
                            modifier = Modifier.clickable { descExpanded = !descExpanded },
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Chapters (${chapters.size})",
                            color = ReaderColors.GlowWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sortDescending = !sortDescending }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Toggle chapter order",
                                tint = ReaderColors.SoftWhite,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (sortDescending) "Latest" else "Ch. 1",
                                color = ReaderColors.MutedWhite,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            items(displayedChapters, key = { it.id }) { chapter ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChapter(chapter) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chapter.title,
                                color = if (chapter.isRead) ReaderColors.MutedWhite else ReaderColors.GlowWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val progressLabel = when {
                                chapter.isRead && chapter.pageEntries.isNotEmpty() -> "Read • ${chapter.pageEntries.size} pages"
                                chapter.isRead -> "Read"
                                chapter.lastReadPage > 0 && chapter.pageEntries.isNotEmpty() ->
                                    "Page ${chapter.lastReadPage + 1} / ${chapter.pageEntries.size}"
                                chapter.pageEntries.isNotEmpty() -> "${chapter.pageEntries.size} pages"
                                else -> "Online"
                            }
                            Text(
                                text = progressLabel,
                                color = ReaderColors.MutedWhite,
                                fontSize = 11.sp,
                            )
                        }

                        IconButton(onClick = { onToggleBookmark(chapter) }) {
                            Icon(
                                imageVector = if (chapter.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "Bookmark chapter",
                                tint = if (chapter.isBookmarked) ReaderColors.GlowWhite else ReaderColors.MutedWhite,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.08f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }
}
