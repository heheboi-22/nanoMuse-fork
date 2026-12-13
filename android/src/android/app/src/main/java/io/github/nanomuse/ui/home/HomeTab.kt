package io.github.nanomuse.ui.home

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.ui.graphics.vector.ImageVector
import com.openminis.app.R

/**
 * The bottom bar, in Muse's order: Chat, Library, Ideas, Goals, Spaces.
 * Icons are outlined at rest and filled when selected, no labels — the bar
 * reads as glyphs, the way Muse draws it. SPACES carries the Feed page
 * (Hermes feed in direct mode when Ideas has its own data; see
 * NanoMuseHome for the page mapping).
 */
enum class HomeTab(
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    CHAT(R.string.nm_tab_chat, Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble),
    LIBRARY(R.string.nm_tab_library, Icons.Outlined.Folder, Icons.Filled.Folder),
    IDEAS(R.string.nm_tab_ideas, Icons.Outlined.Lightbulb, Icons.Filled.Lightbulb),
    GOALS(R.string.nm_tab_goals, Icons.Outlined.CheckBox, Icons.Filled.CheckBox),
    SPACES(R.string.nm_tab_spaces, Icons.Outlined.Category, Icons.Filled.Category),
}
