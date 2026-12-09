package de.example.sudoku.logic.murdoku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Parität der SearchSolver-Diagnose-API (WP15):
 * isUnique/countSolutions/firstSolution/allSolutions/hasSolutionWith/nodes
 * wie in SearchSolver.ts.
 */
class MurdokuSolverDiagnosticsTest {

    private fun solver(size: Int = 4) = MurdokuSolver(
        size = size,
        regions = IntArray(size * size) { it / size / 2 },
        victimCell = -1,
        givens = IntArray(size * size),
        clues = emptyList(),
        objects = IntArray(size * size),
        walkable = (0 until size * size).toSet(),
        victimPerson = size
    )

    @Test
    fun `firstSolution liefert eine vollstaendige Permutation und nodes zaehlt`() {
        val s = solver()
        val sol = s.firstSolution()
        assertNotNull(sol)
        val size = 4
        // jede Person genau einmal, jede Zeile und Spalte genau eine Person
        assertEquals((1..size).toSet(), sol!!.filter { it != 0 }.toSet())
        val placed = sol.mapIndexed { c, p -> p to c }.filter { it.first != 0 }
        assertEquals(size, placed.size)
        assertEquals(size, placed.map { it.second / size }.distinct().size)
        assertEquals(size, placed.map { it.second % size }.distinct().size)
        assertTrue("Suchknoten muessen gezaehlt werden", s.nodes > 0)
    }

    @Test
    fun `countSolutions und allSolutions respektieren das Limit`() {
        val s = solver()
        assertEquals(5, s.countSolutions(5))
        assertEquals(7, s.allSolutions(7).size)
    }

    @Test
    fun `hasSolutionWith akzeptiert konsistente Pins und verwirft Konflikte`() {
        val s = solver()
        val sol = s.firstSolution()!!
        val pins = HashMap<Int, Int>()
        for (cell in sol.indices) if (sol[cell] != 0) pins[sol[cell]] = cell
        assertTrue(s.hasSolutionWith(pins))

        // Person 1 auf die Zelle von Person 2 gepinnt: Zeilen/Spalten-Konflikt
        val conflict = HashMap(pins)
        conflict[1] = pins.getValue(2)
        assertFalse(s.hasSolutionWith(conflict))

        // Pin ausserhalb der Basisdomaene (negativ) ist nie loesbar
        assertFalse(s.hasSolutionWith(mapOf(1 to -1)))
    }

    @Test
    fun `isUnique erkennt eindeutige und mehrdeutige Belegungen`() {
        // 4x4 mit einer Vorgabe bleibt mehrdeutig (viele Permutationen)
        val ambiguous = MurdokuSolver(
            size = 4,
            regions = IntArray(16) { it / 4 / 2 },
            victimCell = -1,
            givens = IntArray(16).also { it[0] = 1 },
            clues = emptyList(),
            objects = IntArray(16),
            walkable = (0 until 16).toSet(),
            victimPerson = 4
        )
        assertFalse(ambiguous.isUnique())

        // Volle Vorgabe einer gueltigen Loesung: eindeutig
        val sol = solver().firstSolution()!!
        val givens = IntArray(16)
        for (cell in sol.indices) givens[cell] = sol[cell]
        val unique = MurdokuSolver(
            size = 4,
            regions = IntArray(16) { it / 4 / 2 },
            victimCell = -1,
            givens = givens,
            clues = emptyList(),
            objects = IntArray(16),
            walkable = (0 until 16).toSet(),
            victimPerson = 4
        )
        assertTrue(unique.isUnique())
    }
}
