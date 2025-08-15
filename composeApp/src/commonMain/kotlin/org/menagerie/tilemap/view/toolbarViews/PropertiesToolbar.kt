package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet

@OptIn(ExperimentalMaterial3Api::class) // For TabRow, Tab
@Composable
fun PropertiesToolbar(
    tileMapInstance: TileMap?, // To get map properties and list of tilesets
    currentSelection: EditorSelection?, // To know what is currently focused externally
    onSelectionChange: (newSelection: EditorSelection) -> Unit, // To update the selection in TileMapEditorView
    onSelectionPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = mutableListOf<String>()
    if (tileMapInstance != null) {
        tabs.add("Map")
    }
    tileMapInstance?.tileSets?.forEach { ts ->
        tabs.add(ts.name) // Assuming TileSet has a unique name
    }

    var selectedTabIndex by remember { mutableStateOf(0) }

    // Effect to synchronize selectedTabIndex with external currentSelection changes
    LaunchedEffect(currentSelection, tabs.size) {
        val newIndex = when (currentSelection) {
            is EditorSelection.MapSelected -> 0 // "Map" is always the first tab if it exists
            is EditorSelection.TileSetSelected -> {
                val tileSetName = currentSelection.tileset.name
                tabs.indexOf(tileSetName).coerceAtLeast(0) // Find index of tileset tab
            }
            null -> if (tabs.isNotEmpty()) 0 else -1 // Default to first tab or no selection
            else -> selectedTabIndex // Keep current if selection type isn't map/tileset
        }
        if (newIndex != -1 && newIndex < tabs.size) {
            selectedTabIndex = newIndex
        } else if (tabs.isNotEmpty()) {
            selectedTabIndex = 0 // Fallback to first tab if current selection is not in tabs
        }
    }


    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(250.dp) // Slightly wider for tabs
            .background(color = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (tabs.isNotEmpty()) {
            TabRow(selectedTabIndex = selectedTabIndex) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = {
                            selectedTabIndex = index
                            // Determine the new selection based on the tab clicked
                            if (title == "Map" && tileMapInstance != null) {
                                onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                            } else {
                                tileMapInstance?.tileSets?.find { it.name == title }?.let {
                                    onSelectionChange(EditorSelection.TileSetSelected(it))
                                }
                            }
                        },
                        text = { Text(title, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        } else {
            // Optional: What to show if there are no tabs (e.g. no map loaded yet)
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                Text("No map loaded", style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Content based on the selected tab (driven by currentSelection from the parent)
        Box(modifier = Modifier.padding(all = 12.dp).fillMaxSize()) {
            when (currentSelection) {
                is EditorSelection.MapSelected -> {
                    MapPropertiesView(
                        tileMap = currentSelection.tileMap,
                        onPropertyChanged = onSelectionPropertyChanged
                    )
                }
                is EditorSelection.TileSetSelected -> {
                    TileSetPropertiesView(
                        tileSet = currentSelection.tileset,
                        onPropertyChanged = onSelectionPropertyChanged
                    )
                }
                null -> {
                    if (tabs.isEmpty()) { // Only show "No item selected" if there really are no tabs
                        // Text("No item selected", style = MaterialTheme.typography.titleMedium)
                    } else {
                        // This case should ideally not happen if tabs exist,
                        // as LaunchedEffect should select the first tab.
                        // Text("Select an item above.", style = MaterialTheme.typography.titleMedium)
                    }
                }
                // Handle other selection types if they exist and are not tabbed
                is EditorSelection.LayerSelected -> { Text("Layer Properties (WIP)")}
                is EditorSelection.TileInstanceSelected -> { Text("Tile Instance Properties (WIP)")}
            }
        }
    }
}

