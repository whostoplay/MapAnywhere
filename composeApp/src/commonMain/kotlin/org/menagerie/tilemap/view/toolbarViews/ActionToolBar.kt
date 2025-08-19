package org.menagerie.tilemap.view.toolbarViews

import Eraser
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box // Added for centering icon when collapsed
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth // Added for header row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Create // Pencil Icon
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import org.menagerie.tilemap.view.ACTION_TOOLBAR_MIN_WIDTH


enum class EditorTool {
    PENCIL,
    ERASER,
    EYEDROPPER,
    BUCKET;

    val icon: ImageVector
        get() = when (this) {
            PENCIL -> Icons.Filled.Create
            ERASER -> AppIcons.Filled.Eraser
            EYEDROPPER -> Icons.Filled.Colorize
            BUCKET -> Icons.Filled.FormatColorFill
        }
}

@Composable
fun EditorActionToolbar(
    currentTool: EditorTool,
    onToolSelected: (EditorTool) -> Unit,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onResize: (newWidth: Dp) -> Unit,
    modifier: Modifier = Modifier,
    currentWidth: Dp
) {
    val currentOnResize by rememberUpdatedState(onResize)

    Row(
        modifier = modifier // The passed modifier is applied to the Row
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp))
    ) {
        // Content Column (original content of the toolbar)
        Column(
            modifier = Modifier
                .weight(1f) // Takes up available space left by the handle
                .fillMaxHeight()
                .padding(vertical = 8.dp), // Original vertical padding applied here
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .padding(bottom = if (isExpanded) 4.dp else 0.dp)
            ) {
                if (isExpanded && currentWidth >= ACTION_TOOLBAR_MIN_WIDTH * 2) {
                    Text(
                        text = "Tools",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                IconButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ArrowDropDown else Icons.AutoMirrored.Filled.ArrowRight,
                        contentDescription = if (isExpanded) "Collapse Tools" else "Expand Tools",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Content: Tools list or Selected Tool Icon
            if (isExpanded) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    ToolButton(
                        icon = EditorTool.PENCIL.icon,
                        label = "Pencil Tool",
                        isSelected = currentTool == EditorTool.PENCIL,
                        onClick = { onToolSelected(EditorTool.PENCIL) }
                    )
                    ToolButton(
                        icon = EditorTool.ERASER.icon,
                        label = "Eraser Tool",
                        isSelected = currentTool == EditorTool.ERASER,
                        onClick = { onToolSelected(EditorTool.ERASER) }
                    )
                    ToolButton(
                        icon = EditorTool.EYEDROPPER.icon,
                        label = "Eyedropper Tool",
                        isSelected = currentTool == EditorTool.EYEDROPPER,
                        onClick = { onToolSelected(EditorTool.EYEDROPPER) }
                    )
                    ToolButton(
                        icon = EditorTool.BUCKET.icon,
                        label = "Bucket Tool",
                        isSelected = currentTool == EditorTool.BUCKET,
                        onClick = { onToolSelected(EditorTool.BUCKET) }
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = currentTool.icon,
                        contentDescription = "Current Tool: ${currentTool.name}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Resize Handle
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(8.dp) // Width of the draggable area
                .background(MaterialTheme.colorScheme.primaryContainer)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val newWidthIncrease = dragAmount.x.toDp()

                        currentOnResize(newWidthIncrease) // Pass the HORIZONTAL DRAG AMOUNT (DELTA)
                    }
                }
        ) {
            HorizontalDivider(
                Modifier
                    .fillMaxHeight()
                    .width(1.dp), // Visual thickness of the handle
                DividerDefaults.Thickness, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            )
        }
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
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent,
                shape = MaterialTheme.shapes.medium // Slightly more rounded shape
            )
            .padding(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface
        )
    }
}
