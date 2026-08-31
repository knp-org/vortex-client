package org.knp.vortex.ui.theme

import androidx.compose.runtime.Composable
import org.knp.liquidglass.theme.LiquidGlassTheme

/**
 * App theme. Liquid Glass is the design system for every Vortex client, so
 * this delegates wholesale to [LiquidGlassTheme] — colors, typography and
 * shapes all come from `@knp-org/liquid-glass-ui` (Android). Do not define
 * a local color scheme here.
 */
@Composable
fun MediaServerTheme(
    content: @Composable () -> Unit
) {
    LiquidGlassTheme(content = content)
}
