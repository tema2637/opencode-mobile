package ai.opencode.core.motion

import ai.opencode.core.R
import ai.opencode.core.sharing.SharedKey
import ai.opencode.core.sharing.shared
import ai.opencode.core.strings.localized
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Motion intensity from Settings → Appearance. [Fluid] is the identity, so every role keeps its
 * tuned numbers; [Calm] shortens and flattens them, [Expressive] stretches them and lets the
 * springs bounce a little more. Reduce Motion still wins over every profile.
 */
@Serializable
enum class MotionProfile(
    val rawValue: String,
    @StringRes private val titleRes: Int,
    @StringRes private val summaryRes: Int,
    val durationScale: Double,
    val bounceScale: Double,
) {
    @SerialName("calm")
    Calm("calm", R.string.core_motion_profile_calm_title, R.string.core_motion_profile_calm_summary, durationScale = 0.72, bounceScale = 0.25),

    @SerialName("fluid")
    Fluid("fluid", R.string.core_motion_profile_fluid_title, R.string.core_motion_profile_fluid_summary, durationScale = 1.0, bounceScale = 1.0),

    @SerialName("expressive")
    Expressive(
        "expressive",
        R.string.core_motion_profile_expressive_title,
        R.string.core_motion_profile_expressive_summary,
        durationScale = 1.18,
        bounceScale = 1.5,
    ),
    ;

    val title: String get() = localized(titleRes)

    val summary: String get() = localized(summaryRes)

    companion object {
        fun fromRawValue(rawValue: String): MotionProfile? = entries.firstOrNull { it.rawValue == rawValue }
    }
}

/** Motion's persisted choices; mutate only from the Settings reducer. */
object MotionSharedKeys {
    /** The motion intensity; [MotionProfile.Fluid] by default. */
    val motionProfile = SharedKey.appStorage("appearance-motion", MotionProfile.Fluid)
}

/** The persisted motion profile, observed. */
@Composable
fun rememberMotionProfile(): MotionProfile {
    val sharedProfile = remember { shared(MotionSharedKeys.motionProfile) }
    return sharedProfile.flow.collectAsState().value
}

/** [base] with [profile]'s duration and bounce applied; [MotionProfile.Fluid] returns it unchanged. */
internal fun MotionCurve.scaledBy(profile: MotionProfile): MotionCurve {
    if (profile == MotionProfile.Fluid) return this
    return when (this) {
        is MotionCurve.Spring -> MotionCurve.Spring(
            duration = duration * profile.durationScale,
            bounce = (bounce * profile.bounceScale).coerceIn(0.0, 0.9),
        )
        is MotionCurve.EaseOut -> MotionCurve.EaseOut(duration * profile.durationScale)
        is MotionCurve.EaseInOut -> MotionCurve.EaseInOut(duration * profile.durationScale)
    }
}
