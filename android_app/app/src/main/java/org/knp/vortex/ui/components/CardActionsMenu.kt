package org.knp.vortex.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.knp.liquidglass.components.GlassDropdownMenu
import org.knp.liquidglass.components.GlassDropdownMenuItem
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.icons.GlassIcons

/** One entry in a card's "⋮" menu (e.g. "Mark as Read"). */
data class CardAction(val label: String, val icon: ImageVector? = null, val onClick: () -> Unit)

/** A "⋮" button that opens [actions] in a glass dropdown. Renders nothing when empty. */
@Composable
fun CardActionsMenu(actions: List<CardAction>, modifier: Modifier = Modifier) {
    if (actions.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        GlassPlainIconButton(onClick = { expanded = true }) {
            Icon(GlassIcons.MoreVertical, contentDescription = "More actions", tint = Color.White)
        }
        GlassDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            actions.forEach { action ->
                GlassDropdownMenuItem(
                    text = action.label,
                    leadingIcon = action.icon?.let { icon -> { Icon(icon, contentDescription = null, tint = Color.White) } },
                    onClick = {
                        expanded = false
                        action.onClick()
                    }
                )
            }
        }
    }
}
