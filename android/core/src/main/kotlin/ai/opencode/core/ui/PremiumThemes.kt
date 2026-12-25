package ai.opencode.core.ui

/**
 * The Signature palettes: hand-picked moods built in OKLCH and derived with the same OKLab steps
 * as the desktop themes, so every surface, hairline and prose tone stays in the theme's own hue.
 */
internal object PremiumThemes {
    private fun ok(l: Double, c: Double, h: Double, a: Double = 1.0): ThemeRGBA = ThemeRGBA.fromOklch(l, c, h, a)

    private val added = ThemeRGBA(0.2039, 0.7804, 0.349)
    private val removed = ThemeRGBA(1.0, 0.2314, 0.1882)
    private val addedInk = ThemeRGBA.fromOklch(0.45, 0.12, 150.0)
    private val removedInk = ThemeRGBA.fromOklch(0.48, 0.17, 25.0)

    private fun variant(
        dark: Boolean,
        canvas: ThemeRGBA,
        ink: ThemeRGBA,
        accent: ThemeRGBA,
        keyword: ThemeRGBA,
        string: ThemeRGBA,
        type: ThemeRGBA,
        comment: ThemeRGBA,
    ): ThemeVariant {
        fun step(fraction: Double): ThemeRGBA = canvas.mixedInOklab(ink, fraction)
        val (_, accentChroma, accentHue) = accent.oklch
        val swatchAccent = ThemeRGBA.fromOklch(if (dark) 0.78 else 0.52, accentChroma * 0.85, accentHue)
        return ThemeVariant(
            canvas = canvas,
            canvasWeak = step(if (dark) 0.055 else 0.032),
            codeBand = step(if (dark) 0.045 else 0.022),
            userBubble = step(if (dark) 0.10 else 0.055),
            surfaceStrong = step(if (dark) 0.175 else 0.115),
            text = ink,
            bodyText = canvas.mixedInOklab(ink, 0.90),
            textStrong = ink,
            textWeak = ink.withAlpha(if (dark) 0.62 else 0.64),
            textTertiary = ink.withAlpha(if (dark) 0.30 else 0.36),
            border = ink.withAlpha(if (dark) 0.24 else 0.22),
            borderStrong = ink.withAlpha(if (dark) 0.42 else 0.40),
            accent = accent,
            link = accent,
            syntaxKeyword = keyword,
            syntaxString = string,
            syntaxNumber = keyword,
            syntaxComment = comment,
            syntaxType = type,
            diffAddedFill = added.withAlpha(0.16),
            diffRemovedFill = removed.withAlpha(0.14),
            glassDiffAddedFill = added.withAlpha(0.16),
            glassDiffRemovedFill = removed.withAlpha(0.14),
            diffAddedText = if (dark) added else addedInk,
            diffRemovedText = if (dark) removed else removedInk,
            swatchCanvas = step(if (dark) 0.075 else 0.05),
            swatchRing = ink.withAlpha(0.30),
            swatchAccent = swatchAccent,
        )
    }

    val obsidian = ThemeDefinition(
        id = AppTheme.Obsidian,
        title = "Obsidian",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.007, 85.0),
            ink = ok(0.22, 0.012, 75.0),
            accent = ok(0.56, 0.150, 62.0),
            keyword = ok(0.54, 0.155, 55.0),
            string = ok(0.55, 0.110, 148.0),
            type = ok(0.52, 0.130, 262.0),
            comment = ok(0.55, 0.020, 80.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.155, 0.006, 80.0),
            ink = ok(0.93, 0.008, 85.0),
            accent = ok(0.80, 0.135, 78.0),
            keyword = ok(0.78, 0.130, 70.0),
            string = ok(0.80, 0.120, 150.0),
            type = ok(0.74, 0.110, 250.0),
            comment = ok(0.60, 0.020, 80.0),
        ),
    )

    val abyss = ThemeDefinition(
        id = AppTheme.Abyss,
        title = "Abyss",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.008, 235.0),
            ink = ok(0.22, 0.025, 255.0),
            accent = ok(0.55, 0.140, 235.0),
            keyword = ok(0.52, 0.150, 265.0),
            string = ok(0.54, 0.110, 185.0),
            type = ok(0.53, 0.130, 225.0),
            comment = ok(0.55, 0.022, 240.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.170, 0.025, 255.0),
            ink = ok(0.93, 0.012, 240.0),
            accent = ok(0.78, 0.130, 215.0),
            keyword = ok(0.76, 0.130, 210.0),
            string = ok(0.82, 0.120, 165.0),
            type = ok(0.74, 0.120, 285.0),
            comment = ok(0.60, 0.025, 250.0),
        ),
    )

    val velvet = ThemeDefinition(
        id = AppTheme.Velvet,
        title = "Velvet",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.008, 340.0),
            ink = ok(0.24, 0.025, 325.0),
            accent = ok(0.55, 0.170, 355.0),
            keyword = ok(0.53, 0.175, 350.0),
            string = ok(0.54, 0.110, 155.0),
            type = ok(0.53, 0.140, 295.0),
            comment = ok(0.56, 0.022, 335.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.165, 0.022, 320.0),
            ink = ok(0.93, 0.012, 330.0),
            accent = ok(0.75, 0.150, 350.0),
            keyword = ok(0.76, 0.150, 350.0),
            string = ok(0.80, 0.110, 155.0),
            type = ok(0.74, 0.120, 290.0),
            comment = ok(0.61, 0.025, 330.0),
        ),
    )

    val ember = ThemeDefinition(
        id = AppTheme.Ember,
        title = "Ember",
        light = variant(
            dark = false,
            canvas = ok(0.972, 0.010, 80.0),
            ink = ok(0.24, 0.016, 50.0),
            accent = ok(0.58, 0.160, 40.0),
            keyword = ok(0.55, 0.165, 35.0),
            string = ok(0.54, 0.110, 145.0),
            type = ok(0.52, 0.130, 300.0),
            comment = ok(0.56, 0.022, 60.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.155, 0.014, 45.0),
            ink = ok(0.92, 0.014, 70.0),
            accent = ok(0.74, 0.150, 48.0),
            keyword = ok(0.74, 0.150, 45.0),
            string = ok(0.80, 0.110, 140.0),
            type = ok(0.72, 0.110, 300.0),
            comment = ok(0.60, 0.020, 55.0),
        ),
    )

    val moss = ThemeDefinition(
        id = AppTheme.Moss,
        title = "Moss",
        light = variant(
            dark = false,
            canvas = ok(0.972, 0.010, 135.0),
            ink = ok(0.23, 0.020, 150.0),
            accent = ok(0.52, 0.120, 150.0),
            keyword = ok(0.50, 0.130, 150.0),
            string = ok(0.53, 0.110, 110.0),
            type = ok(0.52, 0.100, 210.0),
            comment = ok(0.55, 0.020, 145.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.165, 0.018, 150.0),
            ink = ok(0.92, 0.014, 140.0),
            accent = ok(0.78, 0.130, 135.0),
            keyword = ok(0.76, 0.120, 135.0),
            string = ok(0.82, 0.120, 100.0),
            type = ok(0.76, 0.090, 200.0),
            comment = ok(0.60, 0.020, 150.0),
        ),
    )

    val glacier = ThemeDefinition(
        id = AppTheme.Glacier,
        title = "Glacier",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.008, 225.0),
            ink = ok(0.23, 0.025, 245.0),
            accent = ok(0.58, 0.130, 235.0),
            keyword = ok(0.55, 0.150, 260.0),
            string = ok(0.54, 0.110, 190.0),
            type = ok(0.55, 0.130, 225.0),
            comment = ok(0.55, 0.020, 235.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.180, 0.022, 245.0),
            ink = ok(0.94, 0.010, 230.0),
            accent = ok(0.80, 0.110, 220.0),
            keyword = ok(0.78, 0.120, 250.0),
            string = ok(0.82, 0.100, 190.0),
            type = ok(0.80, 0.100, 220.0),
            comment = ok(0.62, 0.020, 240.0),
        ),
    )

    val porcelain = ThemeDefinition(
        id = AppTheme.Porcelain,
        title = "Porcelain",
        light = variant(
            dark = false,
            canvas = ok(0.985, 0.006, 85.0),
            ink = ok(0.21, 0.012, 60.0),
            accent = ok(0.56, 0.150, 42.0),
            keyword = ok(0.54, 0.160, 30.0),
            string = ok(0.55, 0.110, 145.0),
            type = ok(0.52, 0.130, 265.0),
            comment = ok(0.55, 0.020, 70.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.160, 0.010, 60.0),
            ink = ok(0.93, 0.010, 80.0),
            accent = ok(0.78, 0.130, 55.0),
            keyword = ok(0.76, 0.140, 45.0),
            string = ok(0.81, 0.110, 145.0),
            type = ok(0.74, 0.110, 275.0),
            comment = ok(0.61, 0.020, 70.0),
        ),
    )

    val linen = ThemeDefinition(
        id = AppTheme.Linen,
        title = "Linen",
        light = variant(
            dark = false,
            canvas = ok(0.965, 0.016, 85.0),
            ink = ok(0.24, 0.020, 65.0),
            accent = ok(0.52, 0.150, 270.0),
            keyword = ok(0.50, 0.160, 275.0),
            string = ok(0.54, 0.110, 150.0),
            type = ok(0.55, 0.130, 240.0),
            comment = ok(0.56, 0.020, 70.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.165, 0.012, 70.0),
            ink = ok(0.93, 0.012, 85.0),
            accent = ok(0.76, 0.110, 275.0),
            keyword = ok(0.75, 0.120, 280.0),
            string = ok(0.81, 0.110, 150.0),
            type = ok(0.77, 0.100, 235.0),
            comment = ok(0.61, 0.020, 75.0),
        ),
    )

    val nebula = ThemeDefinition(
        id = AppTheme.Nebula,
        title = "Nebula",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.008, 300.0),
            ink = ok(0.24, 0.030, 290.0),
            accent = ok(0.56, 0.190, 315.0),
            keyword = ok(0.53, 0.190, 310.0),
            string = ok(0.54, 0.110, 170.0),
            type = ok(0.54, 0.150, 270.0),
            comment = ok(0.56, 0.025, 295.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.155, 0.030, 285.0),
            ink = ok(0.94, 0.012, 280.0),
            accent = ok(0.75, 0.170, 320.0),
            keyword = ok(0.76, 0.160, 310.0),
            string = ok(0.82, 0.120, 170.0),
            type = ok(0.76, 0.130, 265.0),
            comment = ok(0.62, 0.030, 290.0),
        ),
    )

    val tide = ThemeDefinition(
        id = AppTheme.Tide,
        title = "Tide",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.010, 190.0),
            ink = ok(0.22, 0.025, 215.0),
            accent = ok(0.55, 0.120, 200.0),
            keyword = ok(0.52, 0.130, 205.0),
            string = ok(0.54, 0.110, 155.0),
            type = ok(0.53, 0.110, 245.0),
            comment = ok(0.55, 0.020, 205.0),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.165, 0.020, 210.0),
            ink = ok(0.93, 0.012, 200.0),
            accent = ok(0.77, 0.120, 185.0),
            keyword = ok(0.75, 0.120, 190.0),
            string = ok(0.82, 0.110, 150.0),
            type = ok(0.76, 0.100, 240.0),
            comment = ok(0.60, 0.020, 210.0),
        ),
    )

    /** The Signature palettes in picker order. */
    val all: List<ThemeDefinition> = listOf(obsidian, abyss, velvet, ember, moss, glacier, porcelain, linen, nebula, tide)
}
