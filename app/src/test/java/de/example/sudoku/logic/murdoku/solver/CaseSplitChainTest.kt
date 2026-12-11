package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.solver.rules.CaseSplitChain
import de.example.sudoku.logic.murdoku.solver.rules.CaseSplitRule
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.walkableCellsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A3 (WP27): Widerspruchs-Kette im Hinweis – CaseSplitRule rendert aus ihren
 * Trial-Daten eine mehrzeilige „wenn X hier → … → unmöglich“-Erklärung.
 */
class CaseSplitChainTest {

    private fun engine(vararg rules: DeductionRule) = DeductionEngine(rules.toList())

    private fun state(
        size: Int,
        regions: IntArray,
        clues: List<MurdokuClue> = emptyList(),
        marks: List<Int> = emptyList(),
        victimPerson: Int
    ) = engine().initialState(
        size = size, regions = regions, victimCell = -1, givens = IntArray(size * size),
        clues = clues, objects = IntArray(size * size),
        walkable = walkableCellsOf(List(size * size) { 0 }).toSet(),
        values = IntArray(size * size), marks = marks, victimPerson = victimPerson
    )

    /** mask: Bit p-1 ausgeschlossen; erlaubt = Zellen-Set pro Person. */
    private fun marksByAllowed(size: Int, allowed: Map<Int, Set<Int>>): List<Int> {
        val cells = size * size
        return (0 until cells).map { c ->
            var m = 0
            for (p in 1..size) {
                if (p in allowed && c !in allowed.getValue(p)) m = m or (1 shl (p - 1))
            }
            m
        }
    }

    private val size = 4
    private val regions = IntArray(size * size) { if (it < 8) 0 else if (it < 12) 1 else 2 }
    private val base get() = DeductionEngine.baseRules()

    @Test
    fun `cellName nennt Zeile und Spalte wie der Hinweis-Kasten`() {
        assertEquals("Z4/S1", CaseSplitChain.cellName(4, 12))
        assertEquals("Z1/S1", CaseSplitChain.cellName(4, 0))
        assertEquals("Z2/S3", CaseSplitChain.cellName(4, 6))
    }

    @Test
    fun `tight-Kette erklaert den Widerspruch mehrzeilig aus dem Trial`() {
        // Setup wie die Paritaet: p1@12 (Spalte 0) toetet p2 {0}.
        val marks = marksByAllowed(
            size, mapOf(
                1 to setOf(12, 15),
                2 to setOf(0),
                3 to setOf(5),
                4 to setOf(3, 8)
            )
        )
        val st = state(size, regions, marks = marks, victimPerson = 4)
        val step = engine(CaseSplitRule(base, convergentOnly = false, tight = true)).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("case_split", step!!.ruleId)

        val lines = step.explanation.split("\n")
        assertTrue(lines.size >= 3)
        assertEquals("Wenn Person 1 auf Z4/S1 stünde:", lines.first())
        assertTrue("Sternhunger-Zeile fehlt", lines.any { it.contains("Person 2") && it.contains("kein freies Feld") })
        assertEquals("→ Widerspruch – Z4/S1 ist für Person 1 unmöglich.", lines.last())
    }

    @Test
    fun `convergent-Kette listet jeden Fall und die blockierten Zellen`() {
        // Setup wie die Paritaet: p1 {13,14} blockiert p2s Zelle 13 in JEDEM Fall.
        val marks = marksByAllowed(
            size, mapOf(
                1 to setOf(13, 14),
                2 to setOf(0, 7, 13),
                3 to setOf(8, 11),
                4 to setOf(3, 7)
            )
        )
        val st = state(size, regions, marks = marks, victimPerson = 4)
        val step = engine(CaseSplitRule(base, convergentOnly = true)).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("case_split", step!!.ruleId)
        assertEquals(setOf(13), step.eliminatedCells)

        val lines = step.explanation.split("\n")
        assertEquals("Wo kann Person 1 stehen?", lines.first())
        // Ein Fall je Kandidat der Person (13 und 14).
        assertTrue("Fall Z4/S2 fehlt", lines.any { it.startsWith("Wäre Person 1 auf Z4/S2 →") })
        assertTrue("Fall Z4/S3 fehlt", lines.any { it.startsWith("Wäre Person 1 auf Z4/S3 →") })
        assertEquals("→ In jedem Fall bleibt Z4/S2 für Person 2 blockiert.", lines.last())
    }
}
