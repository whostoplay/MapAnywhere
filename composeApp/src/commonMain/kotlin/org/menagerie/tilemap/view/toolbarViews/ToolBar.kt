package org.menagerie.tilemap.view.toolbarViews

import Eraser // Assuming AppIcons.Filled.Eraser is here
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box // Added for centering icon when collapsed
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth // Added for header row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowRight
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Create // Pencil Icon
import androidx.compose.material.icons.filled.FormatColorFill
// import androidx.compose.material.icons.filled.HelpOutline // Example default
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
    BUCKET;

    // Helper to get the icon for each tool
    val icon: ImageVector
        get() = when (this) {
            PENCIL -> Icons.Filled.Create
            ERASER -> AppIcons.Filled.Eraser // Make sure this is correctly imported/defined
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
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp))
            .padding(vertical = 8.dp)
            .width(IntrinsicSize.Min), // Important for expanded state width
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Header Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            // Arrangement is more dynamic now based on isExpanded
            modifier = Modifier
                .fillMaxWidth() // Allow row to fill the (potentially small) width
                .padding(horizontal = 4.dp)
                .padding(bottom = if (isExpanded) 4.dp else 0.dp) // No bottom padding for header when collapsed
        ) {
            if (isExpanded) {
                Text(
                    text = "Tools",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f) // Pushes arrow to the end
                )
            } else {
                // When collapsed, show the current tool's icon
                // It will be the only item other than the arrow, so weight isn't strictly needed
                // but can help if you add other elements. For centering, parent Box is better.
                // Spacer(Modifier.weight(1f)) // If you want to push to one side
            }

            IconButton(
                onClick = onToggleExpanded,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ArrowDropDown else Icons.Filled.ArrowRight,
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
                modifier = Modifier.padding(horizontal = 4.dp) // Padding for the tools section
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
            // When collapsed, display the currently selected tool's icon centrally
            // The header Row now only contains the arrow, so this Box is for the tool icon
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp) // Add some padding around the icon
            ) {
                Icon(
                    imageVector = currentTool.icon,
                    contentDescription = "Current Tool: ${currentTool.name}", // More descriptive
                    tint = MaterialTheme.colorScheme.primary // Use primary color for active tool icon
                )
            }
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
