package com.biofield.investplanner

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.edit
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.biofield.investplanner.ui.AppRoot
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale

/**
 * FragmentActivity so BiometricPrompt works. The chosen language is applied in attachBaseContext from a tiny
 * synchronous preference (no appcompat dependency); the UI calls recreate() after a change.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val lang = LanguageStore.get(newBase)
        val locale = Locale.forLanguageTag(lang)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppRoot(onRecreate = { recreate() }) }
    }
}

/** Synchronous language preference read before Compose starts (DataStore is async). */
object LanguageStore {
    private const val FILE = "lang_prefs"
    private const val KEY = "lang"
    fun get(context: Context): String = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "en") ?: "en"
    fun set(context: Context, lang: String) { context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(KEY, lang) } }
}
