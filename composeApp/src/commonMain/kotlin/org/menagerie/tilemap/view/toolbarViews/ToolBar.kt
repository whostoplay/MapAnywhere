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
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

enum class EditorTool {
    PENCIL,
    ERASER,
    EYEDROPPER,
    BUCKET,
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
        ToolButton(
                icon = Icons.Filled.Create,
                label = "Pencil Tool",
                isSelected = currentTool == EditorTool.PENCIL,
                onClick = { onToolSelected(EditorTool.PENCIL) }
            )
        ToolButton(
            icon = AppIcons.Filled.Eraser,
            label = "Eraser Tool",
            isSelected = currentTool == EditorTool.ERASER,
            onClick = { onToolSelected(EditorTool.ERASER) }
        )
        ToolButton(
            icon = Icons.Filled.Colorize,
            label = "Eyedropper Tool",
            isSelected = currentTool == EditorTool.EYEDROPPER,
            onClick = { onToolSelected(EditorTool.EYEDROPPER) }
        )

        ToolButton(
            icon = Icons.Filled.FormatColorFill,
            label = "Bucket Tool",
            isSelected = currentTool == EditorTool.BUCKET,
            onClick = { onToolSelected(EditorTool.BUCKET) }
        )
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .padding(8.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = label, tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
        }
    }
}