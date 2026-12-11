package com.readerv1.app.feature.library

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.readerv1.app.core.data.SearchHistoryStore
import com.readerv1.app.core.data.SeriesRecord
import com.readerv1.app.core.designsystem.CircularProgressMeter
import com.readerv1.app.core.designsystem.LocalThemePalette
import com.readerv1.app.core.designsystem.ReaderColors
import com.readerv1.app.core.designsystem.liquidGlass
import com.readerv1.app.core.local.CbzPageRequest
import com.readerv1.app.core.local.ReaderImageLoader
import dev.chrisbanes.haze.HazeState

@Composable
fun LibraryScreen(
    seriesList: List<SeriesRecord>,
    seriesProgress: Map<Long, Float>,
    hazeState: HazeState,
    bottomContentPadding: PaddingValues,
    onOpenSeries: (SeriesRecord) -> Unit,
    onImportCbzClick: () -> Unit,
    onImportFolderClick: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val historyStore = remember(context) { SearchHistoryStore(context) }

    val categories = listOf("All", "Reading", "Plan to Read", "Completed")
    var selectedCategory by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var searchHistory by remember { mutableStateOf(historyStore.getHistory("library")) }

    val filtered = remember(seriesList, selectedCategory, query) {
        seriesList.filter { item ->
            val matchesCat = selectedCategory == "All" || item.category == selectedCategory
            val matchesQuery = query.isBlank() || item.title.contains(query, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    val palette = LocalThemePalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding(),
    ) {
        // Search bar + Import CBZ + Import Folder + Settings Gear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .liquidGlass(shape = RoundedCornerShape(18.dp), glowElevation = 4.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search library",
                    tint = ReaderColors.SoftWhite,
                    modifier = Modifier.size(18.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search library...",
                            color = ReaderColors.MutedWhite,
                            fontSize = 13.sp,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = ReaderColors.GlowWhite, fontSize = 13.sp),
                        cursorBrush = SolidColor(ReaderColors.GlowWhite),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (query.isNotBlank()) {
                                    searchHistory = historyStore.addQuery("library", query)
                                }
                                focusManager.clearFocus()
                                isSearchFocused = false
                            }
                        ),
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
                            .size(16.dp)
                            .clickable { query = "" },
                    )
                }
            }

            HeaderIconButton(icon = Icons.Rounded.Add, description = "Import CBZ", onClick = onImportCbzClick)
            HeaderIconButton(icon = Icons.Rounded.CreateNewFolder, description = "Import Folder", onClick = onImportFolderClick)
            HeaderIconButton(icon = Icons.Rounded.Settings, description = "Settings", onClick = onOpenSettings)
        }

        if (isSearchFocused && searchHistory.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 6.dp)
                    .liquidGlass(shape = RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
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
                            searchHistory = historyStore.clear("library")
                        },
                    )
                }
                searchHistory.forEach { past ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                query = past
                                searchHistory = historyStore.addQuery("library", past)
                                focusManager.clearFocus()
                                isSearchFocused = false
                            }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = ReaderColors.MutedWhite,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = past,
                            color = ReaderColors.GlowWhite,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove",
                            tint = ReaderColors.MutedWhite,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable {
                                    searchHistory = historyStore.removeQuery("library", past)
                                },
                        )
                    }
                }
            }
        }

        // 4-Tab Category Bar (clean underline tabs, no pill circles)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            categories.forEach { category ->
                val selected = category == selectedCategory
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedCategory = category }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = category,
                        color = if (selected) palette.accent else ReaderColors.MutedWhite,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(2.dp)
                            .background(
                                if (selected) palette.accent else Color.Transparent
                            ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
                    .padding(bottom = bottomContentPadding.calculateBottomPadding()),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = ReaderColors.MutedWhite,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = "[ Your Archive is Empty ]",
                        color = ReaderColors.GlowWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Tap + to import a .cbz file, or explore MangaDex to add series.",
                        color = ReaderColors.MutedWhite,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 6.dp,
                    bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.id }) { item ->
                    SeriesGridCard(
                        item = item,
                        progress = seriesProgress[item.id] ?: 0f,
                        onClick = { onOpenSeries(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .liquidGlass(shape = RoundedCornerShape(14.dp), glowElevation = 4.dp)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = ReaderColors.GlowWhite,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SeriesGridCard(
    item: SeriesRecord,
    progress: Float,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val imageLoader = remember(context) { ReaderImageLoader.get(context) }
    val coverModel = remember(item.coverUri) {
        item.coverUri?.let { raw -> CbzPageRequest.fromKeyOrNull(raw) ?: raw }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .liquidGlass(shape = RoundedCornerShape(10.dp)),
        ) {
            if (coverModel != null) {
                AsyncImage(
                    model = coverModel,
                    imageLoader = imageLoader,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF17171F), Color(0xFF07070A))
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Kotatsu-style circular reading percentage meter
            CircularProgressMeter(
                progress = progress,
                size = 26.dp,
                strokeWidth = 2.dp,
                fontSize = 7.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = item.title,
            color = ReaderColors.GlowWhite,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 13.sp,
        )
    }
}
