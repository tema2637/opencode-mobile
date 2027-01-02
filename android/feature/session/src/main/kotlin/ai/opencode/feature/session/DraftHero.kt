@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ai.opencode.feature.session

import ai.opencode.core.R as CoreR
import ai.opencode.core.motion.AmbientClock
import ai.opencode.core.motion.MotionProfile
import ai.opencode.core.motion.MotionRole
import ai.opencode.core.motion.rememberMotionProfile
import ai.opencode.core.motion.rememberReduceMotion
import ai.opencode.core.ui.OpenCodeColors
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.PI
import kotlin.math.sin
import ai.opencode.core.ui.OpenCodeStyleTokens
import ai.opencode.core.ui.OpenCodeTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The brand lockup in a draft's empty middle: the Kaleido tile and wordmark, centred between the
 * header and the draft's project list. [SessionComposerHost.showsDraftHero] keeps it to a resting
 * draft, and the list's top bounds it from below.
 */
@Composable
internal fun KaleidoDraftHero(host: SessionComposerHost, headerHeightDp: Float, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val gap = with(density) { 16.dp.roundToPx() }
    val headerBottom = WindowInsets.statusBarsIgnoringVisibility.getTop(density) + with(density) { headerHeightDp.dp.roundToPx() }
    var originY by remember { mutableIntStateOf(0) }
    Box(modifier.onGloballyPositioned { originY = it.boundsInWindow().top.roundToInt() }) {
        if (host.showsDraftHero) {
            val colors = OpenCodeTheme.colors
            val tokens = OpenCodeTheme.style
            Layout(
                content = { DraftHeroLockup(tokens, colors) },
                modifier = Modifier.fillMaxSize().clearAndSetSemantics {},
            ) { measurables, constraints ->
                val top = headerBottom + gap
                val listTop = host.draftListTopInWindow
                val bottom = if (listTop.isFinite()) (listTop - originY).roundToInt() - gap else -1
                val available = bottom - top
                val lockup = measurables.single().measure(Constraints(maxWidth = constraints.maxWidth))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    if (available >= lockup.height) lockup.place((constraints.maxWidth - lockup.width) / 2, top + (available - lockup.height) / 2)
                }
            }
        }
    }
}

/**
 * The Kaleido tile and wordmark. It rises in once per appearance (rare: an empty draft), then the
 * tile breathes and a halo in the style's colours turns slowly behind it. Under Reduce Motion or
 * the Calm profile it rests; the breath steps at ~30 fps and stops while the app is in the back.
 */
@Composable
private fun DraftHeroLockup(tokens: OpenCodeStyleTokens, colors: OpenCodeColors) {
    val wordmark = if (colors.isDark) CoreR.drawable.kaleido_wordmark_night else CoreR.drawable.kaleido_wordmark
    val reduceMotion = rememberReduceMotion()
    val profile = rememberMotionProfile()
    val still = reduceMotion || profile == MotionProfile.Calm
    val entrance = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (entrance.value < 1f) entrance.animateTo(1f, MotionRole.Surface.animation(reduceMotion = reduceMotion))
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val breathing = !still && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(breathing) {
        if (!breathing) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 33_000_000L) {
                    last = now
                    clock.floatValue = (AmbientClock.phase(AmbientClock.mediaTime(now / 1e9), 9.0)).toFloat()
                }
            }
        }
    }
    val halo = listOf(tokens.accentTint, colors.syntaxKeyword, colors.link, tokens.accentTint)
    Box(
        modifier = Modifier
            .graphicsLayer {
                val e = entrance.value
                alpha = e
                translationY = (1f - e) * 18.dp.toPx()
                val s = 0.94f + 0.06f * e
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                if (!tokens.style.hasBackdrop) return@drawBehind
                val turn = clock.floatValue * 360f
                val radius = size.width * 0.62f
                val center = Offset(size.width / 2f, size.height * 0.34f)
                val strength = (if (tokens.hasGlow) tokens.glowAlpha else 0.18f) * entrance.value
                rotate(turn, center) {
                    drawCircle(
                        brush = Brush.sweepGradient(halo.map { it.copy(alpha = strength * 0.55f) }, center),
                        radius = radius,
                        center = center,
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, colors.canvas.copy(alpha = 0.92f)), center, radius),
                    radius = radius,
                    center = center,
                )
            },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Image(
                painter = painterResource(CoreR.drawable.kaleido_emblem),
                contentDescription = null,
                modifier = Modifier
                    .graphicsLayer {
                        val b = 1f + 0.025f * sin(clock.floatValue * 2f * PI.toFloat() * 2f)
                        scaleX = b
                        scaleY = b
                    }
                    .size(64.dp)
                    .then(
                        if (tokens.style.hasBackdrop) Modifier.border(1.dp, tokens.borderBrush, tokens.cardShape)
                        else Modifier.border(1.dp, colors.border, RoundedCornerShape(14.dp)),
                    ),
            )
            Image(
                painter = painterResource(wordmark),
                contentDescription = null,
                modifier = Modifier
                    .graphicsLayer {
                        val e = ((entrance.value - 0.25f) / 0.75f).coerceIn(0f, 1f)
                        alpha = e
                        translationY = (1f - e) * 10.dp.toPx()
                    }
                    .width(224.dp)
                    .height(56.dp),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
