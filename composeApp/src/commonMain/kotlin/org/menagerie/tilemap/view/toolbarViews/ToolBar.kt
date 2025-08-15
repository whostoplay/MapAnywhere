package org.menagerie.tilemap.view.toolbarViews

import Eraser
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Create
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class EditorTool {
    PENCIL,
    ERASER,
    EYEDROPPER,
}

@Composable
fun EditorActionToolbar(
    currentTool: EditorTool,
    onToolSelected: (EditorTool) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .width(IntrinsicSize.Min),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Tools",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        IconButton(onClick = { onToolSelected(EditorTool.PENCIL) }) {
            Icon(
                imageVector = Icons.Filled.Create,
                contentDescription = "Pencil Tool",
                tint = if (currentTool == EditorTool.PENCIL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = { onToolSelected(EditorTool.ERASER) }) {
            Icon(
                imageVector = AppIcons.Filled.Eraser,
                contentDescription = "Eraser Tool",
                tint = if (currentTool == EditorTool.ERASER) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = {onToolSelected(EditorTool.EYEDROPPER)}) {
            Icon(
                imageVector = Icons.Filled.Colorize,
                contentDescription = EditorTool.EYEDROPPER.name,
                tint = if (currentTool == EditorTool.EYEDROPPER) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
