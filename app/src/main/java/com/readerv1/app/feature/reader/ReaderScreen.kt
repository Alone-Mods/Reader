package com.readerv1.app.feature.reader

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.readerv1.app.core.data.ChapterRecord
import com.readerv1.app.core.data.ColorFilterMode
import com.readerv1.app.core.data.ReaderMode
import com.readerv1.app.core.data.SeriesRecord
import com.readerv1.app.core.designsystem.ImageQuality
import com.readerv1.app.core.designsystem.LocalGlassConfig
import com.readerv1.app.core.designsystem.LocalThemePalette
import com.readerv1.app.core.designsystem.ReaderColors
import com.readerv1.app.core.designsystem.liquidGlass
import com.readerv1.app.core.local.CbzPageRequest
import com.readerv1.app.core.local.ReaderImageLoader
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    series: SeriesRecord,
    chapter: ChapterRecord,
    initialPageOverride: Int? = null,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
    onBack: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onUpdateSeriesSettings: (SeriesRecord) -> Unit,
    onImageQualityChange: (ImageQuality) -> Unit,
    onProgressChanged: (pageIndex: Int, isRead: Boolean) -> Unit,
    onBookmarkPage: (pageIndex: Int) -> Unit,
    onBookmarkChapter: () -> Unit,
) {
    val context = LocalContext.current
    val imageQuality = LocalGlassConfig.current.imageQuality
    val palette = LocalThemePalette.current
    val imageLoader = remember(context) { ReaderImageLoader.get(context) }
    val hazeState = remember { HazeState() }
    val scope = rememberCoroutineScope()

    var showHud by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }
    var bookmarkSavedNotice by remember { mutableStateOf<String?>(null) }
    val startPage = initialPageOverride ?: chapter.lastReadPage
    var currentPage by remember(chapter.id, initialPageOverride) {
        mutableIntStateOf(startPage.coerceIn(0, (chapter.pageEntries.size - 1).coerceAtLeast(0)))
    }
    var zoomScale by remember { mutableFloatStateOf(1f) }

    // Keep screen on while reading if enabled for this series
    DisposableEffect(series.keepScreenOn) {
        val window = (context as? ComponentActivity)?.window
        if (series.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val colorFilter = remember(series.colorFilter) { buildColorFilter(series.colorFilter) }
    val pageModels = remember(chapter.id, chapter.pageEntries, chapter.isZipArchive, chapter.sourceUri) {
        chapter.pageEntries.map { entry ->
            if (chapter.isZipArchive) CbzPageRequest(chapter.sourceUri, entry) else entry
        }
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)
    val pagerState = rememberPagerState(
        initialPage = currentPage,
        pageCount = { pageModels.size.coerceAtLeast(1) },
    )

    // Preload next 2 pages ahead at active ImageQuality
    LaunchedEffect(currentPage, pageModels, imageQuality) {
        for (offset in 1..2) {
            val targetIdx = currentPage + offset
            if (targetIdx in pageModels.indices) {
                imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(pageModels[targetIdx])
                        .allowHardware(false)
                        .bitmapConfig(imageQuality.bitmapConfig)
                        .size(imageQuality.maxWidth, imageQuality.maxHeight)
                        .scale(Scale.FIT)
                        .build()
                )
            }
        }
    }

    // Sync scroll/pager progress -> SQLite
    LaunchedEffect(series.readerMode, listState, chapter.id) {
        if (series.readerMode == ReaderMode.WEBTOON) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect { idx ->
                    currentPage = idx
                    val reachedEnd = pageModels.isNotEmpty() && idx >= pageModels.lastIndex
                    onProgressChanged(idx, reachedEnd)
                }
        }
    }

    LaunchedEffect(series.readerMode, pagerState, chapter.id) {
        if (series.readerMode != ReaderMode.WEBTOON) {
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .collect { idx ->
                    currentPage = idx
                    val reachedEnd = pageModels.isNotEmpty() && idx >= pageModels.lastIndex
                    onProgressChanged(idx, reachedEnd)
                }
        }
    }

    val transformState = rememberTransformableState { zoomChange, _, _ ->
        zoomScale = (zoomScale * zoomChange).coerceIn(1f, 3f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ReaderColors.PitchBlack),
    ) {
        // Main Reader Canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .transformable(state = transformState, enabled = zoomScale > 1.01f)
                .graphicsLayer(
                    scaleX = zoomScale,
                    scaleY = zoomScale,
                )
                .pointerInput(series.readerMode, pageModels.size) {
                    detectTapGestures(
                        onDoubleTap = {
                            zoomScale = if (zoomScale > 1.2f) 1f else 2f
                        },
                        onTap = { offset ->
                            if (showQuickSettings) {
                                showQuickSettings = false
                                return@detectTapGestures
                            }
                            val width = size.width.toFloat()
                            when {
                                series.readerMode != ReaderMode.WEBTOON && offset.x < width * 0.28f -> {
                                    val target = if (series.readerMode == ReaderMode.PAGED_RTL) currentPage + 1 else currentPage - 1
                                    if (target in pageModels.indices) {
                                        scope.launch { pagerState.animateScrollToPage(target) }
                                    }
                                }
                                series.readerMode != ReaderMode.WEBTOON && offset.x > width * 0.72f -> {
                                    val target = if (series.readerMode == ReaderMode.PAGED_RTL) currentPage - 1 else currentPage + 1
                                    if (target in pageModels.indices) {
                                        scope.launch { pagerState.animateScrollToPage(target) }
                                    }
                                }
                                else -> showHud = !showHud
                            }
                        },
                    )
                },
        ) {
            if (pageModels.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "[ No readable pages found in chapter. ]",
                        color = ReaderColors.MutedWhite,
                        fontSize = 14.sp,
                    )
                }
            } else if (series.readerMode == ReaderMode.WEBTOON) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(series.webtoonGapDp.dp),
                ) {
                    itemsIndexed(pageModels) { idx, model ->
                        var retryToken by remember(model) { mutableIntStateOf(0) }
                        val request = remember(model, retryToken, imageQuality) {
                            ImageRequest.Builder(context)
                                .data(model)
                                .allowHardware(false)
                                .bitmapConfig(imageQuality.bitmapConfig)
                                .size(imageQuality.maxWidth, imageQuality.maxHeight)
                                .scale(Scale.FIT)
                                .setParameter("retry", retryToken, memoryCacheKey = null)
                                .setParameter("q", imageQuality.name, memoryCacheKey = null)
                                .build()
                        }
                        SubcomposeAsyncImage(
                            model = request,
                            imageLoader = imageLoader,
                            contentDescription = "Page ${idx + 1}",
                            contentScale = ContentScale.FillWidth,
                            colorFilter = colorFilter,
                            loading = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(420.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            color = ReaderColors.SoftWhite,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Text(
                                            text = "Page ${idx + 1}",
                                            color = ReaderColors.MutedWhite,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            },
                            error = { state ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                        .clickable { retryToken++ },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 24.dp),
                                    ) {
                                        Text(
                                            text = "[ Failed to load page ${idx + 1} • Tap to retry ]",
                                            color = ReaderColors.GlowWhite,
                                            fontSize = 12.sp,
                                        )
                                        val errReason = state.result.throwable.localizedMessage
                                        if (!errReason.isNullOrBlank()) {
                                            Text(
                                                text = errReason,
                                                color = ReaderColors.MutedWhite,
                                                fontSize = 10.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = series.webtoonPaddingDp.dp),
                        )
                    }
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    reverseLayout = series.readerMode == ReaderMode.PAGED_RTL,
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    var retryToken by remember(pageModels[pageIndex]) { mutableIntStateOf(0) }
                    val request = remember(pageModels[pageIndex], retryToken, imageQuality) {
                        ImageRequest.Builder(context)
                            .data(pageModels[pageIndex])
                            .allowHardware(false)
                            .bitmapConfig(imageQuality.bitmapConfig)
                            .size(imageQuality.maxWidth, imageQuality.maxHeight)
                            .scale(Scale.FIT)
                            .setParameter("retry", retryToken, memoryCacheKey = null)
                            .setParameter("q", imageQuality.name, memoryCacheKey = null)
                            .build()
                    }
                    SubcomposeAsyncImage(
                        model = request,
                        imageLoader = imageLoader,
                        contentDescription = "Page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        colorFilter = colorFilter,
                        loading = {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = ReaderColors.GlowWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        },
                        error = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { retryToken++ },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "[ Failed to load page ${pageIndex + 1} • Tap to retry ]",
                                    color = ReaderColors.GlowWhite,
                                    fontSize = 12.sp,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Custom brightness dimmer overlay
        if (series.brightnessDimmer > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = series.brightnessDimmer.coerceIn(0f, 0.75f))),
            )
        }

        // Persistent subtle page indicator when HUD is hidden
        if (!showHud && pageModels.isNotEmpty()) {
            Text(
                text = "${currentPage + 1} / ${pageModels.size}",
                color = ReaderColors.GlowWhite.copy(alpha = 0.55f),
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 8.dp),
            )
        }

        // Liquid-Glass Top Bar
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(22.dp), glowElevation = 12.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = ReaderColors.GlowWhite,
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                    Text(
                        text = series.title,
                        color = ReaderColors.GlowWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = chapter.title,
                        color = ReaderColors.MutedWhite,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = {
                    onBookmarkPage(currentPage)
                    bookmarkSavedNotice = "Bookmarked Page ${currentPage + 1}"
                }) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = "Bookmark current page",
                        tint = ReaderColors.GlowWhite,
                    )
                }
                IconButton(onClick = { showQuickSettings = !showQuickSettings }) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Reader settings",
                        tint = ReaderColors.GlowWhite,
                    )
                }
            }
        }

        // Liquid-Glass Bottom Scrubber & Chapter Controls
        AnimatedVisibility(
            visible = showHud && !showQuickSettings,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(28.dp), glowElevation = 14.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPreviousChapter, enabled = hasPreviousChapter) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous chapter",
                        tint = if (hasPreviousChapter) ReaderColors.GlowWhite else ReaderColors.MutedWhite,
                    )
                }

                if (pageModels.size > 1) {
                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { target ->
                            val targetPage = target.toInt().coerceIn(0, pageModels.lastIndex)
                            scope.launch {
                                if (series.readerMode == ReaderMode.WEBTOON) {
                                    listState.scrollToItem(targetPage)
                                } else {
                                    pagerState.scrollToPage(targetPage)
                                }
                            }
                        },
                        valueRange = 0f..pageModels.lastIndex.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = ReaderColors.GlowWhite,
                            activeTrackColor = ReaderColors.GlowWhite,
                            inactiveTrackColor = ReaderColors.HairlineBorder,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Text(
                    text = "${currentPage + 1}/${pageModels.size.coerceAtLeast(1)}",
                    color = ReaderColors.SoftWhite,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )

                IconButton(onClick = onNextChapter, enabled = hasNextChapter) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next chapter",
                        tint = if (hasNextChapter) ReaderColors.GlowWhite else ReaderColors.MutedWhite,
                    )
                }
            }
        }

        // Liquid-Glass Quick Reader Settings Sheet
        AnimatedVisibility(
            visible = showQuickSettings,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(24.dp), glowElevation = 16.dp, tintAlpha = 0.72f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Reader Preferences (Per Series)",
                    color = ReaderColors.GlowWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )

                // Reader Mode pills
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderMode.entries.forEach { mode ->
                        val selected = series.readerMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) ReaderColors.GlowWhite else Color.White.copy(alpha = 0.08f))
                                .clickable { onUpdateSeriesSettings(series.copy(readerMode = mode)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) ReaderColors.PitchBlack else ReaderColors.SoftWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                if (series.readerMode == ReaderMode.WEBTOON) {
                    SliderRow(
                        label = "Side Padding (${series.webtoonPaddingDp}dp)",
                        value = series.webtoonPaddingDp.toFloat(),
                        range = 0f..32f,
                        onValueChange = { onUpdateSeriesSettings(series.copy(webtoonPaddingDp = it.toInt())) },
                    )
                    SliderRow(
                        label = "Panel Gap (${series.webtoonGapDp}dp)",
                        value = series.webtoonGapDp.toFloat(),
                        range = 0f..24f,
                        onValueChange = { onUpdateSeriesSettings(series.copy(webtoonGapDp = it.toInt())) },
                    )
                }

                SliderRow(
                    label = "Dimmer (${(series.brightnessDimmer * 100).toInt()}%)",
                    value = series.brightnessDimmer,
                    range = 0f..0.75f,
                    onValueChange = { onUpdateSeriesSettings(series.copy(brightnessDimmer = it)) },
                )

                // Image Quality pills (Max / Medium / Data Saver)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ImageQuality.entries.forEach { q ->
                        val selected = imageQuality == q
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) palette.accent else Color.White.copy(alpha = 0.08f))
                                .clickable { onImageQualityChange(q) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = q.displayName,
                                color = if (selected) palette.onAccent else ReaderColors.SoftWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Color Filter pills
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorFilterMode.entries.forEach { filter ->
                        val selected = series.colorFilter == filter
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) ReaderColors.GlowWhite else Color.White.copy(alpha = 0.08f))
                                .clickable { onUpdateSeriesSettings(series.copy(colorFilter = filter)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = filter.label,
                                color = if (selected) ReaderColors.PitchBlack else ReaderColors.SoftWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                onBookmarkPage(currentPage)
                                bookmarkSavedNotice = "Bookmarked Page ${currentPage + 1}"
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Bookmark Page ${currentPage + 1}",
                            color = ReaderColors.GlowWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                onBookmarkChapter()
                                bookmarkSavedNotice = "Bookmarked Chapter"
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Bookmark Chapter",
                            color = ReaderColors.GlowWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (bookmarkSavedNotice != null) {
                    Text(
                        text = "[ ${bookmarkSavedNotice!!} ]",
                        color = ReaderColors.GlowWhite,
                        fontSize = 11.sp,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Keep Screen On", color = ReaderColors.SoftWhite, fontSize = 13.sp)
                    Switch(
                        checked = series.keepScreenOn,
                        onCheckedChange = { onUpdateSeriesSettings(series.copy(keepScreenOn = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ReaderColors.PitchBlack,
                            checkedTrackColor = ReaderColors.GlowWhite,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Text(text = label, color = ReaderColors.SoftWhite, fontSize = 12.sp)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ReaderColors.GlowWhite,
                activeTrackColor = ReaderColors.GlowWhite,
                inactiveTrackColor = ReaderColors.HairlineBorder,
            ),
            modifier = Modifier.height(28.dp),
        )
    }
}

private fun buildColorFilter(mode: ColorFilterMode): ColorFilter? = when (mode) {
    ColorFilterMode.NONE -> null
    ColorFilterMode.GRAYSCALE -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    ColorFilterMode.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.95f, 0f, 0f, 0f, 12f,
                0f, 0.88f, 0f, 0f, 4f,
                0f, 0f, 0.74f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
    )
    ColorFilterMode.INVERT -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
    )
}
