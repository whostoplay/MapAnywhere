package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.MapLayer


data class LayerManagementViewActions(
    val onAddNewLayer: () -> Unit,
    val onSelectLayer: (layerId: Int) -> Unit
)

@Composable
fun LayerManagementView(
    modifier: Modifier = Modifier,
    layers: List<MapLayer>,
    activeLayerId: Int?,
    actions: LayerManagementViewActions,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onResize: (delta: Dp) -> Unit,
    currentWidth: Dp
) {
    val currentOnResize by rememberUpdatedState(onResize)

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
                        contentDescription = if (isExpanded) "Collapse Layers" else "Expand Layers",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (isExpanded) {
                    if(currentWidth >= LAYER_MANAGEMENT_VIEW_MIN_WIDTH * 3) {
                        Text(
                            "Layers",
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
                if (layers.isEmpty() && currentWidth >= LAYER_MANAGEMENT_VIEW_MIN_WIDTH * 2) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No layers yet. Click '+' to add.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(layers, key = { it.id }) { layer ->
                            LayerItem(
                                layer = layer,
                                isActive = layer.id == activeLayerId,
                                onClick = { actions.onSelectLayer(layer.id) }
                            )
                        }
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
    layer: MapLayer,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(
                if (isActive) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        Text(
            text = layer.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface
        )
    }
}
