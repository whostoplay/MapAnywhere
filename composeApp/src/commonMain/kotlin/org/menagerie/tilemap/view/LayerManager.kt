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
import org.menagerie.tilemap.model.Terrain
import org.menagerie.tilemap.model.getCurrentPlatform
import kotlin.math.roundToInt


// Enum to define the type of item in the hierarchy
enum class HierarchyItemType {
    MAP, LAYER, TERRAIN
}

data class LayerManagementViewActions(
    val onAddNewLayer: () -> Unit,
    val onSelectItem: (itemId: String, itemType: HierarchyItemType) -> Unit,
    val onToggleLayerVisibility: (layerId: Int) -> Unit,
    val onReorderLayer: (draggedLayerId: Int, targetLayerId: Int) -> Unit,
    val onAddTerrainToLayer: (layerId: Int) -> Unit,
    val onDeleteLayer: (layerId: Int) -> Unit,
    val onDeleteTerrain: (layerId: Int, terrainId: Int) -> Unit,
    val onToggleItemExpansion: (itemId: String) -> Unit,
)

@Composable
fun HierarchyView(
    modifier: Modifier = Modifier,
    mapName: String = "Map",
    layers: List<MapLayer>,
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

    val flatHierarchyList = remember(mapName, layers, activeItemId, expandedItemIds) {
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
                    isExpanded = expandedItemIds.contains(layerNodeId),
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
                        if (currentWidth >= LAYER_MANAGEMENT_VIEW_MIN_WIDTH * 3) { // Assuming LAYER_MANAGEMENT_VIEW_MIN_WIDTH is defined elsewhere
                            Text(
                                "Hierarchy",
                                style = MaterialTheme.typography.titleSmall,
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
                                        if (startedItem.itemType == HierarchyItemType.LAYER) {
                                            val currentItemBounds = itemBoundsInLazyColumn[startedItem.id]
                                            if (currentItemBounds == null) {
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

                                                for (targetCandidateItem in flatHierarchyList) {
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
                                                        break
                                                    }
                                                }
                                            }
                                            if (dropTargetInfo?.first?.id != newDropTargetInfo?.first?.id || dropTargetInfo?.second != newDropTargetInfo?.second) {
                                                dropTargetInfo = newDropTargetInfo
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        var localDropTargetInfo: Pair<HierarchyListItem, Boolean>? = null
                                        val capturedDraggedItem = draggedItem

                                        if (capturedDraggedItem != null) {
                                            val draggedItemHeight = itemHeights[capturedDraggedItem.id]
                                            if (draggedItemHeight == null) {
                                                // Error case, draggedItemHeight is null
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
                                        dropTargetInfo = localDropTargetInfo

                                        if (capturedDraggedItem != null) {
                                            val capturedDropTargetInfo = dropTargetInfo

                                            if (capturedDropTargetInfo != null) {
                                                val (targetHierarchyItem, isDropBeforeTarget) = capturedDropTargetInfo
                                                if (capturedDraggedItem.id != targetHierarchyItem.id &&
                                                    capturedDraggedItem.itemType == HierarchyItemType.LAYER &&
                                                    targetHierarchyItem.itemType == HierarchyItemType.LAYER
                                                ) {
                                                    val draggedLayerOriginalId = (capturedDraggedItem.originalData as? MapLayer)?.id
                                                    val targetLayerOriginalId = (targetHierarchyItem.originalData as? MapLayer)?.id

                                                    if (draggedLayerOriginalId == null || targetLayerOriginalId == null) {
                                                        // Error case, could not get original MapLayer IDs
                                                    } else {
                                                        var finalTargetIdForAction: Int? = null

                                                        if (isDropBeforeTarget) {
                                                            finalTargetIdForAction = targetLayerOriginalId
                                                            val targetIndex = layers.indexOfFirst { it.id == targetLayerOriginalId }
                                                            if (targetIndex > 0 && layers[targetIndex - 1].id == draggedLayerOriginalId) {
                                                                finalTargetIdForAction = null // No-op
                                                            }
                                                        } else {
                                                            val targetItemIndexInLayers = layers.indexOfFirst { it.id == targetLayerOriginalId }
                                                            if (targetItemIndexInLayers == -1) {
                                                                // Error case, target item not found
                                                            } else {
                                                                if (targetItemIndexInLayers == layers.size - 1) {
                                                                    finalTargetIdForAction = -1 // Signal to drop at the end
                                                                    if (layers.last().id == draggedLayerOriginalId) {
                                                                        finalTargetIdForAction = null // No-op
                                                                    }
                                                                } else {
                                                                    finalTargetIdForAction = layers[targetItemIndexInLayers + 1].id
                                                                    if (layers[targetItemIndexInLayers + 1].id == draggedLayerOriginalId) {
                                                                        finalTargetIdForAction = null // No-op
                                                                    }
                                                                }
                                                            }
                                                        }

                                                        if (draggedLayerOriginalId == finalTargetIdForAction) {
                                                            finalTargetIdForAction = null // No-op
                                                        }

                                                        if (finalTargetIdForAction != null) {
                                                            actions.onReorderLayer(draggedLayerOriginalId, finalTargetIdForAction)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        draggedItem = null
                                        dragDelta = Offset.Zero
                                        dropTargetInfo = null
                                    }
                                )
                            }
                        }
                    }
                    if (flatHierarchyList.size == 1 && layers.isEmpty() && expandedItemIds.contains(mapNodeId)) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No layers yet. Right-click on 'Map' to add a layer.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (flatHierarchyList.isEmpty()) {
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

                    val currentContextMenuItemId = contextMenuState?.first
                    val selectedItemForMenu = currentContextMenuItemId?.let { itemId ->
                        flatHierarchyList.find { it.id == itemId }
                    }

                    if (selectedItemForMenu != null && contextMenuState != null) {
                        val (_, globalClickOffset) = contextMenuState!!
                        val relativeClickOffsetX = globalClickOffset.x - columnWindowOffset.x
                        val relativeClickOffsetY = globalClickOffset.y - columnWindowOffset.y

                        val offsetXInDp = with(density) { relativeClickOffsetX.toDp() }
                        val offsetYInDp = with(density) { relativeClickOffsetY.toDp() }

                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = { contextMenuState = null },
                            offset = DpOffset(offsetXInDp, offsetYInDp)
                        ) {
                            when (selectedItemForMenu.itemType) {
                                HierarchyItemType.MAP -> {
                                    DropdownMenuItem(
                                        text = { Text("Add New Layer") },
                                        onClick = {
                                            actions.onAddNewLayer()
                                            contextMenuState = null
                                        }
                                    )
                                }
                                HierarchyItemType.LAYER -> {
                                    val layer = selectedItemForMenu.originalData as? MapLayer
                                    if (layer != null) {
                                        DropdownMenuItem(
                                            text = { Text("Add Terrain to Layer") },
                                            onClick = {
                                                actions.onAddTerrainToLayer(layer.id)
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
                                    val parentId = selectedItemForMenu.parentId
                                    if (terrain != null && parentId != null) {
                                        val layerIdString = parentId.substringAfter("layer_").substringBefore("_terrain")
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
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }

            draggedItem?.let { item ->
                val contentColumnTopPaddingPx = with(density) { 8.dp.toPx() }
                val spacerBelowHeaderPx = with(density) { 8.dp.toPx() }
                val fixedOffsetY = contentColumnTopPaddingPx + headerRowHeightPx + spacerBelowHeaderPx

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = 0,
                                y = (fixedOffsetY + initialDraggedItemRenderTopY + dragDelta.y - grabPointInDraggedItem.y).roundToInt()
                            )
                        }
                        .zIndex(1f)
                        .graphicsLayer(
                            alpha = 0.75f,
                            shadowElevation = with(density) { 4.dp.toPx() }
                        )
                        .width(currentWidth - 8.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    LayerItem(
                        hierarchyListItem = item.copy(isSelected = true),
                        draggedItem = item,
                        onItemClick = {},
                        onToggleItemExpansion = {},
                        onVisibilityToggle = {},
                        onContextMenuRequested = { },
                        onDragStart = { _, _ -> },
                        onDrag = { _, _ -> },
                        onDragEnd = {}
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(8.dp)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .pointerInput(Unit) {
                    detectDragGestures { change, gestureDragAmount ->
                        change.consume()
                        val delta = gestureDragAmount.x.toDp()
                        currentOnResize(delta)
                    }
                }
        ) { }
    }
}




@Composable
private fun LayerItem(
    hierarchyListItem: HierarchyListItem,
    draggedItem: HierarchyListItem?,
    onItemClick: () -> Unit,
    onToggleItemExpansion: (itemId: String) -> Unit,
    onVisibilityToggle: () -> Unit,
    onContextMenuRequested: (offset: Offset) -> Unit,
    modifier: Modifier = Modifier,
    onDragStart: (item: HierarchyListItem, grabOffset: Offset) -> Unit = { _, _ -> },
    onDrag: (change: androidx.compose.ui.input.pointer.PointerInputChange, dragAmount: Offset) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {}
) {
    val density = LocalDensity.current
    val indentationSize = 16.dp
    val lineThickness = 1.dp
    val lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    var itemWindowOffset by remember { mutableStateOf(Offset.Zero) }

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val dragModifierApplicable = hierarchyListItem.itemType == HierarchyItemType.LAYER
    val dragModifierContent = if (dragModifierApplicable) {
        Modifier.pointerInput(hierarchyListItem.id) {
            detectDragGestures(
                onDragStart = { localOffset ->
                    currentOnDragStart(hierarchyListItem, localOffset)
                },
                onDragEnd = {
                    currentOnDragEnd()
                },
                onDragCancel = {
                    currentOnDragEnd()
                },
                onDrag = { change, gestureDragAmount ->
                    change.consume()
                    currentOnDrag(change, gestureDragAmount)
                }
            )
        }
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(
                if (hierarchyListItem.isSelected && draggedItem?.id != hierarchyListItem.id) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .then(dragModifierContent)
            .onGloballyPositioned { coordinates ->
                itemWindowOffset = coordinates.positionInWindow()
            }
            .pointerInput(hierarchyListItem.id, onItemClick, onContextMenuRequested, itemWindowOffset, draggedItem?.id) {
                detectTapGestures(
                    onTap = {
                        if (draggedItem?.id != hierarchyListItem.id || !dragModifierApplicable) {
                            onItemClick()
                        }
                    },
                    onLongPress = { localPressOffset ->
                        val globalPressOffset = itemWindowOffset + localPressOffset
                        if (getCurrentPlatform() != Platform.Desktop || hierarchyListItem.itemType != HierarchyItemType.LAYER) {
                            onContextMenuRequested(globalPressOffset)
                        }
                    },
                )
            }
            .pointerInput(hierarchyListItem.id, onContextMenuRequested, itemWindowOffset) {
                if (getCurrentPlatform() == Platform.Desktop) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Main)
                            val downChange = event.changes.firstOrNull { it.pressed && !it.previousPressed }

                            if (downChange != null &&
                                event.type == PointerEventType.Press &&
                                event.buttons.isSecondaryPressed
                            ) {
                                val localPressOffset = downChange.position
                                val globalPressOffset = itemWindowOffset + localPressOffset
                                onContextMenuRequested(globalPressOffset)
                                downChange.consume()
                                var pointerStillDown = true
                                while (pointerStillDown) {
                                    val subsequentEvent = awaitPointerEvent(PointerEventPass.Main)
                                    val changeForThisPointer = subsequentEvent.changes.find { it.id == downChange.id }
                                    if (changeForThisPointer != null) {
                                        changeForThisPointer.consume()
                                        if (!changeForThisPointer.pressed) {
                                            pointerStillDown = false
                                        }
                                    } else {
                                        pointerStillDown = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hierarchyListItem.itemType == HierarchyItemType.LAYER) {
            Icon(
                imageVector = Icons.Filled.DragHandle,
                contentDescription = "Drag to reorder ${hierarchyListItem.name}",
                modifier = Modifier.size(24.dp).padding(end = 4.dp),
                tint = if (hierarchyListItem.isSelected && draggedItem?.id != hierarchyListItem.id) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        } else {
            Spacer(Modifier.width(24.dp + 4.dp))
        }

        if (hierarchyListItem.indentLevel > 0) {
            Canvas(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(with(density) { indentationSize * hierarchyListItem.indentLevel })
            ) {
                val itemHeight = size.height
                val lineThicknessPx = with(density) { lineThickness.toPx() }
                val halfLineThicknessPx = lineThicknessPx / 2f
                val indentSizePx = with(density) { indentationSize.toPx() }


                hierarchyListItem.parentLineStates.forEachIndexed { index, lineState ->
                    if (lineState == ParentLineState.CONTINUOUS) {
                        val xOffset = (index * indentSizePx) + (indentSizePx / 2f) - halfLineThicknessPx
                        drawLine(
                            color = lineColor,
                            start = Offset(xOffset, 0f),
                            end = Offset(xOffset, itemHeight),
                            strokeWidth = lineThicknessPx
                        )
                    }
                }

                val currentLevelXBase = ((hierarchyListItem.indentLevel - 1) * indentSizePx) + (indentSizePx / 2f)
                val horizontalLineEndX = currentLevelXBase + (indentSizePx / 2f)
                val lineY = itemHeight / 2f

                drawLine(
                    color = lineColor,
                    start = Offset(currentLevelXBase - halfLineThicknessPx, lineY),
                    end = Offset(horizontalLineEndX, lineY),
                    strokeWidth = lineThicknessPx
                )

                if (hierarchyListItem.isLastChild) {
                    drawLine(
                        color = lineColor,
                        start = Offset(currentLevelXBase - halfLineThicknessPx, 0f),
                        end = Offset(currentLevelXBase - halfLineThicknessPx, lineY + (lineThicknessPx / 2)),
                        strokeWidth = lineThicknessPx
                    )
                } else {
                    drawLine(
                        color = lineColor,
                        start = Offset(currentLevelXBase - halfLineThicknessPx, 0f),
                        end = Offset(currentLevelXBase - halfLineThicknessPx, itemHeight),
                        strokeWidth = lineThicknessPx
                    )
                }
            }
        } else {
            // Spacer covered by drag handle spacer logic for alignment
        }


        val canExpand = (hierarchyListItem.itemType == HierarchyItemType.LAYER && (hierarchyListItem.originalData as? MapLayer)?.terrains?.isNotEmpty() == true) ||
                hierarchyListItem.itemType == HierarchyItemType.MAP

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
        } else {
            Spacer(Modifier.width(24.dp))
        }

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
            Spacer(Modifier.width(4.dp))
        } else {
            if (hierarchyListItem.itemType != HierarchyItemType.MAP && hierarchyListItem.itemType != HierarchyItemType.LAYER) {
                Spacer(Modifier.width(24.dp + 4.dp))
            } else if (hierarchyListItem.itemType == HierarchyItemType.LAYER && !canExpand) {
                Spacer(Modifier.width(4.dp))
            } else {
                Spacer(Modifier.width(4.dp))
            }
        }

        Text(
            text = hierarchyListItem.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (hierarchyListItem.isSelected && draggedItem?.id != hierarchyListItem.id) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
    }
}


enum class ParentLineState {
    CONTINUOUS,
    NONE
}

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
    val isLastChild: Boolean = false,
    val parentLineStates: List<ParentLineState> = emptyList()
)
