package de.example.sudoku.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.example.sudoku.model.AppLanguage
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
        val language = prefs[KEY_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.SYSTEM
        val settings = Settings(
            showErrors = prefs[KEY_SHOW_ERRORS] ?: false,
            theme = theme,
            autoCandidates = prefs[KEY_AUTO_CANDIDATES] ?: false,
            helpMode = helpMode,
            language = language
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

    /**
     * Pro-Level-Spielstand (Referenz storage.ts: Schlüssel pro Level-ID) –
     * „murdoku_game_<levelId>“. levelId leer = alter globaler Slot (Migration).
     */
    suspend fun loadMurdokuGame(levelId: String = ""): SavedMurdokuGame? {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        val key = if (levelId.isEmpty()) KEY_MURDOKU_GAME else murdokuGameKey(levelId)
        return prefs[key]?.let { runCatching { json.decodeFromString<SavedMurdokuGame>(it) }.getOrNull() }
    }

    suspend fun saveMurdokuGame(levelId: String, game: SavedMurdokuGame) {
        // levelId leer = alter globaler Slot (Migration)
        val key = if (levelId.isEmpty()) KEY_MURDOKU_GAME else murdokuGameKey(levelId)
        store.edit { it[key] = json.encodeToString(game) }
    }

    suspend fun deleteMurdokuGame(levelId: String) {
        store.edit { it.remove(murdokuGameKey(levelId)) }
    }

    /** Zuletzt gespieltes Level (Referenz: Resume des zuletzt offenen Falls). */
    suspend fun loadLastMurdokuLevel(): String? {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        return prefs[KEY_LAST_MURDOKU_LEVEL]
    }

    suspend fun saveLastMurdokuLevel(levelId: String) {
        store.edit { it[KEY_LAST_MURDOKU_LEVEL] = levelId }
    }

    /** Gelöste Murdoku-Level (Referenz: solved-set pro Level-ID, für Gelöst-Stempel). */
    suspend fun loadMurdokuSolved(): Set<String> {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        return prefs[KEY_MURDOKU_SOLVED]?.let {
            runCatching { json.decodeFromString<List<String>>(it).toSet() }.getOrNull()
        } ?: emptySet()
    }

    suspend fun saveMurdokuSolved(solved: Set<String>) {
        store.edit { it[KEY_MURDOKU_SOLVED] = json.encodeToString(solved.toList()) }
    }

    /** Beste (niedrigste) Tippzahl pro Level (Referenz: best hints, Solo-Medaille bei 0). */
    suspend fun loadMurdokuBestHints(): Map<String, Int> {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        return prefs[KEY_MURDOKU_BEST_HINTS]?.let {
            runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    suspend fun saveMurdokuBestHints(best: Map<String, Int>) {
        store.edit { it[KEY_MURDOKU_BEST_HINTS] = json.encodeToString(best) }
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

    /** Persistierter Filter für die Murdoku-Level-Liste (WP34). */
    suspend fun loadMurdokuFilter(): Map<String, String?> {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        return mapOf(
            "difficulty" to prefs[KEY_MURDOKU_FILTER_DIFFICULTY],
            "size" to prefs[KEY_MURDOKU_FILTER_SIZE],
            "status" to prefs[KEY_MURDOKU_FILTER_STATUS]
        )
    }

    suspend fun saveMurdokuFilter(difficulty: String?, size: Int?, status: String?) {
        store.edit { prefs ->
            prefs[KEY_MURDOKU_FILTER_DIFFICULTY] = difficulty ?: ""
            prefs[KEY_MURDOKU_FILTER_SIZE] = size?.toString() ?: ""
            prefs[KEY_MURDOKU_FILTER_STATUS] = status ?: ""
        }
    }

    /**
     * Geheim-Autor-Toggle (Referenz loadShowHiddenAuthor): schaltet die Level des
     * versteckten Autors in der Liste sichtbar/unsichtbar. Persistiert, standardmäßig aus.
     */
    suspend fun loadMurdokuShowHiddenAuthor(): Boolean {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        return prefs[KEY_MURDOKU_SHOW_HIDDEN_AUTHOR] ?: false
    }

    suspend fun saveMurdokuShowHiddenAuthor(value: Boolean) {
        store.edit { it[KEY_MURDOKU_SHOW_HIDDEN_AUTHOR] = value }
    }

    /**
     * Tutorial-Fortschritt (eigener Save-Slot, WP35): Phase + Schritt + aktiv.
     * Als JSON unter „murdoku_tutorial_progress“ – unabhängig von den Level-Slots.
     */
    suspend fun loadTutorialProgress(): String? {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        return prefs[KEY_MURDOKU_TUTORIAL_PROGRESS]
    }

    suspend fun saveTutorialProgress(progressJson: String) {
        store.edit { it[KEY_MURDOKU_TUTORIAL_PROGRESS] = progressJson }
    }

    suspend fun clearTutorialProgress() {
        store.edit { it.remove(KEY_MURDOKU_TUTORIAL_PROGRESS) }
    }

    /**
     * Level-Editor-Entwurf (WP36): der komplette Editor-Zustand als JSON unter
     * „murdoku_editor_draft“ – damit verliert der Editor beim Navigieren/Absturz
     * keine Arbeit (Referenz: saveEditorDraft/loadEditorDraft).
     */
    suspend fun loadEditorDraft(): String? {
        val prefs = try {
            store.data.first()
        } catch (e: IOException) {
            emptyPreferences()
        }
        return prefs[KEY_MURDOKU_EDITOR_DRAFT]
    }

    suspend fun saveEditorDraft(draftJson: String) {
        store.edit { it[KEY_MURDOKU_EDITOR_DRAFT] = draftJson }
    }

    suspend fun clearEditorDraft() {
        store.edit { it.remove(KEY_MURDOKU_EDITOR_DRAFT) }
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
            it[KEY_LANGUAGE] = settings.language.name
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
        // App-Sprache (WP37, D3): "app_language" = AppLanguage.name
        private val KEY_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_MURDOKU_GAME = stringPreferencesKey("murdoku_game_v1")
        private val KEY_LAST_MURDOKU_LEVEL = stringPreferencesKey("murdoku_last_level")
        private val KEY_MURDOKU_SOLVED = stringPreferencesKey("murdoku_solved_v1")
        private val KEY_MURDOKU_BEST_HINTS = stringPreferencesKey("murdoku_best_hints_v1")

        private fun murdokuGameKey(levelId: String) =
            stringPreferencesKey("murdoku_game_" + levelId.replace(Regex("[^A-Za-z0-9_-]"), "_"))
        private val KEY_LAST_KIND = stringPreferencesKey("last_game_kind")
        // Persistierte Filter für Murdoku-Level-Liste (WP34)
        private val KEY_MURDOKU_FILTER_DIFFICULTY = stringPreferencesKey("murdoku_filter_difficulty")
        private val KEY_MURDOKU_FILTER_SIZE = stringPreferencesKey("murdoku_filter_size")
        private val KEY_MURDOKU_FILTER_STATUS = stringPreferencesKey("murdoku_filter_status")
        private val KEY_MURDOKU_SHOW_HIDDEN_AUTHOR = booleanPreferencesKey("murdoku_show_hidden_author")
        // Tutorial-Fortschritt (WP35): eigener Slot für Phase/Schritt/aktiv
        private val KEY_MURDOKU_TUTORIAL_PROGRESS = stringPreferencesKey("murdoku_tutorial_progress")
        // Level-Editor-Entwurf (WP36): kompletter Editor-Stand als JSON
        private val KEY_MURDOKU_EDITOR_DRAFT = stringPreferencesKey("murdoku_editor_draft")

        fun from(context: Context) = GameRepository(context.applicationContext.sudokuDataStore)
    }
}
