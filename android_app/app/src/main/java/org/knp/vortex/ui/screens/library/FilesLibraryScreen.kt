package org.knp.vortex.ui.screens.library

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassSectionHeader
import org.knp.liquidglass.components.GlassSurface
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassDialog
import org.knp.liquidglass.components.GlassIconButton
import org.knp.liquidglass.theme.LiquidGlassColors

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import org.knp.vortex.data.remote.FileSystemEntryDto


@Composable
fun FilesLibraryScreen(
    libraryId: Long,
    libraryName: String,
    libraryType: String,
    onPlayMedia: (Long, String?) -> Unit,
    onBack: () -> Unit,
    viewModel: FilesLibraryViewModel = hiltViewModel()
) {
    val uiState = viewModel.uiState
    LaunchedEffect(libraryId) { viewModel.loadInitial(libraryId) }

    // System back navigates up the directory tree before leaving the screen.
    BackHandler(enabled = uiState.currentPath.isNotEmpty()) { viewModel.goUp(libraryId) }

    val effectiveOnBack = {
        if (uiState.currentPath.isNotEmpty()) viewModel.goUp(libraryId) else onBack()
    }

    LibraryScaffold(title = libraryDisplayTitle(libraryName, libraryType), onBack = effectiveOnBack) {
        if (uiState.currentPath.isNotEmpty()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                GlassSectionHeader(title = "... / ${uiState.currentPath.substringAfterLast('/')}")
            }
        }

        when {
            uiState.isLoading -> LibraryLoading()
            uiState.error != null -> LibraryError(uiState.error)
            else -> {
                PosterGrid {
                    items(uiState.entries) { entry ->
                        FileEntryCard(
                            entry = entry,
                            serverUrl = uiState.serverUrl,
                            onOpenDirectory = { viewModel.browse(libraryId, entry.path) },
                            onPlayMedia = { onPlayMedia(it, libraryType) },
                            onExtractDetails = { viewModel.extractVideoDetails(entry) },
                        )
                    }
                }
            }
        }
    }

    uiState.detailsEntry?.let { entry ->
        val sections = remember(uiState.mediaInfo) { uiState.mediaInfo?.detailSections().orEmpty() }
        GlassDialog(
            onDismissRequest = viewModel::dismissVideoDetails,
            title = "Video details",
            dismissText = "Close",
            confirmText = if (uiState.detailsError != null) "Try again" else null,
            onConfirm = { viewModel.extractVideoDetails(entry) },
            content = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(entry.name, style = MaterialTheme.typography.bodyMedium, color = LiquidGlassColors.TextPrimary)
                    when {
                        uiState.isExtractingDetails -> {
                            GlassCircularProgress(modifier = Modifier.align(Alignment.CenterHorizontally))
                            Text("Extracting video details…", color = LiquidGlassColors.TextSecondary)
                        }
                        uiState.detailsError != null -> Text(uiState.detailsError, color = LiquidGlassColors.TextSecondary)
                        else -> sections.forEach { section ->
                            GlassSectionHeader(title = section.title)
                            section.rows.forEach { (label, value) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = LiquidGlassColors.TextSecondary)
                                    Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = LiquidGlassColors.TextPrimary, textAlign = TextAlign.End)
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun FileEntryCard(
    entry: FileSystemEntryDto,
    serverUrl: String,
    onOpenDirectory: () -> Unit,
    onPlayMedia: (Long) -> Unit,
    onExtractDetails: () -> Unit,
) {
    val context = LocalContext.current
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        onClick = {
            if (entry.is_directory) {
                onOpenDirectory()
            } else if (entry.media_id != null) {
                onPlayMedia(entry.media_id)
            } else {
                android.widget.Toast.makeText(context, "Processing media, please wait...", android.widget.Toast.LENGTH_SHORT).show()
            }
        },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val thumbnailRequest = remember(entry.poster_url, entry.media_id, serverUrl) {
                if (entry.poster_url == null && entry.media_id == null) return@remember null
                val imageUrl = org.knp.vortex.utils.formatImageUrl(entry.poster_url, serverUrl)
                    ?: "${serverUrl.trimEnd('/')}/api/v1/media/${entry.media_id}/thumbnail"
                coil.request.ImageRequest.Builder(context)
                    .data(imageUrl)
                    .crossfade(true)
                    .allowHardware(false)
                    .size(512)
                    .build()
            }

            var isError by remember(entry.path) { mutableStateOf(false) }

            if (thumbnailRequest != null && !isError) {
                AsyncImage(
                    model = thumbnailRequest,
                    contentDescription = entry.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    onError = { isError = true }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)),
                                startY = 100f
                            )
                        )
                )
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (entry.is_directory) GlassIcons.Folder else GlassIcons.Play,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Browse only supplies media IDs for scanned video files.
            if (!entry.is_directory && entry.media_id != null) {
                GlassIconButton(
                    onClick = onExtractDetails,
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(GlassIcons.Info, contentDescription = "Video details for ${entry.name}")
                }
            }
        }
    }
}
