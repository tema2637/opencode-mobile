package ai.opencode.core.ui

import ai.opencode.core.motion.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor

/**
 * Eases the semantic colours from the previous theme to [target] over the appearance cross-fade,
 * continuing from wherever an interrupted change was. The first composition starts settled.
 */
@Composable
internal fun rememberAnimatedOpenCodeColors(target: OpenCodeColors): OpenCodeColors {
    var current by remember { mutableStateOf(target) }
    var start by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target === current) return@LaunchedEffect
        start = lerpOpenCodeColors(start, current, progress.value)
        current = target
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = Motion.millis(ThemePalette.THEME_CHANGE_CROSSFADE_SECONDS),
                easing = Motion.EaseOut,
            ),
        )
    }
    val fraction = progress.value
    if (fraction >= 1f) return current
    return lerpOpenCodeColors(start, current, fraction)
}

/** Component-wise colour blend between two resolved palettes; structure comes from [b]. */
internal fun lerpOpenCodeColors(a: OpenCodeColors, b: OpenCodeColors, t: Float): OpenCodeColors {
    if (t <= 0f) return a
    if (t >= 1f) return b
    fun blend(x: Color, y: Color): Color = lerpColor(x, y, t)
    return OpenCodeColors(
        theme = b.theme,
        isDark = b.isDark,
        highContrast = b.highContrast,
        strongBorders = b.strongBorders,
        variant = b.variant,
        canvas = blend(a.canvas, b.canvas),
        groupedCanvas = blend(a.groupedCanvas, b.groupedCanvas),
        groupedCard = blend(a.groupedCard, b.groupedCard),
        codeBand = blend(a.codeBand, b.codeBand),
        userBubble = blend(a.userBubble, b.userBubble),
        inlineCodeFill = blend(a.inlineCodeFill, b.inlineCodeFill),
        text = blend(a.text, b.text),
        strongText = blend(a.strongText, b.strongText),
        secondaryText = blend(a.secondaryText, b.secondaryText),
        tertiaryText = blend(a.tertiaryText, b.tertiaryText),
        defaultBodyText = blend(a.defaultBodyText, b.defaultBodyText),
        border = blend(a.border, b.border),
        accent = blend(a.accent, b.accent),
        sendButtonBackground = blend(a.sendButtonBackground, b.sendButtonBackground),
        sendButtonForeground = blend(a.sendButtonForeground, b.sendButtonForeground),
        link = blend(a.link, b.link),
        signal = blend(a.signal, b.signal),
        selection = blend(a.selection, b.selection),
        onSelection = blend(a.onSelection, b.onSelection),
        focusRing = blend(a.focusRing, b.focusRing),
        rowDivider = blend(a.rowDivider, b.rowDivider),
        syntaxKeyword = blend(a.syntaxKeyword, b.syntaxKeyword),
        syntaxString = blend(a.syntaxString, b.syntaxString),
        syntaxNumber = blend(a.syntaxNumber, b.syntaxNumber),
        syntaxComment = blend(a.syntaxComment, b.syntaxComment),
        syntaxType = blend(a.syntaxType, b.syntaxType),
        diffAddedFill = blend(a.diffAddedFill, b.diffAddedFill),
        diffRemovedFill = blend(a.diffRemovedFill, b.diffRemovedFill),
        diffAddedText = blend(a.diffAddedText, b.diffAddedText),
        diffRemovedText = blend(a.diffRemovedText, b.diffRemovedText),
        destructive = blend(a.destructive, b.destructive),
        danger = blend(a.danger, b.danger),
        warning = blend(a.warning, b.warning),
        bodyTextResolver = { tone -> blend(a.bodyText(tone), b.bodyText(tone)) },
    )
}
