package de.example.sudoku.logic.hint

import de.example.sudoku.logic.RuleChecker
import de.example.sudoku.model.KillerCage

/**
 * Unveränderliche Spielfeld-Repräsentation für die Hint Engine.
 * Enthält nur die Daten, die der Analyse dienen: gesetzte Ziffern und
 * (optional) Killer-Käfige. Manuelle Notizen des Spielers gehören bewusst
 * NICHT hinein – die logische Analyse darf niemals von Notizen abhängen.
 */
data class SudokuBoardState(
    val values: List<Int>,
    val cages: List<KillerCage> = emptyList()
) {
    init {
        require(values.size == 81) { "Spielfeld muss 81 Zellen haben" }
    }

    fun isFilled(index: Int): Boolean = values[index] != 0

    val isSolved: Boolean get() = values.all { it != 0 }
}

/**
 * Kandidaten-Verwaltung. Eine [CandidateMap] ist unveränderlich und enthält
 * für jede leere Zelle eine Bitmaske der möglichen Ziffern (Bit d-1 = Ziffer d).
 * Belegte Zellen haben Maske 0. Manuelle Notizen sind eine reine Anzeige-Ebene
 * und fließen hier nie ein.
 */
class CandidateMap internal constructor(internal val masks: IntArray) {

    /** Bitmaske der Zelle (0 für belegte Zellen). */
    fun mask(index: Int): Int = masks[index]

    /** Ziffern der Zelle als sortierte Liste. */
    fun digits(index: Int): List<Int> =
        (1..9).filter { d -> (masks[index] and (1 shl (d - 1))) != 0 }

    fun has(index: Int, digit: Int): Boolean =
        (masks[index] and (1 shl (digit - 1))) != 0

    fun count(index: Int): Int = Integer.bitCount(masks[index])

    companion object {
        val EMPTY = CandidateMap(IntArray(81))
    }
}

/**
 * Zentrale Kandidatenberechnung. Wiederverwendet die bewährte
 * Regel-Abstimmung aus [RuleChecker]/BitSolver (Zeile, Spalte, Block, Käfig)
 * und zieht anschließend bereits hergeleitete Eliminierungen ab, damit die
 * Hinweissuche fortschreitet, statt Notiz-Hinweise endlos zu wiederholen.
 */
object CandidateCalculator {

    /**
     * @param eliminations optionales Overlay bereits hergeleiteter
     *        Kandidaten-Ausschlüsse (Bitmaske pro Zelle, Bit d-1 = Ziffer d).
     */
    fun compute(
        board: SudokuBoardState,
        eliminations: List<Int>? = null
    ): CandidateMap {
        val raw = RuleChecker.candidates(board.values, board.cages)
        val out = IntArray(81)
        for (i in 0 until 81) {
            out[i] = if (board.values[i] == 0) {
                raw[i] and (eliminations?.get(i) ?: 0).inv()
            } else 0
        }
        return CandidateMap(out)
    }
}
