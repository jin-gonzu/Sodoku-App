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
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuMessage
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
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

/** Serialisierbarer Murdoku-Spielstand (eigenes Spiel, eigene Schlüssel). */
@Serializable
data class SavedMurdokuGame(
    val difficulty: Difficulty = Difficulty.EASY,
    val size: Int,
    val regions: List<Int>,
    val victimCell: Int,
    val victimPerson: Int,
    /** true = Opfer-Karte versteckt; Opfer ist erst gesetzt, wenn victimCell/victimPerson >= 0. */
    val victimHidden: Boolean = false,
    val givens: List<Int>,
    val clues: List<MurdokuClue>,
    /** Objekt pro Feld (0 = keins); fehlt die Liste (alter Spielstand), gibt es keine Objekte. */
    val objects: List<Int> = emptyList(),
    /** Zellen mit begehbarem Objekt; fehlt die Liste, ist nichts begehbar. */
    val walkable: List<Int> = emptyList(),
    val solution: List<Int>,
    val values: List<Int>,
    /** ✕-Markierungen: Bitmaske pro Feld (Bit p-1 = Person p ausgeschlossen). */
    val marks: List<Int> = emptyList(),
    /** Notizen: Bitmaske pro Feld (Bit p-1 = kleiner Buchstabe der Person p); leer = keine Notizen. */
    val notes: List<Int> = emptyList(),
    /** Index pro Person (person-1) in R.array.murdoku_names. */
    val names: List<Int> = emptyList(),
    /** Index pro Region in R.array.murdoku_area_names. */
    val regionNames: List<Int> = emptyList(),
    val selectedCell: Int = -1,
    val selectedPerson: Int = 1,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val elapsed: Int = 0,
    /** Titel eines festen Levels (leer bei generierten Fällen). */
    val levelTitle: String = "",
    /** Original-Clues als Freitext pro Person (Index person-1). */
    val customClueTexts: List<String> = emptyList(),
    /** Originale Lösungsschritte als Freitext. */
    val solutionHints: List<String> = emptyList(),
    /** Visuelle JSON-Angaben (abwärtskompatibel, leer = Standard). */
    val regionFloorTypes: List<Int> = emptyList(),
    val regionFillColors: List<Long> = emptyList(),
    val regionEdgeColors: List<Long> = emptyList(),
    val carpetFrames: List<Int> = emptyList(),
    val objectColors: Map<Int, Pair<Long, Long>> = emptyMap(),
    val personNames: List<String> = emptyList(),
    val roomNames: List<String> = emptyList(),
    val roomLabelPositions: Map<Int, Pair<Float, Float>> = emptyMap()
) {
    /** Wirft bei beschädigten Daten eine Exception – der Aufrufer fängt sie ab. */
    fun toState(): MurdokuState {
        val cells = size * size
        require(size in 5..16)
        require(regions.size == cells && givens.size == cells && solution.size == cells && values.size == cells)
        require(objects.isEmpty() || objects.size == cells)
        require(objects.all { it in 0..MurdokuObject.entries.size })
        require(regions.all { it >= 0 })
        require(walkable.all { it in 0 until cells })
        require(marks.isEmpty() || marks.size == cells)
        require(notes.isEmpty() || notes.size == cells)
        require((givens + solution + values + marks + notes).all { it >= 0 })
        require((givens + solution + values).all { it in 0..size })
        // Bei versteckter Opfer-Karte darf das Opfer noch ungesetzt sein (-1).
        require(
            if (victimHidden) victimCell in -1 until cells && victimPerson in -1..size
            else victimCell in 0 until cells && victimPerson in 1..size
        )
        require(clues.all { it.suspect in 1..size && it.suspect != victimPerson })
        require(names.isEmpty() || names.size == size)
        require(regionNames.isEmpty() || regionNames.all { it >= 0 })
        require(selectedCell in -1 until cells)
        require(selectedPerson in 1..size)
        return MurdokuState(
            difficulty = difficulty,
            size = size,
            regions = regions,
            regionNames = regionNames,
            victimCell = victimCell,
            victimPerson = victimPerson,
            victimHidden = victimHidden,
            givens = givens,
            clues = clues,
            objects = if (objects.isEmpty()) List(cells) { 0 } else objects,
            walkable = walkable,
            solution = solution,
            values = values,
            marks = if (marks.isEmpty()) List(cells) { 0 } else marks,
            notes = if (notes.isEmpty()) List(cells) { 0 } else notes,
            names = names,
            selectedCell = selectedCell,
            selectedPerson = selectedPerson,
            mistakes = mistakes,
            hints = hints,
            undoDepth = 0,
            isLoading = false,
            message = MurdokuMessage.Resumed,
            levelTitle = levelTitle,
            customClueTexts = customClueTexts,
            solutionHints = solutionHints,
            regionFloorTypes = regionFloorTypes,
            regionFillColors = regionFillColors,
            regionEdgeColors = regionEdgeColors,
            carpetFrames = carpetFrames,
            objectColors = objectColors,
            personNames = personNames,
            roomNames = roomNames,
            roomLabelPositions = roomLabelPositions
        )
    }

    companion object {
        fun from(s: MurdokuState, elapsed: Int) = SavedMurdokuGame(
            difficulty = s.difficulty,
            size = s.size,
            regions = s.regions,
            victimCell = s.victimCell,
            victimPerson = s.victimPerson,
            victimHidden = s.victimHidden,
            givens = s.givens,
            clues = s.clues,
            objects = s.objects,
            walkable = s.walkable,
            solution = s.solution,
            values = s.values,
            marks = s.marks,
            notes = s.notes,
            names = s.names,
            regionNames = s.regionNames,
            selectedCell = s.selectedCell,
            selectedPerson = s.selectedPerson,
            mistakes = s.mistakes,
            hints = s.hints,
            elapsed = elapsed,
            levelTitle = s.levelTitle,
            customClueTexts = s.customClueTexts,
            solutionHints = s.solutionHints,
            regionFloorTypes = s.regionFloorTypes,
            regionFillColors = s.regionFillColors,
            regionEdgeColors = s.regionEdgeColors,
            carpetFrames = s.carpetFrames,
            objectColors = s.objectColors,
            personNames = s.personNames,
            roomNames = s.roomNames
        )
    }
}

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
        val settings = Settings(
            showErrors = prefs[KEY_SHOW_ERRORS] ?: false,
            theme = theme,
            autoCandidates = prefs[KEY_AUTO_CANDIDATES] ?: false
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

    suspend fun saveLastKind(kind: String) {
        store.edit { it[KEY_LAST_KIND] = kind }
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
        private val KEY_MURDOKU_GAME = stringPreferencesKey("murdoku_game_v1")
        private val KEY_LAST_KIND = stringPreferencesKey("last_game_kind")

        fun from(context: Context) = GameRepository(context.applicationContext.sudokuDataStore)
    }
}
