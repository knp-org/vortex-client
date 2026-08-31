package org.knp.vortex.ui.screens.library

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassIconButton

import org.knp.liquidglass.components.GlassChip

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassButton
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassSurface
import org.knp.liquidglass.components.GlassTextField
import org.knp.liquidglass.components.GlassTopBar
import org.knp.liquidglass.theme.LiquidGlassColors

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel

import org.knp.vortex.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateLibraryScreen(
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    viewModel: CreateLibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            onSuccess()
            viewModel.resetState()
        }
    }
    
    if (uiState.showDirectoryPicker) {
        DirectoryPickerDialog(
            currentPath = uiState.directoryPath,
            directories = uiState.availableDirectories,
            isLoading = uiState.isDirectoryLoading,
            onDismiss = { viewModel.closeDirectoryPicker() },
            onSelectPath = { viewModel.selectDirectory(it) },
            onNavigate = { viewModel.navigateDirectory(it) }
        )
    }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                val title = if (viewModel.libraryId != -1L) "Edit Library" else "Create Library"
                GlassTopBar(title = title, onBack = onBack)
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(bottom = 16.dp) // Bottom padding only
                    .verticalScroll(rememberScrollState()), // Add scroll support
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Name Input
                    GlassTextField(
                        value = uiState.name,
                        onValueChange = { viewModel.updateName(it) },
                        label = "Library Name",
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Path Selection
                    Text("Folder Paths", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.paths.forEach { path ->
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = path, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    GlassPlainIconButton(onClick = { viewModel.removePath(path) }, modifier = Modifier.size(32.dp)) {
                                        Icon(GlassIcons.Close, contentDescription = "Remove Path", tint = Color(0xFFFFB4AB), modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassTextField(
                                value = uiState.currentPathInput,
                                onValueChange = { viewModel.updateCurrentPathInput(it) },
                                label = "Server Path",
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                trailingIcon = {
                                    GlassPlainIconButton(onClick = { viewModel.openDirectoryPicker() }) {
                                        Icon(GlassIcons.Folder, contentDescription = "Browse", tint = Color.White)
                                    }
                                }
                            )
                            GlassIconButton(
                                onClick = { viewModel.addPath(uiState.currentPathInput) },
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(GlassIcons.Plus, contentDescription = "Add Path", tint = Color.White)
                            }
                        }
                    }
                    Text("Click folder icon to browse server paths, or + to add manual path", color = LiquidGlassColors.TextSecondary, style = MaterialTheme.typography.bodySmall)

                    // Type Dropdown
                    Text("Library Type", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("movies", "tv_shows", "music", "music_videos", "books", "images", "other").forEach { type ->
                            val isSelected = uiState.type == type
                            GlassChip(
                                label = type.replace("_", " ").capitalize(),
                                selected = isSelected,
                                onClick = { viewModel.updateType(type) }
                            )
                        }
                    }

                    if (uiState.error != null) {
                        Text(
                            text = uiState.error!!,
                            color = Color.Red,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    GlassButton(
                        onClick = { viewModel.createLibrary() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(24.dp),
                        enabled = !uiState.isLoading
                    ) {
                        if (uiState.isLoading) {
                            GlassCircularProgress(color = Color.Black, modifier = Modifier.size(24.dp))
                        } else {
                            val btnText = if (viewModel.libraryId != -1L) "Save Changes" else "Done"
                            Text(btnText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun String.capitalize(): String {
    return this.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}
