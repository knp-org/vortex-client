package org.knp.vortex.ui.screens.comic

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassMediaRatios
import org.knp.liquidglass.theme.LiquidGlassShapes

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassButton
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassIconButton
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.vortex.ui.screens.readinglist.AddToReadingListSheet
import org.knp.liquidglass.components.GlassSurface
import org.knp.liquidglass.components.GlassTopBar
import org.knp.liquidglass.theme.LiquidGlassColors

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import org.knp.vortex.data.remote.EpisodeDto
import org.knp.vortex.ui.theme.*

@Composable
fun ComicSeriesDetailScreen(
    onBack: () -> Unit,
    onReadChapter: (Long) -> Unit,
    onEditMetadata: (kind: String, id: Long) -> Unit = { _, _ -> },
    viewModel: ComicSeriesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val canEditMetadata by viewModel.canEditMetadata.collectAsState()
    var readingListItems by remember { mutableStateOf<List<Long>?>(null) }

    readingListItems?.let { ids ->
        AddToReadingListSheet(itemIds = ids, onDismiss = { readingListItems = null })
    }

    GlassBackground {
        Scaffold(containerColor = Color.Transparent) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (uiState.isLoading && uiState.seriesDetail == null) {
                    GlassCircularProgress(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else if (uiState.seriesDetail != null) {
                    val detail = uiState.seriesDetail!!
                    
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 32.dp)
                        ) {
                        item {
                            // Header with poster
                            Box(modifier = Modifier.fillMaxWidth().height(450.dp)) {
                                // Background
                                AsyncImage(
                                    model = org.knp.vortex.utils.formatImageUrl(
                                        detail.backdrop_url ?: detail.poster_url, uiState.serverUrl
                                    ),
                                    contentDescription = "Background",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(LiquidGlassColors.DarkGlass),
                                    contentScale = ContentScale.Crop,
                                    alpha = 0.3f
                                )
                                
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, LiquidGlassColors.Background),
                                                startY = 0f, 
                                                endY = 1300f
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(150.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, LiquidGlassColors.Background),
                                            )
                                        )
                                )

                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(horizontal = 24.dp, vertical = 24.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    // Cover
                                    GlassSurface(
                                        shape = LiquidGlassShapes.Large,
                                        modifier = Modifier
                                            .width(140.dp)
                                            .aspectRatio(GlassMediaRatios.Poster)
                                    ) {
                                        AsyncImage(
                                            model = org.knp.vortex.utils.formatImageUrl(detail.poster_url, uiState.serverUrl),
                                            contentDescription = detail.name,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                        
                                        Spacer(modifier = Modifier.width(20.dp))
                                        
                                        Column(modifier = Modifier.padding(bottom = 8.dp).weight(1f)) {
                                            Text(
                                                text = detail.name,
                                                style = MaterialTheme.typography.headlineMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "${uiState.chapters.size} Chapters",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = LiquidGlassColors.TextSecondary
                                            )
                                            
                                            Spacer(modifier = Modifier.height(12.dp))
                                            
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                // Continue Reading button
                                                GlassButton(
                                                    onClick = { 
                                                        uiState.chapters.firstOrNull()?.let { 
                                                            onReadChapter(it.id) 
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(24.dp),
                                                    ) {
                                                    Icon(GlassIcons.Book, contentDescription = null, modifier = Modifier.size(20.dp))
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Start Reading", fontWeight = FontWeight.Bold)
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                GlassIconButton(
                                                    onClick = { readingListItems = uiState.chapters.map { it.id } },
                                                    enabled = uiState.chapters.isNotEmpty()
                                                ) {
                                                    Icon(GlassIcons.BookmarkAdd, contentDescription = "Add all chapters to reading list")
                                                }
                                            }
                                        }
                                    }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Chapters",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        items(uiState.chapters) { chapter ->
                            ChapterItem(
                                chapter,
                                uiState.serverUrl,
                                onClick = { onReadChapter(chapter.id) },
                                onAddToReadingList = { readingListItems = listOf(chapter.id) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                } else if (uiState.error != null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(text = "Error: ${uiState.error}", color = Color.Red)
                    }
                }
                
                // Top Bar
                GlassTopBar(
                    title = "",
                    onBack = onBack,
                    containerColor = Color.Transparent,
                    actions = {
                        if (canEditMetadata) {
                            GlassPlainIconButton(onClick = { onEditMetadata("book_series", viewModel.bookSeriesId) }) {
                                Icon(GlassIcons.Edit, contentDescription = "Edit Metadata", tint = Color.White)
                            }
                        }
                        GlassPlainIconButton(onClick = { viewModel.toggleSortOrder() }) {
                            Icon(
                                imageVector = GlassIcons.Sort,
                                contentDescription = "Sort Chapters",
                                tint = Color.White
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun ChapterItem(chapter: EpisodeDto, serverUrl: String, onClick: () -> Unit, onAddToReadingList: () -> Unit) {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LiquidGlassColors.DarkGlass)
            ) {
                AsyncImage(
                    model = "${serverUrl.trimEnd('/')}/api/v1/media/${chapter.id}/thumbnail",
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                val displayName = if (!chapter.title.isNullOrBlank()) {
                    chapter.title
                } else {
                    "Chapter ${chapter.episode_number}"
                }
                
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            
            GlassPlainIconButton(onClick = onAddToReadingList) {
                Icon(
                    imageVector = GlassIcons.BookmarkAdd,
                    contentDescription = "Add to reading list",
                    tint = Color.White.copy(alpha = 0.7f)
                )
            }
        }
    }
}
