package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.ExperimentalFoundationApi
import org.menagerie.tilemap.util.icons.Eraser // Assuming AppIcons.Filled.Eraser is related or this is for something else
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Landscape // Added for AUTOTILE_BRUSH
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import org.menagerie.tilemap.util.icons.AppIcons
import org.menagerie.tilemap.view.ACTION_TOOLBAR_MIN_WIDTH

sealed interface Tool {
    val label: String
    val icon: ImageVector
}

enum class TileTool(
    override val label: String,
    override val icon: ImageVector
) : Tool {
    PENCIL("Pencil Tool", Icons.Filled.Create),
    ERASER("Eraser Tool", AppIcons.Filled.Eraser),
    EYEDROPPER("Eyedropper Tool", Icons.Filled.Colorize),
    BUCKET("Bucket Tool", Icons.Filled.FormatColorFill),
    AUTOTILE_BRUSH("Autotile Brush", Icons.Filled.Landscape);
}

enum class DragLayerTool(
    override val label: String,
    override val icon: ImageVector
) : Tool {
    DRAG_LAYER("Drag Layer", Icons.Filled.OpenWith),
    DRAG_BY_TILE("Drag Layer By Tile", Icons.Filled.GridOn)
}

val editorTools: List<Tool> = TileTool.entries + DragLayerTool.entries

@Composable
fun EditorActionToolbar(
    currentTool: Tool,
    onToolSelected: (Tool) -> Unit,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onResize: (newWidth: Dp) -> Unit,
    modifier: Modifier = Modifier,
    currentWidth: Dp
) {
    val currentOnResize by rememberUpdatedState(onResize)

    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp))
    ) {
        // Content Column (original content of the toolbar)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(vertical = 8.dp),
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
                        imageVector = if (isExpanded) Icons.AutoMirrored.Filled.ArrowLeft else Icons.AutoMirrored.Filled.ArrowRight,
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
                    TileTool.entries.forEach { tool -> // Use entries or values()
                        ToolButton(
                            icon = tool.icon,
                            label = tool.label,
                            isSelected = currentTool == tool,
                            onClick = { onToolSelected(tool) }
                        )
                    }

                    HorizontalDivider()

                    // Replace the old loop with the new dropdown button
                    DropDownToolButton(
                        tools = DragLayerTool.entries,
                        currentTool = currentTool,
                        onToolSelected = onToolSelected)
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
                        contentDescription = "Current Tool: ${currentTool.label}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Resize Handle
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(8.dp)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val newWidthIncrease = dragAmount.x.toDp()
                        currentOnResize(newWidthIncrease)
                    }
                }
        ) {
            HorizontalDivider(
                Modifier
                    .fillMaxHeight()
                    .width(1.dp),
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
                shape = MaterialTheme.shapes.medium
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DropDownToolButton(
    tools: List<Tool>,
    currentTool: Tool,
    onToolSelected: (Tool) -> Unit,    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val displayedTool = tools.find { it == currentTool } ?: tools.first()
    val isGroupSelected = tools.any { it == currentTool }

    Box(modifier = modifier) {
        // This Box is now the button.
        // onClick handles the tap, onLongClick handles the long-press.
        Box(
            modifier = Modifier
                .combinedClickable(
                    onClick = { onToolSelected(displayedTool) },
                    onLongClick = { expanded = true }
                )
                .background(
                    if (isGroupSelected) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent,
                    shape = MaterialTheme.shapes.medium
                )
                .padding(8.dp)
        ) {
            Icon(
                imageVector = displayedTool.icon,
                contentDescription = displayedTool.label,
                tint = if (isGroupSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            tools.forEach { tool ->
                DropdownMenuItem(
                    text = { Text(tool.label) },
                    onClick = {
                        onToolSelected(tool)
                        expanded = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = tool.label
                        )
                    }
                )
            }
        }
    }
}