package org.knp.vortex.ui.screens.settings

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassSelectField

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassButton
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassDivider
import org.knp.liquidglass.components.GlassSurface
import org.knp.liquidglass.components.GlassSwitch
import org.knp.liquidglass.components.GlassTextField
import org.knp.liquidglass.components.GlassTopBar
import org.knp.liquidglass.theme.LiquidGlassColors

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.MenuAnchorType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettingsScreen(
    onBack: () -> Unit,
    viewModel: PlayerSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                GlassTopBar(
                    title = "Player Settings",
                    onBack = onBack
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                if (uiState.error != null) {
                    Text(
                        text = uiState.error!!,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
                
                if (uiState.isSaved) {
                    Text(
                        text = "Settings saved successfully",
                        color = Color.Green.copy(alpha = 0.8f),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
                
                if (uiState.isLoading) {
                    GlassCircularProgress(color = Color.White, modifier = Modifier.padding(bottom = 16.dp))
                }

                GlassSurface(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("Playback", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Default Quality
                        Text("Default Quality", color = LiquidGlassColors.TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassSelectField(
                                value = uiState.defaultQuality,
                                options = listOf("original", "1080p", "720p", "480p"),
                                onOptionSelected = { viewModel.updateSetting("defaultQuality", it) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto-Play Next Episode", color = Color.White)
                            GlassSwitch(
                                checked = uiState.autoPlayNext,
                                onCheckedChange = { viewModel.updateSetting("autoPlayNext", it) },
                                )
                        }
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto-Skip Intro", color = Color.White)
                            GlassSwitch(
                                checked = uiState.skipIntro,
                                onCheckedChange = { viewModel.updateSetting("skipIntro", it) },
                                )
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            GlassTextField(
                                value = uiState.skipBackwardTime.toString(),
                                onValueChange = { viewModel.updateSetting("skipBackwardTime", it.toIntOrNull() ?: 10) },
                                label = "Skip Back (s)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            GlassTextField(
                                value = uiState.skipForwardTime.toString(),
                                onValueChange = { viewModel.updateSetting("skipForwardTime", it.toIntOrNull() ?: 10) },
                                label = "Skip Fwd (s)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        GlassDivider(color = Color.White.copy(alpha = 0.1f))
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Text("Subtitles & Display", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text("Subtitle Size", color = LiquidGlassColors.TextSecondary)
                        GlassSelectField(
                            value = uiState.subtitleSize,
                            options = listOf("small", "medium", "large", "xlarge"),
                            onOptionSelected = { viewModel.updateSetting("subtitleSize", it) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Hardware Acceleration", color = Color.White)
                            GlassSwitch(
                                checked = uiState.hardwareDecoding,
                                onCheckedChange = { viewModel.updateSetting("hardwareDecoding", it) },
                                )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                GlassButton(
                    onClick = { viewModel.saveSettings() },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    enabled = !uiState.isLoading,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                    ) {
                    Icon(GlassIcons.Save, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Settings", color = Color.Black)
                }
                
                Spacer(modifier = Modifier.height(64.dp))
            }
        }
    }
}
