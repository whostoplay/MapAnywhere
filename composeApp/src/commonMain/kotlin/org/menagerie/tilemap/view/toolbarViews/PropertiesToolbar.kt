// In /home/azea/Documents/Projects/Map Anywhere/composeApp/src/commonMain/kotlin/org/menagerie/tilemap/view/toolbarViews/PropertiesToolbar.kt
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

    val selectedTabIndex by remember(state.currentSelection, availableTabs, hasLayers) { // Added hasLayers
        derivedStateOf {
            if (availableTabs.isEmpty()) {
                -1
            } else {
                val currentTabKey = when (state.currentSelection) {
                    is EditorSelection.MapSelected -> PropertiesTabKey.MapTabKey
                    is EditorSelection.LayerSelected -> if (hasLayers) PropertiesTabKey.LayerTabKey else PropertiesTabKey.MapTabKey // Ensure layer tab is valid
                    is EditorSelection.TileSetSelected -> PropertiesTabKey.TileSetTabKey
                    else -> { // Default selection logic
                        if (availableTabs.any { it.first == PropertiesTabKey.MapTabKey }) {
                            PropertiesTabKey.MapTabKey
                        } else if (hasLayers && availableTabs.any { it.first == PropertiesTabKey.LayerTabKey }) { // Check hasLayers
                            PropertiesTabKey.LayerTabKey
                        } else if (hasTileSets && availableTabs.any { it.first == PropertiesTabKey.TileSetTabKey }){
                            PropertiesTabKey.TileSetTabKey
                        } else {
                            availableTabs.firstOrNull()?.first // Fallback, should ideally be MapTabKey if map exists
                        }
                    }
                }
                availableTabs.indexOfFirst { it.first == currentTabKey }.coerceAtLeast(0)
            }
        }
    }

    LaunchedEffect(availableTabs, state.currentSelection, state.tileMapInstance, hasLayers, hasTileSets) {
        if (state.tileMapInstance != null && availableTabs.isNotEmpty()) {
            val selectionIsValidForCurrentTabs = when (state.currentSelection) {
                is EditorSelection.MapSelected -> availableTabs.any { it.first is PropertiesTabKey.MapTabKey }
                is EditorSelection.LayerSelected -> hasLayers && availableTabs.any { it.first is PropertiesTabKey.LayerTabKey } // Check hasLayers
                is EditorSelection.TileSetSelected -> hasTileSets && availableTabs.any { it.first is PropertiesTabKey.TileSetTabKey } // Check hasTileSets
                null -> true // Will be handled by subsequent logic
                else -> false
            }

            if (!selectionIsValidForCurrentTabs) {
                // If selection is invalid, try to select Map first.
                if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                } else if (hasLayers && availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }) { // Check hasLayers
                    state.tileMapInstance.getActiveLayer()?.let { activeLayer ->
                        actions.onSelectionChange(EditorSelection.LayerSelected(
                            LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                        ))
                    }
                    // If getActiveLayer returns null (e.g., if layers exist but none are active),
                    // and MapTab isn't an option, this branch might not do anything.
                    // Consider if a fallback to MapSelected is needed if map exists but no active layer.
                } else if (hasTileSets && availableTabs.any { it.first is PropertiesTabKey.TileSetTabKey }){
                    state.tileMapInstance.tileSets.values.firstOrNull()?.let {
                        actions.onSelectionChange(EditorSelection.TileSetSelected(it))
                    }
                }
                // If no valid tab can be selected, currentSelection remains, which might be okay if UI handles it.
            } else if (state.currentSelection is EditorSelection.TileSetSelected) {
                if (!hasTileSets) { // If no tilesets, switch to Map
                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                } else if (state.currentSelection.tileset.id !in (state.tileMapInstance.tileSets.keys)) { // If selected tileset removed
                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance)) // Default to map
                }
            } else if (state.currentSelection is EditorSelection.LayerSelected) {
                if (!hasLayers) { // If no layers, switch to Map
                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                } else {
                    val activeMapLayerId = state.tileMapInstance.activeLayerId
                    val selectedLayerId = state.currentSelection.layer.layerId

                    // If selected layer is no longer in the map OR if active layer changed
                    if (state.tileMapInstance.layers.none { it.id == selectedLayerId } ||
                        (activeMapLayerId != null && selectedLayerId != activeMapLayerId)) {
                        state.tileMapInstance.getActiveLayer()?.let { currentActiveLayer ->
                            actions.onSelectionChange(EditorSelection.LayerSelected(
                                LayerProperties(currentActiveLayer.name, currentActiveLayer.isVisible, currentActiveLayer.id)
                            ))
                        } ?: actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance)) // Fallback to map if no active layer
                    }
                }
            } else if (state.currentSelection == null) { // Map just loaded or selection cleared
                // Default to Map tab if available
                if (availableTabs.any { it.first is PropertiesTabKey.MapTabKey }) {
                    actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                } else if (hasLayers && availableTabs.any { it.first is PropertiesTabKey.LayerTabKey }) { // Then Layer if layers exist
                    state.tileMapInstance.getActiveLayer()?.let { activeLayer ->
                        actions.onSelectionChange(EditorSelection.LayerSelected(
                            LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                        ))
                    }
                } else if (hasTileSets && availableTabs.any { it.first is PropertiesTabKey.TileSetTabKey }) { // Then Tileset if tilesets exist
                    state.tileMapInstance.tileSets.values.firstOrNull()?.let {
                        actions.onSelectionChange(EditorSelection.TileSetSelected(it))
                    }
                }
            }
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
                                                // This logic will be updated in the next step
                                                if (state.tileMapInstance != null) {
                                                    state.tileMapInstance.getActiveLayer()?.let { activeLayer ->
                                                        actions.onSelectionChange(
                                                            EditorSelection.LayerSelected(
                                                                LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                                                            )
                                                        )
                                                    } ?: run { // Fallback if no active layer but Layer tab was clicked (and layers exist)
                                                        if (hasLayers) { // Only try to select a layer if some exist
                                                            // If no active layer, consider selecting the first layer or map
                                                            // For now, let's stick to MapSelected as a safe fallback
                                                            actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                                                        } else { // If no layers at all, definitely select map
                                                            actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance))
                                                        }
                                                    }
                                                }
                                            }
                                            is PropertiesTabKey.TileSetTabKey -> {
                                                if (state.tileMapInstance != null && hasTileSets) {
                                                    // If already selected a valid tileset, no change. Otherwise, select first.
                                                    val currentTilesetSelection = state.currentSelection as? EditorSelection.TileSetSelected
                                                    if (currentTilesetSelection != null &&
                                                        currentTilesetSelection.tileset.id in state.tileMapInstance.tileSets.keys) {
                                                        // No change needed
                                                    } else {
                                                        state.tileMapInstance.tileSets.values.firstOrNull()?.let { firstTileSet ->
                                                            actions.onSelectionChange(EditorSelection.TileSetSelected(firstTileSet))
                                                        } ?: actions.onSelectionChange(EditorSelection.MapSelected(state.tileMapInstance)) // Fallback if no tilesets somehow
                                                    }
                                                } else if (state.tileMapInstance != null) { // No tilesets, but map exists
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
                    Box(modifier = Modifier.padding(all = 12.dp).fillMaxSize()) { // fillMaxSize here applies to the parent Column's remaining space
                        when (val currentSel = state.currentSelection) { // Use 'val' for smart cast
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
                                // Ensure layer selection is still valid
                                if (hasLayers && state.tileMapInstance.layers.any { it.id == currentSel.layer.layerId }) {
                                    val layerData = state.tileMapInstance.getLayerById(currentSel.layer.layerId)
                                    if (layerData != null) {
                                        LayerPropertiesView(
                                            layer = layerData,
                                            onPropertyChanged = actions.onSelectionPropertyChanged
                                        )
                                    } else {
                                        // This case should ideally be caught by LaunchedEffect resyncing selection
                                        Text("Selected layer (ID: ${currentSel.layer.layerId}) not found after check.", style = MaterialTheme.typography.bodyMedium)
                                    }
                                } else {
                                    // This case should also ideally be caught by LaunchedEffect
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
                            is EditorSelection.TileInstanceSelected -> Text("Tile Instance Properties (WIP)") // Should also check if this selection type is valid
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
                            else if (!hasLayers && !hasTileSets) "Map is empty. Add a Layer or Tileset." // More specific message
                            else "Select an item to see its properties.", // Changed from "or load a map"
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}
