package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.solver.rules.CulpritIdentifiedRule
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeductionEngineTest {

    // 5x5-Fixture wie im HintEngine-Test: p1 -> 0, p2 -> 7, p3 -> 14, p4 -> 16, p5(Opfer) -> 23
    private val size = 5
    private val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }
    private val victimCell = 23
    private val givens = IntArray(25).also { it[victimCell] = 5 }

    private val engine = DeductionEngine()

    private fun state(
        values: IntArray = IntArray(25),
        clues: List<MurdokuClue> = emptyList(),
        marks: List<Int> = List(25) { 0 }
    ) = engine.initialState(size, regions, victimCell, givens, clues, IntArray(25), emptySet(), values, marks)

    @Test
    fun `initiale Kandidaten sind strukturell möglich und ohne Clue-Filter`() {
        val s = state()
        // Zelle 23 ist per Given an Person 5 gebunden und wird als platziert übernommen:
        // Zeile 4 und Spalte 3 sind damit für p1 gesperrt
        val expected = (0..24).filter { it != 23 && it / 5 != 4 && it % 5 != 3 }.toSet()
        assertEquals(expected, s.candidates[1].toSet())
    }

    @Test
    fun `Clue-Elimination schließt alle verletzenden Zellen aus und begründet sie mit dem Clue`() {
        val s = state(clues = listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0)))
        val step = engine.nextStep(s, 0)!!
        assertEquals(DeductionKind.ELIMINATE, step.kind)
        assertEquals("clue_elimination", step.ruleId)
        assertEquals(1, step.affectedPerson)
        // alle strukturellen Kandidaten außerhalb Zeile 0 werden ausgeschlossen
        val base = (0..24).filter { it != 23 && it / 5 != 4 && it % 5 != 3 }
        assertEquals(base.filter { it / 5 != 0 }.toSet(), step.eliminatedCells)
        assertEquals(listOf(0), step.referencedClues)
        assertTrue(step.explanation.isNotBlank())
        assertEquals(1, step.difficultyWeight)
    }

    @Test
    fun `apply ELIMINATE entfernt die Zellen aus der Kandidatenmenge`() {
        val s = state(clues = listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0)))
        val step = engine.nextStep(s, 0)!!
        val next = engine.apply(s, step)
        assertTrue(step.eliminatedCells.none { it in next.candidates[1] })
        assertEquals(s.candidates[1].size - step.eliminatedCells.size, next.candidates[1].size)
    }

    @Test
    fun `einzige effektive Kandidatenzelle ergibt PLACE`() {
        val values = IntArray(25).also { it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5 }
        val s = state(values, listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0)))
        val step = engine.nextStep(s, 0)!!
        assertEquals(DeductionKind.PLACE, step.kind)
        assertEquals(setOf(0), step.remainingCells)
        val next = engine.apply(s, step)
        assertEquals(1, next.values[0])
        assertEquals(setOf(0), next.candidates[1].toSet())
    }

    @Test
    fun `widersprüchliche Clues ergeben CONTRADICTION`() {
        val s = state(
            clues = listOf(
                MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
                MurdokuClue(1, MurdokuClueType.IN_ROW, value = 1)
            )
        )
        // p1 hat strukturell Kandidaten, aber clue-feasible keine mehr
        val step = engine.nextStep(s, 0)!!
        assertEquals(DeductionKind.CONTRADICTION, step.kind)
        assertEquals(1, step.affectedPerson)
    }

    @Test
    fun `Hidden Single - nur eine Person erreicht eine Zeile und gehört ihr`() {
        // p1 per Markierung auf die Zellen 0 und 2 (beide Zeile 0) eingeschränkt
        val marks = List(25) { 0 }.toMutableList().also {
            it[5] = 1 // p1 auf Zelle 5 markiert
            it[7] = 1 // p1 auf Zelle 7 markiert
        }
        val values = IntArray(25).also { it[14] = 3; it[16] = 4; it[23] = 5 }
        val s = state(values, listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0)), marks)
        // p2 ist die einzige Person, die Zeile 1 noch erreichen kann
        // (p1 ist per Clue+Markierungen auf Zeile 0 festgelegt) ->
        // Referenz HiddenSingleTechnique: p2 gehört Zeile 1, Rest entfällt.
        val step = engine.nextStep(s, 0)!!
        assertEquals("hidden_single_row", step.ruleId)
        assertEquals(DeductionKind.ELIMINATE, step.kind)
        assertEquals(2, step.affectedPerson)
        assertEquals(setOf(0, 2), step.eliminatedCells)
        assertEquals(2, step.difficultyWeight)
    }

    @Test
    fun `Gebiete sind keine Latin-Square-Einheit - p dort kandidiert schließt q nicht aus`() {
        // Gegenbeispiel aus Issue #44: Alle Kandidaten von p1 liegen in Gebiet 1,
        // p2 hat dort ebenfalls einen Kandidaten (Zelle 23, andere Zeile/Spalte als
        // alle p1-Kandidaten). Eine gültige Lösung platziert p1 und p2 BEIDE im
        // Gebiet (z. B. p1@16, p2@23). Die frühere HiddenAreaRule eliminierte 23
        // für p2 trotzdem – unsound, weil sie Gebiete wie Zeilen/Spalten behandelte
        // (genau eine Person pro Einheit). Gebiete dürfen mehrere Personen enthalten.
        val regions = IntArray(25) { 0 }.also { it[16] = 1; it[17] = 1; it[23] = 1 }
        // p1 erhaelt Zelle 15 (Gebiet 0) als Kandidat, damit die Mord-Regel
        // (Referenz MurderTechnique) hier nicht greift: waere p1 sicher im
        // Gebiet des Opfers, waere er der Taeter und p2 muesste 23 aufgeben.
        val marks = List(25) { 0 }.toMutableList()
        for (cell in 0 until 25) {
            if (cell != 15 && cell != 16 && cell != 17) marks[cell] = marks[cell] or 0b0001 // p1 auf 15/16/17
            if (cell != 23 && cell != 5) marks[cell] = marks[cell] or 0b0010 // p2 nur auf 23/5
        }
        val s = engine.initialState(
            size, regions, victimCell, IntArray(25), emptyList(),
            IntArray(25), emptySet(), IntArray(25), marks
        )
        assertEquals(setOf(15, 16, 17), s.candidates[1].toSet())
        assertEquals(setOf(23, 5), s.candidates[2].toSet())
        // keine verbleibende Regel darf p2 auf Zelle 23 eliminieren
        for (rule in engine.rules) {
            val step = rule.findStep(s, 0) ?: continue
            if (step.kind == DeductionKind.ELIMINATE && step.affectedPerson == 2) {
                assertTrue("unsounde Eliminierung durch ${rule.id}", 23 !in step.eliminatedCells)
            }
        }
    }

    @Test
    fun `CulpritIdentified - genau eine Person kann im Opfer-Gebiet stehen`() {
        // p4 steht platziert im Gebiet des Opfers (Zelle 16, Gebiet 1), Opfer auf 23.
        // Regel direkt geprüft (im Engine-Verlauf feuern ggf. zuerst andere Regeln).
        val values = IntArray(25).also { it[16] = 4; it[23] = 5 }
        val s = state(values)
        val step = CulpritIdentifiedRule.findStep(s, 0)!!
        assertEquals(DeductionKind.CULPRIT_IDENTIFIED, step.kind)
        assertEquals("culprit_identified", step.ruleId)
        assertEquals(4, step.affectedPerson)
        // nach Anwendung ist der Täter im Zustand markiert und die Regel feuert nicht erneut
        val next = engine.apply(s, step)
        assertEquals(4, next.culpritIdentified)
        assertNull(CulpritIdentifiedRule.findStep(next, 1))
    }

    @Test
    fun `CulpritIdentified - unplatziertes Opfer wird ueber die Identitaet ausgeschlossen`() {
        // Generator-Kontext (Issue #48): kein Given, Opfer (p5) noch nicht platziert.
        // Nur das Opfer hat Kandidaten im Opfer-Gebiet (Gebiet 1 = Zellen 16 und 23);
        // die Verdächtigen sind dort per Markierung (Bit p-1) ausgeschlossen.
        val marks = List(25) { 0 }.toMutableList().also {
            it[16] = 0b1111
            it[23] = 0b1111
        }
        val s = engine.initialState(
            size, regions, victimCell, IntArray(25), emptyList(),
            IntArray(25), emptySet(), IntArray(25), marks, victimPerson = 5
        )
        // Opfer als einzige „mögliche“ Person im Gebiet wäre der Täter – unsinnig:
        // die Regel darf nicht feuern.
        assertNull(CulpritIdentifiedRule.findStep(s, 0))

        // Bekommt genau ein Verdächtiger Kandidaten im Opfer-Gebiet, feuert die
        // Regel für ihn – nicht für das Opfer.
        s.candidates[4].add(16)
        val step = CulpritIdentifiedRule.findStep(s, 0)!!
        assertEquals(DeductionKind.CULPRIT_IDENTIFIED, step.kind)
        assertEquals(4, step.affectedPerson)
    }

    @Test
    fun `vollständig platziertes Brett hat keinen ELIMINATE- oder PLACE-Schritt mehr`() {
        val solution = IntArray(25).also { it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5 }
        val s = state(solution)
        val step = engine.nextStep(s, 0)
        assertTrue(step == null || step.kind == DeductionKind.CULPRIT_IDENTIFIED)
    }
}
