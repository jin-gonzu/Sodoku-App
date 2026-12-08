package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.personLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Opfer noch nicht positioniert (victimCell = -1, z. B. Level mit versteckter
 * Opfer-Karte vor dem Platzieren des Opfers durch den User). Die Opfer-Person
 * selbst ist dabei bekannt (victimPerson gesetzt).
 */
class MurdokuVictimTest {

    private val size = 5
    // Gebiet 0 = Zellen 0, 1, 6: Opfer (Person 1) auf Zelle 0 mit genau EINEM
    // Verdächtigen (Person 2 auf Zelle 6) – Regel „alleine mit dem Mörder“ (Issue #57).
    private val regions = IntArray(size * size) { if (it == 0 || it == 1 || it == 6) 0 else 1 }
    // Personen 1..5 auf der Diagonalen platziert (konfliktfrei, vollstaendig)
    private val values = IntArray(size * size) { i -> if (i % (size + 1) == 0) i / (size + 1) + 1 else 0 }

    @Test
    fun `Opfer-Clues ohne gesetztes Opfer sind weder erfuellt noch verletzt`() {
        val victimClues = listOf(
            MurdokuClue(1, MurdokuClueType.NOT_AREA_OF_VICTIM),
            MurdokuClue(1, MurdokuClueType.NOT_IN_ROW_OF_VICTIM),
            MurdokuClue(1, MurdokuClueType.NOT_IN_COL_OF_VICTIM),
            MurdokuClue(1, MurdokuClueType.NEXT_TO_VICTIM),
            MurdokuClue(1, MurdokuClueType.NOT_NEXT_TO_VICTIM)
        )
        for (clue in victimClues) {
            assertFalse("holds: $clue", MurdokuClueEval.holds(clue, values, size, regions, victimCell = -1))
            assertFalse("violated: $clue", MurdokuClueEval.violated(clue, values, size, regions, victimCell = -1))
        }
    }

    @Test
    fun `mit gesetztem Opfer werden Opfer-Clues normal ausgewertet`() {
        // alle Zellen in Region 0, Opfer auf Zelle 0 (dort steht Person 1)
        val clue = MurdokuClue(1, MurdokuClueType.NOT_AREA_OF_VICTIM)
        assertFalse(MurdokuClueEval.holds(clue, values, size, regions, victimCell = 0))
        assertTrue(MurdokuClueEval.violated(clue, values, size, regions, victimCell = 0))
    }

    @Test
    fun `Level mit Opfer ist erst nach Positionieren des Opfers geloest`() {
        // Opfer-Person ist bekannt (victimPerson gesetzt), aber noch nicht platziert (victimCell = -1)
        val base = MurdokuState(
            size = size,
            regions = regions.toList(),
            victimCell = -1,
            victimPerson = 1,
            givens = values.toList(),
            solution = values.toList(),
            values = values.toList(),
            marks = List(size * size) { 0 },
            isLoading = false
        )
        assertTrue(base.allPlaced)
        assertFalse("Opfer-Person bekannt, aber victimSet ohne victimCell = false", base.victimSet)
        assertFalse("ohne positioniertes Opfer nicht finished", base.finished)
        val positioned = base.copy(victimCell = 0)
        assertTrue(positioned.victimSet)
        assertTrue("mit positioniertem Opfer finished", positioned.finished)
    }

    @Test
    fun `Level mit positioniertem Opfer ist sofort geloest`() {
        val base = MurdokuState(
            size = size,
            regions = regions.toList(),
            victimCell = 0,
            victimPerson = 1,
            givens = values.toList(),
            solution = values.toList(),
            values = values.toList(),
            marks = List(size * size) { 0 },
            isLoading = false
        )
        assertTrue(base.finished)
    }

    @Test
    fun `personLabel ohne gesetztes Opfer - fortlaufende Buchstaben, V bleibt reserviert`() {
        assertEquals("A", personLabel(1, -1))
        assertEquals("E", personLabel(5, -1))
        assertEquals("N", personLabel(14, -1))
        assertEquals("O", personLabel(15, -1))
    }
}
