package io.github.nanomuse.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.openminis.app.ui.theme.ChatColors
import dev.chrisbanes.haze.HazeState

/**
 * Muse's bottom navigation: five plain glyphs in a row, no floating pill
 * and no selected disc. The current tab is a filled glyph in the brightest
 * ink; the rest are outlined grey. No labels.
 */
@Composable
fun MuseBottomBar(
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState,
    modifier: Modifier = Modifier,
    visibleTabs: List<HomeTab> = HomeTab.entries,
) {
    val nmDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val selectedTint = if (nmDark) Color.White else Color.Black
    val restingTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ChatColors.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp)
            .height(54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        visibleTabs.forEach { tab ->
            val isSelected = tab == selected
            val tint by animateColorAsState(
                targetValue = if (isSelected) selectedTint else restingTint,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "nmTabTint",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .semantics { role = Role.Tab; this.selected = isSelected }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelect(tab) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isSelected) tab.selectedIcon else tab.icon,
                    contentDescription = stringResource(tab.label),
                    tint = tint,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}
