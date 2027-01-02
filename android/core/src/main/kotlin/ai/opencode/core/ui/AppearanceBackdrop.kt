package ai.opencode.core.ui

import ai.opencode.core.R
import ai.opencode.core.strings.localized
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The AGSL backdrop drawn over an [AppearanceStyle]'s blooms.
 * The first entry of a style is its default. Each style remembers its choice in
 * [ThemeSharedKeys].
 */
@Serializable
enum class AppearanceBackdrop(
    val rawValue: String,
    val style: AppearanceStyle,
    @StringRes private val titleRes: Int,
    /** Peak emission multiplier for the light theme's multiply tint. */
    val lightGain: Float,
    val shaderMode: Float = 0f,
) {
    @SerialName("ribbons")
    Ribbons("ribbons", AppearanceStyle.Aurora, R.string.core_backdrop_ribbons, 0.85f),

    @SerialName("veil")
    Veil("veil", AppearanceStyle.Aurora, R.string.core_backdrop_veil, 1.45f),

    @SerialName("ripples")
    Ripples("ripples", AppearanceStyle.Aurora, R.string.core_backdrop_ripples, 0.55f),

    @SerialName("halo")
    Halo("halo", AppearanceStyle.Aurora, R.string.core_backdrop_halo, 1.0f),

    @SerialName("borealis")
    Borealis("borealis", AppearanceStyle.Aurora, R.string.core_backdrop_borealis, 1.2f),

    @SerialName("bloom")
    Bloom("bloom", AppearanceStyle.Aurora, R.string.core_backdrop_bloom, 1.2f),

    @SerialName("nebula")
    Nebula("nebula", AppearanceStyle.Aurora, R.string.core_backdrop_nebula, 1.1f),

    @SerialName("tide")
    Tide("tide", AppearanceStyle.Aurora, R.string.core_backdrop_tide, 1.2f),

    @SerialName("caustics")
    Caustics("caustics", AppearanceStyle.Glass, R.string.core_backdrop_caustics, 0.75f),

    @SerialName("prism")
    Prism("prism", AppearanceStyle.Glass, R.string.core_backdrop_prism, 0.9f),

    @SerialName("bokeh")
    Bokeh("bokeh", AppearanceStyle.Glass, R.string.core_backdrop_bokeh, 0.9f),

    @SerialName("facets")
    Facets("facets", AppearanceStyle.Glass, R.string.core_backdrop_facets, 1.0f),

    @SerialName("shards")
    Shards("shards", AppearanceStyle.Glass, R.string.core_backdrop_shards, 1.3f),

    @SerialName("flutes")
    Flutes("flutes", AppearanceStyle.Glass, R.string.core_backdrop_flutes, 1.1f),

    @SerialName("lens")
    Lens("lens", AppearanceStyle.Glass, R.string.core_backdrop_lens, 1.2f),

    @SerialName("frost")
    Frost("frost", AppearanceStyle.Glass, R.string.core_backdrop_frost, 1.2f),

    @SerialName("trace")
    Trace("trace", AppearanceStyle.Terminal, R.string.core_backdrop_trace, 1.8f),

    @SerialName("rain")
    Rain("rain", AppearanceStyle.Terminal, R.string.core_backdrop_rain, 2.2f),
    @SerialName("cascade")
    Cascade("cascade", AppearanceStyle.Terminal, R.string.core_backdrop_cascade, 1.45f),
    @SerialName("binary")
    Binary("binary", AppearanceStyle.Terminal, R.string.core_backdrop_binary, 1.65f, 1f),
    @SerialName("jade")
    Jade("jade", AppearanceStyle.Terminal, R.string.core_backdrop_jade, 1.45f, 2f),
    @SerialName("drizzle")
    Drizzle("drizzle", AppearanceStyle.Terminal, R.string.core_backdrop_drizzle, 1.75f, 3f),

    @SerialName("circuit")
    Circuit("circuit", AppearanceStyle.Terminal, R.string.core_backdrop_circuit, 2.0f),

    @SerialName("radar")
    Radar("radar", AppearanceStyle.Terminal, R.string.core_backdrop_radar, 1.8f),

    @SerialName("scope")
    Scope("scope", AppearanceStyle.Terminal, R.string.core_backdrop_scope, 2.0f),

    @SerialName("scan")
    Scan("scan", AppearanceStyle.Terminal, R.string.core_backdrop_scan, 2.0f),

    @SerialName("baud")
    Baud("baud", AppearanceStyle.Terminal, R.string.core_backdrop_baud, 2.0f),

    @SerialName("prompt")
    Prompt("prompt", AppearanceStyle.Terminal, R.string.core_backdrop_prompt, 2.2f),

    @SerialName("fibers")
    Fibers("fibers", AppearanceStyle.Neon, R.string.core_backdrop_fibers, 0.85f),

    @SerialName("grid")
    Grid("grid", AppearanceStyle.Neon, R.string.core_backdrop_grid, 0.35f),

    @SerialName("tunnel")
    Tunnel("tunnel", AppearanceStyle.Neon, R.string.core_backdrop_tunnel, 1.2f),

    @SerialName("bolt")
    Bolt("bolt", AppearanceStyle.Neon, R.string.core_backdrop_bolt, 0.9f),

    @SerialName("vortex")
    Vortex("vortex", AppearanceStyle.Neon, R.string.core_backdrop_vortex, 1.0f),

    @SerialName("hex")
    Hex("hex", AppearanceStyle.Neon, R.string.core_backdrop_hex, 0.6f),

    @SerialName("beam")
    Beam("beam", AppearanceStyle.Neon, R.string.core_backdrop_beam, 1.0f),

    @SerialName("pulse")
    Pulse("pulse", AppearanceStyle.Neon, R.string.core_backdrop_pulse, 0.85f),
    @SerialName("graphite")
    Graphite("graphite", AppearanceStyle.Obsidian, R.string.core_backdrop_graphite, 1.1f),
    @SerialName("silver")
    Silver("silver", AppearanceStyle.Obsidian, R.string.core_backdrop_silver, 1.2f, 1f),
    @SerialName("chrome")
    Chrome("chrome", AppearanceStyle.Obsidian, R.string.core_backdrop_chrome, 1.2f, 2f),
    @SerialName("onyx")
    Onyx("onyx", AppearanceStyle.Obsidian, R.string.core_backdrop_onyx, 1.2f, 3f),
    @SerialName("carbon") Carbon("carbon", AppearanceStyle.Obsidian, R.string.core_backdrop_carbon, 1.4f, 4f),
    @SerialName("grooves") Grooves("grooves", AppearanceStyle.Obsidian, R.string.core_backdrop_grooves, 1.3f, 5f),
    @SerialName("foil") Foil("foil", AppearanceStyle.Obsidian, R.string.core_backdrop_foil, 1.2f, 6f),
    @SerialName("seam") Seam("seam", AppearanceStyle.Obsidian, R.string.core_backdrop_seam, 1.2f, 7f),
    @SerialName("vellum")
    Vellum("vellum", AppearanceStyle.Paper, R.string.core_backdrop_vellum, 1.5f),
    @SerialName("atlas")
    Atlas("atlas", AppearanceStyle.Paper, R.string.core_backdrop_atlas, 1.3f, 1f),
    @SerialName("ink")
    Ink("ink", AppearanceStyle.Paper, R.string.core_backdrop_ink, 1.3f, 2f),
    @SerialName("blueprint")
    Blueprint("blueprint", AppearanceStyle.Paper, R.string.core_backdrop_blueprint, 1.3f, 3f),
    @SerialName("dots") Dots("dots", AppearanceStyle.Paper, R.string.core_backdrop_dots, 1.4f, 4f),
    @SerialName("folds") Folds("folds", AppearanceStyle.Paper, R.string.core_backdrop_folds, 1.3f, 5f),
    @SerialName("linen") Linen("linen", AppearanceStyle.Paper, R.string.core_backdrop_linen, 1.4f, 6f),
    @SerialName("marble") Marble("marble", AppearanceStyle.Paper, R.string.core_backdrop_marble, 1.3f, 7f),
    @SerialName("stardust")
    Stardust("stardust", AppearanceStyle.Cosmos, R.string.core_backdrop_stardust, 1.25f),
    @SerialName("meteors")
    Meteors("meteors", AppearanceStyle.Cosmos, R.string.core_backdrop_meteors, 1.4f, 1f),
    @SerialName("galaxy")
    Galaxy("galaxy", AppearanceStyle.Cosmos, R.string.core_backdrop_galaxy, 1.3f, 2f),
    @SerialName("orbit")
    Orbit("orbit", AppearanceStyle.Cosmos, R.string.core_backdrop_orbit, 1.3f, 3f),
    @SerialName("eclipse") Eclipse("eclipse", AppearanceStyle.Cosmos, R.string.core_backdrop_eclipse, 1.2f, 4f),
    @SerialName("comet") Comet("comet", AppearanceStyle.Cosmos, R.string.core_backdrop_comet, 1.3f, 5f),
    @SerialName("pulsar") Pulsar("pulsar", AppearanceStyle.Cosmos, R.string.core_backdrop_pulsar, 1.3f, 6f),
    @SerialName("horizon") Horizon("horizon", AppearanceStyle.Cosmos, R.string.core_backdrop_horizon, 1.2f, 7f),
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
