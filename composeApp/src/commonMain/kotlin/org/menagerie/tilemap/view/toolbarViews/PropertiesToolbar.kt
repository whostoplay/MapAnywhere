package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement // Added
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row // Added
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size // Added
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons // Added
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown // Added
import androidx.compose.material.icons.filled.ArrowLeft // Added (or ArrowRight if preferred for collapsed)
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon // Added
import androidx.compose.material3.IconButton // Added
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertiesToolbar(
    tileMapInstance: TileMap?,
    currentSelection: EditorSelection?,
    onSelectionChange: (newSelection: EditorSelection) -> Unit,
    onSelectionPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    isExpanded: Boolean, // New parameter
    onToggleExpanded: () -> Unit, // New parameter
    modifier: Modifier = Modifier,
) {
    val tabs = mutableListOf<String>()
    if (tileMapInstance != null) {
        tabs.add("Map")
    }
    tileMapInstance?.tileSets?.forEach { ts ->
        tabs.add(ts.name)
    }

    var selectedTabIndex by remember(tabs) { mutableStateOf(if (tabs.isNotEmpty()) 0 else -1) } // Ensure selectedTabIndex resets if tabs change

    // Adjust selectedTabIndex based on currentSelection or if tabs list changes
    LaunchedEffect(currentSelection, tabs) {
        val newIndex = when (currentSelection) {
            is EditorSelection.MapSelected -> tabs.indexOf("Map").coerceAtLeast(0)
            is EditorSelection.TileSetSelected -> {
                val tileSetName = currentSelection.tileset.name
                tabs.indexOf(tileSetName).coerceAtLeast(0)
            }
            null -> if (tabs.isNotEmpty()) 0 else -1 // Default to first tab if map loaded, else -1
            else -> selectedTabIndex // Keep current if selection type doesn't match tabs
        }

        if (tabs.isEmpty()) {
            selectedTabIndex = -1
        } else if (newIndex >= 0 && newIndex < tabs.size) {
            if (selectedTabIndex != newIndex) { // Only update if it actually changes
                selectedTabIndex = newIndex
            }
        } else if (selectedTabIndex !in tabs.indices && tabs.isNotEmpty()) { // If current index is invalid, reset
            selectedTabIndex = 0
        }
        // Ensure selection is emitted if selectedTabIndex had to be reset due to tabs changing
        if (selectedTabIndex != -1 && selectedTabIndex < tabs.size && tileMapInstance != null) {
            val currentTabTitle = tabs.getOrNull(selectedTabIndex)
            if (currentTabTitle == "Map") {
                if (currentSelection !is EditorSelection.MapSelected) { // Avoid redundant calls
                    onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                }
            } else if (currentTabTitle != null) {
                tileMapInstance.tileSets.find { it.name == currentTabTitle }?.let {
                    if (currentSelection !is EditorSelection.TileSetSelected || currentSelection.tileset.name != it.name) {
                        onSelectionChange(EditorSelection.TileSetSelected(it))
                    }
                }
            }
        } else if (tabs.isEmpty() && currentSelection != null) {
            // Optional: If tabs become empty, maybe clear selection or handle appropriately
            // onSelectionChange(null) // Example: if appropriate
        }
    }


    Column(
        modifier = modifier
            .fillMaxHeight()
            // .width(250.dp) // Width will be controlled by parent (EditorScreen)
            .background(color = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        // Header section with Toggle and Tabs
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), // Add some padding
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleExpanded,
                modifier = Modifier.size(36.dp) // Slightly larger for easier touch
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.AutoMirrored.Filled.ArrowRight else Icons.AutoMirrored.Filled.ArrowLeft,
                    contentDescription = if (isExpanded) "Collapse Properties" else "Expand Properties",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isExpanded) { // Only show TabRow if expanded
                if (tabs.isNotEmpty()) {
                    TabRow(
                        selectedTabIndex = selectedTabIndex.coerceIn(0, tabs.size -1), // Ensure index is valid
                        modifier = Modifier.weight(1f) // TabRow takes remaining space
                    ) {
                        tabs.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTabIndex == index,
                                onClick = {
                                    // selectedTabIndex = index // Updated by LaunchedEffect mostly
                                    if (title == "Map" && tileMapInstance != null) {
                                        onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                                    } else {
                                        tileMapInstance?.tileSets?.find { it.name == title }?.let {
                                            onSelectionChange(EditorSelection.TileSetSelected(it))
                                        }
                                    }
                                },
                                text = { Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 1) } // MaxLines for safety
                            )
                        }
                    }
                } else {
                    // Optional: Placeholder if tabs are empty but toolbar is expanded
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

        // Conditionally display content
        if (isExpanded) {
            if (tabs.isNotEmpty() && selectedTabIndex != -1) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(modifier = Modifier.padding(all = 12.dp).fillMaxSize()) {
                    val selectionToShow = when (val currentTabTitle = tabs.getOrNull(selectedTabIndex)) {
                        "Map" -> EditorSelection.MapSelected(tileMapInstance!!)
                        null -> null // Should not happen if selectedTabIndex is valid and tabs not empty
                        else -> tileMapInstance?.tileSets?.find { it.name == currentTabTitle }?.let { EditorSelection.TileSetSelected(it) }
                    }

                    when (selectionToShow) { // Use selectionToShow for clarity
                        is EditorSelection.MapSelected -> {
                            MapPropertiesView(
                                tileMap = selectionToShow.tileMap, // Use tileMap from selectionToShow
                                onPropertyChanged = onSelectionPropertyChanged
                            )
                        }
                        is EditorSelection.TileSetSelected -> {
                            TileSetPropertiesView(
                                tileSet = selectionToShow.tileset, // Use tileset from selectionToShow
                                onPropertyChanged = onSelectionPropertyChanged
                            )
                        }
                        null -> {
                            // This case should ideally not be reached if tabs are present and selectedTabIndex is valid.
                            // Could be a fallback if currentSelection from parent is out of sync.
                            if (currentSelection is EditorSelection.LayerSelected) Text("Layer Properties (WIP)")
                            else if (currentSelection is EditorSelection.TileInstanceSelected) Text("Tile Instance Properties (WIP)")
                            else Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                Text("Select an item to see its properties.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        // These cases for LayerSelected/TileInstanceSelected might be better handled
                        // if they also had corresponding tabs, or if the logic for 'selectionToShow'
                        // could also derive from currentSelection directly when no tab matches.
                        // For now, sticking to tab-driven content for expanded properties.
                        is EditorSelection.LayerSelected -> { Text("Layer Properties (WIP)")}
                        is EditorSelection.TileInstanceSelected -> { Text("Tile Instance Properties (WIP)")}
                    }
                }
            } else if (tabs.isEmpty()) { // No tabs, but expanded
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp).weight(1f), contentAlignment = Alignment.Center) {
                    Text("No map loaded", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        // If not expanded, the Column will be shorter, just showing the header Row.
    }
}

