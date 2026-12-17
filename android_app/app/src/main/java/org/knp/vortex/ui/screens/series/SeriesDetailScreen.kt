package org.knp.vortex.ui.screens.series

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassBadge
import org.knp.liquidglass.components.GlassChip
import org.knp.liquidglass.components.GlassDropdownMenu
import org.knp.liquidglass.components.GlassDropdownMenuItem
import org.knp.liquidglass.components.GlassMediaRatios
import org.knp.liquidglass.components.GlassSurface
import org.knp.liquidglass.theme.LiquidGlassShapes

import org.knp.liquidglass.components.GlassPrimaryButton

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassButton
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassTopBar
import org.knp.liquidglass.theme.LiquidGlassColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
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

import org.knp.vortex.ui.screens.movie.CastList
import org.knp.vortex.ui.theme.*
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.launch

@Composable
fun SeriesDetailScreen(
    onBack: () -> Unit,
    onIdentify: (Long, String) -> Unit,
    onPlayEpisode: (Long, String) -> Unit,
    onEditMetadata: (kind: String, id: Long) -> Unit = { _, _ -> },
    viewModel: SeriesDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val canEditMetadata by viewModel.canEditMetadata.collectAsState()
    var showMenu by remember { mutableStateOf(false) }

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
                            Box(modifier = Modifier.fillMaxWidth().height(450.dp)) {
                                AsyncImage(
                                    model = org.knp.vortex.utils.formatImageUrl(detail.backdrop_url, uiState.serverUrl) ?: org.knp.vortex.utils.formatImageUrl(detail.poster_url, uiState.serverUrl),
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
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (detail.year != null && detail.year > 0) {
                                                Text(
                                                    text = "${detail.year}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = LiquidGlassColors.TextSecondary
                                                )
                                            }
                                            if (!detail.age_rating.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                GlassBadge(text = detail.age_rating)
                                            }
                                        }
                                        
                                        Spacer(modifier = Modifier.height(12.dp))
                                        GlassPrimaryButton(
                                            onClick = { /* TODO */ },
                                            shape = RoundedCornerShape(24.dp),
                                            ) {
                                            Icon(GlassIcons.Play, contentDescription = null, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Play", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(32.dp)
                            ) {
                                // Details Grid
                                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                                    Row {
                                        Text("Genres", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                        Text(detail.genres ?: "N/A", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row {
                                        Text("Director", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                        Text(detail.director ?: "Unknown", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (!detail.studio.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row {
                                            Text("Studio", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                            Text(detail.studio, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                    if (!detail.origin_country.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row {
                                            Text("Country", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                            Text(detail.origin_country, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                    if (!detail.collection_name.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row {
                                            Text("Collection", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                            Text(detail.collection_name, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                    if (!detail.creator.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row {
                                            Text("Creator", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                            Text(detail.creator, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                    if (!detail.tags.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row {
                                            Text("Tags", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                            Text(detail.tags, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                                
                                if (!detail.plot.isNullOrEmpty()) {
                                    Text(
                                        text = detail.plot,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = LiquidGlassColors.TextSecondary,
                                        lineHeight = 24.sp,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                                
                                CastList(detail.cast, uiState.serverUrl)
                            }
                        }

                        item {
                            Text(
                                text = "Seasons",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(detail.seasons) { season ->
                                    GlassChip(
                                        label = "Season ${season.season_number}",
                                        selected = season.season_number == uiState.selectedSeason,
                                        onClick = { viewModel.selectSeason(season.season_number) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                        }

                        item {
                            if (uiState.episodes.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp)
                                    ) {
                                    items(uiState.episodes, key = { it.id }) { episode ->
                                        SleekEpisodeItem(
                                            episode, uiState.serverUrl,
                                            onClick = { onPlayEpisode(episode.id, episode.file_path) },
                                            onEdit = if (canEditMetadata) {
                                                { onEditMetadata("episode", episode.id) }
                                            } else null
                                        )
                                    }
                                }
                            } else {
                                Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                                    if (uiState.isLoading) {
                                        GlassCircularProgress(color = Color.White)
                                    } else {
                                        Text("No episodes found", color = LiquidGlassColors.TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
                
                GlassTopBar(
                    title = "",
                    onBack = onBack,
                    containerColor = Color.Transparent,
                    actions = {
                        Box {
                            GlassPlainIconButton(onClick = { showMenu = true }) {
                                Icon(
                                    imageVector = GlassIcons.MoreVertical,
                                    contentDescription = "More",
                                    tint = Color.White
                                )
                            }
                            GlassDropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                            ) {
                                GlassDropdownMenuItem(
                                    text = "Refresh Metadata",
                                    onClick = {
                                        viewModel.refreshMetadata()
                                        showMenu = false
                                    }
                                )
                                GlassDropdownMenuItem(
                                    text = "Identify",
                                    onClick = {
                                        uiState.seriesDetail?.let { onIdentify(it.id, it.name) }
                                        showMenu = false
                                    }
                                )
                                if (canEditMetadata) {
                                    GlassDropdownMenuItem(
                                        text = "Edit Series",
                                        onClick = {
                                            showMenu = false
                                            uiState.seriesDetail?.let { onEditMetadata("series", it.id) }
                                        }
                                    )
                                    uiState.seriesDetail?.seasons
                                        ?.firstOrNull { it.season_number == uiState.selectedSeason && it.id > 0 }
                                        ?.let { season ->
                                            GlassDropdownMenuItem(
                                                text = "Edit Season ${season.season_number}",
                                                onClick = {
                                                    showMenu = false
                                                    onEditMetadata("season", season.id)
                                                }
                                            )
                                        }
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun SleekEpisodeItem(episode: EpisodeDto, serverUrl: String, onClick: () -> Unit, onEdit: (() -> Unit)? = null) {
    Column(
        modifier = Modifier
            .width(280.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f/9f)
                .clip(RoundedCornerShape(12.dp))
                .background(LiquidGlassColors.DarkGlass)
        ) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val request = androidx.compose.runtime.remember(episode.poster_url, serverUrl) {
                coil.request.ImageRequest.Builder(context)
                    .data(org.knp.vortex.utils.formatImageUrl(episode.poster_url, serverUrl) ?: "${serverUrl.trimEnd('/')}/api/v1/media/${episode.id}/thumbnail")
                    .crossfade(true)
                    .allowHardware(false)
                    .size(512)
                    .build()
            }
            var isError by androidx.compose.runtime.remember(episode.poster_url) { androidx.compose.runtime.mutableStateOf(false) }

            if (!isError) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    onError = { isError = true }
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(GlassIcons.Play, contentDescription = null, tint = Color.White.copy(alpha = 0.5f))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                GlassSurface(
                    color = LiquidGlassColors.GlassHighlight,
                    shape = LiquidGlassShapes.Pill,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        GlassIcons.Play,
                        contentDescription = null,
                        tint = LiquidGlassColors.TextPrimary,
                        modifier = Modifier.padding(8.dp).align(Alignment.Center)
                    )
                }
            }
            if (onEdit != null) {
                org.knp.liquidglass.components.GlassIconButton(
                    onClick = onEdit,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(36.dp)
                ) {
                    Icon(GlassIcons.Edit, contentDescription = "Edit episode", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = "${episode.episode_number}. ${episode.title ?: "Episode ${episode.episode_number}"}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = episode.plot ?: "No description available.",
            style = MaterialTheme.typography.bodySmall,
            color = LiquidGlassColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp
        )
    }
}

@Composable
fun MetadataChip(text: String) {
    GlassBadge(text = text)
}
