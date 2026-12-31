@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ai.opencode.feature.session

import ai.opencode.core.R as CoreR
import ai.opencode.core.ui.OpenCodeColors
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

@Composable
private fun DraftHeroLockup(tokens: OpenCodeStyleTokens, colors: OpenCodeColors) {
    val wordmark = if (colors.isDark) CoreR.drawable.kaleido_wordmark_night else CoreR.drawable.kaleido_wordmark
    Box(
        modifier = Modifier.drawBehind {
            if (!tokens.hasGlow) return@drawBehind
            val radius = size.width * 0.78f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tokens.glow.copy(alpha = tokens.glowAlpha * 0.45f), tokens.glow.copy(alpha = 0f)),
                    center = center,
                    radius = radius,
                ),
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
                    .size(64.dp)
                    .then(
                        if (tokens.style.hasBackdrop) Modifier.border(1.dp, tokens.borderBrush, tokens.cardShape)
                        else Modifier.border(1.dp, colors.border, RoundedCornerShape(14.dp)),
                    ),
            )
            Image(
                painter = painterResource(wordmark),
                contentDescription = null,
                modifier = Modifier.width(224.dp).height(56.dp),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
