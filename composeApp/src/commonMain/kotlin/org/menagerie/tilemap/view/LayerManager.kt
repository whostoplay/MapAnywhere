package org.menagerie.tilemap.view

import androidx.compose.foundation.Canvas // Added import
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable // Keep for onItemClick
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures // For context menu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items // Make sure this is the correct items import
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.Add
// Import for visibility icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember // Import remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset // Added import
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.MapLayer
import org.menagerie.tilemap.model.Terrain // Assuming Terrain is in this model package

// Enum to define the type of item in the hierarchy
enum class HierarchyItemType {
    MAP, LAYER, TERRAIN
}

data class LayerManagementViewActions(
    val onAddNewLayer: () -> Unit,
    val onSelectItem: (itemId: String, itemType: HierarchyItemType) -> Unit, // Generic selection
    val onToggleLayerVisibility: (layerId: Int) -> Unit, // layerId is sufficient here from originalData
    val onReorderLayer: (draggedLayerId: Int, targetLayerId: Int) -> Unit,
    val onAddTerrainToLayer: (layerId: Int) -> Unit, // layerId from originalData
    // val onSelectTerrain: (layerId: Int, terrainId: Int) -> Unit, // Covered by onSelectItem
    val onDeleteLayer: (layerId: Int) -> Unit, // layerId from originalData
    val onDeleteTerrain: (layerId: Int, terrainId: Int) -> Unit, // ids from originalData

    val onMapContextMenuRequested: (itemId: String) -> Unit = {},
    val onLayerContextMenuRequested: (itemId: String, layerId: Int) -> Unit = { _, _ -> },
    val onTerrainContextMenuRequested: (itemId: String, layerId: Int, terrainId: Int) -> Unit = { _, _, _ -> }
)

@Composable
fun LayerManagementView(
    modifier: Modifier = Modifier,
    mapName: String = "Map",
    layers: List<MapLayer>,
    activeItemId: String?, // Now a String to match HierarchyListItem.id
    actions: LayerManagementViewActions,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onResize: (delta: Dp) -> Unit,
    currentWidth: Dp
) {
    val currentOnResize by rememberUpdatedState(onResize)

    // Flatten the hierarchy for the LazyColumn
    val flatHierarchyList = remember(mapName, layers, activeItemId) {
        val list = mutableListOf<HierarchyListItem>()
        val mapNodeId = "map_root"

        // 1. Map Item (indentLevel 0)
        list.add(
            HierarchyListItem(
                id = mapNodeId,
                parentId = null,
                itemType = HierarchyItemType.MAP,
                name = mapName,
                indentLevel = 0,
                originalData = mapName,
                isVisibilityToggleable = false,
                isVisibleActual = true,
                isSelected = activeItemId == mapNodeId,
                isExpanded = true,
                isLastChild = true,
                parentLineStates = emptyList()
            )
        )

        // 2. Layer Items (indentLevel 1) and their Terrain Items (indentLevel 2)
        layers.forEachIndexed { layerIndex, layer ->
            val layerNodeId = "layer_${layer.id}"
            val isLastLayer = layerIndex == layers.size - 1

            val layerItem = HierarchyListItem(
                id = layerNodeId,
                parentId = mapNodeId,
                itemType = HierarchyItemType.LAYER,
                name = layer.name,
                indentLevel = 1,
                originalData = layer,
                isVisibilityToggleable = true,
                isVisibleActual = layer.isVisible,
                isSelected = activeItemId == layerNodeId,
                isExpanded = true, // Placeholder
                isLastChild = isLastLayer,
                parentLineStates = emptyList()
            )
            list.add(layerItem)

            if (layerItem.isExpanded) {
                layer.terrains.forEachIndexed { terrainIndex, terrain ->
                    val terrainNodeId = "layer_${layer.id}_terrain_${terrain.id}"
                    val isLastTerrain = terrainIndex == layer.terrains.size - 1
                    val terrainParentLineStates = listOf(
                        if (isLastLayer) ParentLineState.NONE else ParentLineState.CONTINUOUS
                    )
                    list.add(
                        HierarchyListItem(
                            id = terrainNodeId,
                            parentId = layerNodeId,
                            itemType = HierarchyItemType.TERRAIN,
                            name = terrain.name,
                            indentLevel = 2,
                            originalData = terrain,
                            isVisibilityToggleable = false,
                            isVisibleActual = true,
                            isSelected = activeItemId == terrainNodeId,
                            isExpanded = false,
                            isLastChild = isLastTerrain,
                            parentLineStates = terrainParentLineStates
                        )
                    )
                }
            }
        }
        list
    }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleExpanded) {
                    Icon(
                        imageVector = if (isExpanded) Icons.AutoMirrored.Filled.ArrowLeft else Icons.AutoMirrored.Filled.ArrowRight,
                        contentDescription = if (isExpanded) "Collapse Panel" else "Expand Panel",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (isExpanded) {
                    if(currentWidth >= LAYER_MANAGEMENT_VIEW_MIN_WIDTH * 3) { // LAYER_MANAGEMENT_VIEW_MIN_WIDTH is from EditorScreen.kt
                        Text(
                            "Hierarchy",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.weight(1f))
                    }
                    IconButton(onClick = actions.onAddNewLayer) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = "Add New Layer",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))

            if (isExpanded) {
                if (flatHierarchyList.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(flatHierarchyList, key = { it.id }) { item ->
                            LayerItem(
                                hierarchyListItem = item,
                                onItemClick = {
                                    actions.onSelectItem(item.id, item.itemType)
                                },
                                onVisibilityToggle = {
                                    if (item.itemType == HierarchyItemType.LAYER && item.originalData is MapLayer) {
                                        actions.onToggleLayerVisibility((item.originalData as MapLayer).id)
                                    }
                                },
                                onContextMenuRequested = {
                                    when (item.itemType) {
                                        HierarchyItemType.MAP -> actions.onMapContextMenuRequested(item.id)
                                        HierarchyItemType.LAYER -> if (item.originalData is MapLayer) {
                                            actions.onLayerContextMenuRequested(item.id, (item.originalData as MapLayer).id)
                                        }
                                        HierarchyItemType.TERRAIN -> if (item.originalData is Terrain && item.parentId != null) {
                                            val layerIdString = item.parentId.substringAfter("layer_").substringBefore("_terrain")
                                            val layerIdFromParent = layerIdString.toIntOrNull()

                                            if (layerIdFromParent != null) {
                                                 actions.onTerrainContextMenuRequested(item.id, layerIdFromParent, (item.originalData as Terrain).id)
                                            } else {
                                                println("Error: Could not determine layerId for terrain ${item.name} from parentId ${item.parentId}")
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                    if (flatHierarchyList.size == 1 && layers.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No layers yet. Click '+' above or use context menu on 'Map'.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Map not loaded.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(8.dp)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val delta = dragAmount.x.toDp()
                        currentOnResize(delta)
                    }
                }
        ) {  }
    }
}

@Composable
private fun LayerItem(
    hierarchyListItem: HierarchyListItem,
    onItemClick: () -> Unit,
    onVisibilityToggle: () -> Unit,
    onContextMenuRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    val indentationSize = 16.dp // Reduced for a more compact look with lines
    val lineThickness = 1.dp   // Can be 1.dp or 2.dp
    val lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) // Slightly more visible

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min) // Ensure row is tall enough for canvas
            .background(
                if (hierarchyListItem.isSelected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onItemClick() },
                    onDoubleTap = { onContextMenuRequested() }, // Or single tap for context menu if preferred
                    onLongPress = { onContextMenuRequested() }
                )
            }
            .padding(vertical = 4.dp), // Reduced vertical padding
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Line drawing part
        if (hierarchyListItem.indentLevel > 0) {
            Canvas(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(indentationSize * hierarchyListItem.indentLevel)
            ) {
                val itemHeight = size.height
                val halfLineThickness = lineThickness.toPx() / 2f

                // Draw vertical lines for each ancestor level based on parentLineStates
                hierarchyListItem.parentLineStates.forEachIndexed { index, lineState ->
                    if (lineState == ParentLineState.CONTINUOUS) {
                        val xOffset = (index * indentationSize.toPx()) + (indentationSize.toPx() / 2f) - halfLineThickness
                        drawLine(
                            color = lineColor,
                            start = Offset(xOffset, 0f),
                            end = Offset(xOffset, itemHeight),
                            strokeWidth = lineThickness.toPx()
                        )
                    }
                }

                // Draw the connector for the current item (L-shape or T-shape)
                val currentLevelXBase = ((hierarchyListItem.indentLevel - 1) * indentationSize.toPx()) + (indentationSize.toPx() / 2f)
                val horizontalLineEndX = currentLevelXBase + (indentationSize.toPx() / 2f)
                val lineY = itemHeight / 2f

                // Horizontal part of the L or T
                drawLine(
                    color = lineColor,
                    start = Offset(currentLevelXBase - halfLineThickness, lineY),
                    end = Offset(horizontalLineEndX, lineY),
                    strokeWidth = lineThickness.toPx()
                )

                // Vertical part of the L or T
                if (hierarchyListItem.isLastChild) {
                    // L-shape: vertical line goes from top to center
                    drawLine(
                        color = lineColor,
                        start = Offset(currentLevelXBase - halfLineThickness, 0f),
                        end = Offset(currentLevelXBase - halfLineThickness, lineY + (lineThickness.toPx()/2) ), // Ensure connects to horizontal
                        strokeWidth = lineThickness.toPx()
                    )
                } else {
                    // T-shape: vertical line goes all the way through
                    drawLine(
                        color = lineColor,
                        start = Offset(currentLevelXBase - halfLineThickness, 0f),
                        end = Offset(currentLevelXBase - halfLineThickness, itemHeight),
                        strokeWidth = lineThickness.toPx()
                    )
                }
            }
        } else {
            // Root item (Map) - provide a small consistent leading space if no lines
            Spacer(Modifier.width(8.dp))
        }

        // Content part (Icon and Text)
        if (hierarchyListItem.isVisibilityToggleable) {
            IconButton(
                onClick = onVisibilityToggle,
                modifier = Modifier.size(24.dp) // Consistent size
            ) {
                Icon(
                    imageVector = if (hierarchyListItem.isVisibleActual) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = if (hierarchyListItem.isVisibleActual) "Hide ${hierarchyListItem.name}" else "Show ${hierarchyListItem.name}",
                    tint = if (hierarchyListItem.isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.width(4.dp))
        } else {
            // If not toggleable, add spacer to align text, only if it's not a root item that already has its spacer
             if (hierarchyListItem.indentLevel > 0 || !hierarchyListItem.isVisibilityToggleable) {
                 //This spacer is for items that are not root AND not toggleable, or are root but not toggleable (like MAP)
                 //For MAP (indent 0, not toggleable), we don't want double spacing. The root Spacer(8.dp) is enough.
                 //If an item has indent > 0 and no icon, it needs this to align.
                 if(hierarchyListItem.indentLevel > 0){
                    Spacer(Modifier.width(24.dp + 4.dp)) // Equivalent to icon + spacer
                 }
            }
        }

        Text(
            text = hierarchyListItem.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (hierarchyListItem.isSelected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 8.dp) // Ensure text doesn't touch edge
        )
    }
}


// Add this enum definition, typically before HierarchyListItem
enum class ParentLineState {
    CONTINUOUS, // Draw a vertical line segment
    NONE        // Do not draw a vertical line segment (ancestor was a last child)
}

/**
 * Represents a single item in the flattened hierarchy list for display.
 *
 * @param id Unique identifier for this item (e.g., "map_root", "layer_123", "layer_123_terrain_456").
 * @param parentId The ID of the parent item, null if this is a root item (like the map).
 * @param itemType The type of this hierarchy item (MAP, LAYER, TERRAIN).
 * @param name The display name for this item.
 * @param indentLevel The depth of this item in the hierarchy, used for visual indentation.
 * @param originalData The underlying data object (e.g., MapLayer, Terrain, or a placeholder for the map).
 * @param isVisibleActual The actual visibility state, primarily for MapLayer.
 * @param isVisibilityToggleable True if this item (typically a Layer) has a visibility toggle.
 * @param isSelected True if this item is currently selected in the UI.
 * @param isExpanded True if this item has children and they are currently shown (for future collapsible sections).
 * @param isLastChild True if this item is the last among its direct siblings.
 * @param parentLineStates A list representing the state of vertical lines for each ancestor level.
 */
data class HierarchyListItem(
    val id: String,
    val parentId: String?,
    val itemType: HierarchyItemType,
    val name: String,
    val indentLevel: Int,
    val originalData: Any, // Could be MapLayer, Terrain, or a simple object for the Map node
    val isVisibleActual: Boolean = true, // For layers, this comes from MapLayer.isVisible
    val isVisibilityToggleable: Boolean = false, // True for Layers
    val isSelected: Boolean = false,
    var isExpanded: Boolean = true, // For future collapsibility, made var. Could be val if driven by ViewModel.
    val isLastChild: Boolean = false, // New property
    val parentLineStates: List<ParentLineState> = emptyList() // New property
)
