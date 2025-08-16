package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap

// Define TabKey for the static tabs
private sealed interface PropertiesTabKey {
    data object MapTabKey : PropertiesTabKey
    data object TileSetTabKey : PropertiesTabKey
    // Add other static top-level property categories here if needed (e.g., LayerTabKey)
}

// These constants will be dynamic if tabs are conditional
// We'll determine indices based on availableTabs list

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertiesToolbar(
    tileMapInstance: TileMap?,
    currentSelection: EditorSelection?,
    onSelectionChange: (newSelection: EditorSelection) -> Unit,
    onSelectionPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasTileSets = remember(tileMapInstance) {
        tileMapInstance?.tileSets?.isNotEmpty() == true
    }

    val availableTabs = remember(tileMapInstance, hasTileSets) {
        if (tileMapInstance == null) {
            emptyList()
        } else {
            buildList {
                add(PropertiesTabKey.MapTabKey to "Map")
                if (hasTileSets) {
                    add(PropertiesTabKey.TileSetTabKey to "Tileset")
                }
                // Add other static tabs here: e.g., PropertiesTabKey.LayerTabKey to "Layer"
            }
        }
    }
    val tabDisplayNames = remember(availableTabs) { availableTabs.map { it.second } }

    val selectedTabIndex by remember(currentSelection, availableTabs) {
        derivedStateOf {
            if (availableTabs.isEmpty()) {
                -1
            } else {
                val currentTabKey = when (currentSelection) {
                    is EditorSelection.MapSelected -> PropertiesTabKey.MapTabKey
                    is EditorSelection.TileSetSelected -> PropertiesTabKey.TileSetTabKey
                    // is EditorSelection.LayerSelected -> PropertiesTabKey.LayerTabKey
                    else -> PropertiesTabKey.MapTabKey // Default to map if no specific selection or selection not in tabs
                }
                availableTabs.indexOfFirst { it.first == currentTabKey }.coerceAtLeast(0)
            }
        }
    }

    LaunchedEffect(availableTabs, currentSelection, tileMapInstance, hasTileSets) {
        if (tileMapInstance != null && availableTabs.isNotEmpty()) {
            val selectionIsValidForCurrentTabs = when (currentSelection) {
                is EditorSelection.MapSelected -> availableTabs.any { it.first is PropertiesTabKey.MapTabKey }
                is EditorSelection.TileSetSelected -> availableTabs.any { it.first is PropertiesTabKey.TileSetTabKey }
                // is EditorSelection.LayerSelected -> availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }
                else -> false // Any other selection type is not directly represented by a tab.
            }

            if (!selectionIsValidForCurrentTabs) {
                // If the current selection isn't one that the current tabs directly represent
                // (e.g. TileSetSelected but TileSet tab is now hidden),
                // default to selecting the Map (if available).
                if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey } && currentSelection !is EditorSelection.MapSelected) {
                    onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                }
            } else if (currentSelection is EditorSelection.TileSetSelected) {
                if (!hasTileSets) {
                    // TileSet was selected, but now there are no tilesets (e.g., last one deleted)
                    // and the TileSet tab is gone. Revert to map selection.
                    if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                        onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                    }
                } else if (currentSelection.tileset.id !in (tileMapInstance.tileSets.keys)) {
                    // A specific TileSet was selected, but it no longer exists in the map.
                    // Revert selection to the map.
                    if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                        onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                    }
                }
            }
        } else if (tileMapInstance == null && currentSelection != null) {
            // No map loaded, but there's a selection.
            // This state should ideally be cleared by the ViewModel or parent Composable.
            // For now, no direct action from toolbar if map is gone,
            // but the tabs will be empty and content area will show "No map loaded".
        }
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(color = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleExpanded,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.AutoMirrored.Filled.ArrowRight else Icons.AutoMirrored.Filled.ArrowLeft,
                    contentDescription = if (isExpanded) "Collapse Properties" else "Expand Properties",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isExpanded) {
                if (tabDisplayNames.isNotEmpty() && selectedTabIndex != -1) {
                    TabRow(
                        selectedTabIndex = selectedTabIndex.coerceIn(0, tabDisplayNames.size - 1),
                        modifier = Modifier.weight(1f)
                    ) {
                        availableTabs.forEachIndexed { index, (tabKey, displayName) ->
                            Tab(
                                selected = selectedTabIndex == index,
                                onClick = {
                                    when (tabKey) {
                                        is PropertiesTabKey.MapTabKey -> {
                                            if (tileMapInstance != null) {
                                                onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                                            }
                                        }
                                        is PropertiesTabKey.TileSetTabKey -> {
                                            // This tab is only shown if hasTileSets is true.
                                            // So tileMapInstance and tileMapInstance.tileSets should not be empty.
                                            if (currentSelection is EditorSelection.TileSetSelected &&
                                                currentSelection.tileset.id in (tileMapInstance?.tileSets?.keys ?: emptySet())) {
                                                // Already on a valid tileset, clicking tab re-affirms if needed,
                                                // or could be a no-op if already selected.
                                                // onSelectionChange(currentSelection) // usually not needed
                                            } else {
                                                // Not currently on a tileset, or selected is invalid; try to select the first one
                                                tileMapInstance?.tileSets?.values?.firstOrNull()?.let { firstTileSet ->
                                                    onSelectionChange(EditorSelection.TileSetSelected(firstTileSet))
                                                }
                                                // If by some chance tileSets becomes empty between check and here,
                                                // the LaunchedEffect should correct the selection.
                                            }
                                        }
                                        // Handle clicks for other static tabs
                                    }
                                },
                                text = { Text(displayName, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        "Properties",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        if (isExpanded) {
            if (availableTabs.isNotEmpty() && selectedTabIndex != -1) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(modifier = Modifier.padding(all = 12.dp).fillMaxSize()) {
                    when (currentSelection) {
                        is EditorSelection.MapSelected -> {
                            MapPropertiesView(
                                tileMap = currentSelection.tileMap,
                                onPropertyChanged = onSelectionPropertyChanged
                            )
                        }
                        is EditorSelection.TileSetSelected -> {
                            // This view will only be shown if the TileSetTab is visible and selected.
                            // The LaunchedEffect tries to ensure that if this is the selection,
                            // the corresponding tileset actually exists.
                            if (hasTileSets && tileMapInstance?.tileSets?.containsKey(currentSelection.tileset.id) == true) {
                                TileSetPropertiesView(
                                    tileSet = currentSelection.tileset, // Could also fetch fresh from tileMapInstance
                                    onPropertyChanged = onSelectionPropertyChanged
                                )
                            } else {
                                // Fallback content if, despite logic, we're in an inconsistent state.
                                // Or, if currentSelection is TileSetSelected but the tab is hidden (should be handled by LaunchedEffect).
                                Text("Tileset not available or selection issue.")
                            }
                        }
                        is EditorSelection.LayerSelected -> Text("Layer Properties (WIP) - Toolbar sees: ${currentSelection.layer.name}")
                        is EditorSelection.TileInstanceSelected -> Text("Tile Instance Properties (WIP)")
                        null -> { // This case is when currentSelection is explicitly null
                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    if (tileMapInstance == null) "No map loaded"
                                    else "Select an item to see its properties.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            } else if (tileMapInstance == null || availableTabs.isEmpty()) { // Handles "No map loaded" or "No tabs to show"
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp).weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        if (tileMapInstance == null) "No map loaded"
                        else "Select an item to see its properties or load a map.", // Or a more generic message
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
