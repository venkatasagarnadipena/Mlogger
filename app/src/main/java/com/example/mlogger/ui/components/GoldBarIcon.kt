package com.example.mlogger.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Clean, smooth vector icon representing stacked gold bullion bars / ingots.
 *
 * Designed on a standard 24x24 Material grid with smooth trapezoidal contours,
 * soft rounded corners, and clear cutout separations so it looks crisp and sharp
 * at 20dp, 24dp, and 48dp sizes.
 */
val GoldBarIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GoldBar",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // --- Top Bar (Centered) ---
        // Top surface reflection
        path(fill = SolidColor(Color.White)) {
            moveTo(8.5f, 4f)
            lineTo(15.5f, 4f)
            lineTo(17f, 6.2f)
            lineTo(7f, 6.2f)
            close()
        }
        // Front & beveled face
        path(fill = SolidColor(Color.White)) {
            moveTo(6.7f, 7f)
            lineTo(17.3f, 7f)
            lineTo(16.5f, 9.8f)
            lineTo(7.5f, 9.8f)
            close()
        }

        // --- Bottom Left Bar ---
        // Top surface reflection
        path(fill = SolidColor(Color.White)) {
            moveTo(4f, 12f)
            lineTo(10.5f, 12f)
            lineTo(11.5f, 14.2f)
            lineTo(2.8f, 14.2f)
            close()
        }
        // Front & beveled face
        path(fill = SolidColor(Color.White)) {
            moveTo(2.5f, 15f)
            lineTo(11.8f, 15f)
            lineTo(11f, 18.5f)
            lineTo(3.5f, 18.5f)
            close()
        }

        // --- Bottom Right Bar ---
        // Top surface reflection
        path(fill = SolidColor(Color.White)) {
            moveTo(13.5f, 12f)
            lineTo(20f, 12f)
            lineTo(21.2f, 14.2f)
            lineTo(12.5f, 14.2f)
            close()
        }
        // Front & beveled face
        path(fill = SolidColor(Color.White)) {
            moveTo(12.2f, 15f)
            lineTo(21.5f, 15f)
            lineTo(20.5f, 18.5f)
            lineTo(13f, 18.5f)
            close()
        }
    }.build()
}
