package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Clue "nicht auf Teppich" (NOT_ON_OBJECT mit CARPET): Steht die Person auf einem
 * Teppich-Feld, ist der Clue definitiv verletzt (holds = false, violated = true) -
 * sowohl in der Einzelpruefung als auch in der Endverifikation eines voll
 * platzierten Bretts ([MurdokuState.firstViolatedClue] nennt den Verdächtigen).
 */
class MurdokuCarpetClueTest {

    private val size = 3
    private val cells = size * size
    private val carpet = MurdokuObject.CARPET.ordinal + 1
    private val chair = MurdokuObject.CHAIR.ordinal + 1
    private val regions = IntArray(cells) { 0 }
    // Teppich belegt zwei Zellen (0 und 1), Stuhl auf Zelle 8
    private val objects = IntArray(cells) { i ->
        when (i) {
            0, 1 -> carpet
            8 -> chair
            else -> 0
        }
    }

    private fun notOnCarpet(suspect: Int) =
        MurdokuClue(suspect, MurdokuClueType.NOT_ON_OBJECT, other = carpet)

    @Test
    fun `nicht auf Teppich - violated wenn Person auf Teppich-Zelle steht`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 2 }
        val clue = notOnCarpet(2)
        assertTrue(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.holds(clue, values, size, regions, -1, objects))
    }

    @Test
    fun `nicht auf Teppich - auch die zweite Teppich-Zelle verletzt den Clue`() {
        val values = IntArray(cells) { 0 }.also { it[1] = 2 }
        assertTrue(MurdokuClueEval.violated(notOnCarpet(2), values, size, regions, -1, objects))
    }

    @Test
    fun `nicht auf Teppich - holds wenn Person neben dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[2] = 2 }
        val clue = notOnCarpet(2)
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
        assertTrue(MurdokuClueEval.holds(clue, values, size, regions, -1, objects))
    }

    @Test
    fun `nicht auf Teppich - holds wenn Person auf einem anderen Objekt steht`() {
        val values = IntArray(cells) { 0 }.also { it[8] = 2 }
        val clue = notOnCarpet(2)
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
        assertTrue(MurdokuClueEval.holds(clue, values, size, regions, -1, objects))
    }

    @Test
    fun `nicht auf Teppich - ohne Objekt-Daten nicht auswertbar`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 2 }
        val clue = notOnCarpet(2)
        // objects leer -> Clue kann weder halten noch verletzt sein
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, -1, IntArray(0)))
        assertFalse(MurdokuClueEval.holds(clue, values, size, regions, -1, IntArray(0)))
    }

    @Test
    fun `nicht auf Teppich - nicht platzierte Person ist nicht verletzt`() {
        val values = IntArray(cells) { 0 }
        assertFalse(MurdokuClueEval.violated(notOnCarpet(2), values, size, regions, -1, objects))
    }

    // --- Endverifikation auf voll platziertem Brett ---

    private fun stateWith(placed: IntArray, clues: List<MurdokuClue>, regionsOverride: IntArray? = null) = MurdokuState(
        size = size,
        regions = (regionsOverride ?: regions).toList(),
        victimCell = 4,
        victimPerson = 1,
        givens = placed.toList(),
        clues = clues,
        objects = objects.toList(),
        solution = placed.toList(),
        values = placed.toList(),
        marks = List(cells) { 0 },
        isLoading = false
    )

    @Test
    fun `Endverifikation - voll platziert, Person steht auf Teppich trotz nicht-auf-Teppich-Clue`() {
        // Opfer (1) auf Zelle 4, Person 2 auf Teppich-Zelle 0, Person 3 auf Zelle 5
        val placed = IntArray(cells) { 0 }.also { it[4] = 1; it[0] = 2; it[5] = 3 }
        val s = stateWith(placed, listOf(notOnCarpet(2)))
        assertTrue(s.allPlaced)
        assertFalse(s.cluesHold)
        assertFalse(s.finished)
        val violated = s.firstViolatedClue()
        assertEquals(2, violated?.suspect)
        assertEquals(MurdokuClueType.NOT_ON_OBJECT, violated?.type)
    }

    @Test
    fun `Endverifikation - voll platziert, Person steht neben dem Teppich - Fall geloest`() {
        val placed = IntArray(cells) { 0 }.also { it[4] = 1; it[2] = 2; it[5] = 3 }
        // Gebiet 1 = Zellen 2 und 4: Opfer (1) mit genau einem Verdächtigen (2) –
        // Regel „alleine mit dem Mörder“ (Issue #57).
        val regionsVictim = IntArray(cells) { if (it == 2 || it == 4) 1 else 0 }
        val s = stateWith(placed, listOf(notOnCarpet(2)), regionsVictim)
        assertTrue(s.allPlaced)
        assertTrue(s.cluesHold)
        assertTrue(s.finished)
        assertNull(s.firstViolatedClue())
    }
}
