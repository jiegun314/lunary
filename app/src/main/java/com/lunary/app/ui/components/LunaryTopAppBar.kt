package com.lunary.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lunary.app.R

/**
 * Quick theme toggle action supplied at the app root so every top-level
 * destination bar displays the toggle directly to the left of Settings.
 */
data class ThemeToggleState(
    val isDark: Boolean,
    val onToggle: () -> Unit
)

val LocalThemeToggle = staticCompositionLocalOf<ThemeToggleState?> { null }

/**
 * Shared top bar for the three top-level destinations.
 *
 * The destination name is always the title. On compact widths the brand logo
 * keeps app identity without taking the title slot; on expanded widths the
 * brand lives in the NavigationRail header instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunaryTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val widthDp = with(density) { windowInfo.containerSize.width.toDp() }
    val heightDp = with(density) { windowInfo.containerSize.height.toDp() }
    val compact = widthDp < 600.dp || heightDp < 480.dp
    val appName = stringResource(R.string.app_name)
    val logoSize = 30.dp * density.fontScale.coerceIn(1f, 1.25f)
    val pageTitleStyle = MaterialTheme.typography.titleLarge.copy(
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
    val titleContent: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = if (compact) "$appName，$title" else title
            }
        ) {
            if (compact) {
                Image(
                    painter = painterResource(R.drawable.ic_brand_logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(logoSize)
                        .clip(CircleShape)
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = title,
                style = pageTitleStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    TopAppBar(
        modifier = modifier,
        title = titleContent,
        actions = {
            LocalThemeToggle.current?.let { themeToggle ->
                IconButton(onClick = themeToggle.onToggle) {
                    Icon(
                        painter = painterResource(
                            if (themeToggle.isDark) R.drawable.ic_light_mode
                            else R.drawable.ic_dark_mode
                        ),
                        contentDescription = stringResource(
                            if (themeToggle.isDark) R.string.switch_to_light_mode
                            else R.string.switch_to_dark_mode
                        )
                    )
                }
            }
            actions()
        }
    )
}
