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
    private val regions = IntArray(size * size) { 0 }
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
}
