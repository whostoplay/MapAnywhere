package org.menagerie.tilemap.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.menagerie.tilemap.model.MapLayer
import org.menagerie.tilemap.model.Platform
import org.menagerie.tilemap.model.Terrain // Keep this import
import org.menagerie.tilemap.model.getCurrentPlatform
import kotlin.math.roundToInt


/**
 * Defines the type of item in the hierarchy.
 * This is used to determine how an item is displayed and what actions are available for it.
 */
enum class HierarchyItemType {
    MAP, LAYER, TERRAIN, TILESET
}

/**
 * Data class that holds all the actions that can be performed on the layer management view.
 * This is passed to the [HierarchyView] to handle user interactions.
 *
 * @param onAddNewLayer Callback to add a new layer to the map.
 * @param onSelectItem Callback to select an item in the hierarchy.
 * @param onToggleLayerVisibility Callback to toggle the visibility of a layer.
 * @param onReorderLayer Callback to reorder a layer.
 * @param onAddTerrainToLayer Callback to add a terrain to a layer.
 * @param onDeleteLayer Callback to delete a layer.
 * @param onDeleteTerrain Callback to delete a terrain from a layer.
 * @param onToggleItemExpansion Callback to toggle the expansion of an item in the hierarchy.
 * @param onOptimizeMap Callback to optimize the entire map.
 * @param onOptimizeLayer Callback to optimize a specific layer.
 */
data class LayerManagementViewActions(
    val onAddNewLayer: () -> Unit,
    val onSelectItem: (itemId: String, itemType: HierarchyItemType) -> Unit,
    val onToggleLayerVisibility: (layerId: Int) -> Unit,
    val onReorderLayer: (draggedLayerId: Int, targetLayerId: Int) -> Unit,
    val onAddTerrainToLayer: (layerId: Int) -> Unit, // Consider passing baseTileSetId if needed directly
    val onDeleteLayer: (layerId: Int) -> Unit,
    val onDeleteTerrain: (layerId: Int, terrainId: Int) -> Unit,
    val onToggleItemExpansion: (itemId: String) -> Unit,
    val onOptimizeMap: () -> Unit,
    val onOptimizeLayer: (layerId: Int) -> Unit,
)

/**
 * A composable that displays a hierarchy of map layers, terrains, and other items.
 * It allows for reordering, visibility toggling, and other actions on the items.
 *
 * @param modifier The modifier to be applied to the view.
 * @param mapName The name of the map.
 * @param layers The list of layers in the map.
 * @param allTerrains A map of all terrains in the map, with their ID as the key.
 * @param activeItemId The ID of the currently active/selected item.
 * @param expandedItemIds A set of IDs of items that are currently expanded.
 * @param actions The actions that can be performed on the view.
 * @param isExpanded Whether the view is currently expanded.
 * @param onToggleExpanded Callback to toggle the expansion of the view.
 * @param onResize Callback to handle resizing of the view.
 * @param currentWidth The current width of the view.
 */
@Composable
fun HierarchyView(
    modifier: Modifier = Modifier,
    mapName: String = "Map",
    layers: List<MapLayer>,
    allTerrains: Map<Int, Terrain>, // Added: Pass all terrains from the map
    activeItemId: String?,
    expandedItemIds: Set<String>,
    actions: LayerManagementViewActions,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onResize: (delta: Dp) -> Unit,
    currentWidth: Dp
) {
    val currentOnResize by rememberUpdatedState(onResize)
    var contextMenuState by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    var columnWindowOffset by remember { mutableStateOf(Offset.Zero) }
    val mapNodeId = "map_root"
    val density = LocalDensity.current

    var draggedItem by remember { mutableStateOf<HierarchyListItem?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var initialDraggedItemRenderTopY by remember { mutableStateOf(0f) }
    var grabPointInDraggedItem by remember { mutableStateOf(Offset.Zero) }
    var dropTargetInfo by remember { mutableStateOf<Pair<HierarchyListItem, Boolean>?>(null) }

    val itemHeights = remember { mutableMapOf<String, Float>() }
    val itemBoundsInLazyColumn = remember { mutableMapOf<String, Rect>() }
    var headerRowHeightPx by remember { mutableStateOf(0f) }

    val flatHierarchyList = remember(mapName, layers, allTerrains, activeItemId, expandedItemIds) {
         println("Rebuilding flatHierarchyList. expandedItemIds: $expandedItemIds, layers count: ${layers.size}, allTerrains count: ${allTerrains.size}") // Debug line 1
        val list = mutableListOf<HierarchyListItem>()
        val mapListItem = HierarchyListItem(
            id = mapNodeId,
            parentId = null,
            itemType = HierarchyItemType.MAP,
            name = mapName,
            indentLevel = 0,
            originalData = mapName,
            isVisibilityToggleable = false,
            isVisibleActual = true,
            isSelected = activeItemId == mapNodeId,
            isExpanded = expandedItemIds.contains(mapNodeId),
            isLastChild = true,
            parentLineStates = emptyList()
        )
        list.add(mapListItem)

        if (mapListItem.isExpanded) {
            layers.forEachIndexed { layerIndex, layer ->
                val layerNodeId = "layer_${layer.id}"
                val isLayerActuallyExpanded = expandedItemIds.contains(layerNodeId) // Explicit check against the prop
                 println("Processing Layer: ${layer.name} (ID: $layerNodeId), ViewModel says expanded: $isLayerActuallyExpanded, terrainIds: ${layer.terrainIds}") // Debug line 2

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
                    isExpanded = isLayerActuallyExpanded, // Use the explicit check
                    isLastChild = (layerIndex == layers.size - 1) && (layer.terrainIds.isEmpty() || !isLayerActuallyExpanded),
                    parentLineStates = emptyList()
                )
                list.add(layerItem)

                if (layerItem.isExpanded) {
                    val terrainsInLayer = layer.terrainIds.mapNotNull { terrainId ->
                        allTerrains[terrainId].also {
                             if (it == null) println("Terrain ID $terrainId NOT found in allTerrains for layer ${layer.name}") // Debug line 3
                        }
                    }
                     if (terrainsInLayer.isNotEmpty()) println("Layer ${layer.name} has resolved terrains: ${terrainsInLayer.map { it.name }}") // Debug line 4


                    terrainsInLayer.forEachIndexed { terrainIndex, terrain ->
                        val terrainNodeId = "layer_${layer.id}_terrain_${terrain.id}"
                        val isLastTerrain = terrainIndex == terrainsInLayer.size - 1
                        val terrainParentLineStates = listOf(
                            if (layerIndex == layers.size - 1) ParentLineState.NONE else ParentLineState.CONTINUOUS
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
                    if (terrainsInLayer.isNotEmpty()) {
                        list.find { it.id == layerNodeId }?.isLastChild = (layerIndex == layers.size - 1) && !layerItem.isExpanded // This should be false if expanded
                    }
                }
            }
        }
        if (layers.isEmpty() || !mapListItem.isExpanded) {
            list.find { it.id == mapNodeId }?.isLastChild = true
        } else {
            list.find { it.id == mapNodeId }?.isLastChild = false
        }
        list
    }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Box {
            Column(
                modifier = Modifier
                    .width(currentWidth - 8.dp)
                    .fillMaxHeight()
                    .padding(8.dp)
                    .onGloballyPositioned { coordinates ->
                        columnWindowOffset = coordinates.positionInWindow()
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { headerRowHeightPx = it.size.height.toFloat() },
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
                        if (currentWidth >= LAYER_MANAGEMENT_VIEW_MIN_WIDTH * 2) {
                            Text(
                                "Hierarchy",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.weight(1f))
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))

                if (isExpanded) {
                    LazyColumn(
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(flatHierarchyList, key = { _, item -> item.id }) { index, item ->
                            val isBeingDragged = draggedItem?.id == item.id

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { layoutCoordinates ->
                                        itemHeights[item.id] = layoutCoordinates.size.height.toFloat()
                                        itemBoundsInLazyColumn[item.id] = layoutCoordinates.boundsInParent()
                                    }
                            ) {
                                if (dropTargetInfo?.first?.id == item.id && draggedItem?.id != item.id) {
                                    val isDropBefore = dropTargetInfo!!.second
                                    val primaryColor = MaterialTheme.colorScheme.primary
                                    Canvas(modifier = Modifier.matchParentSize()) {
                                        val strokeWidthPx = with(density) { 2.dp.toPx() }
                                        drawLine(
                                            color = primaryColor,
                                            start = Offset(0f, if (isDropBefore) 0f else size.height),
                                            end = Offset(size.width, if (isDropBefore) 0f else size.height),
                                            strokeWidth = strokeWidthPx
                                        )
                                    }
                                }

                                LayerItem(
                                    hierarchyListItem = item,
                                    draggedItem = draggedItem,
                                    modifier = Modifier
                                        .alpha(if (isBeingDragged) 0.5f else 1f),
                                    onItemClick = {
                                        if (draggedItem == null) {
                                            actions.onSelectItem(item.id, item.itemType)
                                        }
                                    },
                                    onToggleItemExpansion = actions.onToggleItemExpansion,
                                    onVisibilityToggle = {
                                        if (item.itemType == HierarchyItemType.LAYER && item.originalData is MapLayer) {
                                            actions.onToggleLayerVisibility((item.originalData as MapLayer).id)
                                        }
                                    },
                                    onContextMenuRequested = { globalClickOffset ->
                                        contextMenuState = Pair(item.id, globalClickOffset)
                                    },
                                    onDragStart = { startedItem, grabOffset ->
                                        if (startedItem.itemType == HierarchyItemType.LAYER) { // Only layers are draggable for now
                                            val currentItemBounds = itemBoundsInLazyColumn[startedItem.id]
                                            if (currentItemBounds == null) {
                                                // Should not happen if item is rendered
                                                return@LayerItem
                                            }
                                            val currentActualTopY = currentItemBounds.top

                                            draggedItem = startedItem
                                            dragDelta = Offset.Zero
                                            grabPointInDraggedItem = grabOffset
                                            initialDraggedItemRenderTopY = currentActualTopY
                                            dropTargetInfo = null
                                        }
                                    },
                                    onDrag = { change, gestureDragAmount ->
                                        if (draggedItem != null) {
                                            dragDelta += gestureDragAmount
                                            var newDropTargetInfo: Pair<HierarchyListItem, Boolean>? = null
                                            draggedItem?.let { currentDraggedItem ->
                                                val draggedItemHeight = itemHeights[currentDraggedItem.id]
                                                if (draggedItemHeight == null) {
                                                    return@let
                                                }

                                                val ghostDisplayTopY = initialDraggedItemRenderTopY + dragDelta.y - grabPointInDraggedItem.y
                                                val ghostDisplayBottomY = ghostDisplayTopY + draggedItemHeight
                                                val ghostCenterOffsetYWithinDraggedItem = draggedItemHeight / 2f
                                                val currentGhostCenterY = ghostDisplayTopY + ghostCenterOffsetYWithinDraggedItem

                                                // Find drop target
                                                for (targetCandidateItem in flatHierarchyList) {
                                                    // Can only drop onto other layers
                                                    if (targetCandidateItem.id == currentDraggedItem.id || targetCandidateItem.itemType != HierarchyItemType.LAYER) {
                                                        continue
                                                    }
                                                    val targetBounds = itemBoundsInLazyColumn[targetCandidateItem.id]
                                                    if (targetBounds == null) {
                                                        continue
                                                    }
                                                    val targetTop = targetBounds.top
                                                    val targetBottom = targetBounds.bottom
                                                    val itemsOverlap = ghostDisplayTopY < targetBottom && ghostDisplayBottomY > targetTop

                                                    if (itemsOverlap) {
                                                        val targetCenterY = (targetTop + targetBottom) / 2f
                                                        val isDropBefore = currentGhostCenterY < targetCenterY
                                                        newDropTargetInfo = Pair(targetCandidateItem, isDropBefore)
                                                        break // Found a potential drop target
                                                    }
                                                }
                                            }
                                            // Update dropTargetInfo only if it has actually changed to avoid recomposition
                                            if (dropTargetInfo?.first?.id != newDropTargetInfo?.first?.id || dropTargetInfo?.second != newDropTargetInfo?.second) {
                                                dropTargetInfo = newDropTargetInfo
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        // Capture current state as it might change during processing
                                        var localDropTargetInfo: Pair<HierarchyListItem, Boolean>? = null
                                        val capturedDraggedItem = draggedItem // Store a copy for stable access

                                        if (capturedDraggedItem != null) {
                                            val draggedItemHeight = itemHeights[capturedDraggedItem.id]
                                            if (draggedItemHeight == null) {
                                                // Error case or item disappeared
                                            } else {
                                                val ghostDisplayTopY = initialDraggedItemRenderTopY + dragDelta.y - grabPointInDraggedItem.y
                                                val ghostDisplayBottomY = ghostDisplayTopY + draggedItemHeight
                                                val ghostCenterOffsetYWithinDraggedItem = draggedItemHeight / 2f
                                                val finalGhostCenterY = ghostDisplayTopY + ghostCenterOffsetYWithinDraggedItem

                                                for (targetCandidateItem in flatHierarchyList) {
                                                    if (targetCandidateItem.id == capturedDraggedItem.id || targetCandidateItem.itemType != HierarchyItemType.LAYER) {
                                                        continue
                                                    }
                                                    val targetBounds = itemBoundsInLazyColumn[targetCandidateItem.id]
                                                    if (targetBounds == null) {
                                                        continue
                                                    }
                                                    val targetTop = targetBounds.top
                                                    val targetBottom = targetBounds.bottom
                                                    val itemsOverlap = ghostDisplayTopY < targetBottom && ghostDisplayBottomY > targetTop

                                                    if (itemsOverlap) {
                                                        val targetCenterY = (targetTop + targetBottom) / 2f
                                                        val isDropBefore = finalGhostCenterY < targetCenterY
                                                        localDropTargetInfo = Pair(targetCandidateItem, isDropBefore)
                                                        break
                                                    }
                                                }
                                            }
                                        }
                                        dropTargetInfo = localDropTargetInfo // Set the final drop target

                                        // Perform reorder action
                                        if (capturedDraggedItem != null) {
                                            val capturedDropTargetInfo = dropTargetInfo // Use the final calculated drop target

                                            if (capturedDropTargetInfo != null) {
                                                val (targetHierarchyItem, isDropBeforeTarget) = capturedDropTargetInfo
                                                // Ensure we are dragging a layer onto another layer and it's not the same layer
                                                if (capturedDraggedItem.id != targetHierarchyItem.id &&
                                                    capturedDraggedItem.itemType == HierarchyItemType.LAYER &&
                                                    targetHierarchyItem.itemType == HierarchyItemType.LAYER
                                                ) {
                                                    val draggedLayerOriginalId = (capturedDraggedItem.originalData as? MapLayer)?.id
                                                    val targetLayerOriginalId = (targetHierarchyItem.originalData as? MapLayer)?.id

                                                    if (draggedLayerOriginalId == null || targetLayerOriginalId == null) {
                                                        // Error: could not resolve original layer IDs
                                                    } else {
                                                        var finalTargetIdForAction: Int? = null

                                                        // Determine the ID of the layer *before* which the dragged layer should be placed
                                                        // or -1 to place at the end.
                                                        if (isDropBeforeTarget) {
                                                            finalTargetIdForAction = targetLayerOriginalId
                                                            // No-op check: if dragging before target and item is already there
                                                            val targetIndex = layers.indexOfFirst { it.id == targetLayerOriginalId }
                                                            if (targetIndex > 0 && layers[targetIndex - 1].id == draggedLayerOriginalId) {
                                                                finalTargetIdForAction = null // No actual move
                                                            }
                                                        } else { // Dropping *after* target visually, means before the *next* item or at end
                                                            val targetItemIndexInLayers = layers.indexOfFirst { it.id == targetLayerOriginalId }
                                                            if (targetItemIndexInLayers == -1) {
                                                                // Error
                                                            } else if (targetItemIndexInLayers == layers.size - 1) { // Target is the last layer
                                                                finalTargetIdForAction = -1 // Signal to drop at the end
                                                                // No-op check: if dragging to end and already last (and not itself)
                                                                if (layers.last().id == draggedLayerOriginalId) {
                                                                    finalTargetIdForAction = null
                                                                }
                                                            } else { // Target is not the last layer
                                                                finalTargetIdForAction = layers[targetItemIndexInLayers + 1].id
                                                                // No-op check: if dragging after target, and it's already after target
                                                                if (layers[targetItemIndexInLayers + 1].id == draggedLayerOriginalId) {
                                                                    finalTargetIdForAction = null
                                                                }
                                                            }
                                                        }

                                                        // Prevent reordering onto itself in a way that doesn't change order
                                                        if (draggedLayerOriginalId == finalTargetIdForAction) {
                                                            finalTargetIdForAction = null
                                                        }

                                                        if (finalTargetIdForAction != null) {
                                                            actions.onReorderLayer(draggedLayerOriginalId, finalTargetIdForAction)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Reset drag state
                                        draggedItem = null
                                        dragDelta = Offset.Zero
                                        dropTargetInfo = null // Clear visual cue
                                    }
                                )
                            }
                        }
                    }
                    if (flatHierarchyList.size == 1 && layers.isEmpty() && expandedItemIds.contains(mapNodeId)) { // Only map item exists
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No layers yet. Right-click on '${mapName}' to add a layer.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (flatHierarchyList.isEmpty()) { // Should not happen if map is loaded
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Map not loaded or no items.",
                                style = MaterialTheme.typography.bodyMedium,

                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Context Menu Logic
                    val currentContextMenuItemId = contextMenuState?.first
                    val selectedItemForMenu = currentContextMenuItemId?.let { itemId ->
                        flatHierarchyList.find { it.id == itemId }
                    }

                    if (selectedItemForMenu != null && contextMenuState != null) {
                        val (_, globalClickOffset) = contextMenuState!!
                        // Convert global click offset to local offset relative to the Column
                        val relativeClickOffsetX = globalClickOffset.x - columnWindowOffset.x
                        val relativeClickOffsetY = globalClickOffset.y - columnWindowOffset.y

                        val offsetXInDp = with(density) { relativeClickOffsetX.toDp() }
                        val offsetYInDp = with(density) { relativeClickOffsetY.toDp() }

                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = { contextMenuState = null },
                            offset = DpOffset(offsetXInDp, offsetYInDp) // Use calculated offset
                        ) {
                            when (selectedItemForMenu.itemType) {
                                HierarchyItemType.MAP -> {
                                    DropdownMenuItem(
                                        text = { Text("Add New Layer") },
                                        onClick = {
                                            actions.onAddNewLayer()
                                            contextMenuState = null // Dismiss menu
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Optimize Map") },
                                        onClick = {
                                            actions.onOptimizeMap()
                                            contextMenuState = null // Dismiss menu
                                        }
                                    )
                                }
                                HierarchyItemType.LAYER -> {
                                    val layer = selectedItemForMenu.originalData as? MapLayer
                                    if (layer != null) {
                                        DropdownMenuItem(
                                            text = { Text("Add Terrain to Layer") },
                                            onClick = {
                                                // This action might need more parameters, like base TileSet ID
                                                actions.onAddTerrainToLayer(layer.id)
                                                contextMenuState = null
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Optimize Layer") },
                                            onClick = {
                                                actions.onOptimizeLayer(layer.id)
                                                contextMenuState = null
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete Layer") },
                                            onClick = {
                                                actions.onDeleteLayer(layer.id)
                                                contextMenuState = null
                                            }
                                        )
                                    }
                                }
                                HierarchyItemType.TERRAIN -> {
                                    val terrain = selectedItemForMenu.originalData as? Terrain
                                    // Parent ID for a terrain item is "layer_{layerId}"
                                    val parentId = selectedItemForMenu.parentId
                                    if (terrain != null && parentId != null) {
                                        val layerIdString = parentId.substringAfter("layer_").substringBefore("_terrain") // Ensure this parsing is robust
                                        val layerIdFromParent = layerIdString.toIntOrNull()
                                        if (layerIdFromParent != null) {
                                            DropdownMenuItem(
                                                text = { Text("Delete Terrain") },
                                                onClick = {
                                                    actions.onDeleteTerrain(layerIdFromParent, terrain.id)
                                                    contextMenuState = null
                                                }
                                            )
                                        }
                                    }
                                }
                                HierarchyItemType.TILESET -> {
                                    // Context menu actions for TileSets can be added here
                                    // e.g., "Edit TileSet", "Remove TileSet"
                                }
                            }
                        }
                    }
                } else { // If not expanded (panel is collapsed)
                    Spacer(Modifier.weight(1f)) // Take up remaining space
                }
            }

            // Dragged Item Overlay (Ghost Item)
            draggedItem?.let { item ->
                // Calculate offset for the ghost item
                // This needs to be relative to the LazyColumn's parent Box
                val contentColumnTopPaddingPx = with(density) { 8.dp.toPx() } // Padding of the Column
                val spacerBelowHeaderPx = with(density) { 8.dp.toPx() } // Spacer below header
                // headerRowHeightPx is already in Px

                val fixedOffsetY = contentColumnTopPaddingPx + headerRowHeightPx + spacerBelowHeaderPx

                Box(
                    modifier = Modifier
                        .offset { // Offset from the parent Box of the Column
                            IntOffset(
                                x = 0, // X offset can be fixed or based on initial grab
                                y = (fixedOffsetY + initialDraggedItemRenderTopY + dragDelta.y - grabPointInDraggedItem.y).roundToInt()
                            )
                        }
                        .zIndex(1f) // Ensure it's drawn on top
                        .graphicsLayer( // Optional: for effects like alpha, shadow
                            alpha = 0.75f, // Make it semi-transparent
                            shadowElevation = with(density) { 4.dp.toPx() }
                        )
                        .width(currentWidth - 8.dp) // Match the width of items
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh) // Distinct background
                ) {
                    LayerItem( // Recompose the item being dragged
                        hierarchyListItem = item.copy(isSelected = true), // Visually mark as selected/active
                        draggedItem = item, // Pass itself to avoid re-triggering drag on the ghost
                        onItemClick = {}, // No action on click for ghost
                        onToggleItemExpansion = { },
                        onVisibilityToggle = {},
                        onContextMenuRequested = { },
                        onDragStart = { _, _ -> }, // No further drag ops on ghost
                        onDrag = { _, _ -> },
                        onDragEnd = {}
                    )
                }
            }
        }

        // Resizer Handle
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(8.dp)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) // Make it a bit subtle
                .pointerInput(Unit) { // Use Unit as key if no specific state needed for this input
                    detectDragGestures { change, gestureDragAmount ->
                        change.consume() // Consume the drag event
                        val delta = gestureDragAmount.x.toDp() // Convert pixel drag to Dp
                        currentOnResize(delta)
                    }
                }
        ) { /* Empty content, just for hit testing and background */ }
    }
}





@Composable
private fun LayerItem(
    hierarchyListItem: HierarchyListItem,
    draggedItem: HierarchyListItem?, // To know if this specific item is the one being globally dragged
    onItemClick: () -> Unit,
    onToggleItemExpansion: (itemId: String) -> Unit,
    onVisibilityToggle: () -> Unit,
    onContextMenuRequested: (offset: Offset) -> Unit, // Global offset for menu positioning
    modifier: Modifier = Modifier,
    onDragStart: (item: HierarchyListItem, grabOffset: Offset) -> Unit = { _, _ -> }, // Offset within the item where drag started
    onDrag: (change: androidx.compose.ui.input.pointer.PointerInputChange, dragAmount: Offset) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {}
) {
    val density = LocalDensity.current
    val indentationSize = 16.dp // Standard indentation per level
    val lineThickness = 1.dp
    val lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    var itemWindowOffset by remember { mutableStateOf(Offset.Zero) } // Store window offset for context menu

    // Remember updated lambdas to avoid issues with stale closures in pointerInput
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    // Drag gesture modifier - only applicable if the item type is draggable (e.g., LAYER)
    val dragModifierApplicable = hierarchyListItem.itemType == HierarchyItemType.LAYER
    val dragModifierContent = if (dragModifierApplicable) {
        Modifier.pointerInput(hierarchyListItem.id) { // Keyed by ID to re-apply if item changes
            detectDragGestures(
                onDragStart = { localOffset -> // localOffset is where the drag started *within this item*
                    currentOnDragStart(hierarchyListItem, localOffset)
                },
                onDragEnd = {
                    currentOnDragEnd()
                },
                onDragCancel = { // Also treat cancel as drag end for cleanup
                    currentOnDragEnd()
                },
                onDrag = { change, gestureDragAmount ->
                    change.consume() // Consume the change to prevent parent gestures
                    currentOnDrag(change, gestureDragAmount)
                }
            )
        }
    } else {
        Modifier // No drag gesture if not applicable
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min) // Ensure Row height wraps content, important for Canvas lines
            .background(
                if (hierarchyListItem.isSelected && draggedItem?.id != hierarchyListItem.id) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent // Highlight if selected and not being dragged (ghost is separate)
            )
            .then(dragModifierContent) // Apply drag gestures
            .onGloballyPositioned { coordinates -> // Get global position for context menu
                itemWindowOffset = coordinates.positionInWindow()
            }
            .pointerInput(hierarchyListItem.id, onItemClick, onContextMenuRequested, itemWindowOffset, draggedItem?.id) { // Key for taps
                detectTapGestures(
                    onTap = {
                        // Only process tap if not currently dragging this item (to avoid conflict with drag start)
                        if (draggedItem?.id != hierarchyListItem.id || !dragModifierApplicable) {
                            onItemClick()
                        }
                    },
                    onLongPress = { localPressOffset -> // For touch devices
                        val globalPressOffset = itemWindowOffset + localPressOffset
                        // Long press for context menu, especially on non-desktop or if item type isn't draggable (like Map)
                        if (getCurrentPlatform() != Platform.Desktop || hierarchyListItem.itemType != HierarchyItemType.LAYER) {
                            onContextMenuRequested(globalPressOffset)
                        }
                    },
                )
            }
            // Secondary click (Right-click) for Desktop
            .pointerInput(hierarchyListItem.id, onContextMenuRequested, itemWindowOffset) { // Separate key for right-click
                if (getCurrentPlatform() == Platform.Desktop || getCurrentPlatform() == Platform.Web) { // Only for desktop
                    awaitPointerEventScope {
                        while (true) { // Listen for events indefinitely
                            val event = awaitPointerEvent(pass = PointerEventPass.Main)
                            val downChange = event.changes.firstOrNull { it.pressed && !it.previousPressed }

                            if (downChange != null &&
                                event.type == PointerEventType.Press &&
                                event.buttons.isSecondaryPressed // Check for right-click
                            ) {
                                val localPressOffset = downChange.position // Position within the item
                                val globalPressOffset = itemWindowOffset + localPressOffset
                                onContextMenuRequested(globalPressOffset)
                                downChange.consume() // Consume the event

                                // Keep consuming subsequent events for this pointer until it's released
                                var pointerStillDown = true
                                while (pointerStillDown) {
                                    val subsequentEvent = awaitPointerEvent(PointerEventPass.Main)
                                    val changeForThisPointer = subsequentEvent.changes.find { it.id == downChange.id }
                                    if (changeForThisPointer != null) {
                                        changeForThisPointer.consume() // Consume move/up events
                                        if (!changeForThisPointer.pressed) { // Pointer released
                                            pointerStillDown = false
                                        }
                                    } else { // Pointer ID not found, likely an issue or different event type
                                        pointerStillDown = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
            .padding(vertical = 4.dp), // Padding for the item content
        verticalAlignment = Alignment.CenterVertically
    ) {
        // --- Calculations for Indentation and Padding ---
        val canExpand = hierarchyListItem.itemType == HierarchyItemType.MAP ||
                (hierarchyListItem.itemType == HierarchyItemType.LAYER && (hierarchyListItem.originalData as? MapLayer)?.terrainIds?.isNotEmpty() == true)

        val totalIndentWidth = (28.dp) + (indentationSize * hierarchyListItem.indentLevel)


        // --- End Calculations ---

        // region Prefix items (Drag Handle, Indentation, Expansion)
        Box(
            modifier = Modifier.width(totalIndentWidth).fillMaxHeight()
        ) {
            // Draw indentation lines
            Canvas(modifier = Modifier.matchParentSize()) {
                val itemHeightPx = size.height
                val lineThicknessPx = lineThickness.toPx()
                val halfLineThicknessPx = lineThicknessPx / 2f
                val indentSizePx = indentationSize.toPx()

                // This is the starting X coordinate for drawing.
                // For Layers and Maps, it's after the drag handle space. For Terrains, it starts from 0.
                val drawingStartX = when (hierarchyListItem.itemType) {
                    HierarchyItemType.MAP, HierarchyItemType.LAYER -> (28.dp).toPx()
                    HierarchyItemType.TERRAIN -> (28.dp).toPx() // This was 0f
                    else -> 0f
                }



                // Draw parent connection lines (vertical stems)
                hierarchyListItem.parentLineStates.forEachIndexed { index, lineState ->
                    if (lineState == ParentLineState.CONTINUOUS) {
                        val xOffset = drawingStartX + (index * indentSizePx) + (indentSizePx / 2f)
                        drawLine(
                            color = lineColor,
                            start = Offset(xOffset - halfLineThicknessPx, 0f),
                            end = Offset(xOffset - halfLineThicknessPx, itemHeightPx),
                            strokeWidth = lineThicknessPx
                        )
                    }
                }

                // Draw the "L" shape connector for the current item
                if (hierarchyListItem.indentLevel > 0) {
                    val currentLevelXBase = drawingStartX + ((hierarchyListItem.indentLevel - 1) * indentSizePx) + (indentSizePx / 2f)
                    val horizontalLineEndX = size.width // Draw across the entire box
                    val lineY = itemHeightPx / 2f

                    // Horizontal part of the "L"
                    drawLine(
                        color = lineColor,
                        start = Offset(currentLevelXBase - halfLineThicknessPx, lineY),
                        end = Offset(horizontalLineEndX, lineY),
                        strokeWidth = lineThicknessPx
                    )

                    // Vertical part of the "L"
                    val verticalLineX = currentLevelXBase - halfLineThicknessPx
                    if (hierarchyListItem.isLastChild) {
                        drawLine(
                            color = lineColor,
                            start = Offset(verticalLineX, 0f),
                            end = Offset(verticalLineX, lineY + (lineThicknessPx / 2)),
                            strokeWidth = lineThicknessPx
                        )
                    } else {
                        drawLine(
                            color = lineColor,
                            start = Offset(verticalLineX, 0f),
                            end = Offset(verticalLineX, itemHeightPx),
                            strokeWidth = lineThicknessPx
                        )
                    }
                }
            }

            // Draw Drag Handle icon for Layers
            if (hierarchyListItem.itemType == HierarchyItemType.LAYER) {
                Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = "Drag to reorder ${hierarchyListItem.name}",
                    modifier = Modifier.size(24.dp).padding(end = 4.dp).align(Alignment.CenterStart),
                    tint = if (hierarchyListItem.isSelected && draggedItem?.id != hierarchyListItem.id) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
        // endregion

        // Visibility Toggle (for items that support it, e.g., Layer)
        if (hierarchyListItem.isVisibilityToggleable) {
            IconButton(
                onClick = onVisibilityToggle,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = if (hierarchyListItem.isVisibleActual) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = if (hierarchyListItem.isVisibleActual) "Hide ${hierarchyListItem.name}" else "Show ${hierarchyListItem.name}",
                    tint = if (hierarchyListItem.isSelected && draggedItem?.id != hierarchyListItem.id) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.width(4.dp)) // Small spacer after visibility icon
            // Draw Expansion Arrow icon
            if (canExpand) {
                IconButton(
                    onClick = { onToggleItemExpansion(hierarchyListItem.id) },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = if (hierarchyListItem.isExpanded) Icons.Filled.ArrowDropDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = if (hierarchyListItem.isExpanded) "Collapse ${hierarchyListItem.name}" else "Expand ${hierarchyListItem.name}",
                        tint = if (hierarchyListItem.isSelected && draggedItem?.id != hierarchyListItem.id) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

        } else if (hierarchyListItem.itemType == HierarchyItemType.LAYER) {
            // If it's a layer that is not toggleable (e.g. has no terrain), add a spacer to align text
            Spacer(Modifier.width(24.dp + 4.dp))
        } else if (hierarchyListItem.itemType == HierarchyItemType.TERRAIN) {
            // For terrains, add a small spacer to align their text with the parent layer's text
            Spacer(Modifier.width(4.dp))
        }


        // Item Name
        Text(
            text = hierarchyListItem.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (hierarchyListItem.isSelected && draggedItem?.id != hierarchyListItem.id) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 8.dp) // Take remaining space, add padding at end
        )
    }
}



/**
 * Represents the state of the line drawn to the parent of a hierarchy item.
 */
enum class ParentLineState {
    /**
     * The parent has more children after this item's branch, so the line should be continuous.
     */
    CONTINUOUS,

    /**
     * The parent has no more children after this item's branch, or this is a root item.
     */
    NONE
}

/**
 * Data class for items in the flattened hierarchy list.
 * This is used to render the hierarchy in a [LazyColumn].
 *
 * @param id Unique ID for this item in the list (e.g., "map_root", "layer_1", "layer_1_terrain_5").
 * @param parentId ID of the parent item.
 * @param itemType The type of the item.
 * @param name The name of the item.
 * @param indentLevel The indentation level of the item in the hierarchy.
 * @param originalData The actual data that this item represents (e.g., a [MapLayer] or [Terrain]).
 * @param isVisibleActual The actual visibility state of the item.
 * @param isVisibilityToggleable Whether the visibility of this item can be toggled.
 * @param isSelected Whether this item is currently selected.
 * @param isExpanded Whether this item is currently expanded to show its children.
 * @param isLastChild Whether this is the last child of its parent.
 * @param parentLineStates The states of the parent lines for drawing indentation guides.
 */
data class HierarchyListItem(
    val id: String,
    val parentId: String?,
    val itemType: HierarchyItemType,
    val name: String,
    val indentLevel: Int,
    val originalData: Any,
    val isVisibleActual: Boolean = true,
    val isVisibilityToggleable: Boolean = false,
    val isSelected: Boolean = false,
    var isExpanded: Boolean = true,
    var isLastChild: Boolean = false,
    val parentLineStates: List<ParentLineState> = emptyList()
)
