package org.knp.vortex.ui.screens.movie

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassBadge
import org.knp.liquidglass.components.GlassDropdownMenu
import org.knp.liquidglass.components.GlassDropdownMenuItem
import org.knp.liquidglass.components.GlassMediaRatios
import org.knp.liquidglass.theme.LiquidGlassShapes

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassButton
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassSurface
import org.knp.liquidglass.components.GlassTopBar
import org.knp.liquidglass.theme.LiquidGlassColors

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieDetailScreen(
    mediaId: Long,
    onPlay: (Long) -> Unit,
    onBack: () -> Unit,
    onIdentify: (Long, String?, String?) -> Unit = { _, _, _ -> },
    onEditMetadata: (kind: String, id: Long) -> Unit = { _, _ -> },
    viewModel: MovieDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val canEditMetadata by viewModel.canEditMetadata.collectAsState()
    val scrollState = rememberScrollState()
    var showMenu by remember { mutableStateOf(false) }

    LaunchedEffect(mediaId) {
        viewModel.loadMedia(mediaId)
    }

    GlassBackground {
        Scaffold(containerColor = Color.Transparent) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (uiState.isLoading) {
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
                        // Header Section (Backdrop + Poster Overlay)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(450.dp)
                        ) {
                            // Backdrop
                            AsyncImage(
                                model = org.knp.vortex.utils.formatImageUrl(media.backdrop_url, uiState.serverUrl) ?: org.knp.vortex.utils.formatImageUrl(media.poster_url, uiState.serverUrl),
                                contentDescription = "Background",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(LiquidGlassColors.DarkGlass),
                                contentScale = ContentScale.Crop
                            )
                            
                            // Gradient Overlay (Bottom Up)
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
                            
                            // Solid fade at bottom to merge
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

                            // Content (Poster + Info)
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
                                        model = org.knp.vortex.utils.formatImageUrl(media.poster_url, uiState.serverUrl),
                                        contentDescription = media.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                
                                Spacer(modifier = Modifier.width(20.dp))
                                
                                Column(
                                    modifier = Modifier
                                        .padding(bottom = 8.dp)
                                        .weight(1f)
                                ) {
                                    Text(
                                        text = media.title ?: "Unknown",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    
                                    Spacer(modifier = Modifier.height(4.dp))
                                    
                                    // Metadata Row
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (media.year != null && media.year > 0) {
                                            Text(
                                                text = "${media.year}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = LiquidGlassColors.TextSecondary
                                            )
                                        }
                                        if (media.runtime != null && media.runtime > 0) {
                                            Text(
                                                text = "${media.runtime / 60}h ${media.runtime % 60}m",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = LiquidGlassColors.TextSecondary
                                            )
                                        }
                                        if (!media.age_rating.isNullOrBlank()) {
                                            GlassBadge(text = media.age_rating)
                                        }
                                        GlassBadge(text = "HD")
                                    }

                                    if (!media.genres.isNullOrEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        // Fix: FlowRow for wrapping genres
                                        @OptIn(ExperimentalLayoutApi::class)
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            media.genres.split(", ").take(3).forEach { genre ->
                                                MetadataChip(text = genre)
                                            }
                                        }
                                    }
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    
                                    // Play Button
                                    GlassButton(
                                        onClick = { onPlay(mediaId) },
                                        shape = RoundedCornerShape(24.dp),
                                        ) {
                                        Icon(GlassIcons.Play, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Play", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Description and Other Details
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(32.dp)
                        ) {
                            // Details Grid
                            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                                Row {
                                    Text("Genres", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                    Text(media.genres ?: "N/A", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row {
                                    Text("Director", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                    Text(media.director ?: "Unknown", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (!media.studio.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row {
                                        Text("Studio", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                        Text(media.studio, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (!media.origin_country.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row {
                                        Text("Country", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                        Text(media.origin_country, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (!media.collection_name.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row {
                                        Text("Collection", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                        Text(media.collection_name, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (!media.creator.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row {
                                        Text("Creator", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                        Text(media.creator, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (!media.tags.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row {
                                        Text("Tags", color = LiquidGlassColors.TextSecondary, modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodyMedium)
                                        Text(media.tags, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            
                            // Synopsis
                            if (!media.plot.isNullOrEmpty()) {
                                Text(
                                    text = media.plot,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LiquidGlassColors.TextSecondary,
                                    lineHeight = 24.sp,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                            }
                            
                            CastList(media.cast, uiState.serverUrl)
                            
                            // File Info Card (Glassy)
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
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
                            
                            // Bottom spacer for safe area
                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }
                    
                    // Top Bar Overlay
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
                                        text = "Refresh Metadata", // Fixed Text Color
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
                                                onEditMetadata(uiState.media?.media_type ?: "movie", mediaId)
                                            }
                                        )
                                    }
                                    GlassDropdownMenuItem(
                                        text = "Identify", // Fixed Text Color
                                        onClick = {
                                            showMenu = false
                                            onIdentify(mediaId, uiState.media?.title, uiState.media?.media_type)
                                        }
                                    )
                                }
                            }
                        }
                    )
                } else if (uiState.error != null) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Error loading media",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = uiState.error ?: "Unknown error",
                            color = LiquidGlassColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataChip(text: String) {
    GlassBadge(text = text)
}

data class CastMember(
    val name: String,
    val character: String,
    val profile_url: String?
)

@Composable
fun CastList(castJson: String?, serverUrl: String) {
    if (castJson.isNullOrBlank()) return
    
    val castMembers = remember(castJson) {
        try {
            val array = org.json.JSONArray(castJson)
            val list = mutableListOf<CastMember>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val profileUrl = if (obj.has("profile_url") && !obj.isNull("profile_url")) {
                    obj.optString("profile_url").takeIf { it.isNotBlank() && it != "null" }
                } else {
                    null
                }
                list.add(
                    CastMember(
                        name = obj.optString("name", ""),
                        character = obj.optString("character", ""),
                        profile_url = profileUrl
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    if (castMembers.isNotEmpty()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
                Text(
                    text = "Cast",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(12.dp))
                GlassBadge(text = "${castMembers.size}")
            }
            
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = 24.dp)
                ) {
                items(castMembers) { actor ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(100.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(90.dp)
                                .clip(CircleShape)
                                .background(LiquidGlassColors.DarkGlass)
                                .border(2.dp, Color.White.copy(alpha = 0.05f), CircleShape)
                        ) {
                            if (actor.profile_url != null) {
                                AsyncImage(
                                    model = org.knp.vortex.utils.formatImageUrl(actor.profile_url, serverUrl),
                                    contentDescription = actor.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = GlassIcons.Person,
                                    contentDescription = null,
                                    tint = LiquidGlassColors.TextSecondary,
                                    modifier = Modifier.align(Alignment.Center).size(32.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = actor.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = actor.character,
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidGlassColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
