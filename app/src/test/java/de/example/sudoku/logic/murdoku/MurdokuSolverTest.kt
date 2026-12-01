package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuSolverTest {

    // 5x5: p1 -> (0,0)=0, p2 -> (1,2)=7, p3 -> (2,4)=14, p4 -> (3,1)=16, p5 -> (4,3)=23 (Opfer)
    private val size = 5
    private val solution = IntArray(25).also {
        it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5
    }
    private val victimCell = 23
    private val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }

    @Test
    fun `alle Vorgaben given, genau eine Loesung`() {
        val solver = MurdokuSolver(size, regions, victimCell, solution.copyOf(), emptyList())
        val found = solver.findSolutions(2)
        assertEquals(1, found.size)
        assertTrue(found[0].contentEquals(solution))
    }

    @Test
    fun `nur Opfer vorgegeben und keine Clues, viele Loesungen`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val solver = MurdokuSolver(size, regions, victimCell, givens, emptyList())
        val found = solver.findSolutions(2)
        assertEquals(2, found.size) // Limit 2 erreicht -> nicht eindeutig
    }

    @Test
    fun `Zeilen- und Spalten-Clues für alle Verdächtigen, eindeutig`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val clues = mutableListOf<MurdokuClue>()
        for (p in 1..4) {
            val cell = solution.indexOf(p)
            clues += MurdokuClue(p, MurdokuClueType.IN_ROW, value = cell / size)
            clues += MurdokuClue(p, MurdokuClueType.IN_COL, value = cell % size)
        }
        val solver = MurdokuSolver(size, regions, victimCell, givens, clues)
        val found = solver.findSolutions(2)
        assertEquals(1, found.size)
        assertTrue(found[0].contentEquals(solution))
    }

    @Test
    fun `widersprüchliche Clues, keine Loesung`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 1) // unmöglich
        )
        val solver = MurdokuSolver(size, regions, victimCell, givens, clues)
        assertTrue(solver.findSolutions(2).isEmpty())
    }

    @Test
    fun `nodeLimit bricht Suche ab`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val solver = MurdokuSolver(size, regions, victimCell, givens, emptyList())
        solver.nodeLimit = 10
        solver.findSolutions(120)
        assertTrue(solver.aborted)
    }
}
