package org.knp.vortex.ui.screens.identify

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassSurface
import org.knp.liquidglass.components.GlassTextField
import org.knp.liquidglass.components.GlassTopBar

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import org.knp.vortex.data.remote.MetadataSearchResultDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdentifyScreen(
    mediaId: Long,
    initialTitle: String,
    mediaType: String?,
    seriesName: String? = null,
    onBack: () -> Unit,
    onIdentified: () -> Unit,
    viewModel: IdentifyViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(initialTitle) {
        viewModel.updateQuery(initialTitle)
        viewModel.search(mediaType)
    }

    LaunchedEffect(uiState.identifySuccess) {
        if (uiState.identifySuccess) {
            onIdentified()
        }
    }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                GlassTopBar(
                    title = "Identify Media",
                    onBack = onBack
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                // Search Bar
                GlassTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.updateQuery(it) },
                    label = "Search Metadata...",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        GlassPlainIconButton(onClick = { viewModel.search(mediaType) }) {
                            Icon(GlassIcons.Search, contentDescription = "Search", tint = Color.White)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (uiState.isLoading || uiState.isIdentifying) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        GlassCircularProgress(color = Color.White)
                    }
                } else if (uiState.searchResults.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No results found", color = Color.Gray)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.searchResults) { result ->
                            SearchResultCard(
                                result = result,
                                onClick = { 
                                    var providerName = "tmdb"
                                    var providerId = ""
                                    
                                    val tmdb = result.provider_ids?.get("tmdb")
                                    if (tmdb != null) {
                                        providerId = if (tmdb is Number) tmdb.toLong().toString() else tmdb.toString()
                                    } else {
                                        val first = result.provider_ids?.entries?.firstOrNull()
                                        if (first != null) {
                                            providerName = first.key
                                            providerId = if (first.value is Number) (first.value as Number).toLong().toString() else first.value.toString()
                                        }
                                    }
                                    
                                    if (providerId.isNotEmpty()) {
                                        viewModel.identify(mediaId, providerId, mediaType, seriesName, providerName)
                                    }
                                },
                                serverUrl = uiState.serverUrl
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchResultCard(result: MetadataSearchResultDto, serverUrl: String, onClick: () -> Unit) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            AsyncImage(
                model = org.knp.vortex.utils.formatImageUrl(result.poster_url, serverUrl),
                contentDescription = result.title,
                modifier = Modifier
                    .width(80.dp)
                    .height(120.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (!result.year.isNullOrEmpty()) {
                    Text(
                        text = result.year,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = result.plot ?: "No Description",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
