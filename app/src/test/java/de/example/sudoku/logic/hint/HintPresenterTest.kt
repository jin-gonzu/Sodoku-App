package de.example.sudoku.logic.hint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HintPresenterTest {

    @Test
    fun `vier Stufen sind vollstaendig und nicht leer`() {
        val board = SudokuBoardState(T.puzzle(0))
        val result = HintEngine.nextStep(board.values)
        assertTrue(result is HintResult.Step)
        val p = (result as HintResult.Step).presentation

        assertEquals(4, p.levels.size)
        assertEquals(1, p.levels[0].level)
        assertEquals(4, p.levels[3].level)
        p.levels.forEach { assertTrue("Stufentext darf nicht leer sein", it.text.isNotBlank()) }
    }

    @Test
    fun `Stufe 1 verraet weder Ziffer noch Zielzelle`() {
        val board = SudokuBoardState(T.puzzle(0, 36))
        val hints = HiddenSingleStrategy().findHints(board, CandidateCalculator.compute(board))
        val presentation = HintPresenter.present(hints.first { it.unit?.index == 0 })

        val level1 = presentation.level(1)
        assertTrue(level1.highlight.targetCells.isEmpty())
        assertTrue(level1.highlight.highlightedDigits.isEmpty())
        assertFalse(level1.text.contains("5 muss") || level1.text.contains("4 muss"))
    }

    @Test
    fun `Stufen bauen aufeinander auf und enden mit der vollstaendigen Loesung`() {
        val board = SudokuBoardState(T.puzzle(0))
        val result = HintEngine.nextStep(board.values)
        val p = (result as HintResult.Step).presentation
        val hint = p.hint

        // Stufe 4 nennt die Ziffer (Naked Single: 5 in R1C1).
        val value = hint.placements.first().value
        assertTrue(p.level(4).text.contains(value.toString()))
        // Stufe 2 markiert die relevante Ziffer in den Kandidaten.
        assertTrue(p.level(2).highlight.highlightedDigits.contains(value))
        // Stufe 4 markiert die Zielzelle.
        assertTrue(p.level(4).highlight.targetCells.contains(hint.placements.first().cell.index))
    }

    @Test
    fun `Presenter ist deterministisch`() {
        val board = SudokuBoardState(T.puzzle(0, 36))
        val candidates = CandidateCalculator.compute(board)
        val hints = HiddenSingleStrategy().findHints(board, candidates)
        val hint = hints.first()

        assertEquals(HintPresenter.present(hint), HintPresenter.present(hint))
    }

    @Test
    fun `Eliminierungen werden erst auf Stufe 4 visualisiert`() {
        val b = SudokuBoardState(
            List(81) { i -> if (i == 0 || i == 1 || i == 3) 0 else T.SOLUTION[i] }
        )
        val c = T.candidates(
            0 to T.mask(2, 6),
            1 to T.mask(2, 6),
            3 to T.mask(2, 5, 6)
        )
        val hint = NakedPairStrategy().findHints(b, c).first()
        val p = HintPresenter.present(hint)

        assertTrue(p.level(3).highlight.eliminations.isEmpty())
        assertEquals(2, p.level(4).highlight.eliminations[3]?.size)
        assertTrue(p.level(4).text.contains("R1C4"))
    }
}
