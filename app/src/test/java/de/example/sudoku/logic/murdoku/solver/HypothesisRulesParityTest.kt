package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.solver.rules.CaseSplitRule
import de.example.sudoku.logic.murdoku.solver.rules.EmptyRoomForcingRule
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.walkableCellsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Referenz-Paritaet Batch D (Hypothesen-Ebene):
 *  - EmptyRoomForcingTechnique: "Welches Gebiet bleibt leer?" – stirbt JEDE
 *    denkbare Belegung eines Gebiets schnell im Widerspruch, bleibt es leer.
 *  - CaseSplitTechnique convergentOnly: "egal wo X steht, dieselben Zellen
 *    bleiben blockiert" – reine Deduktion, niemals Widerspruchs-Beweis.
 *  - CaseSplitTechnique tight: kurzer Widerspruch "Angenommen X steht hier ->
 *    jemandem bleibt kein Platz" schliesst den Kandidaten aus.
 *
 * Trial-Semantik wie Referenz SolveContext.place: die hypothetische Platzierung
 * streicht Zelle samt Zeile und Spalte aus allen anderen Domaenen.
 */
class HypothesisRulesParityTest {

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
    fun `emptyRoomForcing streicht das Gebiet, dessen jede Belegung stirbt`() {
        // Gebiet 2 = Zellen 12-15 (Zeile 3). Nur p1 erreicht es (Zellen 13, 14).
        // p1@13 streicht Spalte 1 -> p2 {1,5,9} (alles Spalte 1) leer -> tot.
        // p1@14 streicht Spalte 2 -> p3 {2,6,10} (alles Spalte 2) leer -> tot.
        // Jede Belegung stirbt sofort -> Gebiet 2 bleibt leer.
        val marks = marksByAllowed(
            size, mapOf(
                1 to setOf(1, 13, 14),
                2 to setOf(1, 5, 9),
                3 to setOf(2, 6, 10),
                4 to (0..7).toSet()
            )
        )
        val clues = listOf(MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 1))
        val st = state(size, regions, clues, marks, victimPerson = 4)
        val step = engine(EmptyRoomForcingRule(base, 2)).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("empty_room_forcing", step!!.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals(setOf(13, 14), step.eliminatedCells)
    }

    @Test
    fun `emptyRoomForcing schweigt, wenn eine Belegung ueberlebt`() {
        // Gebiete: 0 = Rest, 1 = {12,13}, 2 = {3,14,15}. Gebiet 2 hat zwei
        // Sitze: p1@14 und p2@3. p2@3 stirbt (Opfer p4 {3,15} verliert beide
        // Zellen an Spalte 3), aber p1@14 ueberlebt: das Opfer landet per
        // Single-Candidate auf 3, p2 auf 0 – kein Widerspruch. Also kann
        // Gebiet 2 belegt sein -> kein Schritt.
        val regions2 = IntArray(size * size) { if (it == 3 || it == 14 || it == 15) 2 else if (it == 12 || it == 13) 1 else 0 }
        val marks = marksByAllowed(
            size, mapOf(
                1 to setOf(1, 14),
                2 to setOf(3, 4),
                3 to setOf(5, 9),
                4 to setOf(3, 15)
            )
        )
        val clues = listOf(MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 1))
        val st = state(size, regions2, clues, marks, victimPerson = 4)
        assertNull(engine(EmptyRoomForcingRule(base, 2)).nextStep(st, 0))
    }

    @Test
    fun `caseSplit convergent schneidet Zellen, die in JEDEM Fall unmoeglich sind`() {
        // p1 {13,14} belegt in jedem Fall Zeile 3 -> p2s Zeile-3-Zelle 13
        // ist in JEDEM Fall blockiert ("egal wo p1 steht"). Beide Zweige
        // bleiben lebendig (forced_cell beschraenkt p3 auf 8 und p4 auf 7,
        // niemand stirbt) -> saubere Konvergenz, kein Widerspruchs-Beweis.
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
        assertEquals(2, step.affectedPerson)
        assertEquals(setOf(13), step.eliminatedCells)
    }

    @Test
    fun `caseSplit convergent eliminiert nie per Widerspruch`() {
        // p1@12 toetet p2 ({0} liegt in Spalte 0) -> ein toter Zweig. Der
        // konvergente Modus darf das NICHT als "p1 kann nicht auf 12 stehen"
        // verwenden: Person p1 wird komplett uebersprungen. Keine weitere
        // Person hat 2-3 Kandidaten -> kein Schritt.
        val marks = marksByAllowed(
            size, mapOf(
                1 to setOf(12, 15),
                2 to setOf(0),
                3 to setOf(5),
                4 to setOf(3, 8)
            )
        )
        val st = state(size, regions, marks = marks, victimPerson = 4)
        assertNull(engine(CaseSplitRule(base, convergentOnly = true)).nextStep(st, 0))
    }

    @Test
    fun `caseSplit tight eliminiert den Kandidaten des toten Zweigs`() {
        // "Angenommen p1 steht auf Zelle 12 (Spalte 0): p2 {0} hat dann keinen
        // Platz -> Zelle 12 ist unmoeglich." Kurzer Widerspruch, erlaubt.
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
        assertEquals(1, step.affectedPerson)
        assertEquals(setOf(12), step.eliminatedCells)
    }

    @Test
    fun `generatorRules enthaelt keinen CaseSplit`() {
        // Referenz noCaseSplit: Der Generator nimmt niemals eine echte
        // Fallunterscheidung als menschlich loesbar an.
        val gen = DeductionEngine.generatorRules()
        assertNull(gen.firstOrNull { it is CaseSplitRule })
        assertNotNull(gen.firstOrNull { it is EmptyRoomForcingRule })
        val def = DeductionEngine.defaultRules()
        assertEquals(2, def.filterIsInstance<CaseSplitRule>().size)
        assertNotNull(def.firstOrNull { it is EmptyRoomForcingRule })
    }
}
