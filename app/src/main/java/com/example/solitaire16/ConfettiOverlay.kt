package com.example.solitaire16

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val xFraction: Float,
    val initialYOffset: Float,
    val speedMultiplier: Float,
    val sizePx: Float,
    val color: Color,
    val swayAmplitude: Float,
    val swayFrequency: Float,
    val rotationSpeed: Float
)

@Composable
fun ConfettiOverlay(modifier: Modifier = Modifier) {
    val palette = remember {
        listOf(
            Color(0xFFFFD54F),
            Color(0xFFE53935),
            Color(0xFF43A047),
            Color(0xFF1E88E5),
            Color(0xFFAB47BC),
            Color(0xFFFF7043),
            Color(0xFF26C6DA)
        )
    }

    val particles = remember {
        List(110) {
            ConfettiParticle(
                xFraction = Random.nextFloat(),
                initialYOffset = Random.nextFloat(),
                speedMultiplier = 0.75f + Random.nextFloat() * 0.7f,
                sizePx = 14f + Random.nextFloat() * 14f,
                color = palette[Random.nextInt(palette.size)],
                swayAmplitude = 25f + Random.nextFloat() * 45f,
                swayFrequency = 2f + Random.nextFloat() * 3f,
                rotationSpeed = 180f + Random.nextFloat() * 360f
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "confetti_loop")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_progress"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        particles.forEach { p ->
            val currentCycle = (progress * p.speedMultiplier + p.initialYOffset) % 1f
            val yPos = currentCycle * (height + 80f) - 40f
            val xPos = (p.xFraction * width) +
                sin(currentCycle * Math.PI.toFloat() * p.swayFrequency) * p.swayAmplitude
            val angle = currentCycle * p.rotationSpeed

            withTransform({
                rotate(degrees = angle, pivot = Offset(xPos, yPos))
            }) {
                drawRect(
                    color = p.color,
                    topLeft = Offset(xPos - p.sizePx / 2f, yPos - p.sizePx / 4f),
                    size = Size(p.sizePx, p.sizePx * 0.6f)
                )
            }
        }
    }
}
