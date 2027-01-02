package ai.opencode.core.ui

import ai.opencode.core.R
import ai.opencode.core.strings.localized
import androidx.annotation.StringRes
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The surface finish layered over the colour theme. Every style works with every [AppTheme]; the
 * theme keeps deciding the palette, the style decides the window backdrop, corner radii, card
 * fills, edge light and how much glow the accent gets.
 */
@Serializable
enum class AppearanceStyle(
    val rawValue: String,
    @StringRes private val titleRes: Int,
    @StringRes private val summaryRes: Int,
) {
    /** The desktop look: flat surfaces, hairline borders, small radii. */
    @SerialName("classic")
    Classic("classic", R.string.core_appearance_style_classic_title, R.string.core_appearance_style_classic_summary),

    /** Soft colour blooms behind the canvas, rounder cards and a gentle drift. */
    @SerialName("aurora")
    Aurora("aurora", R.string.core_appearance_style_aurora_title, R.string.core_appearance_style_aurora_summary),

    /** Translucent cards with a lit edge and airy corners. */
    @SerialName("glass")
    Glass("glass", R.string.core_appearance_style_glass_title, R.string.core_appearance_style_glass_summary),

    /** Sharp corners and a quiet monochrome frame. */
    @SerialName("terminal")
    Terminal("terminal", R.string.core_appearance_style_terminal_title, R.string.core_appearance_style_terminal_summary),

    /** Accent glow over deep surfaces with crisp light edges. */
    @SerialName("neon")
    Neon("neon", R.string.core_appearance_style_neon_title, R.string.core_appearance_style_neon_summary),
    @SerialName("obsidian")
    Obsidian("obsidian", R.string.core_appearance_style_obsidian_title, R.string.core_appearance_style_obsidian_summary),
    @SerialName("paper")
    Paper("paper", R.string.core_appearance_style_paper_title, R.string.core_appearance_style_paper_summary),
    @SerialName("cosmos")
    Cosmos("cosmos", R.string.core_appearance_style_cosmos_title, R.string.core_appearance_style_cosmos_summary),
    ;

    val title: String get() = localized(titleRes)

    val summary: String get() = localized(summaryRes)

    /** True for styles that paint more than the flat canvas colour. */
    val hasBackdrop: Boolean get() = this != Classic

    companion object {
        fun fromRawValue(rawValue: String): AppearanceStyle? = entries.firstOrNull { it.rawValue == rawValue }
    }
}

/** The resolved Style-pack tokens for the current theme, mode and style. Read via `OpenCodeTheme.style`. */
@Immutable
class OpenCodeStyleTokens(
    val style: AppearanceStyle,
    /** Material's shape scale for this style (dialogs, menus, fields, sheets). */
    val shapes: Shapes,
    val cardShape: RoundedCornerShape,
    /** Corner radius of a grouped settings card's outer rows. */
    val cardCorner: Dp,
    val bubbleShape: RoundedCornerShape,
    val controlShape: RoundedCornerShape,
    val panelShape: RoundedCornerShape,
    val sheetShape: RoundedCornerShape,
    /**
     * The style's hue: the theme accent when it carries colour, else the palette's link blue (or
     * its syntax keyword when the link is grey). Classic and Terminal keep the plain theme accent.
     */
    val accentTint: Color,
    /** Cards and grouped rows: opaque on Classic and Terminal, tinted or translucent on the rest. */
    val cardFill: Color,
    /** The cards' hairline: a solid border or a lit gradient. */
    val borderBrush: Brush,
    /** Accent colour for glows, or [Color.Transparent] when the style has none. */
    val glow: Color,
    /** 0 when the style has no glow. */
    val glowAlpha: Float,
    /** The user bubble's fill. */
    val bubbleFill: Color,
    /** Scales the transcript's bubble corner radius. */
    val bubbleRadiusScale: Float,
    /** Whether user bubbles carry a lit hairline from [borderBrush]. */
    val bubbleOutline: Boolean,
) {
    val hasGlow: Boolean get() = glowAlpha > 0f
    val composerCorner: Dp get() = if (style == AppearanceStyle.Classic) 12.dp else cardCorner

    companion object {
        fun resolve(style: AppearanceStyle, colors: OpenCodeColors): OpenCodeStyleTokens {
            val dark = colors.isDark
            val accent = colors.accent
            val hue = styleAccent(colors)
            val border = colors.border
            val lit = if (dark) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.80f)
            return when (style) {
                AppearanceStyle.Classic -> OpenCodeStyleTokens(
                    style = style,
                    shapes = materialShapes(scale = 1f, sheet = OpenCodeRadius.sheet),
                    cardShape = RoundedCornerShape(OpenCodeRadius.card),
                    cardCorner = OpenCodeRadius.card,
                    bubbleShape = RoundedCornerShape(OpenCodeRadius.card),
                    controlShape = RoundedCornerShape(OpenCodeRadius.control),
                    panelShape = RoundedCornerShape(OpenCodeRadius.panel),
                    sheetShape = RoundedCornerShape(OpenCodeRadius.sheet),
                    accentTint = accent,
                    cardFill = colors.groupedCard,
                    borderBrush = Brush.linearGradient(listOf(border, border)),
                    glow = Color.Transparent,
                    glowAlpha = 0f,
                    bubbleFill = colors.userBubble,
                    bubbleRadiusScale = 1f,
                    bubbleOutline = false,
                )
                AppearanceStyle.Aurora -> OpenCodeStyleTokens(
                    style = style,
                    shapes = materialShapes(scale = 1.35f, sheet = 20.dp),
                    cardShape = RoundedCornerShape(14.dp),
                    cardCorner = 14.dp,
                    bubbleShape = RoundedCornerShape(16.dp),
                    controlShape = RoundedCornerShape(12.dp),
                    panelShape = RoundedCornerShape(16.dp),
                    sheetShape = RoundedCornerShape(20.dp),
                    accentTint = hue,
                    cardFill = lerp(colors.groupedCard, hue, if (dark) 0.06f else 0.04f),
                    borderBrush = Brush.linearGradient(
                        listOf(
                            hue.copy(alpha = if (dark) 0.46f else 0.34f),
                            border,
                            colors.syntaxKeyword.copy(alpha = if (dark) 0.24f else 0.14f),
                        ),
                    ),
                    glow = hue,
                    glowAlpha = if (dark) 0.26f else 0.16f,
                    bubbleFill = lerp(colors.userBubble, hue, if (dark) 0.12f else 0.07f),
                    bubbleRadiusScale = 1.5f,
                    bubbleOutline = true,
                )
                AppearanceStyle.Glass -> OpenCodeStyleTokens(
                    style = style,
                    shapes = materialShapes(scale = 1.5f, sheet = 24.dp),
                    cardShape = RoundedCornerShape(16.dp),
                    cardCorner = 16.dp,
                    bubbleShape = RoundedCornerShape(18.dp),
                    controlShape = RoundedCornerShape(13.dp),
                    panelShape = RoundedCornerShape(18.dp),
                    sheetShape = RoundedCornerShape(24.dp),
                    accentTint = hue,
                    cardFill = lerp(colors.groupedCard, hue, if (dark) 0.10f else 0.07f).copy(alpha = if (dark) 0.62f else 0.72f),
                    borderBrush = Brush.linearGradient(
                        listOf(
                            lerp(hue, Color.White, if (dark) 0.35f else 0.55f).copy(alpha = if (dark) 0.55f else 0.60f),
                            border.copy(alpha = 0.7f),
                            lit.copy(alpha = if (dark) 0.16f else 0.35f),
                        ),
                    ),
                    glow = hue,
                    glowAlpha = if (dark) 0.34f else 0.18f,
                    bubbleFill = lerp(colors.userBubble, hue, if (dark) 0.12f else 0.08f).copy(alpha = if (dark) 0.66f else 0.78f),
                    bubbleRadiusScale = 1.7f,
                    bubbleOutline = true,
                )
                AppearanceStyle.Terminal -> OpenCodeStyleTokens(
                    style = style,
                    shapes = materialShapes(scale = 0.35f, sheet = 8.dp),
                    cardShape = RoundedCornerShape(4.dp),
                    cardCorner = 4.dp,
                    bubbleShape = RoundedCornerShape(4.dp),
                    controlShape = RoundedCornerShape(4.dp),
                    panelShape = RoundedCornerShape(6.dp),
                    sheetShape = RoundedCornerShape(8.dp),
                    accentTint = accent,
                    cardFill = colors.groupedCard,
                    borderBrush = Brush.linearGradient(listOf(border, accent.copy(alpha = 0.28f))),
                    glow = Color.Transparent,
                    glowAlpha = 0f,
                    bubbleFill = lerp(colors.userBubble, colors.syntaxString, 0.055f),
                    bubbleRadiusScale = 0.4f,
                    bubbleOutline = true,
                )
                AppearanceStyle.Neon -> OpenCodeStyleTokens(
                    style = style,
                    shapes = materialShapes(scale = 1.15f, sheet = 20.dp),
                    cardShape = RoundedCornerShape(12.dp),
                    cardCorner = 12.dp,
                    bubbleShape = RoundedCornerShape(14.dp),
                    controlShape = RoundedCornerShape(10.dp),
                    panelShape = RoundedCornerShape(16.dp),
                    sheetShape = RoundedCornerShape(20.dp),
                    accentTint = hue,
                    cardFill = lerp(colors.groupedCard, hue, if (dark) 0.08f else 0.04f),
                    borderBrush = Brush.linearGradient(
                        listOf(
                            hue.copy(alpha = if (dark) 0.70f else 0.50f),
                            border.copy(alpha = 0.8f),
                            colors.syntaxKeyword.copy(alpha = if (dark) 0.45f else 0.30f),
                        ),
                    ),
                    glow = hue,
                    glowAlpha = if (dark) 0.55f else 0.26f,
                    bubbleFill = lerp(colors.userBubble, hue, if (dark) 0.16f else 0.08f),
                    bubbleRadiusScale = 1.3f,
                    bubbleOutline = true,
                )
                AppearanceStyle.Obsidian, AppearanceStyle.Paper, AppearanceStyle.Cosmos -> {
                    val space = style == AppearanceStyle.Cosmos
                    val paper = style == AppearanceStyle.Paper
                    val corner = if (space) 18.dp else if (paper) 6.dp else 10.dp
                    val tint = when {
                        paper -> lerp(Color(0xFFC99555), hue, 0.35f)
                        space -> lerp(hue, Color(0xFF9882FF), 0.35f)
                        else -> lerp(hue, Color(0xFF9FAEBD), 0.76f)
                    }
                    val fill = if (!paper && !space && dark) Color(0xFF0D1014) else colors.groupedCard
                    OpenCodeStyleTokens(
                        style = style,
                        shapes = materialShapes(corner.value / 12f, corner + 4.dp),
                        cardShape = RoundedCornerShape(corner), cardCorner = corner,
                        bubbleShape = RoundedCornerShape(corner), controlShape = RoundedCornerShape(corner * 0.75f),
                        panelShape = RoundedCornerShape(corner), sheetShape = RoundedCornerShape(corner + 4.dp),
                        accentTint = tint, cardFill = lerp(fill, tint, if (paper) 0.09f else 0.05f),
                        borderBrush = Brush.linearGradient(listOf(tint.copy(alpha = if (paper) 0.3f else 0.56f), border, if (space) hue.copy(alpha = 0.4f) else border)),
                        glow = tint, glowAlpha = if (space) 0.32f else 0f,
                        bubbleFill = lerp(colors.userBubble, tint, if (space) 0.16f else 0.10f),
                        bubbleRadiusScale = corner.value / 12f, bubbleOutline = true,
                    )
                }
            }
        }

        private fun styleAccent(colors: OpenCodeColors): Color {
            val accent = colors.accent
            if (accent.chroma() >= 0.16f) return accent
            val link = colors.link
            return if (link.chroma() >= 0.16f) link else colors.variant.syntaxKeyword.color
        }

        private fun materialShapes(scale: Float, sheet: Dp): Shapes {
            fun radius(dp: Dp): CornerBasedShape = RoundedCornerShape(dp * scale)
            return Shapes(
                extraSmall = radius(OpenCodeRadius.sm),
                small = radius(OpenCodeRadius.sm),
                medium = radius(OpenCodeRadius.fill),
                large = radius(OpenCodeRadius.card),
                extraLarge = RoundedCornerShape(sheet),
            )
        }
    }
}

val LocalOpenCodeStyle = staticCompositionLocalOf<OpenCodeStyleTokens?> { null }
