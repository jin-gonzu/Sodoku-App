package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Endverifikation: Sind alle Personen platziert, muss geprueft werden, ob die
 * Platzierungen zu den Clues passen. Bei vollstaendiger Belegung liefert
 * [MurdokuState.firstViolatedClue] genau den Clue des verletzenden Verdächtigen
 * (Basis der Fehlermeldung im ViewModel), sonst ist der Fall geloest.
 */
class MurdokuEndVerificationTest {

    private val size = 5
    // Gebiet 0 = Zellen 0, 1, 6: Opfer (Person 1) auf Zelle 0 mit genau EINEM
    // Verdächtigen (Person 2 auf Zelle 6) – Regel „alleine mit dem Mörder“ (Issue #57).
    private val regions = IntArray(size * size) { if (it == 0 || it == 1 || it == 6) 0 else 1 }
    // Personen 1..5 auf der Diagonalen platziert (konfliktfrei, vollstaendig)
    private val values = IntArray(size * size) { i -> if (i % (size + 1) == 0) i / (size + 1) + 1 else 0 }

    private fun stateWith(clues: List<MurdokuClue>, placed: IntArray = values) = MurdokuState(
        size = size,
        regions = regions.toList(),
        victimCell = 0,
        victimPerson = 1,
        givens = values.toList(),
        clues = clues,
        solution = values.toList(),
        values = placed.toList(),
        marks = List(size * size) { 0 },
        isLoading = false
    )

    @Test
    fun `voll platziert mit verletztem Clue - firstViolatedClue nennt den Verdächtigen`() {
        // Person 2 steht auf Zelle 6 (Zeile 1), Clue verlangt Zeile 0
        val clue = MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0)
        val s = stateWith(listOf(clue))
        assertTrue(s.allPlaced)
        assertFalse(s.cluesHold)
        assertFalse(s.finished)
        val violated = s.firstViolatedClue()
        assertEquals(clue, violated)
        assertEquals(2, violated?.suspect)
    }

    @Test
    fun `voll platziert mit erfuellten Clues - kein verletzter Clue, Fall geloest`() {
        // Person 2 steht auf Zelle 6 (Zeile 1)
        val clue = MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1)
        val s = stateWith(listOf(clue))
        assertTrue(s.allPlaced)
        assertTrue(s.cluesHold)
        assertTrue(s.finished)
        assertNull(s.firstViolatedClue())
    }

    @Test
    fun `dieselbe Person doppelt in einer Zeile - Konflikt, nicht finished`() {
        // Doppelbelegung derselben Person (nur ueber Vorgaben moeglich, placeAt verschiebt stattdessen)
        val dup = IntArray(size * size) { 0 }.also {
            it[0] = 1; it[1] = 1; it[6] = 2; it[12] = 3; it[18] = 4; it[24] = 5
        }
        val s = stateWith(emptyList(), dup)
        assertTrue(s.conflicts.isNotEmpty())
        assertFalse(s.allPlaced) // Person 1 doppelt -> nicht eindeutig voll platziert
        assertFalse(s.finished)
    }

    @Test
    fun `violations liefert ALLE verletzten Clues samt Verursacher`() {
        // p2 auf Zelle 6 (Zeile 1), p3 auf Zelle 12 (Zeile 2); beide Clues verlangen Zeile 0
        val c2 = MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0)
        val c3 = MurdokuClue(3, MurdokuClueType.IN_ROW, value = 0)
        val s = stateWith(listOf(c2, c3))
        val v = s.violations()
        assertEquals(2, v.size)
        assertEquals(listOf(c2, c3), v.map { it.first })
        assertEquals(listOf(2, 3), v.map { it.second })
        assertEquals(c2 to 2, s.firstViolation())
    }

    @Test
    fun `violations leer wenn alle Clues erfuellt`() {
        val s = stateWith(listOf(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1)))
        assertTrue(s.violations().isEmpty())
        assertNull(s.firstViolation())
    }

    @Test
    fun `ANY_OF-Clue auf State-Ebene verletzt wenn keine Alternative passt`() {
        // p2 auf Zelle 6 (Zeile 1, Spalte 1): weder IN_ROW(0) noch IN_COL(0)
        val anyOf = MurdokuClue(
            2, MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0),
                MurdokuClue(2, MurdokuClueType.IN_COL, value = 0)
            )
        )
        val s = stateWith(listOf(anyOf))
        assertFalse(s.cluesHold)
        assertFalse(s.finished)
        assertEquals(1, s.violations().size)
        assertEquals(2, s.violations()[0].second)
    }

    @Test
    fun `ANY_OF-Clue auf State-Ebene erfuellt wenn eine Alternative passt`() {
        // p2 in Zeile 1: IN_ROW(1) passt
        val anyOf = MurdokuClue(
            2, MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
                MurdokuClue(2, MurdokuClueType.IN_COL, value = 0)
            )
        )
        val s = stateWith(listOf(anyOf))
        assertTrue(s.cluesHold)
        assertTrue(s.finished)
        assertTrue(s.violations().isEmpty())
    }
}
