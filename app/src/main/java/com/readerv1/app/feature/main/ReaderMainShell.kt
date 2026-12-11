package com.readerv1.app.feature.main

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.readerv1.app.core.data.ChapterRecord
import com.readerv1.app.core.data.ReaderRepository
import com.readerv1.app.core.data.SeriesRecord
import com.readerv1.app.core.designsystem.GlassConfig
import com.readerv1.app.core.designsystem.LocalThemePalette
import com.readerv1.app.core.designsystem.OrvSystemDialog
import com.readerv1.app.core.designsystem.ReaderColors
import com.readerv1.app.core.designsystem.liquidGlass
import com.readerv1.app.core.source.SourceManager
import com.readerv1.app.core.source.SourceManga
import com.readerv1.app.core.update.AppReleaseInfo
import com.readerv1.app.core.update.AppUpdateChecker
import com.readerv1.app.core.update.UpdateCheckResult
import com.readerv1.app.feature.bookmarks.BookmarksScreen
import com.readerv1.app.feature.details.OnlineSeriesDetailScreen
import com.readerv1.app.feature.details.SeriesDetailScreen
import com.readerv1.app.feature.explore.ExploreScreen
import com.readerv1.app.feature.history.HistoryScreen
import com.readerv1.app.feature.library.LibraryScreen
import com.readerv1.app.feature.reader.ReaderScreen
import com.readerv1.app.feature.settings.SettingsScreen
import com.readerv1.app.feature.updates.UpdatesScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

enum class ReaderTab(val label: String, val icon: ImageVector) {
    Library("Library", Icons.Rounded.AutoStories),
    Explore("Explore", Icons.Rounded.Explore),
    Bookmarks("Saved", Icons.Rounded.Bookmark),
    Updates("Alerts", Icons.Rounded.Notifications),
    History("History", Icons.Rounded.History),
}

@Composable
fun ReaderMainShell(
    glassConfig: GlassConfig,
    onGlassConfigChange: (GlassConfig) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { ReaderRepository(context) }
    val sourceManager = remember(context) { SourceManager(context) }
    val scope = rememberCoroutineScope()

    val seriesList by repository.seriesList.collectAsState()
    val seriesProgress by repository.seriesProgress.collectAsState()
    val history by repository.history.collectAsState()
    val bookmarks by repository.bookmarks.collectAsState()
    val updates by repository.updates.collectAsState()
    val fourthWallEnabled by repository.fourthWallEnabled.collectAsState()

    var currentTab by remember { mutableStateOf(ReaderTab.Library) }
    var showSettings by remember { mutableStateOf(false) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var activeSystemError by remember { mutableStateOf<String?>(null) }
    var availableAppUpdate by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var isDownloadingAppUpdate by remember { mutableStateOf(false) }
    var isOpeningChapter by remember { mutableStateOf(false) }

    var selectedSeriesId by remember { mutableStateOf<Long?>(null) }
    var selectedChapters by remember { mutableStateOf<List<ChapterRecord>>(emptyList()) }
    var activeChapter by remember { mutableStateOf<ChapterRecord?>(null) }
    var activePageOverride by remember { mutableStateOf<Int?>(null) }

    var selectedOnlineManga by remember { mutableStateOf<SourceManga?>(null) }

    val selectedSeries = remember(seriesList, selectedSeriesId) {
        seriesList.firstOrNull { it.id == selectedSeriesId }
    }

    LaunchedEffect(Unit) {
        repository.refresh()
        val res = AppUpdateChecker.checkForUpdate()
        if (res is UpdateCheckResult.Available) {
            availableAppUpdate = res.release
        }
    }

    LaunchedEffect(selectedSeriesId) {
        val id = selectedSeriesId
        selectedChapters = if (id != null) repository.getChapters(id) else emptyList()
    }

    suspend fun resolveAndOpenChapter(chapter: ChapterRecord, pageOverride: Int? = null) {
        activePageOverride = pageOverride
        if (chapter.pageEntries.isNotEmpty() || !chapter.sourceUri.startsWith("online://")) {
            activeChapter = chapter
            return
        }
        // Format: online://<sourceId>/chapter/<chapterId>
        val rest = chapter.sourceUri.removePrefix("online://")
        val sourceId = rest.substringBefore("/chapter/")
        val remoteChapterId = rest.substringAfter("/chapter/", "")
        val source = sourceManager.getSourceById(sourceId)
        if (source == null || remoteChapterId.isBlank()) {
            activeSystemError = "Source '$sourceId' is unavailable."
            return
        }
        isOpeningChapter = true
        runCatching { source.getPages(remoteChapterId, glassConfig.imageQuality, chapter.memoJson) }
            .onSuccess { pages ->
                activeChapter = chapter.copy(pageEntries = pages)
            }
            .onFailure { err ->
                activeSystemError = err.message ?: "Failed to load chapter pages."
            }
        isOpeningChapter = false
    }

    val cbzPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            scope.launch {
                repository.importCbz(uri).onFailure { err ->
                    activeSystemError = err.message ?: "Failed to import CBZ archive."
                }
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            scope.launch {
                repository.importFolder(uri).onFailure { err ->
                    activeSystemError = err.message ?: "Failed to import folder."
                }
            }
        }
    }

    BackHandler(enabled = showSettings || activeChapter != null || selectedSeries != null || selectedOnlineManga != null) {
        when {
            showSettings -> showSettings = false
            activeChapter != null -> {
                activeChapter = null
                selectedSeriesId?.let { id ->
                    scope.launch { selectedChapters = repository.getChapters(id) }
                }
            }
            selectedSeries != null -> selectedSeriesId = null
            selectedOnlineManga != null -> selectedOnlineManga = null
        }
    }

    if (showSettings) {
        SettingsScreen(
            glassConfig = glassConfig,
            onGlassConfigChange = onGlassConfigChange,
            onUpdateAvailable = { release -> availableAppUpdate = release },
            onBack = { showSettings = false },
        )
        availableAppUpdate?.let { release ->
            OrvSystemDialog(
                message = "UPDATE AVAILABLE: ${release.versionTag}",
                subtitle = release.releaseNotes.ifBlank { "A new release is live on Alone-Mods/Reader." },
                primaryActionLabel = if (isDownloadingAppUpdate) "DOWNLOADING..." else "INSTALL UPDATE",
                onPrimaryAction = {
                    if (!isDownloadingAppUpdate) {
                        scope.launch {
                            isDownloadingAppUpdate = true
                            AppUpdateChecker.downloadAndInstallUpdate(context, release)
                                .onFailure { err ->
                                    activeSystemError = err.message ?: "Failed to download update."
                                }
                            isDownloadingAppUpdate = false
                            availableAppUpdate = null
                        }
                    }
                },
                onDismiss = { availableAppUpdate = null },
            )
        }
        return
    }

    // 1. Full-screen Reader View
    val currentSeries = selectedSeries
    val readingChapter = activeChapter
    if (currentSeries != null && readingChapter != null) {
        val currentIdx = selectedChapters.indexOfFirst { it.id == readingChapter.id }
        androidx.compose.runtime.key(readingChapter.id, activePageOverride) {
            ReaderScreen(
            series = currentSeries,
            chapter = readingChapter,
            initialPageOverride = activePageOverride,
            hasPreviousChapter = currentIdx > 0,
            hasNextChapter = currentIdx in 0 until selectedChapters.lastIndex,
            onBack = {
                activeChapter = null
                activePageOverride = null
                scope.launch { selectedChapters = repository.getChapters(currentSeries.id) }
            },
            onPreviousChapter = {
                if (currentIdx > 0) {
                    scope.launch { resolveAndOpenChapter(selectedChapters[currentIdx - 1]) }
                }
            },
            onNextChapter = {
                if (currentIdx in 0 until selectedChapters.lastIndex) {
                    scope.launch { resolveAndOpenChapter(selectedChapters[currentIdx + 1]) }
                }
            },
            onUpdateSeriesSettings = { updated ->
                scope.launch { repository.updateSeriesSettings(updated) }
            },
            onImageQualityChange = { newQuality ->
                val nextConfig = glassConfig.copy(imageQuality = newQuality)
                onGlassConfigChange(nextConfig)
                if (readingChapter.sourceUri.startsWith("online://")) {
                    val rest = readingChapter.sourceUri.removePrefix("online://")
                    val srcId = rest.substringBefore("/chapter/")
                    val chId = rest.substringAfter("/chapter/", "")
                    val src = sourceManager.getSourceById(srcId)
                    if (src != null && chId.isNotBlank()) {
                        scope.launch {
                            runCatching { src.getPages(chId, newQuality, readingChapter.memoJson) }
                                .onSuccess { pages ->
                                    activeChapter = readingChapter.copy(pageEntries = pages)
                                }
                        }
                    }
                }
            },
            onProgressChanged = { pageIdx, isRead ->
                scope.launch {
                    repository.saveChapterProgress(
                        seriesId = currentSeries.id,
                        chapterId = readingChapter.id,
                        chapterNumber = readingChapter.chapterNumber,
                        pageIndex = pageIdx,
                        isRead = isRead,
                    )
                }
            },
            onBookmarkPage = { pageIdx ->
                scope.launch {
                    repository.addBookmark(currentSeries.id, readingChapter.id, pageIdx)
                }
            },
            onBookmarkChapter = {
                scope.launch {
                    repository.addBookmark(currentSeries.id, readingChapter.id, null)
                }
            },
        )
        }
        return
    }

    // 2. Saved Series Detail View
    if (currentSeries != null) {
        val categories = listOf("Reading", "Plan to Read", "Completed")
        Box(modifier = Modifier.fillMaxSize()) {
            SeriesDetailScreen(
                series = currentSeries,
                chapters = selectedChapters,
                onBack = { selectedSeriesId = null },
                onOpenChapter = { chapter ->
                    scope.launch { resolveAndOpenChapter(chapter) }
                },
                onToggleBookmark = { chapter ->
                    scope.launch {
                        if (chapter.isBookmarked) {
                            repository.toggleChapterBookmark(chapter.id, false)
                            repository.refresh()
                        } else {
                            repository.addBookmark(currentSeries.id, chapter.id, null)
                        }
                        selectedChapters = repository.getChapters(currentSeries.id)
                    }
                },
                onCycleCategory = {
                    val next = categories[(categories.indexOf(currentSeries.category) + 1) % categories.size]
                    scope.launch { repository.updateSeriesSettings(currentSeries.copy(category = next)) }
                },
                onDeleteSeries = {
                    scope.launch {
                        repository.deleteSeries(currentSeries.id)
                        selectedSeriesId = null
                    }
                },
            )
            if (isOpeningChapter) {
                LoadingOverlay()
            }
        }
        return
    }

    // 3. Online Series Detail View (from Explore)
    val onlineManga = selectedOnlineManga
    if (onlineManga != null) {
        val onlineSource = sourceManager.getSourceById(onlineManga.sourceId)
        if (onlineSource != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                OnlineSeriesDetailScreen(
                    manga = onlineManga,
                    source = onlineSource,
                    onBack = { selectedOnlineManga = null },
                    onAddToLibrary = { enrichedManga, remoteChapters ->
                        scope.launch {
                            val id = repository.saveOnlineSeries(enrichedManga, remoteChapters)
                            selectedOnlineManga = null
                            selectedSeriesId = id
                        }
                    },
                    onOpenChapter = { enrichedManga, remoteChapter, allRemoteChapters ->
                        scope.launch {
                            val id = repository.saveOnlineSeries(enrichedManga, allRemoteChapters)
                            val savedChapters = repository.getChapters(id)
                            selectedSeriesId = id
                            selectedChapters = savedChapters
                            selectedOnlineManga = null
                            val target = savedChapters.firstOrNull {
                                it.sourceUri.endsWith("/${remoteChapter.id}")
                            } ?: savedChapters.firstOrNull()
                            if (target != null) {
                                resolveAndOpenChapter(target)
                            }
                        }
                    },
                    onError = { err -> activeSystemError = err },
                )
                if (isOpeningChapter) {
                    LoadingOverlay()
                }
            }
            return
        }
    }

    // 4. Adaptive Main Shell
    val hazeState = remember { HazeState() }
    val palette = LocalThemePalette.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        val isTablet = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isTablet) {
                LiquidGlassNavRail(
                    currentTab = currentTab,
                    hazeState = hazeState,
                    onSelectTab = { currentTab = it },
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val bottomPadding = PaddingValues(bottom = if (isTablet) 0.dp else 96.dp)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = hazeState),
                ) {
                    when (currentTab) {
                        ReaderTab.Library -> LibraryScreen(
                            seriesList = seriesList,
                            seriesProgress = seriesProgress,
                            hazeState = hazeState,
                            bottomContentPadding = bottomPadding,
                            onOpenSeries = { selectedSeriesId = it.id },
                            onImportCbzClick = {
                                cbzPicker.launch(arrayOf("application/zip", "application/x-cbz", "application/octet-stream", "*/*"))
                            },
                            onImportFolderClick = {
                                folderPicker.launch(null)
                            },
                            onOpenSettings = { showSettings = true },
                        )
                        ReaderTab.Explore -> ExploreScreen(
                            sourceManager = sourceManager,
                            bottomContentPadding = bottomPadding,
                            onOpenOnlineManga = { selectedOnlineManga = it },
                            onShowSystemError = { activeSystemError = it },
                        )
                        ReaderTab.Bookmarks -> BookmarksScreen(
                            bookmarks = bookmarks,
                            bottomContentPadding = bottomPadding,
                            onOpenBookmark = { bm ->
                                selectedSeriesId = bm.seriesId
                                scope.launch {
                                    val chaps = repository.getChapters(bm.seriesId)
                                    selectedChapters = chaps
                                    val target = chaps.firstOrNull { it.id == bm.chapterId }
                                    if (target != null) {
                                        resolveAndOpenChapter(target, pageOverride = bm.pageIndex)
                                    }
                                }
                            },
                            onRemoveBookmark = { bm ->
                                scope.launch { repository.removeBookmark(bm.id) }
                            },
                        )
                        ReaderTab.Updates -> UpdatesScreen(
                            updates = updates,
                            isChecking = isCheckingUpdates,
                            bottomContentPadding = bottomPadding,
                            onCheckNow = {
                                scope.launch {
                                    isCheckingUpdates = true
                                    repository.checkForUpdates(sourceManager)
                                    isCheckingUpdates = false
                                }
                            },
                            onOpenUpdate = { alert ->
                                selectedSeriesId = alert.seriesId
                                scope.launch {
                                    val chaps = repository.getChapters(alert.seriesId)
                                    selectedChapters = chaps
                                    val target = chaps.firstOrNull { it.id == alert.latestChapterId }
                                        ?: chaps.lastOrNull()
                                    if (target != null) {
                                        resolveAndOpenChapter(target)
                                    }
                                }
                            },
                        )
                        ReaderTab.History -> HistoryScreen(
                            history = history,
                            fourthWallEnabled = fourthWallEnabled,
                            onFourthWallToggle = { repository.setFourthWallEnabled(it) },
                            onOpenHistoryEntry = { entry ->
                                selectedSeriesId = entry.seriesId
                                scope.launch {
                                    val chaps = repository.getChapters(entry.seriesId)
                                    selectedChapters = chaps
                                    val target = chaps.firstOrNull { it.id == entry.chapterId }
                                    if (target != null) {
                                        resolveAndOpenChapter(target)
                                    }
                                }
                            },
                            hazeState = hazeState,
                            bottomContentPadding = bottomPadding,
                        )
                    }
                }

                if (!isTablet) {
                    LiquidGlassBottomPill(
                        currentTab = currentTab,
                        hazeState = hazeState,
                        onSelectTab = { currentTab = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }

    activeSystemError?.let { errorMsg ->
        OrvSystemDialog(
            message = errorMsg,
            subtitle = "Check your connection or source status and try again.",
            onPrimaryAction = { activeSystemError = null },
            onDismiss = { activeSystemError = null },
        )
    }

    availableAppUpdate?.let { release ->
        OrvSystemDialog(
            message = "UPDATE AVAILABLE: ${release.versionTag}",
            subtitle = release.releaseNotes.ifBlank { "A new release is live on Alone-Mods/Reader." },
            primaryActionLabel = if (isDownloadingAppUpdate) "DOWNLOADING..." else "INSTALL UPDATE",
            onPrimaryAction = {
                if (!isDownloadingAppUpdate) {
                    scope.launch {
                        isDownloadingAppUpdate = true
                        AppUpdateChecker.downloadAndInstallUpdate(context, release)
                            .onFailure { err ->
                                activeSystemError = err.message ?: "Failed to download update."
                            }
                        isDownloadingAppUpdate = false
                        availableAppUpdate = null
                    }
                }
            },
            onDismiss = { availableAppUpdate = null },
        )
    }
}

@Composable
private fun LoadingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            color = ReaderColors.GlowWhite,
            strokeWidth = 2.dp,
            modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
private fun LiquidGlassBottomPill(
    currentTab: ReaderTab,
    hazeState: HazeState,
    onSelectTab: (ReaderTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalThemePalette.current.accent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                hazeState = hazeState,
                shape = RoundedCornerShape(30.dp),
                glowElevation = 14.dp,
                tintAlpha = 0.54f,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReaderTab.entries.forEach { tab ->
            val selected = tab == currentTab
            val interactionSource = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        if (selected) accent.copy(alpha = 0.16f) else Color.Transparent
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelectTab(tab) },
                    )
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (selected) accent else ReaderColors.MutedWhite,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    color = if (selected) accent else ReaderColors.MutedWhite,
                    fontSize = 9.sp,
                    maxLines = 1,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassNavRail(
    currentTab: ReaderTab,
    hazeState: HazeState,
    onSelectTab: (ReaderTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(14.dp)
            .width(84.dp)
            .liquidGlass(
                hazeState = hazeState,
                shape = RoundedCornerShape(28.dp),
                glowElevation = 14.dp,
                tintAlpha = 0.56f,
            )
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ReaderTab.entries.forEach { tab ->
            val selected = tab == currentTab
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (selected) ReaderColors.GlowWhite else ReaderColors.MutedWhite,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tab.label,
                    color = if (selected) ReaderColors.GlowWhite else ReaderColors.MutedWhite,
                    fontSize = 9.sp,
                    maxLines = 1,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}
