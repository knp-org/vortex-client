package org.knp.vortex.ui.screens.search

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassSectionHeader
import org.knp.liquidglass.components.GlassTextField
import org.knp.liquidglass.theme.LiquidGlassColors
import org.knp.vortex.ui.components.AppHeader
import org.knp.vortex.ui.components.MediaCard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import org.knp.vortex.ui.theme.*

@Composable
fun SearchScreen(
    onPlayMedia: (Long, String?) -> Unit,
    onOpenSeries: (Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    AppHeader(subtitle = "Search")
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassTextField(
                        value = uiState.query,
                        onValueChange = { query -> viewModel.onQueryChange(query) },
                        label = "Search movies and series...",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search
                        )
                    )
                }
            }
        ) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                GlassCircularProgress(color = Color.White)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                if (uiState.query.isBlank()) {
                    item {
                         Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                              Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                  Icon(GlassIcons.Search, contentDescription = null, tint = LiquidGlassColors.TextSecondary, modifier = Modifier.size(64.dp))
                                  Text("Search your library", color = LiquidGlassColors.TextSecondary, style = MaterialTheme.typography.titleMedium)
                              }
                         }
                    }
                } else {
                     if (uiState.series.isNotEmpty()) {
                        item {
                            GlassSectionHeader("Series")
                        }
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(uiState.series) { series ->
                                    MediaCard(
                                        title = series.name,
                                        posterUrl = org.knp.vortex.utils.formatImageUrl(series.poster_url, uiState.serverUrl),
                                        onClick = { onOpenSeries(series.id) },
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.movies.isNotEmpty()) {
                        item {
                            GlassSectionHeader("Movies")
                        }
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(uiState.movies) { movie ->
                                    MediaCard(
                                        title = movie.title,
                                        posterUrl = org.knp.vortex.utils.formatImageUrl(movie.poster_url, uiState.serverUrl),
                                        year = movie.year,
                                        onClick = { onPlayMedia(movie.id, movie.library_type) },
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }
                        }
                    }
                    
                    if (uiState.movies.isEmpty() && uiState.series.isEmpty()) {
                         item {
                              Text("No results found for \"${uiState.query}\"", color = LiquidGlassColors.TextSecondary)
                         }
                    }
                }
            }
        }
    }
}
}
