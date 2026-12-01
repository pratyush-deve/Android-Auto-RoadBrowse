package com.pratyush.roadbrowse.gameexp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val HomeBg = Color(0xFF0D1015)
private val HomeSurface = Color(0xFF151A22)
private val HomeElevated = Color(0xFF1C222D)
private val HomeBorder = Color(0xFF28313F)
private val HomeAccent = Color(0xFF38BDF8)
private val HomeText = Color(0xFFF1F5F9)
private val HomeMuted = Color(0xFF94A3B8)

/**
 * Clean, restrained automotive browser home page optimized for 800x400 and larger displays.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserHomeScreen(
    shortcuts: List<BookmarkItem>,
    bookmarks: List<BookmarkItem>,
    recentSites: List<RecentSite>,
    onNavigate: (String) -> Unit,
    onRemoveBookmark: (BookmarkItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val submitSearch = {
        if (searchQuery.isNotBlank()) {
            onNavigate(searchQuery)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HomeBg)
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Large search / URL bar
        Surface(
            color = HomeElevated,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(
                width = if (searchFocused) 1.5.dp else 1.dp,
                color = if (searchFocused) HomeAccent else HomeBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = if (searchFocused) HomeAccent else HomeMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search DuckDuckGo or enter web address",
                            color = HomeMuted,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = HomeText, fontSize = 14.sp),
                        cursorBrush = SolidColor(HomeAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { submitSearch() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { searchFocused = it.isFocused }
                    )
                }
                Button(
                    onClick = submitSearch,
                    enabled = searchQuery.isNotBlank(),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HomeAccent,
                        contentColor = HomeBg,
                        disabledContainerColor = HomeSurface,
                        disabledContentColor = HomeMuted
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Go", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Frequently visited shortcuts
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Shortcuts")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                shortcuts.forEach { item ->
                    ShortcutChip(
                        title = item.title,
                        onClick = { onNavigate(item.url) }
                    )
                }
            }
        }

        // Bookmarks & Recent websites side-by-side on wide/landscape displays (like 800x400)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 560.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    BookmarksSection(
                        bookmarks = bookmarks,
                        onOpen = { onNavigate(it.url) },
                        onRemove = onRemoveBookmark,
                        modifier = Modifier.weight(1f)
                    )
                    RecentSitesSection(
                        recentSites = recentSites,
                        onOpen = { onNavigate(it.url) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BookmarksSection(
                        bookmarks = bookmarks,
                        onOpen = { onNavigate(it.url) },
                        onRemove = onRemoveBookmark
                    )
                    RecentSitesSection(
                        recentSites = recentSites,
                        onOpen = { onNavigate(it.url) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = HomeMuted,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun ShortcutChip(
    title: String,
    onClick: () -> Unit
) {
    Surface(
        color = HomeSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HomeBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Public,
                contentDescription = null,
                tint = HomeAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                color = HomeText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BookmarksSection(
    bookmarks: List<BookmarkItem>,
    onOpen: (BookmarkItem) -> Unit,
    onRemove: (BookmarkItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HomeSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HomeBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SectionTitle("Bookmarks")
            if (bookmarks.isEmpty()) {
                Text(
                    text = "No bookmarks saved yet.",
                    color = HomeMuted,
                    fontSize = 12.sp
                )
            } else {
                bookmarks.take(5).forEach { bookmark ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(bookmark) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = null,
                            tint = HomeAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bookmark.title,
                                color = HomeText,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = UrlNavigator.extractTitleOrHost(bookmark.url),
                                color = HomeMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onRemove(bookmark) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove bookmark",
                                tint = HomeMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentSitesSection(
    recentSites: List<RecentSite>,
    onOpen: (RecentSite) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HomeSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HomeBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SectionTitle("Recent Websites")
            if (recentSites.isEmpty()) {
                Text(
                    text = "Visited websites will appear here.",
                    color = HomeMuted,
                    fontSize = 12.sp
                )
            } else {
                recentSites.take(5).forEach { site ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(site) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = HomeMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = site.title,
                                color = HomeText,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = UrlNavigator.extractTitleOrHost(site.url),
                                color = HomeMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
