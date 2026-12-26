package pl.lisio.app.platform

import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration

@Composable
actual fun PlatformLanguage(tag: String?) {
    // Android sets the language of the system again after every change of the configuration, also after a rotation
    remember(tag, LocalConfiguration.current) {
        LocaleList.setDefault(if (tag == null) Resources.getSystem().configuration.locales else LocaleList.forLanguageTags(tag))
    }
}
