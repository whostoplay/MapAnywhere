package org.menagerie.tilemap.util.icons

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

object AppIcons {
 object Filled
}

val AppIcons.Filled.Eraser: ImageVector
    get() {
        if (eraserMaterial != null) {
            return eraserMaterial!!
        }
        eraserMaterial = materialIcon(name = "Filled.Eraser") {
            materialPath {
                // Segment 1
                moveTo(17.25f, 18.00f)
                horizontalLineToRelative(4.75f)
                verticalLineToRelative(2.00f)
                horizontalLineTo(15.25f)
                lineToRelative(2.00f, -2.00f)
                close()

                // Segment 2
                moveToRelative(-12.50f, 2.00f)
                lineToRelative(-2.12f, -2.12f)
                quadToRelative(-0.57f, -0.57f, -0.59f, -1.42f)
                reflectiveQuadToRelative(0.56f, -1.45f)
                lineToRelative(11.00f, -11.40f)
                quadToRelative(0.57f, -0.60f, 1.41f, -0.60f)
                reflectiveQuadToRelative(1.41f, 0.57f)
                lineToRelative(4.97f, 4.97f)
                quadToRelative(0.57f, 0.57f, 0.57f, 1.42f)
                reflectiveQuadToRelative(-0.57f, 1.42f)
                lineTo(13.00f, 20.00f)
                horizontalLineTo(4.75f)
                close()

                // Segment 3
                moveToRelative(7.40f, -2.00f)
                lineToRelative(7.85f, -8.05f)
                lineToRelative(-4.95f, -4.95f)
                lineToRelative(-11.05f, 11.40f)
                lineToRelative(1.60f, 1.60f)
                horizontalLineToRelative(6.55f)
                close()

                // Segment 4
                moveToRelative(-0.15f, -6.00f)
                close()
            }
        }
        return eraserMaterial!!
    }

private var eraserMaterial: ImageVector? = null