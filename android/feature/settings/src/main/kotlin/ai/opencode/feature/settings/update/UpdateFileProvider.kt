package ai.opencode.feature.settings.update

import ai.opencode.feature.settings.R
import android.content.Context
import androidx.core.content.FileProvider

/** Serves the downloaded update APK to Android's package installer. */
class UpdateFileProvider : FileProvider(R.xml.update_paths) {
    companion object {
        fun authority(context: Context): String = "${context.packageName}.updates"
    }
}
