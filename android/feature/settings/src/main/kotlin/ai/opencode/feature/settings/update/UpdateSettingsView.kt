package ai.opencode.feature.settings.update

import ai.opencode.core.R as CoreR
import ai.opencode.core.dependencies.dependency
import ai.opencode.core.ui.OpenCodePrimaryButton
import ai.opencode.core.ui.OpenCodeSecondaryButton
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.feature.settings.AppVersion
import ai.opencode.feature.settings.R
import ai.opencode.feature.settings.SettingsDivider
import ai.opencode.feature.settings.SettingsFooterText
import ai.opencode.feature.settings.SettingsPageScaffold
import ai.opencode.feature.settings.SettingsRow
import ai.opencode.feature.settings.SettingsStore
import ai.opencode.feature.settings.SettingsText
import ai.opencode.feature.settings.SettingsTint
import ai.opencode.feature.settings.SettingsValueRow
import ai.opencode.feature.settings.footerOnly
import ai.opencode.feature.settings.settingsSection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Settings › Updates: the installed and latest visual-channel builds, a check button, and the
 * download / install actions for the newer build when there is one.
 */
@Composable
fun UpdateSettingsView(store: SettingsStore) {
    val client = dependency(AppUpdateClient)
    val state = client.state
    val current = AppVersion.current
    LaunchedEffect(Unit) { client.checkIfIdle() }
    val latest = when (state) {
        is AppUpdateState.Available -> releaseLabel(state.release)
        is AppUpdateState.Downloading -> releaseLabel(state.release)
        is AppUpdateState.Ready -> releaseLabel(state.release)
        is AppUpdateState.Failed -> state.release?.let { releaseLabel(it) } ?: stringResource(R.string.settings_updates_unknown)
        is AppUpdateState.Checking -> stringResource(R.string.settings_updates_checking)
        AppUpdateState.Idle -> stringResource(R.string.settings_updates_unknown)
        AppUpdateState.UpToDate -> stringResource(R.string.settings_updates_version_format, current.version, current.build)
    }

    SettingsPageScaffold(title = stringResource(R.string.settings_updates_title), store = store) {
        settingsSection(key = "update-versions") {
            SettingsValueRow(
                title = stringResource(R.string.settings_updates_installed),
                value = stringResource(R.string.settings_updates_version_format, current.version, current.build),
            )
            SettingsDivider(inset = true)
            SettingsValueRow(
                title = stringResource(R.string.settings_updates_latest),
                value = latest,
            )
            SettingsDivider(inset = true)
            SettingsRow(
                title = stringResource(R.string.settings_updates_check),
                symbol = "arrow.clockwise",
                tint = SettingsTint.Blue,
                onClick = { client.check() },
            )
        }
        if (state !is AppUpdateState.Idle) {
            settingsSection(key = "update-action") {
                UpdateAction(state, client)
            }
        }
        footerOnly(key = "update-footer") {
            SettingsFooterText(stringResource(R.string.settings_updates_footer))
        }
    }
}

@Composable
private fun UpdateAction(state: AppUpdateState, client: AppUpdateClient) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (state) {
            AppUpdateState.Idle -> Unit
            AppUpdateState.Checking -> {
                StatusBody(stringResource(R.string.settings_updates_checking_body))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            AppUpdateState.UpToDate -> {
                StatusTitle(stringResource(R.string.settings_updates_up_to_date_title))
                StatusBody(stringResource(R.string.settings_updates_up_to_date_body, AppVersion.current.version))
            }
            is AppUpdateState.Available -> {
                val release = state.release
                StatusTitle(stringResource(R.string.settings_updates_available_title, release.versionName, release.versionCode.toString()))
                StatusBody(stringResource(R.string.settings_updates_available_body, formatSize(release.sizeBytes)))
                OpenCodePrimaryButton(
                    text = stringResource(R.string.settings_updates_download),
                    onClick = { client.download() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is AppUpdateState.Downloading -> {
                val percent = (state.progress * 100f).roundToInt()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.settings_updates_downloading, percent),
                        style = SettingsText.title,
                        color = OpenCodeTheme.colors.text,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(
                            R.string.settings_updates_downloading_sizes,
                            formatSize(state.downloaded),
                            formatSize(state.total),
                        ),
                        style = SettingsText.summary.copy(fontFeatureSettings = "tnum"),
                        color = OpenCodeTheme.colors.secondaryText,
                    )
                }
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                OpenCodeSecondaryButton(
                    text = stringResource(CoreR.string.common_cancel),
                    onClick = { client.cancelDownload() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is AppUpdateState.Ready -> {
                StatusTitle(stringResource(R.string.settings_updates_ready_title, state.release.versionName, state.release.versionCode.toString()))
                StatusBody(stringResource(R.string.settings_updates_ready_body))
                OpenCodePrimaryButton(
                    text = stringResource(R.string.settings_updates_install),
                    onClick = { client.install() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is AppUpdateState.Failed -> {
                val (title, body) = when (state.error) {
                    AppUpdateError.network -> R.string.settings_updates_failed_network to R.string.settings_updates_failed_network_body
                    AppUpdateError.download -> R.string.settings_updates_failed_download to R.string.settings_updates_failed_download_body
                    AppUpdateError.verification -> R.string.settings_updates_failed_verification to R.string.settings_updates_failed_verification_body
                }
                StatusTitle(stringResource(title))
                StatusBody(stringResource(body))
                OpenCodePrimaryButton(
                    text = stringResource(if (state.release != null) CoreR.string.common_try_again else CoreR.string.common_retry),
                    onClick = { if (state.release != null) client.download() else client.check() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun releaseLabel(release: AppUpdateRelease): String =
    stringResource(R.string.settings_updates_version_format, release.versionName, release.versionCode.toString())

@Composable
private fun StatusTitle(text: String) {
    Text(text, style = SettingsText.title, color = OpenCodeTheme.colors.text)
}

@Composable
private fun StatusBody(text: String) {
    Text(text, style = SettingsText.summary, color = OpenCodeTheme.colors.secondaryText)
}

@Composable
private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return stringResource(R.string.settings_updates_unknown)
    val megabytes = bytes / (1024.0 * 1024.0)
    val number = if (megabytes >= 100.0) String.format(Locale.ROOT, "%.0f", megabytes) else String.format(Locale.ROOT, "%.1f", megabytes)
    return stringResource(R.string.settings_updates_size_mb, number)
}
