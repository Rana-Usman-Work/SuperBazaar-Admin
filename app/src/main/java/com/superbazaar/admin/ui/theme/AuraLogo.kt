package com.superbazaar.admin.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AuraLogo(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "aura_transition")
    
    // Smooth continuous rotation
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "aura_rotation"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationZ = rotation
            }
    ) {
        val dotCount = 8
        // Make the dots proportionally sized to the container
        val dotRadius = size.minDimension / 6f 
        // Push them out to form a ring
        val ringRadius = (size.minDimension / 2f) - dotRadius

        for (i in 0 until dotCount) {
            val angleInDegrees = i * (360f / dotCount)
            val angleInRadians = angleInDegrees * (Math.PI / 180f).toFloat()
            
            val x = center.x + ringRadius * cos(angleInRadians)
            val y = center.y + ringRadius * sin(angleInRadians)

            // Draw each petal with a beautiful Purple-to-Cyan gradient
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF651FFF), Color(0xFF00E5FF))
                ),
                radius = dotRadius,
                center = Offset(x, y)
            )
        }
    }
}
