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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.readerv1.app.core.designsystem.ReaderColors
import com.readerv1.app.core.designsystem.liquidGlass
import com.readerv1.app.core.local.ReaderImageLoader
import com.readerv1.app.core.source.MangaSource
import com.readerv1.app.core.source.SourceChapter
import com.readerv1.app.core.source.SourceManga
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

@Composable
fun OnlineSeriesDetailScreen(
    manga: SourceManga,
    source: MangaSource,
    onBack: () -> Unit,
    onAddToLibrary: (SourceManga, List<SourceChapter>) -> Unit,
    onOpenChapter: (SourceManga, SourceChapter, List<SourceChapter>) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val imageLoader = remember(context) { ReaderImageLoader.get(context) }

    var detailedManga by remember(manga.id) { mutableStateOf(manga) }
    var chapters by remember { mutableStateOf<List<SourceChapter>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var sortDescending by remember { mutableStateOf(false) }
    var descExpanded by remember { mutableStateOf(false) }

    val displayedChapters = remember(chapters, sortDescending) {
        if (sortDescending) chapters.reversed() else chapters
    }

    LaunchedEffect(manga.id, source.id) {
        isLoading = true
        val enriched = runCatching { source.getDetails(manga) }.getOrNull() ?: manga
        detailedManga = enriched
        runCatching { source.getChapters(enriched.id, enriched.memoJson) }
            .onSuccess { chapters = it }
            .onFailure { err -> onError(err.message ?: "Failed to load chapters.") }
        isLoading = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ReaderColors.PitchBlack),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .liquidGlass(shape = RoundedCornerShape(50), glowElevation = 4.dp)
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

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(114.dp)
                            .aspectRatio(0.68f)
                            .liquidGlass(shape = RoundedCornerShape(16.dp)),
                    ) {
                        if (manga.coverUrl != null) {
                            AsyncImage(
                                model = manga.coverUrl,
                                imageLoader = imageLoader,
                                contentDescription = manga.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp)),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = detailedManga.title,
                            color = ReaderColors.GlowWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val infoLine = buildList {
                            add(source.name)
                            if (detailedManga.status.isNotBlank()) add(detailedManga.status)
                            if (detailedManga.rating.isNotBlank()) add(detailedManga.rating)
                        }.joinToString(" • ")
                        Text(
                            text = infoLine,
                            color = ReaderColors.SoftWhite,
                            fontSize = 12.sp,
                        )
                        if (detailedManga.author.isNotBlank()) {
                            Text(
                                text = "By ${detailedManga.author}",
                                color = ReaderColors.MutedWhite,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (chapters.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(ReaderColors.GlowWhite)
                                        .clickable { onOpenChapter(detailedManga, chapters.first(), chapters) }
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = ReaderColors.PitchBlack,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text(
                                        text = "Read Ch. 1",
                                        color = ReaderColors.PitchBlack,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .liquidGlass(shape = RoundedCornerShape(50), glowElevation = 4.dp)
                                    .clickable(enabled = !isLoading) { onAddToLibrary(detailedManga, chapters) }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = null,
                                    tint = ReaderColors.GlowWhite,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Save",
                                    color = ReaderColors.GlowWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                if (detailedManga.genres.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        detailedManga.genres.forEach { genre ->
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

                if (detailedManga.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = detailedManga.description,
                        color = ReaderColors.SoftWhite,
                        fontSize = 12.sp,
                        maxLines = if (descExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 17.sp,
                        modifier = Modifier.clickable { descExpanded = !descExpanded },
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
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

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = ReaderColors.GlowWhite,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        } else if (chapters.isEmpty()) {
            item {
                Text(
                    text = "[ No readable chapters hosted on this source. ]",
                    color = ReaderColors.MutedWhite,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        } else {
            itemsIndexed(displayedChapters, key = { idx, ch -> "${ch.id}_$idx" }) { _, chapter ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChapter(detailedManga, chapter, chapters) },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = chapter.title,
                            color = ReaderColors.GlowWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!chapter.scanlator.isNullOrBlank()) {
                            Text(
                                text = chapter.scanlator,
                                color = ReaderColors.MutedWhite,
                                fontSize = 11.sp,
                                maxLines = 1,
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
        }

        item {
            Spacer(modifier = Modifier.navigationBarsPadding())
        }
    }
}
