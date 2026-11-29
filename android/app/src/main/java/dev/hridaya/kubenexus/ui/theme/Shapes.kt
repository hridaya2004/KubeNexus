package dev.hridaya.kubenexus.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape

/**
 * The fully rounded shape: a circle on a square, a pill on a rectangle. material3 has no
 * `Shapes.full` token yet, and MaterialShapes.Circle stretches into an ellipse on anything
 * that is not square.
 */
val FullShape: Shape = RoundedCornerShape(percent = 50)
