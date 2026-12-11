package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WP32: Fehleranzeige darf bei Asset-Leveln (leere Lösung) nie greifen –
 * Referenz prüft nicht gegen eine gespeicherte Lösung. Nur generierte Level
 * mit vollständiger Lösung werden gegen die Lösung geprüft.
 */
class MurdokuErrorDisplayTest {

    private val size = 4
    private val cells = size * size

    private fun stateWithSolution(solution: List<Int>) = MurdokuState(
        size = size,
        regions = List(cells) { 0 },
        values = List(cells) { 0 },
        solution = solution
    )

    @Test
    fun `Asset-Level mit Null-Loesung hat keine Solution zum Prüfen`() {
        val s = stateWithSolution(List(cells) { 0 })
        assertFalse(s.hasSolution)
        // jede Platzierung wäre sonst „falsch“
        assertFalse(s.hasSolution && s.isSolutionMismatch(0, 1))
    }

    @Test
    fun `leere Solution-Liste hat keine Solution zum Prüfen`() {
        val s = stateWithSolution(emptyList())
        assertFalse(s.hasSolution)
    }

    @Test
    fun `generiertes Level mit voller Loesung wird geprueft`() {
        // p1@0, p2@5, p3@10, Opfer p4@15
        val sol = List(cells) { 0 }.toMutableList().also {
            it[0] = 1; it[5] = 2; it[10] = 3; it[15] = 4
        }
        val s = stateWithSolution(sol)
        assertTrue(s.hasSolution)
        assertFalse(s.isSolutionMismatch(0, 1))   // richtig
        assertTrue(s.isSolutionMismatch(0, 2))    // falsch
    }
}
