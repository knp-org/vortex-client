package org.knp.vortex.ui.screens.settings

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassButton
import org.knp.liquidglass.components.GlassDialog
import org.knp.liquidglass.components.GlassSelectField
import org.knp.liquidglass.components.GlassDropdownMenuItem
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassSurface
import org.knp.liquidglass.components.GlassSwitch
import org.knp.liquidglass.components.GlassTextField
import org.knp.liquidglass.components.GlassTopBar
import org.knp.liquidglass.theme.LiquidGlassColors

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun MetadataProvidersScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showResetDialog by remember { mutableStateOf(false) }
    var selectedProvider by remember { mutableStateOf<org.knp.vortex.data.remote.ProviderInfoDto?>(null) }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                GlassTopBar(title = "Metadata Providers", onBack = onBack)
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                selectedProvider?.let { provider ->
                    var currentConfig by remember { mutableStateOf<Map<String, Any>?>(null) }
                    var editedConfig by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
                    var isLoading by remember { mutableStateOf(true) }

                    LaunchedEffect(provider.id) {
                        currentConfig = viewModel.getProviderConfig(provider.id)
                        val initialEdit = mutableMapOf<String, String>()
                        provider.config_schema.forEach { field ->
                            initialEdit[field.key] = currentConfig?.get(field.key)?.toString() ?: ""
                        }
                        editedConfig = initialEdit
                        isLoading = false
                    }

                    if (!isLoading) {
                        GlassDialog(
                            onDismissRequest = { selectedProvider = null },
                            title = "${provider.name} Settings",
                            content = {
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    provider.config_schema.forEach { field ->
                                        if (field.field_type == "select" && field.options != null) {
                                            val labelForValue = { value: String ->
                                                field.options.find { it.getOrNull(0) == value }?.getOrNull(1) ?: value
                                            }
                                            GlassSelectField(
                                                value = editedConfig[field.key] ?: "",
                                                options = field.options.map { it.getOrNull(0) ?: "" },
                                                onOptionSelected = { optValue ->
                                                    editedConfig = editedConfig.toMutableMap().apply { put(field.key, optValue) }
                                                },
                                                label = field.label,
                                                optionLabel = labelForValue,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        } else {
                                            GlassTextField(
                                                value = editedConfig[field.key] ?: "",
                                                onValueChange = { newValue -> 
                                                    editedConfig = editedConfig.toMutableMap().apply { put(field.key, newValue) }
                                                },
                                                label = field.label,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                GlassButton(
                                    onClick = { 
                                        viewModel.updateProviderConfig(provider.id, editedConfig)
                                        selectedProvider = null
                                    },
                                    shape = RoundedCornerShape(24.dp)
                                ) {
                                    Text("Save", fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                GlassButton(
                                    onClick = { selectedProvider = null },
                                    shape = RoundedCornerShape(24.dp)
                                ) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }
                }
                
                if (showResetDialog) {
                    GlassDialog(
                        onDismissRequest = { showResetDialog = false },
                        title = "Reset Database?",
                        content = {
                            Text(
                                "This will clear all metadata and scanned libraries. This action cannot be undone.",
                                color = Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        confirmButton = {
                            GlassButton(
                                onClick = { 
                                    viewModel.resetDatabase() 
                                    showResetDialog = false
                                },
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Text("Reset", fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            GlassButton(
                                onClick = { showResetDialog = false },
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                val errorColor = Color(0xFFFFB4AB)
                GlassSurface(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = errorColor.copy(alpha = 0.05f)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Glowing circular icon container for Error
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        colors = listOf(
                                            errorColor.copy(alpha = 0.15f),
                                            errorColor.copy(alpha = 0.02f)
                                        )
                                    )
                                )
                                .border(
                                    1.dp,
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        colors = listOf(
                                            errorColor.copy(alpha = 0.35f),
                                            errorColor.copy(alpha = 0.05f)
                                        )
                                    ),
                                    androidx.compose.foundation.shape.CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = GlassIcons.Warning,
                                contentDescription = null,
                                tint = errorColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("Reset Database", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                            Text("Clear all metadata and libraries completely", color = LiquidGlassColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "Providers",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                uiState.providers.forEachIndexed { index, provider ->
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = provider.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = provider.description,
                                    color = LiquidGlassColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(16.dp))

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                GlassPlainIconButton(
                                    onClick = { viewModel.moveProviderUp(provider.id) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.ChevronUp,
                                        contentDescription = "Move Up",
                                        tint = if (index > 0) Color.White else Color.Gray
                                    )
                                }
                                GlassPlainIconButton(
                                    onClick = { viewModel.moveProviderDown(provider.id) },
                                    enabled = index < uiState.providers.size - 1,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.ChevronDown,
                                        contentDescription = "Move Down",
                                        tint = if (index < uiState.providers.size - 1) Color.White else Color.Gray
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.width(16.dp))

                            if (provider.config_schema.isNotEmpty()) {
                                GlassPlainIconButton(
                                    onClick = { selectedProvider = provider },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.Settings,
                                        contentDescription = "Settings",
                                        tint = if (provider.configured) Color.White else LiquidGlassColors.Error
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            GlassSwitch(
                                checked = provider.enabled,
                                onCheckedChange = { viewModel.toggleProvider(provider.id, it) },
                            )
                        }
                    }
                }
            }
        }
    }
}
