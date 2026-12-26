package ai.opencode.core.ui

import ai.opencode.core.motion.MotionProfile
import ai.opencode.core.motion.rememberMotionProfile
import ai.opencode.core.motion.rememberReduceMotion
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** One full drift of the ambient blooms, slow enough to read as light rather than animation. */
private const val BACKDROP_DRIFT_MILLIS = 22_000

/**
 * Paints the window canvas: the theme's flat canvas, plus the selected [AppearanceStyle]'s ambient
 * light. Aurora and Neon drift slowly unless Reduce Motion is on or the motion profile is Calm.
 */
@Composable
fun Modifier.openCodeBackdrop(): Modifier {
    val colors = OpenCodeTheme.colors
    val style = OpenCodeTheme.style.style
    val reduceMotion = rememberReduceMotion()
    val profile = rememberMotionProfile()
    if (!style.hasBackdrop) return drawBehind { drawRect(colors.canvas) }
    val drift = style.ambientDrift && !reduceMotion && profile != MotionProfile.Calm
    val phase = if (drift) {
        val transition = rememberInfiniteTransition(label = "backdropDrift")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(BACKDROP_DRIFT_MILLIS, easing = LinearEasing), RepeatMode.Restart),
            label = "backdropPhase",
        ).value
    } else {
        0.125f
    }
    return drawBehind { drawOpenCodeStyleBackdrop(style, colors, phase) }
}

/** The same backdrop for a fixed [style] and palette, for style previews. */
fun Modifier.openCodeStyleBackdrop(style: AppearanceStyle, colors: OpenCodeColors, shape: Shape): Modifier =
    clip(shape).drawBehind { drawOpenCodeStyleBackdrop(style, colors, phase = 0.125f) }

/** Draws the style's ambient light over the canvas colour. [phase] in `0..1` moves the blooms. */
fun DrawScope.drawOpenCodeStyleBackdrop(
    style: AppearanceStyle,
    colors: OpenCodeColors,
    phase: Float = 0.125f,
) {
    drawRect(colors.canvas)
    if (!style.hasBackdrop) return
    val width = size.width
    val height = size.height
    val reach = max(width, height)
    val dark = colors.isDark
    val link = colors.link
    val keyword = colors.variant.syntaxKeyword.color
    // Palettes whose accent is a near-neutral (OpenCode's #DBDBDB) would bloom grey fog; the
    // link and keyword tokens carry the hue instead.
    val primary = if (colors.accent.chroma() >= 0.16f) colors.accent else if (link.chroma() >= keyword.chroma()) link else keyword
    val secondary = when {
        link != primary && link.chroma() >= 0.08f -> link
        keyword != primary -> keyword
        else -> colors.accent
    }
    val angle = phase * 2f * PI.toFloat()
    val dx = sin(angle) * 0.06f
    val dy = cos(angle) * 0.045f

    fun bloom(color: Color, alpha: Float, cx: Float, cy: Float, radius: Float) {
        if (alpha <= 0f) return
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = alpha),
                    color.copy(alpha = alpha * 0.42f),
                    Color.Transparent,
                ),
                center = Offset(width * cx, height * cy),
                radius = reach * radius,
            ),
        )
    }

    when (style) {
        AppearanceStyle.Classic -> Unit
        AppearanceStyle.Aurora -> {
            val strength = if (dark) 1f else 0.72f
            bloom(primary, 0.24f * strength, 0.88f + dx, 0.06f + dy, 0.78f)
            bloom(secondary, 0.15f * strength, 0.06f - dx, 0.80f - dy, 0.70f)
            if (keyword != primary && keyword != secondary) {
                bloom(keyword, 0.10f * strength, 0.22f + dx * 0.6f, 0.18f + dy * 0.6f, 0.52f)
            }
            bloom(primary, 0.10f * strength, 0.5f - dx * 0.5f, 0.42f + dy * 0.5f, 0.60f)
            drawRect(
                Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (dark) 0.03f else 0.22f), Color.Transparent),
                    endY = height * 0.42f,
                ),
            )
        }
        AppearanceStyle.Glass -> {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.07f else 0.55f),
                    0.28f to primary.copy(alpha = if (dark) 0.06f else 0.035f),
                    1f to Color.Transparent,
                ),
            )
            bloom(primary, if (dark) 0.10f else 0.06f, 0.94f, -0.02f, 0.62f)
            bloom(secondary, if (dark) 0.07f else 0.04f, 0.04f, 1.02f, 0.55f)
        }
        AppearanceStyle.Terminal -> {
            drawRect(
                Brush.verticalGradient(
                    colors = listOf(colors.accent.copy(alpha = if (dark) 0.075f else 0.045f), Color.Transparent),
                    endY = height * 0.34f,
                ),
            )
            val line = colors.border.copy(alpha = colors.border.alpha * 0.35f)
            if (line.alpha > 0f) {
                val step = 28.dp.toPx()
                var x = step
                while (x < width) {
                    drawLine(line, Offset(x, 0f), Offset(x, height), strokeWidth = 1f)
                    x += step
                }
            }
        }
        AppearanceStyle.Neon -> {
            val strength = if (dark) 1f else 0.5f
            bloom(primary, 0.32f * strength, 0.90f + dx, 0.02f + dy, 0.64f)
            bloom(secondary, 0.24f * strength, 0.08f - dx, 0.95f - dy, 0.60f)
            if (keyword != primary && keyword != secondary) {
                bloom(keyword, 0.11f * strength, 0.14f + dx, 0.18f, 0.38f)
            }
            bloom(primary, 0.09f * strength, 0.55f - dx * 0.5f, 0.52f + dy * 0.5f, 0.46f)
        }
    }
}

private fun Color.chroma(): Float = maxOf(red, green, blue) - minOf(red, green, blue)
