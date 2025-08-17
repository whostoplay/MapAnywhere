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
import org.menagerie.tilemap.model.LayerProperties // Assuming this data class exists
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap
// Import your LayerPropertiesView if it's in a different package
// import org.menagerie.tilemap.view.LayerPropertiesView

// Define TabKey for the static tabs
private sealed interface PropertiesTabKey {
    data object MapTabKey : PropertiesTabKey
    data object LayerTabKey : PropertiesTabKey // Added
    data object TileSetTabKey : PropertiesTabKey
}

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
                // Layer tab is always shown if a map is loaded,
                // as a map implies layers or the concept of a primary drawing surface.
                add(PropertiesTabKey.LayerTabKey to "Layer")
                if (hasTileSets) {
                    add(PropertiesTabKey.TileSetTabKey to "Tileset")
                }
            }
        }
    }
    val tabDisplayNames = remember(availableTabs) { availableTabs.map { it.second } }

    val selectedTabIndex by remember(currentSelection, availableTabs) {
        derivedStateOf {
            if (availableTabs.isEmpty()) {
                -1 // No tabs available
            } else {
                val currentTabKey = when (currentSelection) {
                    is EditorSelection.MapSelected -> PropertiesTabKey.MapTabKey
                    is EditorSelection.LayerSelected -> PropertiesTabKey.LayerTabKey
                    is EditorSelection.TileSetSelected -> PropertiesTabKey.TileSetTabKey
                    else -> { // Default selection logic
                        // Try to default to Map tab if it exists, otherwise Layer, then first available.
                        if (availableTabs.any { it.first == PropertiesTabKey.MapTabKey }) {
                            PropertiesTabKey.MapTabKey
                        } else if (availableTabs.any { it.first == PropertiesTabKey.LayerTabKey }) {
                            PropertiesTabKey.LayerTabKey
                        } else {
                            availableTabs.firstOrNull()?.first // Fallback to the first tab's key
                        }
                    }
                }
                availableTabs.indexOfFirst { it.first == currentTabKey }.coerceAtLeast(0)
            }
        }
    }

    LaunchedEffect(availableTabs, currentSelection, tileMapInstance, hasTileSets) {
        if (tileMapInstance != null && availableTabs.isNotEmpty()) {
            val selectionIsValidForCurrentTabs = when (currentSelection) {
                is EditorSelection.MapSelected -> availableTabs.any { it.first is PropertiesTabKey.MapTabKey }
                is EditorSelection.LayerSelected -> availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }
                is EditorSelection.TileSetSelected -> availableTabs.any { it.first is PropertiesTabKey.TileSetTabKey }
                null -> true // Null selection is valid if there's no map or nothing to select
                else -> false // Any other selection type is not directly represented by a main tab.
            }

            if (!selectionIsValidForCurrentTabs) {
                // If the current selection isn't one that the current tabs directly represent,
                // default to selecting the Map (if available), then Layer.
                if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                    onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                } else if (availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }) {
                    tileMapInstance.getActiveLayer()?.let { activeLayer ->
                        onSelectionChange(EditorSelection.LayerSelected(
                            LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                        ))
                    }
                }
            } else if (currentSelection is EditorSelection.TileSetSelected) {
                if (!hasTileSets) {
                    if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                        onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                    } else if (availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }) {
                        tileMapInstance.getActiveLayer()?.let { activeLayer ->
                            onSelectionChange(EditorSelection.LayerSelected(
                                LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                            ))
                        }
                    }
                } else if (currentSelection.tileset.id !in (tileMapInstance.tileSets.keys)) {
                    if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                        onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                    } // Potentially fallback to Layer as above if Map tab also disappears
                }
            } else if (currentSelection is EditorSelection.LayerSelected) {
                // If a layer is selected, ensure it's still valid and matches the active layer in the map.
                val activeMapLayerId = tileMapInstance.activeLayerId
                val selectedLayerId = currentSelection.layer.layerId

                if (tileMapInstance.layers.none { it.id == selectedLayerId }) {
                    // Selected layer no longer exists, try to select the current active layer.
                    tileMapInstance.getActiveLayer()?.let { currentActiveLayer ->
                        onSelectionChange(EditorSelection.LayerSelected(
                            LayerProperties(currentActiveLayer.name, currentActiveLayer.isVisible, currentActiveLayer.id)
                        ))
                    } ?: onSelectionChange(EditorSelection.MapSelected(tileMapInstance)) // Fallback to map
                } else if (activeMapLayerId != null && selectedLayerId != activeMapLayerId) {
                    // A layer is selected, but it's not the map's *active* layer.
                    // This could happen if active layer changes outside toolbar. Resync.
                    tileMapInstance.getActiveLayer()?.let { currentActiveLayer ->
                        onSelectionChange(EditorSelection.LayerSelected(
                            LayerProperties(currentActiveLayer.name, currentActiveLayer.isVisible, currentActiveLayer.id)
                        ))
                    }
                }
            } else if (currentSelection == null && tileMapInstance != null) {
                // If there's a map but no selection, default to selecting the map or active layer
                if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                    onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                } else if (availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }) {
                    tileMapInstance.getActiveLayer()?.let { activeLayer ->
                        onSelectionChange(EditorSelection.LayerSelected(
                            LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                        ))
                    }
                }
            }
        } else if (tileMapInstance == null && currentSelection != null) {
            // No map loaded, but there's a selection. Request parent to clear it.
            // This could be onSelectionChange(null), but the ViewModel usually handles this.
            // For now, toolbar assumes ViewModel will sync to a null selection if map is removed.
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
                                        is PropertiesTabKey.LayerTabKey -> {
                                            if (tileMapInstance != null) {
                                                // When Layer tab is clicked, select the map's active layer
                                                tileMapInstance.getActiveLayer()?.let { activeLayer ->
                                                    onSelectionChange(
                                                        EditorSelection.LayerSelected(
                                                            LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                                                        )
                                                    )
                                                } ?: run {
                                                    // Fallback: if no active layer, but map exists, select map
                                                    onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                                                }
                                            }
                                        }
                                        is PropertiesTabKey.TileSetTabKey -> {
                                            if (currentSelection is EditorSelection.TileSetSelected &&
                                                currentSelection.tileset.id in (tileMapInstance?.tileSets?.keys ?: emptySet())) {
                                                // No change needed if already on a valid tileset
                                            } else {
                                                tileMapInstance?.tileSets?.values?.firstOrNull()?.let { firstTileSet ->
                                                    onSelectionChange(EditorSelection.TileSetSelected(firstTileSet))
                                                }
                                            }
                                        }
                                    }
                                },
                                text = { Text(displayName, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                            )
                        }
                    }
                } else { // No tabs, or selectedTabIndex is -1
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
            if (availableTabs.isNotEmpty() && selectedTabIndex != -1 && tileMapInstance != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(modifier = Modifier.padding(all = 12.dp).fillMaxSize()) {
                    when (currentSelection) {
                        is EditorSelection.MapSelected -> {
                            MapPropertiesView( // Assuming MapPropertiesView.kt
                                tileMap = currentSelection.tileMap,
                                onPropertyChanged = onSelectionPropertyChanged
                            )
                        }
                        is EditorSelection.LayerSelected -> {
                            // Fetch the most up-to-date layer data from the tileMapInstance
                            // using the ID from the currentSelection.
                            val layerData = tileMapInstance.getLayerById(currentSelection.layer.layerId)
                            if (layerData != null) {
                                LayerPropertiesView( // Assuming LayerPropertiesView.kt
                                    // Pass the full MapLayer object if your LayerPropertiesView expects it
                                    // or just LayerProperties if that's what it needs.
                                    // For full data, use layerData (MapLayer type)
                                    layer = layerData,
                                    onPropertyChanged = onSelectionPropertyChanged
                                )
                            } else {
                                // This case should ideally be prevented by the LaunchedEffect
                                Text("Selected layer (ID: ${currentSelection.layer.layerId}) not found in the current map. Please select another item.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is EditorSelection.TileSetSelected -> {
                            if (hasTileSets && tileMapInstance.tileSets.containsKey(currentSelection.tileset.id)) {
                                // Fetch fresh to ensure data consistency
                                val tileSetData = tileMapInstance.findTileSet(currentSelection.tileset.id)
                                if (tileSetData != null) {
                                    TileSetPropertiesView( // Assuming TileSetPropertiesView.kt
                                        tileSet = tileSetData,
                                        onPropertyChanged = onSelectionPropertyChanged
                                    )
                                } else {
                                    Text("Tileset not available (ID: ${currentSelection.tileset.id}).")
                                }
                            } else {
                                Text("Tileset not available or selection issue.")
                            }
                        }
                        is EditorSelection.TileInstanceSelected -> Text("Tile Instance Properties (WIP)")
                        null -> {
                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    "Select an item to see its properties.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            } else { // Handles "No map loaded" or no tabs when expanded
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp).weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        if (tileMapInstance == null) "No map loaded"
                        else "Select an item to see its properties or load a map.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
