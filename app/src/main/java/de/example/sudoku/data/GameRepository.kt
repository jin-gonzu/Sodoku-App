package de.example.sudoku.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.example.sudoku.model.AppTheme
import de.example.sudoku.model.HelpMode
import de.example.sudoku.model.Settings
import de.example.sudoku.model.Stats
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.sudokuDataStore: DataStore<Preferences> by preferencesDataStore(name = "sudoku_store")

data class Persisted(
    val game: SavedGame?,
    val stats: Stats,
    val settings: Settings,
    val lastKind: String = "SUDOKU"
)

class GameRepository(private val store: DataStore<Preferences>) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    suspend fun load(): Persisted {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        val game = prefs[KEY_GAME]?.let { runCatching { json.decodeFromString<SavedGame>(it) }.getOrNull() }
        val stats = prefs[KEY_STATS]?.let { runCatching { json.decodeFromString<Stats>(it) }.getOrNull() } ?: Stats()
        val themeStr = prefs[KEY_THEME]
        val theme = themeStr?.let { runCatching { AppTheme.valueOf(it) }.getOrNull() } ?: AppTheme.LIGHT
        val helpMode = prefs[KEY_MURDOKU_HELP_MODE]?.let { runCatching { HelpMode.valueOf(it) }.getOrNull() }
            ?: HelpMode.FULL
        val settings = Settings(
            showErrors = prefs[KEY_SHOW_ERRORS] ?: false,
            theme = theme,
            autoCandidates = prefs[KEY_AUTO_CANDIDATES] ?: false,
            helpMode = helpMode
        )
        return Persisted(game, stats, settings, prefs[KEY_LAST_KIND] ?: "SUDOKU")
    }

    suspend fun saveGame(game: SavedGame) {
        store.edit { it[KEY_GAME] = json.encodeToString(game) }
    }

    suspend fun loadStats(): Stats {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        return prefs[KEY_STATS]?.let { runCatching { json.decodeFromString<Stats>(it) }.getOrNull() } ?: Stats()
    }

    suspend fun loadMurdokuGame(): SavedMurdokuGame? {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        return prefs[KEY_MURDOKU_GAME]?.let { runCatching { json.decodeFromString<SavedMurdokuGame>(it) }.getOrNull() }
    }

    suspend fun saveMurdokuGame(game: SavedMurdokuGame) {
        store.edit { it[KEY_MURDOKU_GAME] = json.encodeToString(game) }
    }

    suspend fun saveShowErrors(showErrors: Boolean) {
        store.edit { it[KEY_SHOW_ERRORS] = showErrors }
    }

    suspend fun saveHelpMode(mode: HelpMode) {
        store.edit { it[KEY_MURDOKU_HELP_MODE] = mode.name }
    }

    suspend fun saveLastKind(kind: String) {
        store.edit { it[KEY_LAST_KIND] = kind }
    }

    suspend fun saveStats(stats: Stats) {
        store.edit { it[KEY_STATS] = json.encodeToString(stats) }
    }

    /**
     * Atomares Read-Modify-Write der Statistik (Issue #35): läuft in einer
     * DataStore-Transaktion und ist damit gegen konkurrierende Updates aus
     * Sudoku- und Murdoku-ViewModel serialisiert – das frühere getrennte
     * loadStats/saveStats in den ViewModels konnte Updates verlieren.
     */
    suspend fun updateStats(transform: (Stats) -> Stats): Stats {
        var updated = Stats()
        store.edit { prefs ->
            val current = prefs[KEY_STATS]
                ?.let { runCatching { json.decodeFromString<Stats>(it) }.getOrNull() }
                ?: Stats()
            updated = transform(current)
            prefs[KEY_STATS] = json.encodeToString(updated)
        }
        return updated
    }

    suspend fun saveSettings(settings: Settings) {
        store.edit {
            it[KEY_SHOW_ERRORS] = settings.showErrors
            it[KEY_THEME] = settings.theme.name
            it[KEY_AUTO_CANDIDATES] = settings.autoCandidates
            it[KEY_MURDOKU_HELP_MODE] = settings.helpMode.name
        }
    }

    companion object {
        // Neue Schlüssel: das alte Format ("game_json") ist nicht kompatibel.
        private val KEY_GAME = stringPreferencesKey("game_v2")
        private val KEY_STATS = stringPreferencesKey("stats_v2")
        private val KEY_SHOW_ERRORS = booleanPreferencesKey("show_errors")
        private val KEY_THEME = stringPreferencesKey("app_theme")
        private val KEY_AUTO_CANDIDATES = booleanPreferencesKey("auto_candidates")
        private val KEY_MURDOKU_HELP_MODE = stringPreferencesKey("murdoku_help_mode")
        private val KEY_MURDOKU_GAME = stringPreferencesKey("murdoku_game_v1")
        private val KEY_LAST_KIND = stringPreferencesKey("last_game_kind")

        fun from(context: Context) = GameRepository(context.applicationContext.sudokuDataStore)
    }
}
