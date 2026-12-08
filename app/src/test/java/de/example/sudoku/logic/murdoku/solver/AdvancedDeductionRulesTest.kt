package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.solver.rules.NakedPairRule
import de.example.sudoku.logic.murdoku.solver.rules.PointingRule
import de.example.sudoku.logic.murdoku.solver.rules.SubsetRule
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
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
    private fun stateWith(cands: Map<Int, Set<Int>>, clues: List<MurdokuClue> = emptyList()): DeductionState {
        val s = engine.initialState(size, regions, victimCell, givens, clues, IntArray(25), emptySet(), IntArray(25), emptyList())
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
    fun `Pointing - Kandidaten einer Zeile in einem Gebiet begruenden keinen Ausschluss`() {
        // Gegenbeispiel aus Issue #46: p1 {0, 12} – in Zeile 0 liegt nur Kandidat 0
        // (Gebiet 0). Die frühere Regel eliminierte daraus p2 auf Zelle 2 (Rest der
        // Zeile außerhalb Gebiet 0) – obwohl p1 laut Lösung auf 12 (Zeile 2) stehen
        // kann und p2 dann auf 2 völlig frei ist. Ohne IN_AREA-Clue fehlt die
        // Prämisse „p steht zwingend im Gebiet“ – Pointing darf nicht feuern.
        val s = stateWith(mapOf(1 to setOf(0, 12), 2 to setOf(2, 5), 3 to setOf(10, 11), 4 to setOf(20, 21)))
        assertNull(PointingRule.findStep(s, 0))
    }

    @Test
    fun `Pointing - IN_AREA und eine Zeile im Gebiet streichen p im Rest der Zeile`() {
        // p1 muss in Gebiet 1 stehen (IN_AREA) und kommt dort nur in Zeile 1 vor
        // (Zellen 5, 6) -> p1 scheidet im Rest der Zeile 1 außerhalb des Gebiets aus
        val s = stateWith(
            mapOf(1 to setOf(5, 6, 7), 2 to setOf(10, 11), 3 to setOf(12, 13), 4 to setOf(20, 21)),
            clues = listOf(MurdokuClue(1, MurdokuClueType.IN_AREA, other = 1))
        )
        val step = PointingRule.findStep(s, 0)!!
        assertEquals("pointing", step.ruleId)
        assertEquals(DeductionKind.ELIMINATE, step.kind)
        assertEquals(1, step.affectedPerson)
        assertEquals(setOf(7), step.eliminatedCells)
        assertEquals(setOf(5, 6), step.remainingCells)
        assertEquals(listOf(0), step.referencedClues)
        assertEquals(2, step.difficultyWeight)
    }

    @Test
    fun `Pointing - IN_AREA und eine Spalte im Gebiet streichen p im Rest der Spalte`() {
        // p1 muss in Gebiet 1 stehen und kommt dort nur in Spalte 1 vor
        // (Zellen 6, 16) -> Zelle 11 (Spalte 1, Gebiet 0) scheidet für p1 aus
        val s = stateWith(
            mapOf(1 to setOf(6, 16, 11), 2 to setOf(10, 12), 3 to setOf(13, 14), 4 to setOf(20, 21)),
            clues = listOf(MurdokuClue(1, MurdokuClueType.IN_AREA, other = 1))
        )
        val step = PointingRule.findStep(s, 0)!!
        assertEquals("pointing", step.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals(setOf(11), step.eliminatedCells)
        assertEquals(setOf(6, 16), step.remainingCells)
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
