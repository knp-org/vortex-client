package org.knp.vortex.ui.screens.settings

import org.knp.liquidglass.components.GlassDialog

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassButton
import org.knp.liquidglass.components.GlassTextField
import org.knp.liquidglass.components.GlassTopBar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun ServerConfigScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showResetDialog by androidx.compose.runtime.remember { mutableStateOf(false) }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                GlassTopBar(title = "Server Configuration", onBack = onBack)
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
                GlassTextField(
                    value = uiState.serverUrl,
                    onValueChange = { viewModel.updateServerUrl(it) },
                    label = "Server URL",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                        autoCorrect = false
                    )
                )

                Text(
                    text = "Enter the full URL of your media server (e.g., http://192.168.1.100:3000)",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassButton(
                        onClick = { viewModel.resetToDefault() },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        ) {
                        Text("Reset to Default")
                    }

                    GlassButton(
                        onClick = { viewModel.saveSettings() },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text("Save")
                    }
                }

                if (uiState.isSaved) {
                    Text(
                        text = "✓ Settings saved. Restart app to apply changes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF4CAF50)
                    )
                }
                
                uiState.error?.let {
                    Text(
                        text = "⚠ $it",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Red
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                val errorColor = Color(0xFFFFB4AB) // From DESIGN.md
                GlassButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    ) {
                    Text("Reset Server Database")
                }
            }

            if (showResetDialog) {
                GlassDialog(
                    onDismissRequest = { showResetDialog = false },
                    title = "Reset Database",
                    text = "Are you sure you want to clear the server database? This will delete all media and library data. This action cannot be undone.",
                    dismissText = "Cancel",
                    confirmText = "Reset",
                    onConfirm = {
                        viewModel.resetDatabase()
                        showResetDialog = false
                    },
                    destructive = true
                )
            }
        }
    }
}
