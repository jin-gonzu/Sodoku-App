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
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMessage
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import de.example.sudoku.model.KillerCage
import de.example.sudoku.model.Settings
import de.example.sudoku.model.Stats
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.sudokuDataStore: DataStore<Preferences> by preferencesDataStore(name = "sudoku_store")

/** Serialisierbarer Spielstand. Notizen werden als Bitmaske (Bit d-1 = Ziffer d) gespeichert. */
@Serializable
data class SavedGame(
    val mode: GameMode = GameMode.NORMAL,
    val difficulty: Difficulty = Difficulty.EASY,
    val cages: List<KillerCage> = emptyList(),
    val puzzle: List<Int>,
    val solution: List<Int>,
    val values: List<Int>,
    val notes: List<Int>,
    /** Separate Auto-Kandidaten-Ebene (Bitmasken). Fehlt das Feld (alter Spielstand), ist sie leer. */
    val autoNotes: List<Int> = emptyList(),
    /** Felder, deren Auto-Kandidaten manuell bearbeitet wurden. */
    val autoManualCells: List<Int> = emptyList(),
    val selected: Int = 40,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val elapsed: Int = 0
) {
    /** Wirft bei beschädigten Daten eine Exception – der Aufrufer fängt sie ab. */
    fun toState(): GameState {
        require(puzzle.size == 81 && solution.size == 81 && values.size == 81 && notes.size == 81)
        require((puzzle + solution + values).all { it in 0..9 })
        require(solution.none { it == 0 })
        require(selected in 0..80)
        require(cages.all { cage -> cage.cells.size in 1..9 && cage.cells.all { it in 0..80 } })
        if (mode == GameMode.KILLER) require(cages.sumOf { it.cells.size } == 81)
        return GameState(
            mode = mode,
            difficulty = difficulty,
            cages = cages,
            puzzle = puzzle,
            solution = solution,
            values = values,
            notes = notes.map { mask -> (1..9).filter { ((mask shr (it - 1)) and 1) == 1 }.toSet() },
            autoNotes = if (autoNotes.size == 81) {
                autoNotes.map { mask -> (1..9).filter { ((mask shr (it - 1)) and 1) == 1 }.toSet() }
            } else {
                List(81) { emptySet() }
            },
            autoManualCells = autoManualCells.filter { it in 0..80 }.toSet(),
            selected = selected,
            mistakes = mistakes,
            hints = hints,
            undoDepth = 0,
            isLoading = false,
            message = GameMessage.Resumed
        )
    }

    companion object {
        fun from(s: GameState, elapsed: Int) = SavedGame(
            mode = s.mode,
            difficulty = s.difficulty,
            cages = s.cages,
            puzzle = s.puzzle,
            solution = s.solution,
            values = s.values,
            notes = s.notes.map { set -> set.fold(0) { acc, n -> acc or (1 shl (n - 1)) } },
            autoNotes = s.autoNotes.map { set -> set.fold(0) { acc, n -> acc or (1 shl (n - 1)) } },
            autoManualCells = s.autoManualCells.toList(),
            selected = s.selected,
            mistakes = s.mistakes,
            hints = s.hints,
            elapsed = elapsed
        )
    }
}

data class Persisted(val game: SavedGame?, val stats: Stats, val settings: Settings)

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
        val settings = Settings(
            showErrors = prefs[KEY_SHOW_ERRORS] ?: false,
            theme = theme,
            autoCandidates = prefs[KEY_AUTO_CANDIDATES] ?: false
        )
        return Persisted(game, stats, settings)
    }

    suspend fun saveGame(game: SavedGame) {
        store.edit { it[KEY_GAME] = json.encodeToString(game) }
    }

    suspend fun saveStats(stats: Stats) {
        store.edit { it[KEY_STATS] = json.encodeToString(stats) }
    }

    suspend fun saveSettings(settings: Settings) {
        store.edit {
            it[KEY_SHOW_ERRORS] = settings.showErrors
            it[KEY_THEME] = settings.theme.name
            it[KEY_AUTO_CANDIDATES] = settings.autoCandidates
        }
    }

    companion object {
        // Neue Schlüssel: das alte Format ("game_json") ist nicht kompatibel.
        private val KEY_GAME = stringPreferencesKey("game_v2")
        private val KEY_STATS = stringPreferencesKey("stats_v2")
        private val KEY_SHOW_ERRORS = booleanPreferencesKey("show_errors")
        private val KEY_THEME = stringPreferencesKey("app_theme")
        private val KEY_AUTO_CANDIDATES = booleanPreferencesKey("auto_candidates")

        fun from(context: Context) = GameRepository(context.applicationContext.sudokuDataStore)
    }
}
