package de.example.sudoku.model

import androidx.annotation.StringRes
import de.example.sudoku.R
import de.example.sudoku.logic.hint.HintPresentation
import de.example.sudoku.logic.RuleChecker
import kotlinx.serialization.Serializable

enum class GameMode(@StringRes val labelRes: Int) {
    NORMAL(R.string.mode_normal),
    KILLER(R.string.mode_killer),
    MURDOKU(R.string.mode_murdoku)
}

enum class Difficulty(@StringRes val labelRes: Int, val clues: Int) {
    EASY(R.string.diff_easy, 40),
    MEDIUM(R.string.diff_medium, 32),
    HARD(R.string.diff_hard, 27),
    VERY_HARD(R.string.diff_very_hard, 23)
}

enum class AppTheme(@StringRes val labelRes: Int) {
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
    ORANGE_BLACK(R.string.theme_orange_black),
    FOREST(R.string.theme_forest),
    OCEAN(R.string.theme_ocean),
    PAPER(R.string.theme_paper),
    MIDNIGHT(R.string.theme_midnight)
}

@Serializable
data class KillerCage(val cells: List<Int>, val sum: Int)

/** Ermittlungshilfe beim Auswählen (Referenz settings.helpMode: full/reduced/none). */
enum class HelpMode(@StringRes val labelRes: Int) {
    FULL(R.string.murdoku_help_full),
    REDUCED(R.string.murdoku_help_reduced),
    NONE(R.string.murdoku_help_none)
}

/** Titel der Einstellungs-Gruppe (murdoku_help_title ist bereits der Hilfe-Dialog). */
val HELP_MODE_TITLE_RES: Int get() = R.string.murdoku_help_mode_title

/**
 * App-Sprache (WP37, D3): SYSTEM folgt der Gerätesprache, sonst fester
 * BCP-47-Tag. Wird beim Activity-Start als Context-Locale angewendet
 * (siehe AppLocale.kt) und in den Einstellungen umgeschaltet.
 */
enum class AppLanguage(@StringRes val labelRes: Int, val tag: String?) {
    SYSTEM(R.string.lang_system, null),
    GERMAN(R.string.lang_german, "de"),
    ENGLISH(R.string.lang_english, "en")
}

data class Settings(
    val showErrors: Boolean = false,
    val theme: AppTheme = AppTheme.LIGHT,
    val autoCandidates: Boolean = false,
    val helpMode: HelpMode = HelpMode.FULL,
    val language: AppLanguage = AppLanguage.SYSTEM
)

/**
 * Aktiver Hinweis: ein logischer Schritt mit vier abrufbaren Stufen
 * (Orientierung, Strategie, logischer Schluss, Lösung). Alle Stufen
 * beziehen sich auf exakt denselben Schritt.
 */
data class ActiveHint(
    val presentation: HintPresentation,
    val level: Int = 1
)

/** Nur das Brett – Zeit, Fehler, Hinweise und Statistik sind bewusst NICHT Teil des Undo. */
class BoardSnapshot(
    val values: List<Int>,
    val notes: List<Set<Int>>,
    val autoNotes: List<Set<Int>>,
    val autoManualCells: Set<Int>,
    val eliminations: List<Int>,
    val selected: Int
)

data class GameState(
    val mode: GameMode = GameMode.NORMAL,
    val difficulty: Difficulty = Difficulty.EASY,
    val cages: List<KillerCage> = emptyList(),
    val puzzle: List<Int> = List(81) { 0 },
    val solution: List<Int> = List(81) { 0 },
    val values: List<Int> = List(81) { 0 },
    val notes: List<Set<Int>> = List(81) { emptySet() },
    val autoNotes: List<Set<Int>> = List(81) { emptySet() },
    /** Felder, deren Auto-Kandidaten der Nutzer manuell bearbeitet hat – das Auto-Update überspringt sie. */
    val autoManualCells: Set<Int> = emptySet(),
    /**
     * Logisch hergeleitete Kandidaten-Ausschluesse aus angewendeten Hinweisen
     * (Bitmaske pro Zelle, Bit d-1 = Ziffer d). Die Hinweissuche zieht sie von
     * den Regel-Kandidaten ab, damit Notiz-Hinweise fortschreiten, statt sich
     * endlos zu wiederholen. Default bleibt alten Speicherstaenden kompatibel.
     */
    val eliminations: List<Int> = List(81) { 0 },
    val selected: Int = 40,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val undoDepth: Int = 0,
    val isLoading: Boolean = true,
    val message: GameMessage = GameMessage.Select,
    val activeHint: ActiveHint? = null
) {
    /** Felder, die gegen Zeilen-/Spalten-/Box-/Käfigregeln verstoßen. */
    val conflicts: Set<Int> by lazy(LazyThreadSafetyMode.NONE) {
        RuleChecker.conflicts(values, cages)
    }

    /** Gelöst = alles befüllt und kein Regelverstoß (nicht: "stimmt mit gespeicherter Lösung überein"). */
    val finished: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        !isLoading && values.all { it != 0 } && conflicts.isEmpty()
    }

    /** Index = Feld, Wert = Käfignummer oder -1. */
    val cageOf: IntArray by lazy(LazyThreadSafetyMode.NONE) {
        IntArray(81) { -1 }.also { arr ->
            cages.forEachIndexed { idx, cage -> cage.cells.forEach { arr[it] = idx } }
        }
    }

    /** Wie oft jede Ziffer (Index 1..9) aktuell auf dem Brett steht. */
    val digitCounts: IntArray by lazy(LazyThreadSafetyMode.NONE) {
        IntArray(10).also { counts -> values.forEach { counts[it]++ } }
    }

    fun canEdit(index: Int): Boolean =
        !isLoading && !finished && index in 0..80 && puzzle[index] == 0
}
