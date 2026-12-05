package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuClueParserTest {

    private fun carpet() = MurdokuObject.CARPET.ordinal + 1
    private fun chair() = MurdokuObject.CHAIR.ordinal + 1
    private fun bed() = MurdokuObject.BED.ordinal + 1
    private fun car() = MurdokuObject.CAR.ordinal + 1
    private fun oil() = MurdokuObject.OIL.ordinal + 1

    @Test
    fun `only person on a carpet wird zu ALONE_ON_OBJECT`() {
        val clues = MurdokuClueParser.parse("The only person on a carpet.", suspect = 7)
        assertEquals(listOf(MurdokuClue(7, MurdokuClueType.ALONE_ON_OBJECT, other = carpet())), clues)
    }

    @Test
    fun `only person sitting in a chair wird erkannt`() {
        val clues = MurdokuClueParser.parse("She was the only person sitting in a chair.", suspect = 2)
        assertEquals(listOf(MurdokuClue(2, MurdokuClueType.ALONE_ON_OBJECT, other = chair())), clues)
    }

    @Test
    fun `only person on a bed in the house ignoriert Zusatztext`() {
        val clues = MurdokuClueParser.parse("He was the only person\non a bed in the house.", suspect = 1)
        assertEquals(listOf(MurdokuClue(1, MurdokuClueType.ALONE_ON_OBJECT, other = bed())), clues)
    }

    @Test
    fun `only person in a car matcht nicht carpet`() {
        val clues = MurdokuClueParser.parse("He was the only person in a car.", suspect = 3)
        assertEquals(listOf(MurdokuClue(3, MurdokuClueType.ALONE_ON_OBJECT, other = car())), clues)
    }

    @Test
    fun `only person on a water puddle wird zu OEL`() {
        val clues = MurdokuClueParser.parse("He was the only person on a water puddle.", suspect = 4)
        assertEquals(listOf(MurdokuClue(4, MurdokuClueType.ALONE_ON_OBJECT, other = oil())), clues)
    }

    @Test
    fun `not on a carpet wird zu NOT_ON_OBJECT`() {
        val clues = MurdokuClueParser.parse("He was not on a carpet.", suspect = 5)
        assertEquals(listOf(MurdokuClue(5, MurdokuClueType.NOT_ON_OBJECT, other = carpet())), clues)
    }

    @Test
    fun `not on a mud puddle wird zu NOT_ON_OBJECT OEL`() {
        val clues = MurdokuClueParser.parse("He was not on a mud puddle. ", suspect = 6)
        assertEquals(listOf(MurdokuClue(6, MurdokuClueType.NOT_ON_OBJECT, other = oil())), clues)
    }

    @Test
    fun `not sitting in a chair wird erkannt`() {
        val clues = MurdokuClueParser.parse("He was not sitting in a chair.", suspect = 1)
        assertEquals(listOf(MurdokuClue(1, MurdokuClueType.NOT_ON_OBJECT, other = chair())), clues)
    }

    @Test
    fun `unbekannte Objekte und Raum-Clues bleiben Freitext`() {
        assertTrue(MurdokuClueParser.parse("He was the only person sitting in any Store.", suspect = 1).isEmpty())
        assertTrue(MurdokuClueParser.parse("He was the only person on a path tile.", suspect = 1).isEmpty())
        assertTrue(MurdokuClueParser.parse("He was in the Bathroom.", suspect = 1).isEmpty())
        assertTrue(MurdokuClueParser.parse("He was not in the first or in the last column.", suspect = 1).isEmpty())
        assertTrue(MurdokuClueParser.parse("He was beside a tree.", suspect = 1).isEmpty())
    }

    @Test
    fun `parseAll vergibt suspect aus dem Index`() {
        val clues = MurdokuClueParser.parseAll(listOf("The only person on a carpet.", "He was not on a carpet."))
        assertEquals(2, clues.size)
        assertEquals(1, clues[0].suspect)
        assertEquals(MurdokuClueType.ALONE_ON_OBJECT, clues[0].type)
        assertEquals(2, clues[1].suspect)
        assertEquals(MurdokuClueType.NOT_ON_OBJECT, clues[1].type)
    }

    @Test
    fun `mehrere Muster in einem Text werden alle erkannt`() {
        val clues = MurdokuClueParser.parse("He was not on a carpet. She was the only person on a bed.", suspect = 1)
        assertEquals(
            listOf(
                MurdokuClue(1, MurdokuClueType.NOT_ON_OBJECT, other = carpet()),
                MurdokuClue(1, MurdokuClueType.ALONE_ON_OBJECT, other = bed())
            ),
            clues
        )
    }
}
