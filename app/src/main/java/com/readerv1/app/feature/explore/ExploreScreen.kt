package com.readerv1.app.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.readerv1.app.core.data.SearchHistoryStore
import com.readerv1.app.core.designsystem.ReaderColors
import com.readerv1.app.core.designsystem.liquidGlass
import com.readerv1.app.core.local.ReaderImageLoader
import com.readerv1.app.core.source.SourceManager
import com.readerv1.app.core.source.SourceManga
import com.readerv1.app.core.source.SourceSearchGroup
import com.readerv1.app.core.source.mihon.MihonExtensionLoader
import com.readerv1.app.core.source.mihon.MihonRemoteExtension
import com.readerv1.app.core.source.mihon.MihonRepoParser
import kotlinx.coroutines.launch

@Composable
fun ExploreScreen(
    sourceManager: SourceManager,
    bottomContentPadding: PaddingValues,
    onOpenOnlineManga: (SourceManga) -> Unit,
    onShowSystemError: (String) -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val imageLoader = remember(context) { ReaderImageLoader.get(context) }
    val historyStore = remember(context) { SearchHistoryStore(context) }
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var searchHistory by remember { mutableStateOf(historyStore.getHistory("explore")) }
    var isLoading by remember { mutableStateOf(false) }
    var groups by remember { mutableStateOf<List<SourceSearchGroup>>(emptyList()) }
    var showExtensionsDialog by remember { mutableStateOf(false) }

    fun runSearch(searchQuery: String) {
        if (searchQuery.isNotBlank()) {
            searchHistory = historyStore.addQuery("explore", searchQuery)
        }
        focusManager.clearFocus()
        isSearchFocused = false
        scope.launch {
            isLoading = true
            groups = sourceManager.globalSearch(searchQuery)
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        if (groups.isEmpty()) {
            runSearch("")
        }
    }

    // Auto-refresh installed extensions when returning from Android's APK installer
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && groups.isNotEmpty()) {
                val installedCount = sourceManager.getAllSources().size
                if (installedCount != groups.size) {
                    runSearch(query)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ReaderColors.PitchBlack)
            .statusBarsPadding(),
    ) {
        // Global Search Bar + Extensions Repo Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .liquidGlass(shape = RoundedCornerShape(20.dp), glowElevation = 6.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Global search",
                    tint = ReaderColors.SoftWhite,
                    modifier = Modifier.size(19.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Global search across sources...",
                            color = ReaderColors.MutedWhite,
                            fontSize = 14.sp,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = ReaderColors.GlowWhite, fontSize = 14.sp),
                        cursorBrush = SolidColor(ReaderColors.GlowWhite),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isSearchFocused = it.isFocused },
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = ReaderColors.MutedWhite,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                query = ""
                                runSearch("")
                            },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .liquidGlass(shape = RoundedCornerShape(16.dp), glowElevation = 6.dp)
                    .clickable { showExtensionsDialog = true }
                    .padding(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = "Extension repos",
                    tint = ReaderColors.GlowWhite,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (isSearchFocused && searchHistory.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
                    .liquidGlass(shape = RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Recent Searches",
                        color = ReaderColors.MutedWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Clear",
                        color = ReaderColors.SoftWhite,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable {
                            searchHistory = historyStore.clear("explore")
                        },
                    )
                }
                searchHistory.forEach { past ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                query = past
                                runSearch(past)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = ReaderColors.MutedWhite,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = past,
                            color = ReaderColors.GlowWhite,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove",
                            tint = ReaderColors.MutedWhite,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable {
                                    searchHistory = historyStore.removeQuery("explore", past)
                                },
                        )
                    }
                }
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomContentPadding.calculateBottomPadding()),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = ReaderColors.GlowWhite,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = bottomContentPadding.calculateBottomPadding() + 18.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                items(groups, key = { it.source.id }) { group ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = group.source.name,
                                color = ReaderColors.GlowWhite,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (group.source.isBuiltIn) "BUILT-IN" else "SANDBOX",
                                color = ReaderColors.MutedWhite,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (group.error != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .liquidGlass(shape = RoundedCornerShape(16.dp))
                                    .clickable { onShowSystemError(group.error) }
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = "[ ${group.error} ] — Tap for details",
                                    color = ReaderColors.SoftWhite,
                                    fontSize = 12.sp,
                                )
                            }
                        } else if (group.results.isEmpty()) {
                            Text(
                                text = "No matches found in ${group.source.name}.",
                                color = ReaderColors.MutedWhite,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(
                                    items = group.results,
                                    key = { idx, manga -> "${manga.sourceId}_${manga.id}_$idx" },
                                ) { _, manga ->
                                    Column(
                                        modifier = Modifier
                                            .width(114.dp)
                                            .clickable { onOpenOnlineManga(manga) },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(0.68f)
                                                .liquidGlass(shape = RoundedCornerShape(14.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (manga.coverUrl != null) {
                                                val coverReq = remember(manga.coverUrl, manga.referer) {
                                                    ImageRequest.Builder(context)
                                                        .data(manga.coverUrl)
                                                        .apply {
                                                            manga.referer?.let { addHeader("Referer", it) }
                                                        }
                                                        .build()
                                                }
                                                AsyncImage(
                                                    model = coverReq,
                                                    imageLoader = imageLoader,
                                                    contentDescription = manga.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(14.dp)),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoStories,
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = 0.2f),
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = manga.title,
                                            color = ReaderColors.GlowWhite,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 15.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExtensionsDialog) {
        ExtensionReposDialog(
            sourceManager = sourceManager,
            onDismiss = {
                showExtensionsDialog = false
                if (sourceManager.getAllSources().size != groups.size) {
                    runSearch(query)
                }
            },
            onReposUpdated = {
                showExtensionsDialog = false
                runSearch(query)
            },
            onError = onShowSystemError,
        )
    }
}

@Composable
private fun ExtensionReposDialog(
    sourceManager: SourceManager,
    onDismiss: () -> Unit,
    onReposUpdated: () -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var repoUrl by remember { mutableStateOf("") }
    var extFilter by remember { mutableStateOf("") }
    var repos by remember { mutableStateOf(sourceManager.getRepoUrls()) }
    var catalog by remember { mutableStateOf(sourceManager.getMihonCatalog()) }
    var installedPkgs by remember { mutableStateOf(MihonExtensionLoader.getInAppInstalledPackages(context)) }
    var isSyncing by remember { mutableStateOf(false) }
    var installingPkg by remember { mutableStateOf<String?>(null) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var didModify by remember { mutableStateOf(false) }

    val filteredCatalog = remember(catalog, extFilter) {
        val list = if (extFilter.isBlank()) {
            catalog.filter { it.lang.equals("en", ignoreCase = true) || it.lang.equals("all", ignoreCase = true) }
        } else {
            catalog.filter {
                it.name.contains(extFilter, ignoreCase = true) ||
                    it.lang.contains(extFilter, ignoreCase = true)
            }
        }
        list.take(40)
    }

    val closeDialog = {
        if (didModify) onReposUpdated() else onDismiss()
    }

    Dialog(
        onDismissRequest = closeDialog,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFA0B0B10))
                .liquidGlass(shape = RoundedCornerShape(22.dp), glowElevation = 10.dp)
                .padding(18.dp),
        ) {
            Text(
                text = "Extension Repositories",
                color = ReaderColors.GlowWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Supports Mihon index.pb / index.min.json & sandboxed JSON repos.",
                color = ReaderColors.MutedWhite,
                fontSize = 11.sp,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (repoUrl.isEmpty()) {
                    Text(
                        text = "https://github.com/.../raw/repo/index.pb",
                        color = ReaderColors.MutedWhite,
                        fontSize = 12.sp,
                    )
                }
                BasicTextField(
                    value = repoUrl,
                    onValueChange = { repoUrl = it },
                    singleLine = true,
                    textStyle = TextStyle(color = ReaderColors.GlowWhite, fontSize = 12.sp),
                    cursorBrush = SolidColor(ReaderColors.GlowWhite),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .liquidGlass(shape = RoundedCornerShape(50))
                        .clickable(enabled = !isSyncing) {
                            repoUrl = MihonRepoParser.KEIYOUSHI_REPO_URL
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "Use Keiyoushi Repo",
                        color = ReaderColors.GlowWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ReaderColors.GlowWhite)
                        .clickable(enabled = !isSyncing && repoUrl.isNotBlank()) {
                            scope.launch {
                                isSyncing = true
                                dialogError = null
                                sourceManager.addRepoUrl(repoUrl)
                                    .onSuccess {
                                        repos = sourceManager.getRepoUrls()
                                        catalog = sourceManager.getMihonCatalog()
                                        repoUrl = ""
                                        didModify = true
                                    }
                                    .onFailure { err ->
                                        val msg = err.message ?: "Failed to sync repository."
                                        dialogError = msg
                                        onError(msg)
                                    }
                                isSyncing = false
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = if (isSyncing) "Syncing..." else "Add & Sync",
                        color = ReaderColors.PitchBlack,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (repos.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    repos.forEach { url ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = url,
                                color = ReaderColors.SoftWhite,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove repo",
                                tint = ReaderColors.MutedWhite,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        sourceManager.removeRepoUrl(url)
                                        repos = sourceManager.getRepoUrls()
                                        catalog = sourceManager.getMihonCatalog()
                                        didModify = true
                                    }
                                    .padding(2.dp),
                            )
                        }
                    }
                }
            }

            dialogError?.let { errMsg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "[ $errMsg ]",
                    color = ReaderColors.OrvSystemBlueGlow,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ReaderColors.OrvSystemBlue.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            if (catalog.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    if (extFilter.isEmpty()) {
                        Text(
                            text = "Filter ${catalog.size} extensions (e.g. Asura, Mangatown)...",
                            color = ReaderColors.MutedWhite,
                            fontSize = 12.sp,
                        )
                    }
                    BasicTextField(
                        value = extFilter,
                        onValueChange = { extFilter = it },
                        singleLine = true,
                        textStyle = TextStyle(color = ReaderColors.GlowWhite, fontSize = 12.sp),
                        cursorBrush = SolidColor(ReaderColors.GlowWhite),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredCatalog, key = { it.pkg }) { ext: MihonRemoteExtension ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = ext.name,
                                    color = ReaderColors.GlowWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${ext.lang.uppercase()} • v${ext.version}",
                                    color = ReaderColors.MutedWhite,
                                    fontSize = 10.sp,
                                )
                            }
                            val isInstalled = ext.pkg in installedPkgs
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isInstalled) Color.White.copy(alpha = 0.14f) else ReaderColors.GlowWhite)
                                    .clickable(enabled = installingPkg == null) {
                                        if (isInstalled) {
                                            MihonExtensionLoader.uninstallInApp(context, ext.pkg)
                                            installedPkgs = MihonExtensionLoader.getInAppInstalledPackages(context)
                                            didModify = true
                                        } else {
                                            scope.launch {
                                                installingPkg = ext.pkg
                                                dialogError = null
                                                MihonExtensionLoader.installInApp(context, ext)
                                                    .onSuccess {
                                                        installedPkgs = MihonExtensionLoader.getInAppInstalledPackages(context)
                                                        didModify = true
                                                    }
                                                    .onFailure { err ->
                                                        val msg = err.message ?: "Failed to load extension."
                                                        dialogError = msg
                                                        onError(msg)
                                                    }
                                                installingPkg = null
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = when {
                                        installingPkg == ext.pkg -> "..."
                                        isInstalled -> "Remove"
                                        else -> "Install"
                                    },
                                    color = if (isInstalled) ReaderColors.GlowWhite else ReaderColors.PitchBlack,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { closeDialog() }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Done",
                        color = ReaderColors.GlowWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
