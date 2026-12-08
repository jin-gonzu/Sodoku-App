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
 * Clue "einzige Person neben einer Pflanze" (ALONE_NEXT_TO_OBJECT_TYPE):
 * Der Verdächtige muss neben dem Objekt-Typ stehen UND kein anderer darf neben
 * einem solchen Objekt stehen. Steht eine andere Person (z. B. B im Garten) neben
 * der Pflanze, ist der Clue definitiv verletzt - gemeldet wird der Verdächtige des Clues.
 */
class MurdokuAloneNextToObjectTest {

    private val size = 3
    private val cells = size * size
    private val plant = MurdokuObject.PLANT.ordinal + 1
    private val carpet = MurdokuObject.CARPET.ordinal + 1
    private val regions = IntArray(cells) { 0 }
    // Pflanze auf Zelle 4 (Mitte); Teppich auf Zellen 0 und 1
    private val objects = IntArray(cells) { i ->
        when (i) {
            4 -> plant
            0, 1 -> carpet
            else -> 0
        }
    }

    private fun onlyBesidePlant(suspect: Int) =
        MurdokuClue(suspect, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, other = plant)

    // Zellen neben der Pflanze (Zelle 4): 1, 3, 5, 7

    @Test
    fun `holds wenn nur der Verdächtige neben der Pflanze steht`() {
        val values = IntArray(cells) { 0 }.also { it[1] = 1; it[0] = 2; it[8] = 3 }
        val clue = onlyBesidePlant(1)
        assertTrue(MurdokuClueEval.holds(clue, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
    }

    @Test
    fun `violated wenn eine andere Person neben der Pflanze steht - gemeldet wird der Verdächtige`() {
        // A (1) neben der Pflanze auf Zelle 1, B (2) ebenfalls neben der Pflanze auf Zelle 5
        val values = IntArray(cells) { 0 }.also { it[1] = 1; it[5] = 2; it[8] = 3 }
        val clue = onlyBesidePlant(1)
        assertTrue(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.holds(clue, values, size, regions, -1, objects))
        assertEquals(1, MurdokuClueEval.offender(clue, values, size, regions, objects))
    }

    @Test
    fun `violated auch wenn der Verdächtige noch nicht platziert ist, aber eine andere neben der Pflanze steht`() {
        val values = IntArray(cells) { 0 }.also { it[5] = 2; it[8] = 3 }
        val clue = onlyBesidePlant(1)
        assertTrue(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
        assertEquals(1, MurdokuClueEval.offender(clue, values, size, regions, objects))
    }

    @Test
    fun `violated wenn der Verdächtige selbst nicht neben der Pflanze steht - Verursacher ist der Verdächtige`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 1; it[2] = 2; it[8] = 3 }
        val clue = onlyBesidePlant(1)
        assertTrue(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.holds(clue, values, size, regions, -1, objects))
        assertEquals(1, MurdokuClueEval.offender(clue, values, size, regions, objects))
    }

    @Test
    fun `nicht verletzt wenn niemand neben der Pflanze steht und der Verdächtige unplatziert ist`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 2; it[8] = 3 }
        assertFalse(MurdokuClueEval.violated(onlyBesidePlant(1), values, size, regions, -1, objects))
    }

    @Test
    fun `ohne Objekt-Daten nicht auswertbar`() {
        val values = IntArray(cells) { 0 }.also { it[1] = 1; it[5] = 2 }
        val clue = onlyBesidePlant(1)
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, -1, IntArray(0)))
        assertFalse(MurdokuClueEval.holds(clue, values, size, regions, -1, IntArray(0)))
    }

    @Test
    fun `ALONE_ON_OBJECT - gemeldet wird der Verdächtige`() {
        // A (1) und B (2) stehen beide auf Teppich-Zellen (0 und 1)
        val values = IntArray(cells) { 0 }.also { it[0] = 1; it[1] = 2; it[8] = 3 }
        val clue = MurdokuClue(1, MurdokuClueType.ALONE_ON_OBJECT, other = carpet)
        assertTrue(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
        assertEquals(1, MurdokuClueEval.offender(clue, values, size, regions, objects))
    }

    @Test
    fun `Gebietsgrenze zaehlt nicht als neben - andere Region neben der Pflanze ist erlaubt`() {
        // Pflanze auf Zelle 4 (Region 0); Zelle 1 liegt orthogonal daneben, aber in Region 1
        val regionsOther = IntArray(cells) { if (it == 1) 1 else 0 }
        val values = IntArray(cells) { 0 }.also { it[3] = 1; it[1] = 2; it[8] = 3 }
        val clue = onlyBesidePlant(1)
        // B (2) auf Zelle 1: angrenzend, aber andere Region -> nicht "neben" der Pflanze
        assertFalse(MurdokuClueEval.violated(clue, values, size, regionsOther, -1, objects))
        assertTrue(MurdokuClueEval.holds(clue, values, size, regionsOther, -1, objects))
        // dieselbe Belegung in einer Region -> B zählt als neben der Pflanze
        assertTrue(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
        assertEquals(1, MurdokuClueEval.offender(clue, values, size, regions, objects))
    }

    @Test
    fun `zweiter Objekttyp (value) zaehlt ebenfalls als neben`() {
        // Pflanze auf Zelle 4, Strauch auf Zelle 8; Clue erlaubt neben Pflanze ODER Strauch
        val shrub = MurdokuObject.SHRUB.ordinal + 1
        val objects2 = objects.copyOf().also { it[8] = shrub }
        val clue = MurdokuClue(1, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, other = plant, value = shrub)
        // A (1) neben Pflanze auf Zelle 1, B (2) neben Strauch auf Zelle 7, C (3) auf Zelle 0 (nirgends neben)
        val values = IntArray(cells) { 0 }.also { it[1] = 1; it[7] = 2; it[0] = 3 }
        assertTrue(MurdokuClueEval.violated(clue, values, size, regions, -1, objects2))
        assertEquals(1, MurdokuClueEval.offender(clue, values, size, regions, objects2))
        // B und C nicht neben Strauch/Pflanze -> alles ok
        val ok = IntArray(cells) { 0 }.also { it[1] = 1; it[2] = 2; it[6] = 3 }
        assertFalse(MurdokuClueEval.violated(clue, ok, size, regions, -1, objects2))
        assertTrue(MurdokuClueEval.holds(clue, ok, size, regions, -1, objects2))
    }

    @Test
    fun `holds schlägt fehl wenn der Verdächtige unplatziert ist`() {
        val values = IntArray(cells) { 0 }.also { it[2] = 2; it[8] = 3 }
        assertFalse(MurdokuClueEval.holds(onlyBesidePlant(1), values, size, regions, -1, objects))
    }

    // --- Endverifikation auf voll platziertem Brett ---

    private fun stateWith(
        placed: IntArray,
        clues: List<MurdokuClue>,
        regionsOverride: IntArray? = null
    ) = MurdokuState(
        size = size,
        regions = (regionsOverride ?: regions).toList(),
        victimCell = 8,
        victimPerson = 3,
        givens = placed.toList(),
        clues = clues,
        objects = objects.toList(),
        solution = placed.toList(),
        values = placed.toList(),
        marks = List(cells) { 0 },
        isLoading = false
    )

    @Test
    fun `Endverifikation - B steht neben der Pflanze im Garten - A wird als falsch gemeldet`() {
        // Opfer (3) auf Zelle 8, A (1) neben Pflanze auf Zelle 1, B (2) neben Pflanze auf Zelle 5
        val placed = IntArray(cells) { 0 }.also { it[8] = 3; it[1] = 1; it[5] = 2 }
        val s = stateWith(placed, listOf(onlyBesidePlant(1)))
        assertTrue(s.allPlaced)
        assertFalse(s.finished)
        val (clue, offender) = s.firstViolation()!!
        assertEquals(1, clue.suspect)
        assertEquals(MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, clue.type)
        assertEquals(1, offender)
    }

    @Test
    fun `Endverifikation - niemand sonst neben der Pflanze - Fall gelöst`() {
        val placed = IntArray(cells) { 0 }.also { it[8] = 3; it[1] = 1; it[2] = 2 }
        // Gebiet 1 = Zellen 2 und 8: Opfer (3) mit genau einem Verdächtigen (2) –
        // Regel „alleine mit dem Mörder“ (Issue #57). Pflanze (Zelle 4) bleibt mit
        // A (Zelle 1) im selben Gebiet 0 – „neben“ bleibt erfüllt.
        val regionsVictim = IntArray(cells) { if (it == 2 || it == 8) 1 else 0 }
        val s = stateWith(placed, listOf(onlyBesidePlant(1)), regionsVictim)
        assertTrue(s.allPlaced)
        assertTrue(s.finished)
        assertNull(s.firstViolation())
    }
}
