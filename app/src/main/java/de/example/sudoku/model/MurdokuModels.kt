package de.example.sudoku.model

import androidx.annotation.StringRes
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuRules
import kotlinx.serialization.Serializable

/**
 * Murdoku: Personen-IDs laufen von 1 bis size. Eine davon ist das Opfer
 * ([MurdokuState.victimPerson]), die übrigen sind Verdächtige.
 * Anzeige als Buchstabe: Das Opfer ist immer "O", die Verdächtigen bekommen
 * fortlaufend A, B, C, ... (das "O" wird ausgelassen).
 */
fun personLabel(person: Int, victimPerson: Int): String {
    if (person == victimPerson) return "O"
    var idx = person - 1
    if (person > victimPerson) idx--
    var letter = 'A' + idx
    if (letter >= 'O') letter += 1
    return letter.toString()
}

/**
 * Objekte auf dem Tatort (Illustrationen von murdoku.com, als PNG in res/drawable)
 * – blockieren ihr Feld ("cannot be occupied").
 */
@Serializable
enum class MurdokuObject(@StringRes val labelRes: Int, val drawableRes: Int) {
    TABLE(R.string.murdoku_obj_table, R.drawable.murdoku_obj_table),
    CHAIR(R.string.murdoku_obj_chair, R.drawable.murdoku_obj_chair),
    BED(R.string.murdoku_obj_bed, R.drawable.murdoku_obj_bed),
    PLANT(R.string.murdoku_obj_plant, R.drawable.murdoku_obj_plant),
    LAMPOST(R.string.murdoku_obj_lamppost, R.drawable.murdoku_obj_lamppost),
    TV(R.string.murdoku_obj_tv, R.drawable.murdoku_obj_tv),
    LOCKER(R.string.murdoku_obj_locker, R.drawable.murdoku_obj_locker),
    SHELF(R.string.murdoku_obj_shelf, R.drawable.murdoku_obj_shelf),
    PIANO(R.string.murdoku_obj_piano, R.drawable.murdoku_obj_piano),
    SAFE(R.string.murdoku_obj_safe, R.drawable.murdoku_obj_safe),
    PAINTING(R.string.murdoku_obj_painting, R.drawable.murdoku_obj_painting),
    CLOCK(R.string.murdoku_obj_clock, R.drawable.murdoku_obj_grandfatherclock),
    FLOWERS(R.string.murdoku_obj_flowers, R.drawable.murdoku_obj_flowers),
    SHRUB(R.string.murdoku_obj_shrub, R.drawable.murdoku_obj_shrub),
    BARREL(R.string.murdoku_obj_barrel, R.drawable.murdoku_obj_barrel),
    CRATE(R.string.murdoku_obj_crate, R.drawable.murdoku_obj_crate)
}

@Serializable
enum class MurdokuClueType {
    IN_ROW, IN_COL,
    SAME_AREA_AS, DIFF_AREA_FROM, NOT_AREA_OF_VICTIM,
    NEXT_TO_VICTIM, NOT_NEXT_TO_VICTIM, NEXT_TO,
    NEXT_TO_OBJECT,
    NOT_IN_ROW_OF_VICTIM, NOT_IN_COL_OF_VICTIM,
    CORNER, EDGE
}

/**
 * Textueller Clue zu einem Verdächtigen. Parameter:
 * [other] = Bezugsperson bei SAME_AREA_AS / DIFF_AREA_FROM / NEXT_TO,
 *           Objekt-Zelle bei NEXT_TO_OBJECT,
 * [value] = 0-basierte Zeile/Spalte bei IN_ROW / IN_COL.
 */
@Serializable
data class MurdokuClue(
    val suspect: Int,
    val type: MurdokuClueType,
    val other: Int = 0,
    val value: Int = 0
)

sealed interface MurdokuMessage {

    val isError: Boolean get() = false

    data object Select : MurdokuMessage
    data object Generating : MurdokuMessage
    data class NewGame(val difficulty: Difficulty) : MurdokuMessage
    data object Resumed : MurdokuMessage
    data class Placed(val person: Int) : MurdokuMessage
    data object Removed : MurdokuMessage
    data object UndoDone : MurdokuMessage
    data object NothingToUndo : MurdokuMessage
    data object Solved : MurdokuMessage

    data object Conflict : MurdokuMessage { override val isError: Boolean = true }
    data object WrongPerson : MurdokuMessage { override val isError: Boolean = true }
}

/**
 * Spielstand eines Murdoku-Rätsels. Das Brett hat [size] x [size] Felder;
 * [values] hält pro Feld eine Person (1..size) oder 0.
 */
data class MurdokuState(
    val difficulty: Difficulty = Difficulty.EASY,
    val size: Int = 0,
    val regions: List<Int> = emptyList(),
    val victimCell: Int = -1,
    val victimPerson: Int = -1,
    val givens: List<Int> = emptyList(),
    val clues: List<MurdokuClue> = emptyList(),
    /** Objekt pro Feld (0 = keins, sonst MurdokuObject.ordinal + 1). Objekt-Felder sind blockiert. */
    val objects: List<Int> = emptyList(),
    val solution: List<Int> = emptyList(),
    val values: List<Int> = emptyList(),
    val selectedCell: Int = -1,
    val selectedPerson: Int = 1,
    val mistakes: Int = 0,
    val undoDepth: Int = 0,
    val isLoading: Boolean = true,
    val message: MurdokuMessage = MurdokuMessage.Generating
) {
    val cellCount: Int get() = size * size

    /** Verdächtige = alle Personen außer dem Opfer. */
    val suspects: List<Int> get() = (1..size).filter { it != victimPerson }

    /** Zellen mit doppelter Person in einer Zeile oder Spalte. */
    val conflicts: Set<Int> by lazy(LazyThreadSafetyMode.NONE) {
        MurdokuRules.conflicts(values.toIntArray(), size)
    }

    /** Alle size Personen sind genau einmal platziert. */
    val allPlaced: Boolean get() {
        if (size <= 0) return false
        val placed = values.filter { it != 0 }
        return placed.size == size && placed.distinct().size == size
    }

    /** Gelöst = alle platziert, keine Konflikte und alle Clues erfüllt (eindeutige Lösung). */
    val finished: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        !isLoading && allPlaced && conflicts.isEmpty() && cluesHold
    }

    val cluesHold: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        clues.all { MurdokuClueEval.holds(it, values.toIntArray(), size, regions.toIntArray(), victimCell) }
    }

    fun objectAt(index: Int): Int = objects.getOrElse(index) { 0 }

    fun canEdit(index: Int): Boolean =
        !isLoading && !finished && index in 0 until cellCount &&
            givens.getOrElse(index) { 0 } == 0 && objectAt(index) == 0
}
