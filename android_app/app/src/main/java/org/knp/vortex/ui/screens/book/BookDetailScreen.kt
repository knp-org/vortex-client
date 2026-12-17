package org.knp.vortex.ui.screens.book

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassDropdownMenu
import org.knp.liquidglass.components.GlassDropdownMenuItem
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    mediaId: Long,
    onRead: (Long) -> Unit,
    onBack: () -> Unit,
    onEditMetadata: (kind: String, id: Long) -> Unit = { _, _ -> },
    viewModel: BookDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val canEditMetadata by viewModel.canEditMetadata.collectAsState()
    val scrollState = rememberScrollState()
    var showMenu by remember { mutableStateOf(false) }
    var showReadingListSheet by remember { mutableStateOf(false) }

    LaunchedEffect(mediaId) {
        viewModel.loadMedia(mediaId)
    }

    if (showReadingListSheet) {
        AddToReadingListSheet(itemIds = listOf(mediaId), onDismiss = { showReadingListSheet = false })
    }

    GlassBackground {
        Scaffold(containerColor = Color.Transparent) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (uiState.isLoading && uiState.media == null) {
                    GlassCircularProgress(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White
                    )
                } else if (uiState.media != null) {
                    val media = uiState.media!!
                    
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                    ) {
                        // Header Section
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(450.dp)
                        ) {
                            // Backdrop
                            AsyncImage(
                                model = media.poster_url?.let { url ->
                                    if (url.startsWith("/")) "${uiState.serverUrl.trimEnd('/')}$url" else url
                                },
                                contentDescription = "Background",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(LiquidGlassColors.DarkGlass),
                                contentScale = ContentScale.Crop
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
                                // Poster Card
                                GlassSurface(
                                    shape = LiquidGlassShapes.Large,
                                    modifier = Modifier
                                        .width(140.dp)
                                        .aspectRatio(GlassMediaRatios.Poster)
                                ) {
                                    AsyncImage(
                                        model = media.poster_url?.let { url ->
                                            if (url.startsWith("/")) "${uiState.serverUrl.trimEnd('/')}$url" else url
                                        },
                                        contentDescription = media.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                
                                Spacer(modifier = Modifier.width(20.dp))
                                
                                Column(modifier = Modifier.padding(bottom = 8.dp).weight(1f)) {
                                    Text(
                                        text = media.title ?: "Unknown Title",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val byline = listOfNotNull(
                                        media.author?.takeIf { it.isNotBlank() }?.let { "by $it" },
                                        media.year?.toString(),
                                    ).joinToString("  ·  ")
                                    if (byline.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = byline,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = LiquidGlassColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        GlassButton(
                                            onClick = { onRead(mediaId) },
                                            shape = RoundedCornerShape(24.dp),
                                            ) {
                                            Icon(GlassIcons.Book, contentDescription = null, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Read Now", fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        GlassIconButton(onClick = { showReadingListSheet = true }) {
                                            Icon(GlassIcons.BookmarkAdd, contentDescription = "Add to reading list")
                                        }
                                    }
                                }
                            }
                        }

                        // Content (Info)
                        Column(
                             modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 24.dp)
                        ) {
                            if (!media.plot.isNullOrEmpty()) {
                                Text(
                                    text = "Description",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = media.plot,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LiquidGlassColors.TextSecondary,
                                    lineHeight = 24.sp
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                            }
                            
                            // File Info
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "File Information",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = media.file_path.substringAfterLast("/").substringAfterLast("\\"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LiquidGlassColors.TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }
                    
                    // Top Bar
                    GlassTopBar(
                        title = "",
                        onBack = onBack,
                        containerColor = Color.Transparent,
                        actions = {
                            Box {
                                GlassPlainIconButton(onClick = { showMenu = true }) {
                                    Icon(GlassIcons.MoreVertical, contentDescription = "More", tint = Color.White)
                                }
                                GlassDropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                ) {
                                    GlassDropdownMenuItem(
                                        text = "Refresh Metadata",
                                        onClick = {
                                            viewModel.refreshMetadata(mediaId)
                                            showMenu = false
                                        }
                                    )
                                    if (canEditMetadata) {
                                        GlassDropdownMenuItem(
                                            text = "Edit Metadata",
                                            onClick = {
                                                showMenu = false
                                                onEditMetadata("book", mediaId)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                } else if (uiState.error != null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(text = "Error: ${uiState.error}", color = Color.Red)
                    }
                }
            }
        }
    }
}
