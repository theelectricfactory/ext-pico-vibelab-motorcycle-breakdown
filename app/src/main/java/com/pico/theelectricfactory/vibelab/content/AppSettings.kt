package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * The languages the interface is written in. [nativeName] is how the language names itself, which is
 * how the settings list it, so each option is readable by the people who need it.
 */
internal enum class Language(val tag: String, val locale: Locale, val nativeName: String) {
    ENGLISH("en", Locale.ENGLISH, "English"),
    CHINESE("zh", Locale.SIMPLIFIED_CHINESE, "中文"),
}

private const val PREFERENCES = "settings"
private const val LANGUAGE_KEY = "language"
private const val MUSIC_KEY = "music"
private const val SOUNDS_KEY = "sounds"
private const val BACKGROUND_KEY = "background"
private const val ONBOARDING_SEEN_KEY = "onboarding_seen"

/**
 * What the user can change in the settings panel, saved so it lasts from one session to the next.
 * Every value is Compose state, so whatever reads it updates the moment it changes, with no restart.
 */
internal object AppSettings {
    private lateinit var preferences: SharedPreferences

    /**
     * The interface language. It starts as the device's — Chinese on a device set to any Chinese,
     * English otherwise — until the user picks one; that pick wins from then on.
     *
     * Only the interface follows it: the text in `strings.xml` and in the parts' copy (see
     * [localizedString]). The 3D title, the models and the audio stay as they are.
     */
    var language: Language by mutableStateOf(Language.ENGLISH)
        private set

    /** Whether the background music plays (see [BackgroundMusic]). */
    var musicOn: Boolean by mutableStateOf(true)
        private set

    /** Whether the sound effects play (see [SoundPlayer]). */
    var soundsOn: Boolean by mutableStateOf(true)
        private set

    /** Whether the virtual surrounding hides the room (see [createBackdrop]). Off until switched on. */
    var backgroundOn: Boolean by mutableStateOf(false)
        private set

    /** Whether the instructions have been seen through once; until then they open on their own. */
    var onboardingSeen: Boolean = false
        private set

    /** Called once, from the Application, before anything is drawn. */
    fun load(context: Context) {
        preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val saved = preferences.getString(LANGUAGE_KEY, null)
        language =
            Language.entries.firstOrNull { it.tag == saved }
                ?: if (context.resources.configuration.locales[0].language == Language.CHINESE.tag) {
                    Language.CHINESE
                } else {
                    Language.ENGLISH
                }
        musicOn = preferences.getBoolean(MUSIC_KEY, true)
        soundsOn = preferences.getBoolean(SOUNDS_KEY, true)
        backgroundOn = preferences.getBoolean(BACKGROUND_KEY, false)
        onboardingSeen = preferences.getBoolean(ONBOARDING_SEEN_KEY, false)
    }

    fun markOnboardingSeen() {
        onboardingSeen = true
        preferences.edit().putBoolean(ONBOARDING_SEEN_KEY, true).apply()
    }

    fun selectLanguage(language: Language) {
        this.language = language
        preferences.edit().putString(LANGUAGE_KEY, language.tag).apply()
    }

    fun setMusic(on: Boolean) {
        musicOn = on
        preferences.edit().putBoolean(MUSIC_KEY, on).apply()
    }

    fun setSounds(on: Boolean) {
        soundsOn = on
        preferences.edit().putBoolean(SOUNDS_KEY, on).apply()
    }

    fun setBackground(on: Boolean) {
        backgroundOn = on
        preferences.edit().putBoolean(BACKGROUND_KEY, on).apply()
    }
}

/**
 * A string from `strings.xml` in [AppSettings.language], whatever the device is set to. Reading it
 * here, not through `stringResource`, is what lets the interface switch language without a restart.
 */
@Composable
internal fun localizedString(@StringRes id: Int, vararg args: Any): String =
    localizedResources().getString(id, *args)

@Composable
private fun localizedResources(): Resources {
    val context = LocalContext.current
    val language = AppSettings.language
    return remember(context, language) {
        val configuration = Configuration(context.resources.configuration).apply { setLocale(language.locale) }
        context.createConfigurationContext(configuration).resources
    }
}
