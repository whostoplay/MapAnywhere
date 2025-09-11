package org.menagerie.tilemap.view

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog // Explicit import for Material 3 AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.TileSet

@Composable
fun BaseTileSetSelectionDialog(
    availableTileSets: List<TileSet>,
    initialTerrainName: String?,
    onTileSetSelected: (tileSetId: Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTileSetIdState by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = {
            onCancel()
        },
        title = {
            Text("Select Base TileSet for Terrain")
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (availableTileSets.isEmpty()) {
                    Text("No TileSets available to select.")
                } else {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(availableTileSets, key = { it.id }) { tileSet ->
                            val isSelected = selectedTileSetIdState == tileSet.id
                            Box(
                                modifier = Modifier
                                    .width(120.dp)
                                    .aspectRatio(1f)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline // Different color if selected
                                    )
                                    .clickable {
                                        selectedTileSetIdState = tileSet.id
                                    }
                                    .padding(if (isSelected) 1.dp else 3.dp)
                            ) {
                                if (tileSet.sourceImage != null) {
                                    Image(
                                        bitmap = tileSet.sourceImage,
                                        contentDescription = tileSet.name, // Accessibility: describe the image
                                        modifier = Modifier.fillMaxSize(),   // Fill the parent Box
                                        contentScale = ContentScale.Fit    // Scale image to fit, maintain aspect ratio
                                    )
                                } else {
                                    // Placeholder if sourceImage is null
                                    Box(
                                        modifier = Modifier.fillMaxSize()
                                            .background(Color.DarkGray), // Simple placeholder
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "No Preview",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }

                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selectedTileSetIdState?.let { selectedId ->
                        onTileSetSelected(selectedId)
                    }
                },
                enabled = selectedTileSetIdState != null
            ) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(onClick = { onCancel() }) {
                Text("Cancel")
            }
        },
        modifier = modifier
            .widthIn(min = 280.dp, max = 560.dp)
            .heightIn(min = 200.dp, max = 600.dp)
    )
}
