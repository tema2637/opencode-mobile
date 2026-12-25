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
            canvas = ok(0.975, 0.007, 85),
            ink = ok(0.22, 0.012, 75),
            accent = ok(0.56, 0.150, 62),
            keyword = ok(0.54, 0.155, 55),
            string = ok(0.55, 0.110, 148),
            type = ok(0.52, 0.130, 262),
            comment = ok(0.55, 0.020, 80),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.155, 0.006, 80),
            ink = ok(0.93, 0.008, 85),
            accent = ok(0.80, 0.135, 78),
            keyword = ok(0.78, 0.130, 70),
            string = ok(0.80, 0.120, 150),
            type = ok(0.74, 0.110, 250),
            comment = ok(0.60, 0.020, 80),
        ),
    )

    val abyss = ThemeDefinition(
        id = AppTheme.Abyss,
        title = "Abyss",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.008, 235),
            ink = ok(0.22, 0.025, 255),
            accent = ok(0.55, 0.140, 235),
            keyword = ok(0.52, 0.150, 265),
            string = ok(0.54, 0.110, 185),
            type = ok(0.53, 0.130, 225),
            comment = ok(0.55, 0.022, 240),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.170, 0.025, 255),
            ink = ok(0.93, 0.012, 240),
            accent = ok(0.78, 0.130, 215),
            keyword = ok(0.76, 0.130, 210),
            string = ok(0.82, 0.120, 165),
            type = ok(0.74, 0.120, 285),
            comment = ok(0.60, 0.025, 250),
        ),
    )

    val velvet = ThemeDefinition(
        id = AppTheme.Velvet,
        title = "Velvet",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.008, 340),
            ink = ok(0.24, 0.025, 325),
            accent = ok(0.55, 0.170, 355),
            keyword = ok(0.53, 0.175, 350),
            string = ok(0.54, 0.110, 155),
            type = ok(0.53, 0.140, 295),
            comment = ok(0.56, 0.022, 335),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.165, 0.022, 320),
            ink = ok(0.93, 0.012, 330),
            accent = ok(0.75, 0.150, 350),
            keyword = ok(0.76, 0.150, 350),
            string = ok(0.80, 0.110, 155),
            type = ok(0.74, 0.120, 290),
            comment = ok(0.61, 0.025, 330),
        ),
    )

    val ember = ThemeDefinition(
        id = AppTheme.Ember,
        title = "Ember",
        light = variant(
            dark = false,
            canvas = ok(0.972, 0.010, 80),
            ink = ok(0.24, 0.016, 50),
            accent = ok(0.58, 0.160, 40),
            keyword = ok(0.55, 0.165, 35),
            string = ok(0.54, 0.110, 145),
            type = ok(0.52, 0.130, 300),
            comment = ok(0.56, 0.022, 60),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.155, 0.014, 45),
            ink = ok(0.92, 0.014, 70),
            accent = ok(0.74, 0.150, 48),
            keyword = ok(0.74, 0.150, 45),
            string = ok(0.80, 0.110, 140),
            type = ok(0.72, 0.110, 300),
            comment = ok(0.60, 0.020, 55),
        ),
    )

    val moss = ThemeDefinition(
        id = AppTheme.Moss,
        title = "Moss",
        light = variant(
            dark = false,
            canvas = ok(0.972, 0.010, 135),
            ink = ok(0.23, 0.020, 150),
            accent = ok(0.52, 0.120, 150),
            keyword = ok(0.50, 0.130, 150),
            string = ok(0.53, 0.110, 110),
            type = ok(0.52, 0.100, 210),
            comment = ok(0.55, 0.020, 145),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.165, 0.018, 150),
            ink = ok(0.92, 0.014, 140),
            accent = ok(0.78, 0.130, 135),
            keyword = ok(0.76, 0.120, 135),
            string = ok(0.82, 0.120, 100),
            type = ok(0.76, 0.090, 200),
            comment = ok(0.60, 0.020, 150),
        ),
    )

    val glacier = ThemeDefinition(
        id = AppTheme.Glacier,
        title = "Glacier",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.008, 225),
            ink = ok(0.23, 0.025, 245),
            accent = ok(0.58, 0.130, 235),
            keyword = ok(0.55, 0.150, 260),
            string = ok(0.54, 0.110, 190),
            type = ok(0.55, 0.130, 225),
            comment = ok(0.55, 0.020, 235),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.180, 0.022, 245),
            ink = ok(0.94, 0.010, 230),
            accent = ok(0.80, 0.110, 220),
            keyword = ok(0.78, 0.120, 250),
            string = ok(0.82, 0.100, 190),
            type = ok(0.80, 0.100, 220),
            comment = ok(0.62, 0.020, 240),
        ),
    )

    val porcelain = ThemeDefinition(
        id = AppTheme.Porcelain,
        title = "Porcelain",
        light = variant(
            dark = false,
            canvas = ok(0.985, 0.006, 85),
            ink = ok(0.21, 0.012, 60),
            accent = ok(0.56, 0.150, 42),
            keyword = ok(0.54, 0.160, 30),
            string = ok(0.55, 0.110, 145),
            type = ok(0.52, 0.130, 265),
            comment = ok(0.55, 0.020, 70),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.160, 0.010, 60),
            ink = ok(0.93, 0.010, 80),
            accent = ok(0.78, 0.130, 55),
            keyword = ok(0.76, 0.140, 45),
            string = ok(0.81, 0.110, 145),
            type = ok(0.74, 0.110, 275),
            comment = ok(0.61, 0.020, 70),
        ),
    )

    val linen = ThemeDefinition(
        id = AppTheme.Linen,
        title = "Linen",
        light = variant(
            dark = false,
            canvas = ok(0.965, 0.016, 85),
            ink = ok(0.24, 0.020, 65),
            accent = ok(0.52, 0.150, 270),
            keyword = ok(0.50, 0.160, 275),
            string = ok(0.54, 0.110, 150),
            type = ok(0.55, 0.130, 240),
            comment = ok(0.56, 0.020, 70),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.165, 0.012, 70),
            ink = ok(0.93, 0.012, 85),
            accent = ok(0.76, 0.110, 275),
            keyword = ok(0.75, 0.120, 280),
            string = ok(0.81, 0.110, 150),
            type = ok(0.77, 0.100, 235),
            comment = ok(0.61, 0.020, 75),
        ),
    )

    val nebula = ThemeDefinition(
        id = AppTheme.Nebula,
        title = "Nebula",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.008, 300),
            ink = ok(0.24, 0.030, 290),
            accent = ok(0.56, 0.190, 315),
            keyword = ok(0.53, 0.190, 310),
            string = ok(0.54, 0.110, 170),
            type = ok(0.54, 0.150, 270),
            comment = ok(0.56, 0.025, 295),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.155, 0.030, 285),
            ink = ok(0.94, 0.012, 280),
            accent = ok(0.75, 0.170, 320),
            keyword = ok(0.76, 0.160, 310),
            string = ok(0.82, 0.120, 170),
            type = ok(0.76, 0.130, 265),
            comment = ok(0.62, 0.030, 290),
        ),
    )

    val tide = ThemeDefinition(
        id = AppTheme.Tide,
        title = "Tide",
        light = variant(
            dark = false,
            canvas = ok(0.975, 0.010, 190),
            ink = ok(0.22, 0.025, 215),
            accent = ok(0.55, 0.120, 200),
            keyword = ok(0.52, 0.130, 205),
            string = ok(0.54, 0.110, 155),
            type = ok(0.53, 0.110, 245),
            comment = ok(0.55, 0.020, 205),
        ),
        dark = variant(
            dark = true,
            canvas = ok(0.165, 0.020, 210),
            ink = ok(0.93, 0.012, 200),
            accent = ok(0.77, 0.120, 185),
            keyword = ok(0.75, 0.120, 190),
            string = ok(0.82, 0.110, 150),
            type = ok(0.76, 0.100, 240),
            comment = ok(0.60, 0.020, 210),
        ),
    )

    /** The Signature palettes in picker order. */
    val all: List<ThemeDefinition> = listOf(obsidian, abyss, velvet, ember, moss, glacier, porcelain, linen, nebula, tide)
}
