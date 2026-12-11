package com.readerv1.app.feature.bookmarks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.readerv1.app.core.data.BookmarkEntry
import com.readerv1.app.core.designsystem.ReaderColors
import com.readerv1.app.core.designsystem.liquidGlass
import com.readerv1.app.core.local.CbzPageRequest
import com.readerv1.app.core.local.ReaderImageLoader

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkEntry>,
    bottomContentPadding: PaddingValues,
    onOpenBookmark: (BookmarkEntry) -> Unit,
    onRemoveBookmark: (BookmarkEntry) -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "Bookmarks",
                color = ReaderColors.GlowWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Saved pages and chapters from your reader",
                color = ReaderColors.MutedWhite,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (bookmarks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = ReaderColors.MutedWhite,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "[ No Bookmarks Yet ]",
                            color = ReaderColors.GlowWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Tap the bookmark icon inside the reader HUD or Quick Settings to save a page or chapter.",
                            color = ReaderColors.MutedWhite,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        } else {
            items(bookmarks, key = { it.id }) { item ->
                val coverModel = item.coverUri?.let { CbzPageRequest.fromKeyOrNull(it) ?: it }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(16.dp))
                        .clickable { onOpenBookmark(item) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(
                        model = coverModel,
                        imageLoader = imageLoader,
                        contentDescription = item.seriesTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 46.dp, height = 64.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.seriesTitle,
                            color = ReaderColors.GlowWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = item.chapterTitle,
                            color = ReaderColors.SoftWhite,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val badge = if (item.pageIndex != null) {
                            "Page ${item.pageIndex + 1}"
                        } else {
                            "Full Chapter"
                        }
                        Text(
                            text = badge,
                            color = ReaderColors.MutedWhite,
                            fontSize = 11.sp,
                        )
                    }
                    IconButton(onClick = { onRemoveBookmark(item) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove bookmark",
                            tint = ReaderColors.MutedWhite,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
