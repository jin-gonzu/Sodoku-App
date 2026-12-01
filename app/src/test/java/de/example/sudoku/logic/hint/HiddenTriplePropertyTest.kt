package de.example.sudoku.logic.hint

import de.example.sudoku.logic.BitSolver
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Property-Test: Jede Elimination der Hidden-Triple-Strategie muss logisch
 * gültig sein – das Brett darf mit (Zelle = Kandidat) keine Lösung mehr haben.
 */
class HiddenTriplePropertyTest {

    @Test
    fun `alle Hidden-Triple-Eliminationen sind gueltig`() {
        val rnd = java.util.Random(42)
        var hints = 0
        var eliminations = 0
        repeat(300) {
            val blanks = (0..80).shuffled(rnd).take(40)
            val values = T.puzzle(*blanks.toIntArray())
            val board = SudokuBoardState(values)
            val candidates = CandidateCalculator.compute(board)
            for (h in HiddenTripleStrategy().findHints(board, candidates)) {
                hints++
                for (e in h.eliminations) {
                    eliminations++
                    val withGuess = values.toMutableList().also { it[e.cell.index] = e.candidate }
                    val sols = BitSolver(withGuess.toIntArray()).findSolutions(1)
                    assertTrue(
                        "Ungueltige Elimination: ${e.candidate} aus Zelle ${e.cell.index} " +
                            "(Hint ${h.numbers} in Zellen ${h.patternCells.map { it.index }}, Brett=$values)",
                        sols.isEmpty()
                    )
                }
            }
        }
        println("PROPERTY hints=$hints eliminations=$eliminations")
    }
}
