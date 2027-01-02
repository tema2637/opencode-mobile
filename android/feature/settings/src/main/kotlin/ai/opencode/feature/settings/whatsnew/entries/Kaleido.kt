package ai.opencode.feature.settings.whatsnew.entries

import ai.opencode.core.strings.localized
import ai.opencode.feature.settings.R
import ai.opencode.feature.settings.whatsnew.WhatsNewEntry
import ai.opencode.feature.settings.whatsnew.WhatsNewShipped

private val appearance = WhatsNewEntry.Destination.Open(WhatsNewEntry.SettingsDestination.Appearance)

internal val WhatsNewShipped.kaleidoMotion get() = WhatsNewEntry.feature(
    id = "kaleido-37-38", day = "2027-01-02",
    title = localized(R.string.settings_whatsnew_kaleido_motion_title),
    symbol = "sparkles", tint = WhatsNewEntry.Tint.purple,
    summary = localized(R.string.settings_whatsnew_kaleido_motion_summary),
    details = listOf(
        localized(R.string.settings_whatsnew_kaleido_motion_session),
        localized(R.string.settings_whatsnew_kaleido_motion_preview),
    ),
    example = localized(R.string.settings_whatsnew_kaleido_motion_example),
    tryIt = appearance,
)

internal val WhatsNewShipped.kaleidoRain get() = WhatsNewEntry.feature(
    id = "kaleido-36", day = "2026-12-31",
    title = localized(R.string.settings_whatsnew_kaleido_rain_title),
    symbol = "paintpalette", tint = WhatsNewEntry.Tint.green,
    summary = localized(R.string.settings_whatsnew_kaleido_rain_summary),
    details = listOf(localized(R.string.settings_whatsnew_kaleido_rain_controls)),
    example = localized(R.string.settings_whatsnew_kaleido_rain_example),
    tryIt = appearance,
)

internal val WhatsNewShipped.kaleidoStyles get() = WhatsNewEntry.feature(
    id = "kaleido-34-35", day = "2026-12-29",
    title = localized(R.string.settings_whatsnew_kaleido_styles_title),
    symbol = "paintpalette", tint = WhatsNewEntry.Tint.indigo,
    summary = localized(R.string.settings_whatsnew_kaleido_styles_summary),
    details = listOf(localized(R.string.settings_whatsnew_kaleido_styles_detail)),
    example = localized(R.string.settings_whatsnew_kaleido_styles_example),
    tryIt = appearance,
)
