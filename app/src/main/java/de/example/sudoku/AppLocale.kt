package de.example.sudoku

import android.content.Context
import android.content.res.Configuration
import androidx.core.os.LocaleListCompat
import de.example.sudoku.model.AppLanguage

/**
 * Wendet die eingestellte App-Sprache als Context-Locale an (WP37, D3).
 * Da die Activity eine ComponentActivity ist, geschieht das Umschalten über
 * Context-Wrapping in [MainActivity.attachBaseContext] statt über
 * AppCompatDelegate. SYSTEM lässt die Konfiguration unverändert – ab
 * Android 13 greift dann zusätzlich die systemweite Per-App-Sprache
 * (locales_config.xml im Manifest).
 */
fun applyAppLocale(base: Context, language: AppLanguage): Context {
    val tag = language.tag ?: return base
    val locale = LocaleListCompat.forLanguageTags(tag).get(0) ?: return base
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    return base.createConfigurationContext(config)
}
