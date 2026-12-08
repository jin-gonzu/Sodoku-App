package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.solver.rules.NakedPairRule
import de.example.sudoku.logic.murdoku.solver.rules.PointingRule
import de.example.sudoku.logic.murdoku.solver.rules.SubsetRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvancedDeductionRulesTest {

    private val size = 5
    private val regions = IntArray(25) { 0 }.also { it[2] = 1; it[5] = 1; it[6] = 1; it[16] = 1; it[23] = 1 }
    private val victimCell = 23
    private val givens = IntArray(25).also { it[victimCell] = 5 }

    private val engine = DeductionEngine()

    /** Baut einen Zustand und überschreibt die Kandidatenmengen gezielt (Regeln laufen auf state.candidates). */
    private fun stateWith(cands: Map<Int, Set<Int>>): DeductionState {
        val s = engine.initialState(size, regions, victimCell, givens, emptyList(), IntArray(25), emptySet(), IntArray(25), emptyList())
        for ((p, cells) in cands) s.candidates[p] = cells.toSortedSet()
        return s
    }

    @Test
    fun `Subset - echte Teilmenge begründet keinen Ausschluss`() {
        // Gegenbeispiel aus Issue #45: p1 {0,1} ist echte Teilmenge von p2 {0,1,5}.
        // p1 belegt nur EINE der Zellen – p2 darf auf der anderen stehen
        // (p1->0, p2->1 ist eine gültige Belegung). Die frühere Regel
        // eliminierte {0,1} für p2 trotzdem und zwang p2 damit falsch auf 5.
        val s = stateWith(mapOf(1 to setOf(0, 1), 2 to setOf(0, 1, 5), 3 to setOf(10, 11), 4 to setOf(20, 21)))
        assertNull(SubsetRule.findStep(s, 0))
    }

    @Test
    fun `Subset - drei Personen auf drei Zellen beschraenkt streicht bei anderen`() {
        // p1 {0,1}, p2 {1,2}, p3 {0,2}: gemeinsam auf {0,1,2} beschränkt ->
        // Schubfachprinzip: diese drei Zellen sind von p1..p3 belegt,
        // p4 scheidet auf Zelle 0 aus.
        val s = stateWith(mapOf(1 to setOf(0, 1), 2 to setOf(1, 2), 3 to setOf(0, 2), 4 to setOf(0, 20)))
        val step = SubsetRule.findStep(s, 0)!!
        assertEquals("subset", step.ruleId)
        assertEquals(DeductionKind.ELIMINATE, step.kind)
        assertEquals(4, step.affectedPerson)
        assertEquals(setOf(0), step.eliminatedCells)
        assertEquals(setOf(20), step.remainingCells)
        assertEquals(3, step.difficultyWeight)
        assertTrue(step.explanation.isNotBlank())
    }

    @Test
    fun `Subset - ohne naked subset ergibt null`() {
        val s = stateWith(mapOf(1 to setOf(0, 1), 2 to setOf(0, 2), 3 to setOf(10, 11), 4 to setOf(20, 21)))
        assertNull(SubsetRule.findStep(s, 0))
    }

    @Test
    fun `Naked Pair - Paar-Zellen scheiden bei dritter Person aus`() {
        val s = stateWith(mapOf(1 to setOf(0, 6), 2 to setOf(0, 6), 3 to setOf(0, 2), 4 to setOf(20, 21)))
        val step = NakedPairRule.findStep(s, 0)!!
        assertEquals("naked_pair", step.ruleId)
        assertEquals(3, step.affectedPerson)
        assertEquals(setOf(0), step.eliminatedCells)
        assertEquals(setOf(2), step.remainingCells)
        assertEquals(3, step.difficultyWeight)
    }

    @Test
    fun `Naked Pair - ohne Treffer bei anderen null`() {
        val s = stateWith(mapOf(1 to setOf(0, 6), 2 to setOf(0, 6), 3 to setOf(10, 11), 4 to setOf(20, 21)))
        assertNull(NakedPairRule.findStep(s, 0))
    }

    @Test
    fun `Pointing - Kandidaten in Zeile liegen in einem Gebiet`() {
        // p1: Kandidaten {0,1} in Zeile 0, beide Gebiet 0 -> Rest of Zeile 0 (Zelle 2, Gebiet 1) scheidet für p2 aus
        val s = stateWith(mapOf(1 to setOf(0, 1), 2 to setOf(2, 5), 3 to setOf(10, 11), 4 to setOf(20, 21)))
        val step = PointingRule.findStep(s, 0)!!
        assertEquals("pointing", step.ruleId)
        assertEquals(2, step.affectedPerson)
        assertEquals(setOf(2), step.eliminatedCells)
        assertEquals(setOf(5), step.remainingCells)
        assertEquals(2, step.difficultyWeight)
    }

    @Test
    fun `Pointing - Zeile mit gemischten Gebieten ergibt null`() {
        // p1: Zeile 0 gemischt (Gebiet 0 und 1) -> kein Pointing; alle übrigen Mengen nicht uniform
        val s = stateWith(mapOf(1 to setOf(0, 2), 2 to setOf(10, 11), 3 to setOf(20, 21), 4 to setOf(15, 24)))
        assertNull(PointingRule.findStep(s, 0))
    }

    @Test
    fun `Engine integriert fortgeschrittene Regeln nach den Hidden Singles`() {
        // Paar {0,6} (verteilt auf Zeile/Spalte/Gebiet, damit keine Hidden-/Pointing-Regel feuert),
        // p3 enthält Paar-Zelle 0 -> Naked Pair streicht Zelle 0 bei p3
        val s = stateWith(mapOf(1 to setOf(0, 6), 2 to setOf(0, 6), 3 to setOf(0, 16), 4 to setOf(20, 6)))
        val step = engine.nextStep(s, 0)!!
        assertEquals("naked_pair", step.ruleId)
        assertEquals(3, step.affectedPerson)
        assertEquals(setOf(0), step.eliminatedCells)
        // Anwendung entfernt Zelle 0 aus p3
        val next = engine.apply(s, step)
        assertTrue(0 !in next.candidates[3])
        assertEquals(setOf(16), next.candidates[3].toSet())
    }
}
