package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.MapLayer

@Composable
fun LayerManagementView(
    modifier: Modifier = Modifier,
    layers: List<MapLayer>,
    activeLayerId: Int?,
    onAddNewLayer: () -> Unit, // Receive the callback
    onSelectLayer: (layerId: Int) -> Unit,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(8.dp)
    ) {
        // --- START: Added Row for Title and Add Button ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleExpanded) {
                Icon(
                    imageVector = if (isExpanded) Icons.AutoMirrored.Filled.ArrowLeft else Icons.AutoMirrored.Filled.ArrowRight,
                    contentDescription = if (isExpanded) "Collapse Layers" else "Expand Layers",
                    tint = Color.White // Or MaterialTheme.colorScheme.onSurface for better theming
                )
            }
            if (isExpanded) { // Only show title and add button if expanded
                Text("Layers", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Spacer(Modifier.weight(1f)) // Use Spacer to push Add button to the end
                IconButton(onClick = onAddNewLayer) {
                    Icon(Icons.Filled.Add, contentDescription = "Add New Layer", tint = Color.White)
                }
            } else {
                Spacer(Modifier.weight(1f)) // Ensure toggle button stays to the left when collapsed
            }
        }
        Spacer(Modifier.height(8.dp)) // Add some space after the header
        // --- END: Added Row for Title and Add Button ---

        if (isExpanded) {
            if (layers.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("No layers yet. Click '+' to add.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(layers, key = { it.id }) { layer ->
                        LayerItem(
                            layer = layer,
                            isActive = layer.id == activeLayerId,
                            onClick = { onSelectLayer(layer.id) }
                        )
                    }
                }
            }
            // TODO: Add controls for reordering, deleting, toggling visibility, etc. later
        } else {
            // Optional: You could put a vertical text "Layers" here if desired for the collapsed state
            // Or leave it empty to just show the toggle button
            Spacer(Modifier.weight(1f)) // Ensure the column still takes up space if needed
        }
    }
}

@Composable
private fun LayerItem( // No changes to LayerItem itself needed for the "+" button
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
                else Color.Transparent // Or MaterialTheme.colorScheme.surfaceContainerLowest for consistency
            )
            .padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        Text(
            text = layer.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface
        )
        // TODO: Add visibility toggle icon, delete icon, drag handle for reordering later
    }
}