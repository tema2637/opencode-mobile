package ai.opencode.core.ui

import ai.opencode.core.sharing.SharedKey

/**
 * Settings → Appearance's persisted choices, same names and defaults. Mutate only from the Settings
 * reducer.
 */
object ThemeSharedKeys {
    /** The chosen theme; [AppTheme.OpenCode] (the desktop brand palette) by default on this branch. */
    val appTheme = SharedKey.appStorage("appearance-theme", AppTheme.OpenCode)

    /** System / Light / Dark override; [AppearanceColorScheme.System] by default. */
    val appearanceColorScheme = SharedKey.appStorage("appearance-color-scheme", AppearanceColorScheme.System)

    /** The surface finish layered over the theme; [AppearanceStyle.Classic] by default. */
    val appearanceStyle = SharedKey.appStorage("appearance-style", AppearanceStyle.Classic)

    /** Aurora's backdrop variant, remembered per style. */
    val appearanceBackdropAurora = SharedKey.appStorage("appearance-backdrop-aurora", AppearanceBackdrop.Ribbons)

    /** Glass's backdrop variant, remembered per style. */
    val appearanceBackdropGlass = SharedKey.appStorage("appearance-backdrop-glass", AppearanceBackdrop.Caustics)

    /** Terminal's backdrop variant, remembered per style. */
    val appearanceBackdropTerminal = SharedKey.appStorage("appearance-backdrop-terminal", AppearanceBackdrop.Trace)

    /** Neon's backdrop variant, remembered per style. */
    val appearanceBackdropNeon = SharedKey.appStorage("appearance-backdrop-neon", AppearanceBackdrop.Fibers)
    val backdropIntensity = SharedKey.appStorage("appearance-backdrop-intensity", 100)
    val backdropSpeed = SharedKey.appStorage("appearance-backdrop-speed", 100)
    private val obsidian = SharedKey.appStorage("appearance-backdrop-obsidian", AppearanceBackdrop.Graphite)
    private val paper = SharedKey.appStorage("appearance-backdrop-paper", AppearanceBackdrop.Vellum)
    private val cosmos = SharedKey.appStorage("appearance-backdrop-cosmos", AppearanceBackdrop.Stardust)

    /** The backdrop variant key for [style]; null for [AppearanceStyle.Classic], which is flat. */
    fun appearanceBackdrop(style: AppearanceStyle): SharedKey<AppearanceBackdrop>? = when (style) {
        AppearanceStyle.Classic -> null
        AppearanceStyle.Aurora -> appearanceBackdropAurora
        AppearanceStyle.Glass -> appearanceBackdropGlass
        AppearanceStyle.Terminal -> appearanceBackdropTerminal
        AppearanceStyle.Neon -> appearanceBackdropNeon
        AppearanceStyle.Obsidian -> obsidian
        AppearanceStyle.Paper -> paper
        AppearanceStyle.Cosmos -> cosmos
    }
}
