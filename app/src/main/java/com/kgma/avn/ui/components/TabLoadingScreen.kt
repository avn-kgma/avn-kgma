package com.kgma.avn.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class MorphShapeSpec(
    val k1: Int,
    val a1: Float,
    val k2: Int = 0,
    val a2: Float = 0f
)

private val ExpressiveShapes = listOf(
    MorphShapeSpec(k1 = 4, a1 = 0.16f),               // 4-leaf clover
    MorphShapeSpec(k1 = 3, a1 = 0.15f, k2 = 6, a2 = 0.03f), // Rounded triangle
    MorphShapeSpec(k1 = 6, a1 = 0.11f),               // 6-petal flower
    MorphShapeSpec(k1 = 2, a1 = 0.21f, k2 = 4, a2 = 0.04f), // Pill / oval
    MorphShapeSpec(k1 = 5, a1 = 0.13f),               // 5-petal star
    MorphShapeSpec(k1 = 8, a1 = 0.08f)                // 8-scallop cookie
)

private fun smoothStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

private fun evalSpecRadius(spec: MorphShapeSpec, theta: Float): Float {
    var r = 1f + spec.a1 * cos(spec.k1 * theta)
    if (spec.k2 != 0) {
        r += spec.a2 * cos(spec.k2 * theta)
    }
    return r
}

@Composable
fun TabLoadingScreen(
    message: String = "Loading...",
    blurEnabled: Boolean = true,
    modifier: Modifier = Modifier.fillMaxSize()
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val infiniteTransition = rememberInfiniteTransition(label = "expressive_loading")
    val morphPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = ExpressiveShapes.size.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "morph_phase"
    )
    val rotationDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation_deg"
    )

    val path = remember { Path() }

    Box(
        modifier = modifier
            .then(
                if (!blurEnabled) {
                    Modifier.background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.20f))
                } else {
                    Modifier
                }
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        if (blurEnabled) {
            // Blurred ambient background glow
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .blur(32.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.28f),
                                tertiary.copy(alpha = 0.16f),
                                secondary.copy(alpha = 0.0f)
                            )
                        ),
                        shape = CircleShape
                    )
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(containerColor.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(48.dp)) {
                    val count = ExpressiveShapes.size
                    val idx0 = morphPhase.toInt() % count
                    val idx1 = (idx0 + 1) % count
                    val frac = smoothStep(morphPhase - morphPhase.toInt())
                    val s0 = ExpressiveShapes[idx0]
                    val s1 = ExpressiveShapes[idx1]

                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val baseR = size.minDimension * 0.37f
                    val steps = 96

                    path.reset()
                    for (i in 0 until steps) {
                        val theta = (2.0 * PI * i / steps).toFloat()
                        val r0 = evalSpecRadius(s0, theta)
                        val r1 = evalSpecRadius(s1, theta)
                        val r = baseR * (r0 + (r1 - r0) * frac)
                        val x = cx + r * cos(theta)
                        val y = cy + r * sin(theta)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()

                    rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
                        drawPath(path = path, color = primary)
                    }
                }
            }

            if (message.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurfaceVariant
                )
            }
        }
    }
}
