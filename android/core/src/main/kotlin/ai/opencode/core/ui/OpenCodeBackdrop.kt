package ai.opencode.core.ui

import ai.opencode.core.motion.AmbientClock
import ai.opencode.core.motion.MotionProfile
import ai.opencode.core.motion.rememberMotionProfile
import ai.opencode.core.motion.rememberReduceMotion
import ai.opencode.core.sharing.shared
import android.graphics.RuntimeShader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** One full drift of the ambient blooms, slow enough to read as light rather than animation. */
private const val BACKDROP_DRIFT_SECONDS = 22.0

/** The phase a still backdrop rests at: the blooms' home before drift. */
private const val BACKDROP_REST_PHASE = 0.125f

/**
 * The drift redraws at most this often (~30 fps): the blooms move a fraction of a pixel a frame, so
 * a 60/120 Hz redraw would only burn battery.
 */
private const val BACKDROP_FRAME_NANOS = 33_000_000L

/**
 * True while a screen that covers the window is up (Settings). [openCodeBackdrop] then holds its
 * frame still, so a backdrop nobody can see stops redrawing.
 */
val LocalOpenCodeBackdropPaused = compositionLocalOf { false }

/**
 * Paints the window canvas: the theme's flat canvas, the selected [AppearanceStyle]'s blooms and
 * its [AppearanceBackdrop] shader (additive on dark themes, a multiply tint on light themes). Drift
 * holds still when Reduce Motion is on, the motion profile is Calm, the window is not in front, or
 * [LocalOpenCodeBackdropPaused] is set.
 *
 * The phase is read only in the draw phase, so the drift invalidates the draw phase instead of
 * recomposing the screen around it, and it steps at ~30 fps on the frame clock.
 */
@Composable
fun Modifier.openCodeBackdrop(still: Boolean = false): Modifier {
    val colors = OpenCodeTheme.colors
    val style = OpenCodeTheme.style.style
    val backdrop = OpenCodeTheme.backdrop
    val reduceMotion = rememberReduceMotion()
    val profile = rememberMotionProfile()
    val paused = LocalOpenCodeBackdropPaused.current
    if (!style.hasBackdrop || backdrop == null) return Modifier.drawBehind { drawRect(colors.canvas) }
    val intensity by remember { shared(ThemeSharedKeys.backdropIntensity).flow }.collectAsState()
    val speed by remember { shared(ThemeSharedKeys.backdropSpeed).flow }.collectAsState()
    if (intensity <= 0) return Modifier.drawBehind { drawRect(backdropBase(style, colors)) }
    val strength = intensity.coerceAtMost(if (colors.highContrast) 100 else 150) / 100f
    val drift = !still && speed > 0 && !reduceMotion && profile != MotionProfile.Calm && !paused
    val phase = remember { mutableFloatStateOf(BACKDROP_REST_PHASE) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(drift, resumed, speed) {
        if (!drift || !resumed) {
            if (phase.floatValue != BACKDROP_REST_PHASE) phase.floatValue = BACKDROP_REST_PHASE
            return@LaunchedEffect
        }
        val period = BACKDROP_DRIFT_SECONDS * 100 / speed.coerceAtMost(200)
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= BACKDROP_FRAME_NANOS) {
                    last = now
                    val seconds = now / 1e9
                    phase.floatValue = AmbientClock.phase(AmbientClock.mediaTime(seconds), period).toFloat()
                }
            }
        }
    }
    val cache = remember { BackdropCache() }
    val shader = remember(backdrop) { BackdropShader(backdrop) }
    return Modifier.graphicsLayer {}.drawBehind {
        val currentPhase = phase.floatValue
        drawBackdropLayers(cache.layers(style, colors, size.width, size.height, currentPhase), strength.coerceAtMost(1f))
        shader.draw(this, style, colors, currentPhase, strength)
    }
}

/**
 * The same backdrop for a fixed [style], palette and [backdrop] variant, for previews. A [live]
 * preview drifts on the window's clock while the app is in front and motion isn't reduced.
 */
@Composable
fun Modifier.openCodeStyleBackdrop(
    style: AppearanceStyle,
    colors: OpenCodeColors,
    shape: Shape,
    backdrop: AppearanceBackdrop? = null,
    live: Boolean = false,
): Modifier {
    val variant = backdrop?.takeIf { it.style == style } ?: AppearanceBackdrop.defaultFor(style)
    if (live && variant == OpenCodeTheme.backdrop && style == OpenCodeTheme.style.style) {
        return clip(shape).then(Modifier.openCodeBackdrop())
    }
    val cache = remember { BackdropCache() }
    val shader = if (style.hasBackdrop && variant != null) remember(variant) { BackdropShader(variant) } else null
    return clip(shape).drawBehind {
        val current = BACKDROP_REST_PHASE
        drawBackdropLayers(cache.layers(style, colors, size.width, size.height, current))
        shader?.draw(this, style, colors, current)
    }
}

/**
 * The window backdrop with a soft cross-fade when the style or its variant changes, so a pick in
 * Settings washes over the screen instead of cutting. Reduce Motion keeps the short fade.
 */
@Composable
fun Modifier.openCodeBackdropCrossfade(still: Boolean = false): Modifier {
    val style = OpenCodeTheme.style.style
    val backdrop = OpenCodeTheme.backdrop
    val colors = OpenCodeTheme.colors
    var previous by remember { mutableStateOf<Pair<AppearanceStyle, AppearanceBackdrop?>?>(null) }
    var shown by remember { mutableStateOf(style to backdrop) }
    val reveal = remember { androidx.compose.animation.core.Animatable(1f) }
    val reduceMotion = rememberReduceMotion()
    val intensity by remember { shared(ThemeSharedKeys.backdropIntensity).flow }.collectAsState()
    val paused = LocalOpenCodeBackdropPaused.current || intensity == 0
    LaunchedEffect(style, backdrop, paused) {
        if (paused) {
            shown = style to backdrop
            previous = null
            return@LaunchedEffect
        }
        if (shown == (style to backdrop)) return@LaunchedEffect
        previous = shown
        shown = style to backdrop
        reveal.snapTo(0f)
        reveal.animateTo(1f, ai.opencode.core.motion.MotionRole.Swap.animation(reduceMotion = reduceMotion))
        previous = null
    }
    val old = previous
    val oldCache = remember { BackdropCache() }
    val oldShader = old?.second?.let { remember(it) { BackdropShader(it) } }
    return this
        .then(Modifier.openCodeBackdrop(still))
        .drawBehind {
            if (old == null) return@drawBehind
            val fade = 1f - reveal.value
            if (fade <= 0f) return@drawBehind
            drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint().apply { alpha = fade })
            val strength = intensity.coerceIn(0, if (colors.highContrast) 100 else 150) / 100f
            drawBackdropLayers(oldCache.layers(old.first, colors, size.width, size.height, BACKDROP_REST_PHASE), strength.coerceAtMost(1f))
            oldShader?.draw(this, old.first, colors, BACKDROP_REST_PHASE, strength)
            drawContext.canvas.restore()
        }
}

/**
 * One compiled AGSL backdrop, owned by a single draw site because its uniforms are mutated
 * in the draw phase. A shader the device rejects leaves the bloom layers alone.
 */
private class BackdropShader(private val backdrop: AppearanceBackdrop) {
    private val shader: RuntimeShader? = try {
        RuntimeShader(OpenCodeBackdropShaders.source(backdrop))
    } catch (_: RuntimeException) {
        null
    }
    private val shaderBrush: ShaderBrush? = shader?.let { ShaderBrush(it) }

    fun draw(scope: DrawScope, style: AppearanceStyle, colors: OpenCodeColors, phase: Float, strength: Float = 1f) {
        val runtime = shader ?: return
        val brush = shaderBrush ?: return
        val palette = backdropPalette(colors)
        val ink = if (style == AppearanceStyle.Terminal) colors.accent else palette.primary
        val dark = colors.isDark
        val core = if (dark) hotColor(ink) else deepColor(ink)
        runtime.setFloatUniform("uRes", scope.size.width, scope.size.height, scope.density, phase)
        runtime.setFloatUniform("uColA", ink.red, ink.green, ink.blue, 1f)
        runtime.setFloatUniform("uColB", palette.secondary.red, palette.secondary.green, palette.secondary.blue, 1f)
        runtime.setFloatUniform("uColC", palette.tertiary.red, palette.tertiary.green, palette.tertiary.blue, 1f)
        runtime.setFloatUniform("uColD", core.red, core.green, core.blue, 1f)
        runtime.setFloatUniform(
            "uParams",
            if (colors.highContrast) 0.6f * strength else strength,
            if (dark) 0f else 1f,
            backdrop.lightGain,
            backdrop.shaderMode,
        )
        scope.drawRect(brush, blendMode = if (dark) BlendMode.Plus else BlendMode.Multiply)
    }
}

private class BackdropPalette(val primary: Color, val secondary: Color, val tertiary: Color)

private fun backdropPalette(colors: OpenCodeColors): BackdropPalette {
    val link = colors.link
    val keyword = colors.variant.syntaxKeyword.color
    val syntaxString = colors.variant.syntaxString.color
    // Palettes whose accent is a near-neutral (OpenCode's #DBDBDB) would bloom grey fog; the
    // link and keyword tokens carry the hue instead.
    val primary = if (colors.accent.chroma() >= 0.16f) colors.accent else if (link.chroma() >= keyword.chroma()) link else keyword
    val secondary = when {
        link != primary && link.chroma() >= 0.08f -> link
        keyword != primary -> keyword
        else -> colors.accent
    }
    val tertiary = when {
        syntaxString != primary && syntaxString != secondary -> syntaxString
        keyword != primary && keyword != secondary -> keyword
        else -> colors.variant.syntaxType.color
    }
    return BackdropPalette(primary, secondary, tertiary)
}

private fun hotColor(color: Color): Color = Color(
    red = 0.72f + 0.28f * color.red,
    green = 0.72f + 0.28f * color.green,
    blue = 0.72f + 0.28f * color.blue,
    alpha = 1f,
)

private fun deepColor(color: Color): Color = Color(
    red = color.red * 0.78f,
    green = color.green * 0.78f,
    blue = color.blue * 0.78f,
    alpha = 1f,
)

/** One painted part of the backdrop, already positioned in the draw area's pixels. */
private sealed interface BackdropLayer {
    class Solid(val color: Color) : BackdropLayer
    class Fill(val brush: Brush, val left: Float, val top: Float, val width: Float, val height: Float) : BackdropLayer
    class Fade(val brush: Brush, val height: Float) : BackdropLayer
    class Rules(val color: Color, val step: Dp) : BackdropLayer
}

private data class BackdropKey(
    val style: AppearanceStyle,
    val colors: OpenCodeColors,
    val width: Float,
    val height: Float,
    val phase: Float,
)

/** Reuses the last frame's brushes while the size, palette, style and phase are unchanged. */
private class BackdropCache {
    private var key: BackdropKey? = null
    private var layers: List<BackdropLayer> = emptyList()

    fun layers(style: AppearanceStyle, colors: OpenCodeColors, width: Float, height: Float, phase: Float): List<BackdropLayer> {
        val next = BackdropKey(style, colors, width, height, phase)
        if (next == key) return layers
        val built = buildBackdropLayers(style, colors, width, height, phase)
        key = next
        layers = built
        return built
    }
}

private fun DrawScope.drawBackdropLayers(layers: List<BackdropLayer>, strength: Float = 1f) {
    for (layer in layers) {
        when (layer) {
            is BackdropLayer.Solid -> drawRect(layer.color)
            is BackdropLayer.Fill -> drawRect(layer.brush, topLeft = Offset(layer.left, layer.top), size = Size(layer.width, layer.height), alpha = strength)
            is BackdropLayer.Fade -> drawRect(layer.brush, topLeft = Offset.Zero, size = Size(size.width, layer.height), alpha = strength)
            is BackdropLayer.Rules -> {
                val step = layer.step.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(layer.color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f, alpha = strength)
                    x += step
                }
            }
        }
    }
}

private fun backdropBase(style: AppearanceStyle, colors: OpenCodeColors) =
    if (style == AppearanceStyle.Obsidian && colors.isDark) Color.Black else colors.canvas

private fun buildBackdropLayers(
    style: AppearanceStyle,
    colors: OpenCodeColors,
    width: Float,
    height: Float,
    phase: Float,
): List<BackdropLayer> {
    val layers = ArrayList<BackdropLayer>(6)
    layers += BackdropLayer.Solid(backdropBase(style, colors))
    if (!style.hasBackdrop || width <= 0f || height <= 0f) return layers
    val reach = max(width, height)
    val dark = colors.isDark
    val keyword = colors.variant.syntaxKeyword.color
    val palette = backdropPalette(colors)
    val primary = palette.primary
    val secondary = palette.secondary
    val angle = phase * 2f * PI.toFloat()
    val dx = sin(angle) * 0.06f
    val dy = cos(angle) * 0.045f

    fun bloom(color: Color, alpha: Float, cx: Float, cy: Float, radius: Float) {
        if (alpha <= 0f) return
        val centerX = width * cx
        val centerY = height * cy
        val reachPx = reach * radius
        if (reachPx <= 0f) return
        // A bloom is transparent past its radius, so paint only the (clipped) square around that
        // circle instead of blending a full-screen quad for every bloom. The brush is anchored to
        // the square's corner to land on the same pixels.
        val left = max(0f, centerX - reachPx)
        val top = max(0f, centerY - reachPx)
        val right = min(width, centerX + reachPx)
        val bottom = min(height, centerY + reachPx)
        if (right <= left || bottom <= top) return
        layers += BackdropLayer.Fill(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.42f), Color.Transparent),
                center = Offset(centerX - left, centerY - top),
                radius = reachPx,
            ),
            left = left,
            top = top,
            width = right - left,
            height = bottom - top,
        )
    }

    when (style) {
        AppearanceStyle.Classic -> Unit
        AppearanceStyle.Obsidian -> Unit
        AppearanceStyle.Paper -> {
            val warm = androidx.compose.ui.graphics.lerp(Color(0xFFE5B574), primary, 0.35f)
            bloom(warm, if (dark) 0.09f else 0.21f, 0.25f + dx * 0.4f, 0.22f, 1.1f)
            bloom(secondary, if (dark) 0.05f else 0.08f, 0.9f, 0.92f - dy * 0.4f, 0.7f)
        }
        AppearanceStyle.Cosmos -> {
            val nebula = androidx.compose.ui.graphics.lerp(Color(0xFF7251CF), secondary, 0.45f)
            bloom(nebula, if (dark) 0.24f else 0.12f, 0.82f + dx, 0.08f + dy, 0.56f)
            bloom(primary, if (dark) 0.16f else 0.08f, 0.12f - dx, 0.84f, 0.5f)
        }
        AppearanceStyle.Aurora -> {
            val strength = if (dark) 0.55f else 0.72f
            bloom(primary, 0.24f * strength, 0.88f + dx, 0.06f + dy, 0.78f)
            bloom(secondary, 0.15f * strength, 0.06f - dx, 0.80f - dy, 0.70f)
            if (keyword != primary && keyword != secondary) {
                bloom(keyword, 0.10f * strength, 0.22f + dx * 0.6f, 0.18f + dy * 0.6f, 0.52f)
            }
            bloom(primary, 0.10f * strength, 0.5f - dx * 0.5f, 0.42f + dy * 0.5f, 0.60f)
            val fadeHeight = height * 0.42f
            layers += BackdropLayer.Fade(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (dark) 0.03f else 0.22f), Color.Transparent),
                    endY = fadeHeight,
                ),
                height = fadeHeight,
            )
        }
        AppearanceStyle.Glass -> {
            layers += BackdropLayer.Fill(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.07f else 0.55f),
                    0.28f to primary.copy(alpha = if (dark) 0.06f else 0.035f),
                    1f to Color.Transparent,
                ),
                left = 0f,
                top = 0f,
                width = width,
                height = height,
            )
            bloom(primary, if (dark) 0.055f else 0.06f, 0.94f, -0.02f, 0.62f)
            bloom(secondary, if (dark) 0.039f else 0.04f, 0.04f, 1.02f, 0.55f)
        }
        AppearanceStyle.Terminal -> {
            val fadeHeight = height * 0.34f
            layers += BackdropLayer.Fade(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.accent.copy(alpha = if (dark) 0.075f else 0.045f), Color.Transparent),
                    endY = fadeHeight,
                ),
                height = fadeHeight,
            )
            val line = colors.border.copy(alpha = colors.border.alpha * 0.35f)
            if (line.alpha > 0f) layers += BackdropLayer.Rules(line, 28.dp)
        }
        AppearanceStyle.Neon -> {
            val strength = if (dark) 0.55f else 0.5f
            bloom(primary, 0.32f * strength, 0.90f + dx, 0.02f + dy, 0.64f)
            bloom(secondary, 0.24f * strength, 0.08f - dx, 0.95f - dy, 0.60f)
            if (keyword != primary && keyword != secondary) {
                bloom(keyword, 0.11f * strength, 0.14f + dx, 0.18f, 0.38f)
            }
            bloom(primary, 0.09f * strength, 0.55f - dx * 0.5f, 0.52f + dy * 0.5f, 0.46f)
        }
    }
    return layers
}

internal fun Color.chroma(): Float = maxOf(red, green, blue) - minOf(red, green, blue)
