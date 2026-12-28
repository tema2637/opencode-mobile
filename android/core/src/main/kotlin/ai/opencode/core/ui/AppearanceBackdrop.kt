package ai.opencode.core.ui

import ai.opencode.core.R
import ai.opencode.core.strings.localized
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The AGSL backdrop drawn over an [AppearanceStyle]'s blooms. Every style with a backdrop offers
 * its own four; the first entry of a style is its default. Each style remembers its choice in
 * [ThemeSharedKeys].
 */
@Serializable
enum class AppearanceBackdrop(
    val rawValue: String,
    val style: AppearanceStyle,
    @StringRes private val titleRes: Int,
    /** Peak emission multiplier for the light theme's multiply tint. */
    val lightGain: Float,
) {
    @SerialName("ribbons")
    Ribbons("ribbons", AppearanceStyle.Aurora, R.string.core_backdrop_ribbons, 1.45f),

    @SerialName("veil")
    Veil("veil", AppearanceStyle.Aurora, R.string.core_backdrop_veil, 2.4f),

    @SerialName("ripples")
    Ripples("ripples", AppearanceStyle.Aurora, R.string.core_backdrop_ripples, 0.8f),

    @SerialName("halo")
    Halo("halo", AppearanceStyle.Aurora, R.string.core_backdrop_halo, 1.6f),

    @SerialName("caustics")
    Caustics("caustics", AppearanceStyle.Glass, R.string.core_backdrop_caustics, 0.95f),

    @SerialName("prism")
    Prism("prism", AppearanceStyle.Glass, R.string.core_backdrop_prism, 1.3f),

    @SerialName("bokeh")
    Bokeh("bokeh", AppearanceStyle.Glass, R.string.core_backdrop_bokeh, 1.25f),

    @SerialName("facets")
    Facets("facets", AppearanceStyle.Glass, R.string.core_backdrop_facets, 1.5f),

    @SerialName("trace")
    Trace("trace", AppearanceStyle.Terminal, R.string.core_backdrop_trace, 3.2f),

    @SerialName("rain")
    Rain("rain", AppearanceStyle.Terminal, R.string.core_backdrop_rain, 4.2f),

    @SerialName("circuit")
    Circuit("circuit", AppearanceStyle.Terminal, R.string.core_backdrop_circuit, 4.0f),

    @SerialName("radar")
    Radar("radar", AppearanceStyle.Terminal, R.string.core_backdrop_radar, 3.2f),

    @SerialName("fibers")
    Fibers("fibers", AppearanceStyle.Neon, R.string.core_backdrop_fibers, 1.2f),

    @SerialName("grid")
    Grid("grid", AppearanceStyle.Neon, R.string.core_backdrop_grid, 0.5f),

    @SerialName("tunnel")
    Tunnel("tunnel", AppearanceStyle.Neon, R.string.core_backdrop_tunnel, 2.2f),

    @SerialName("bolt")
    Bolt("bolt", AppearanceStyle.Neon, R.string.core_backdrop_bolt, 1.4f),
    ;

    val title: String get() = localized(titleRes)

    companion object {
        fun entriesOf(style: AppearanceStyle): List<AppearanceBackdrop> = entries.filter { it.style == style }

        /** The style's default variant, or null for [AppearanceStyle.Classic]. */
        fun defaultFor(style: AppearanceStyle): AppearanceBackdrop? = entries.firstOrNull { it.style == style }
    }
}

/** The active [AppearanceBackdrop] variant, provided by [OpenCodeTheme]; null on Classic. */
val LocalOpenCodeBackdropVariant = staticCompositionLocalOf<AppearanceBackdrop?> { null }
