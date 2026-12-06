package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuClueEvalObjectTest {

    private val size = 3
    private val cells = size * size
    private val carpet = MurdokuObject.CARPET.ordinal + 1
    private val regions = IntArray(cells) { 0 }
    // Teppich auf Zelle 0 und 4
    private val objects = IntArray(cells) { i -> if (i == 0 || i == 4) carpet else 0 }

    private fun clue(type: MurdokuClueType) = MurdokuClue(suspect = 1, type = type, other = carpet)

    @Test
    fun `ALONE_ON_OBJECT holds wenn nur der Verdächtige auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 1 }
        assertTrue(MurdokuClueEval.holds(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT holds schlägt fehl wenn eine andere Person auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 1; it[4] = 2 }
        assertFalse(MurdokuClueEval.holds(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT holds schlägt fehl wenn der Verdächtige nicht auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[1] = 1 }
        assertFalse(MurdokuClueEval.holds(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT violated bei anderer Person auf dem Teppich`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 1; it[4] = 2 }
        assertTrue(MurdokuClueEval.violated(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT violated wenn der Verdächtige nicht auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[1] = 1 }
        assertTrue(MurdokuClueEval.violated(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT nicht verletzt wenn nur der Verdächtige auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 1 }
        assertFalse(MurdokuClueEval.violated(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `NOT_ON_OBJECT holds neben dem Teppich und violated auf dem Teppich`() {
        val neben = IntArray(cells) { 0 }.also { it[1] = 1 }
        val auf = IntArray(cells) { 0 }.also { it[0] = 1 }
        assertTrue(MurdokuClueEval.holds(clue(MurdokuClueType.NOT_ON_OBJECT), neben, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.holds(clue(MurdokuClueType.NOT_ON_OBJECT), auf, size, regions, -1, objects))
        assertTrue(MurdokuClueEval.violated(clue(MurdokuClueType.NOT_ON_OBJECT), auf, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.violated(clue(MurdokuClueType.NOT_ON_OBJECT), neben, size, regions, -1, objects))
    }

    @Test
    fun `Only person on a carpet - zwei Personen auf dem Teppich ist ein Fehler`() {
        // Clue aus dem Freitext parsen: Person 1 ist die einzige Person auf einem Teppich
        val parsed = MurdokuClueParser.parse("The only person on a carpet.", suspect = 1)
        assertEquals(1, parsed.size)
        val clue = parsed[0]
        assertEquals(MurdokuClueType.ALONE_ON_OBJECT, clue.type)
        assertEquals(carpet, clue.other)

        // BEIDE Personen (1 und 2) stehen auf Teppich-Zellen (0 und 4) -> definitiv verletzt
        val beideDrauf = IntArray(cells) { 0 }.also { it[0] = 1; it[4] = 2 }
        assertTrue(MurdokuClueEval.violated(clue, beideDrauf, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.holds(clue, beideDrauf, size, regions, -1, objects))
        // gemeldet wird die Person, deren Hinweis verletzt ist (der Verdächtige selbst)
        assertEquals(1, MurdokuClueEval.offender(clue, beideDrauf, size, regions, objects))

        // nur der Verdächtige auf dem Teppich -> kein Fehler
        val nurVerdächtiger = IntArray(cells) { 0 }.also { it[0] = 1 }
        assertFalse(MurdokuClueEval.violated(clue, nurVerdächtiger, size, regions, -1, objects))
        assertTrue(MurdokuClueEval.holds(clue, nurVerdächtiger, size, regions, -1, objects))

        // zweite Person auf dem Teppich, Verdächtiger daneben -> ebenfalls verletzt
        val verdächtigerDaneben = IntArray(cells) { 0 }.also { it[1] = 1; it[4] = 2 }
        assertTrue(MurdokuClueEval.violated(clue, verdächtigerDaneben, size, regions, -1, objects))
    }

    @Test
    fun `NOT_NEXT_TO_OBJECT_TYPE holds neben anderem Objekt und violated neben dem Teppich`() {
        val shrub = MurdokuObject.SHRUB.ordinal + 1
        val objs = IntArray(cells) { i -> if (i == 0) shrub else 0 }
        val c = MurdokuClue(suspect = 1, type = MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, other = carpet)
        // Person auf Zelle 1 (neben Teppich auf 0) -> verletzt; auf Zelle 8 (nicht neben 0) -> ok
        val nebenTeppich = IntArray(cells) { 0 }.also { it[1] = 1 }
        val nichtNeben = IntArray(cells) { 0 }.also { it[8] = 1 }
        assertTrue(MurdokuClueEval.violated(c, nebenTeppich, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.holds(c, nebenTeppich, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.violated(c, nichtNeben, size, regions, -1, objs))
        assertTrue(MurdokuClueEval.holds(c, nichtNeben, size, regions, -1, objs))
    }

    @Test
    fun `ANY_OF holds wenn eine Alternative erfuellt ist und violated erst wenn alle verletzt`() {
        val shrub = MurdokuObject.SHRUB.ordinal + 1
        val plant = MurdokuObject.PLANT.ordinal + 1
        val objs = IntArray(cells) { i -> if (i == 0) shrub else if (i == 2) plant else 0 }
        val anyOf = MurdokuClue(
            suspect = 1, type = MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = shrub),
                MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = plant)
            )
        )
        // neben Shrub (Zelle 1) -> erfuellt, nicht verletzt
        val nebenShrub = IntArray(cells) { 0 }.also { it[1] = 1 }
        assertTrue(MurdokuClueEval.holds(anyOf, nebenShrub, size, regions, -1, objs))
        assertFalse(MurdokuClueEval.violated(anyOf, nebenShrub, size, regions, -1, objs))
        // neben keinem der beiden (Zelle 8) -> verletzt
        val nirgendwo = IntArray(cells) { 0 }.also { it[8] = 1 }
        assertFalse(MurdokuClueEval.holds(anyOf, nirgendwo, size, regions, -1, objs))
        assertTrue(MurdokuClueEval.violated(anyOf, nirgendwo, size, regions, -1, objs))
    }
}
