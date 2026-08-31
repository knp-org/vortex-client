package org.knp.vortex.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import org.knp.liquidglass.components.GlassAppHeader
import org.knp.vortex.R

/**
 * Vortex-branded screen header. Pure glue: it supplies the product mark to
 * [GlassAppHeader]; all styling lives in the Liquid Glass library.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppHeader(
    title: String? = null,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onLogoLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    GlassAppHeader(
        modifier = modifier,
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        brand = {
            Image(
                painter = painterResource(id = R.drawable.ic_logo_full),
                contentDescription = "Vortex",
                modifier = Modifier
                    .size(32.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onLogoLongClick
                    )
            )
        },
        actions = actions
    )
}
