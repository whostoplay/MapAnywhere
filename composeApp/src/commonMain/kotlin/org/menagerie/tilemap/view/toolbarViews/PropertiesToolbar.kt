package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.LayerProperties
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap

// Define TabKey for the static tabs
private sealed interface PropertiesTabKey {
    data object MapTabKey : PropertiesTabKey
    data object LayerTabKey : PropertiesTabKey
    data object TileSetTabKey : PropertiesTabKey
}

data class PropertiesToolbarActions(
    val onSelectionPropertyChanged: (PropertyUpdateAction) -> Unit,
    val onSelectionChange: (EditorSelection) -> Unit,
)


data class PropertiesToolbarState(
    val tileMapInstance: TileMap?,
    val currentSelection: EditorSelection?,
    val defaultNewTileSetWidth: Int,
    val defaultNewTileSetHeight: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertiesToolbar(
    state: PropertiesToolbarState,
    actions: PropertiesToolbarActions,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
    onResize: (Dp) -> Unit,
    currentWidth: Dp,
) {
    val currentOnResize by rememberUpdatedState(onResize)

    val hasTileSets = remember(state.tileMapInstance) {
        state.tileMapInstance?.tileSets?.isNotEmpty() == true
    }

    val hasLayers = remember(state.tileMapInstance?.layers) { // More specific key
        state.tileMapInstance?.layers?.isNotEmpty() == true
    }

    val availableTabs = remember(state.tileMapInstance, hasLayers, hasTileSets) {
        if (state.tileMapInstance == null) {
            emptyList()
        } else {
            buildList {
                add(PropertiesTabKey.MapTabKey to "Map")
                if (hasLayers) {
                    add(PropertiesTabKey.LayerTabKey to "Layer")
                }
                if (hasTileSets) {
                    add(PropertiesTabKey.TileSetTabKey to "Tileset")
                }
            }
        }
    }

    val tabDisplayNames = remember(availableTabs) { availableTabs.map { it.second } }

    val selectedTabIndex by remember(state.currentSelection, availableTabs, hasLayers, state.tileMapInstance) {
        derivedStateOf {
            if (availableTabs.isEmpty()) {
                -1
            } else {
                val currentTabKey: PropertiesTabKey? = when (val selection = state.currentSelection) {
                    is EditorSelection.MapSelected -> PropertiesTabKey.MapTabKey
                    is EditorSelection.LayerSelected -> if (hasLayers) PropertiesTabKey.LayerTabKey else PropertiesTabKey.MapTabKey
                    is EditorSelection.TileSetSelected -> PropertiesTabKey.TileSetTabKey
                    is EditorSelection.TerrainSelected -> {
                        // When terrain is selected, try to show the Layer tab if its parent layer exists, else Map tab.
                        val parentLayerExists = state.tileMapInstance?.layers?.any { it.id == selection.layerId } == true
                        if (hasLayers && parentLayerExists && availableTabs.any { it.first == PropertiesTabKey.LayerTabKey }) {
                            PropertiesTabKey.LayerTabKey
                        } else if (availableTabs.any { it.first == PropertiesTabKey.MapTabKey }) {
                            PropertiesTabKey.MapTabKey
                        } else {
                            // Fallback if neither Layer nor Map tab is suitable/available
                            availableTabs.firstOrNull()?.first
                        }
                    }
                    else -> { // Default selection logic for null or other selection types
                        if (availableTabs.any { it.first == PropertiesTabKey.MapTabKey }) {
                            PropertiesTabKey.MapTabKey
                        } else if (hasLayers && availableTabs.any { it.first == PropertiesTabKey.LayerTabKey }) {
                            PropertiesTabKey.LayerTabKey
                        } else if (hasTileSets && availableTabs.any { it.first == PropertiesTabKey.TileSetTabKey }){
                            PropertiesTabKey.TileSetTabKey
                        } else {
                            availableTabs.firstOrNull()?.first // Fallback
                        }
                    }
                }
                currentTabKey?.let { key -> availableTabs.indexOfFirst { it.first == key } }?.coerceAtLeast(0) ?: -1
            }
        }
    }

    LaunchedEffect(availableTabs, state.currentSelection, state.tileMapInstance, hasLayers, hasTileSets) {
        if (state.tileMapInstance != null && availableTabs.isNotEmpty()) {
            val selectionIsValidForCurrentTabs = when (val currentSel = state.currentSelection) {
                is EditorSelection.MapSelected -> availableTabs.any { it.first is PropertiesTabKey.MapTabKey }
                is EditorSelection.LayerSelected -> hasLayers && availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }
                is EditorSelection.TileSetSelected -> hasTileSets && availableTabs.any { it.first is PropertiesTabKey.TileSetTabKey }
                is EditorSelection.TerrainSelected -> {
                    // Terrain selection is valid if its parent layer and the terrain itself exist.
                    // The tab display will fall back gracefully based on selectedTabIndex logic.
                    val layerExists = state.tileMapInstance.layers.any { it.id == currentSel.layerId }
                    val terrainExists = state.tileMapInstance.terrains.containsKey(currentSel.terrainId) &&
                                        state.tileMapInstance.getLayerById(currentSel.layerId)?.terrainIds?.contains(currentSel.terrainId) == true
                    layerExists && terrainExists
                }
                null -> true // Will be handled by subsequent logic to default selection
                else -> false // Other unhandled selection types
            }

            if (!selectionIsValidForCurrentTabs) {
                // If current selection is no longer valid (e.g. selected layer deleted, or terrain's layer deleted)
                // then change selection to a sensible default.
                val currentSel = state.currentSelection // for smart cast
                if (currentSel is EditorSelection.TerrainSelected) {
                    // If terrain's layer or terrain itself is gone, try selecting the layer, then map.
                    val parentLayer = state.tileMapInstance.getLayerById(currentSel.layerId)
                    if (parentLayer != null && hasLayers && availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }) {
                        actions.onSelectionChange(EditorSelection.LayerSelected(LayerProperties(parentLayer.name, parentLayer.isVisible, parentLayer.id)))
                    } else if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                        actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                    }
                    // Add more fallbacks if needed
                } else {
                    // Default logic for other invalid selections (Map, Layer, TileSet)
                    if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                        actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                    } else if (hasLayers && availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }) {
                        state.tileMapInstance.getActiveLayer()?.let { activeLayer ->
                            actions.onSelectionChange(EditorSelection.LayerSelected(
                                LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                            ))
                        }
                    } else if (hasTileSets && availableTabs.any { it.first is PropertiesTabKey.TileSetTabKey }){
                        state.tileMapInstance.tileSets.values.firstOrNull()?.let {
                            actions.onSelectionChange(EditorSelection.TileSetSelected(it))
                        }
                    }
                }
            } else if (state.currentSelection is EditorSelection.TileSetSelected) {
                if (!hasTileSets) {
                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                } else if (state.currentSelection.tileset.id !in (state.tileMapInstance.tileSets.keys)) {
                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                }
            } else if (state.currentSelection is EditorSelection.LayerSelected) {
                if (!hasLayers) {
                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                } else {
                    val activeMapLayerId = state.tileMapInstance.activeLayerId
                    val selectedLayerId = state.currentSelection.layer.layerId
                    if (state.tileMapInstance.layers.none { it.id == selectedLayerId } ||
                        (activeMapLayerId != null && selectedLayerId != activeMapLayerId && state.tileMapInstance.getLayerById(activeMapLayerId) != null)) {
                         // If selected layer is gone, or if active layer changed AND the new active layer is valid
                        state.tileMapInstance.getActiveLayer()?.let { currentActiveLayer ->
                            actions.onSelectionChange(EditorSelection.LayerSelected(
                                LayerProperties(currentActiveLayer.name, currentActiveLayer.isVisible, currentActiveLayer.id)
                            ))
                        } ?: actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                    }
                }
            } else if (state.currentSelection == null) {
                if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                } else if (hasLayers && availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }) {
                    state.tileMapInstance.getActiveLayer()?.let { activeLayer ->
                        actions.onSelectionChange(EditorSelection.LayerSelected(
                            LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                        ))
                    }
                } else if (hasTileSets && availableTabs.any { it.first is PropertiesTabKey.TileSetTabKey }) {
                    state.tileMapInstance.tileSets.values.firstOrNull()?.let {
                        actions.onSelectionChange(EditorSelection.TileSetSelected(it))
                    }
                }
            }
            // If currentSelection is TerrainSelected and it's valid, no specific action.onSelectionChange is called here,
            // allowing the TerrainSelection to persist. The selectedTabIndex will handle the visual tab state.
        }
    }

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(8.dp) // Width of the draggable area
            .background(MaterialTheme.colorScheme.primaryContainer)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val newWidthIncrease = -dragAmount.x.toDp()

                    currentOnResize(newWidthIncrease) // Pass the HORIZONTAL DRAG AMOUNT (DELTA)
                }
            }
    ) {

    }
    Row(
        modifier = modifier // Original modifier (width, fillMaxHeight) applied to the Row
            .background(color = MaterialTheme.colorScheme.surfaceVariant) // Background moved to Row
    ) {
        // TODO: Add resize handle Box here as the first child in the next step

        Column(
            modifier = Modifier
                .weight(1f) // Takes up available space left by the handle
                .fillMaxHeight()
        ) {
            // --- Header Row for Toggle Button and Tabs ---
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
                                                if (state.tileMapInstance != null) {
                                                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                                                }
                                            }
                                            is PropertiesTabKey.LayerTabKey -> {
                                                if (state.tileMapInstance != null) {
                                                    state.tileMapInstance.getActiveLayer()?.let { activeLayer ->
                                                        actions.onSelectionChange(
                                                            EditorSelection.LayerSelected(
                                                                LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                                                            )
                                                        )
                                                    } ?: run { 
                                                        if (hasLayers) { 
                                                            actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                                                        } else { 
                                                            actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                                                        }
                                                    }
                                                }
                                            }
                                            is PropertiesTabKey.TileSetTabKey -> {
                                                if (state.tileMapInstance != null && hasTileSets) {
                                                    val currentTilesetSelection = state.currentSelection as? EditorSelection.TileSetSelected
                                                    if (currentTilesetSelection != null &&
                                                        currentTilesetSelection.tileset.id in state.tileMapInstance.tileSets.keys) {
                                                        // No change needed if already selected a valid and existing tileset tab
                                                    } else {
                                                        state.tileMapInstance.tileSets.values.firstOrNull()?.let { firstTileSet ->
                                                            actions.onSelectionChange(EditorSelection.TileSetSelected(firstTileSet))
                                                        } ?: actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                                                    }
                                                } else if (state.tileMapInstance != null) { 
                                                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                                                }
                                            }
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
            // --- End Header Row ---

            if (isExpanded) {
                if (availableTabs.isNotEmpty() && selectedTabIndex != -1 && state.tileMapInstance != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(modifier = Modifier.padding(all = 12.dp).fillMaxSize()) { 
                        when (val currentSel = state.currentSelection) { 
                            is EditorSelection.MapSelected -> {
                                MapPropertiesView(
                                    tileMap = currentSel.tileMap,
                                    defaultNewTileSetWidth = state.defaultNewTileSetWidth,
                                    defaultNewTileSetHeight = state.defaultNewTileSetHeight,
                                    onPropertyChanged = actions.onSelectionPropertyChanged,
                                    currentDefaultNewLayerGridWidth = state.tileMapInstance.defaultNewLayerGridWidth,
                                    currentDefaultNewLayerGridHeight = state.tileMapInstance.defaultNewLayerGridHeight,
                                )
                            }
                            is EditorSelection.LayerSelected -> {
                                if (hasLayers && state.tileMapInstance.layers.any { it.id == currentSel.layer.layerId }) {
                                    val layerData = state.tileMapInstance.getLayerById(currentSel.layer.layerId)
                                    if (layerData != null) {
                                        LayerPropertiesView(
                                            layer = layerData,
                                            onPropertyChanged = actions.onSelectionPropertyChanged,
                                            mapWidth = state.tileMapInstance.mapWidth,
                                            mapHeight = state.tileMapInstance.mapHeight,
                                        )
                                    } else {
                                        Text("Selected layer (ID: ${currentSel.layer.layerId}) not found after check.", style = MaterialTheme.typography.bodyMedium)
                                    }
                                } else {
                                    Text("Layer selection is no longer valid.", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            is EditorSelection.TileSetSelected -> {
                                if (hasTileSets && state.tileMapInstance.tileSets.containsKey(currentSel.tileset.id)) {
                                    val tileSetData = state.tileMapInstance.findTileSet(currentSel.tileset.id)
                                    if (tileSetData != null) {
                                        TileSetPropertiesView(
                                            tileSet = tileSetData,
                                            onPropertyChanged = actions.onSelectionPropertyChanged
                                        )
                                    } else {
                                        Text("Tileset not available (ID: ${currentSel.tileset.id}) after check.")
                                    }
                                } else {
                                    Text("Tileset selection is no longer valid or no tilesets available.")
                                }
                            }
                            is EditorSelection.TerrainSelected -> {
                                // When a Terrain is selected, this PropertiesToolbar doesn't display terrain-specific properties.
                                // It falls back to showing properties for the parent Layer or Map,
                                // determined by selectedTabIndex. Here, we can show a generic message or the view
                                // corresponding to the fallback tab.
                                // For now, let's explicitly state that terrain properties are elsewhere.
                                val parentLayerOfTerrain = state.tileMapInstance.getLayerById(currentSel.layerId)
                                if (parentLayerOfTerrain != null && selectedTabIndex == availableTabs.indexOfFirst { it.first == PropertiesTabKey.LayerTabKey }) {
                                     LayerPropertiesView(
                                        layer = parentLayerOfTerrain,
                                        onPropertyChanged = actions.onSelectionPropertyChanged,
                                        mapWidth = state.tileMapInstance.mapWidth,
                                        mapHeight = state.tileMapInstance.mapHeight,
                                    )
                                } else if (selectedTabIndex == availableTabs.indexOfFirst { it.first == PropertiesTabKey.MapTabKey }) {
                                     MapPropertiesView(
                                        tileMap = state.tileMapInstance, // map instance must be non-null here
                                        defaultNewTileSetWidth = state.defaultNewTileSetWidth,
                                        defaultNewTileSetHeight = state.defaultNewTileSetHeight,
                                        onPropertyChanged = actions.onSelectionPropertyChanged,
                                        currentDefaultNewLayerGridWidth = state.tileMapInstance.defaultNewLayerGridWidth,
                                        currentDefaultNewLayerGridHeight = state.tileMapInstance.defaultNewLayerGridHeight,
                                    )
                                }
                                else {
                                    Text("Terrain '${state.tileMapInstance.terrains[currentSel.terrainId]?.name ?: "ID ${currentSel.terrainId}"}' on layer '${parentLayerOfTerrain?.name ?: "ID ${currentSel.layerId}"}' selected. Specific terrain properties are managed in the Terrain Editor.", style = MaterialTheme.typography.bodyMedium)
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
                } else {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp).weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            if (state.tileMapInstance == null) "No map loaded"
                            else if (!hasLayers && !hasTileSets) "Map is empty. Add a Layer or Tileset." 
                            else "Select an item to see its properties.", 
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}
