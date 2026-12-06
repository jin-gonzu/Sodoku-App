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
        // negierte Disjunktion (De Morgan) bleibt Freitext
        assertTrue(MurdokuClueParser.parse("He was not in the first or in the last column.", suspect = 1).isEmpty())
        assertTrue(MurdokuClueParser.parse("He was alone with a man.", suspect = 1).isEmpty())
        assertTrue(MurdokuClueParser.parse("He was alone on a sidewalk.", suspect = 1).isEmpty())
    }

    @Test
    fun `on-in Objekt wird zu ON_OBJECT`() {
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.ON_OBJECT, other = chair())),
            MurdokuClueParser.parse("She was sitting in a chair.", suspect = 1)
        )
        assertEquals(
            listOf(MurdokuClue(2, MurdokuClueType.ON_OBJECT, other = carpet())),
            MurdokuClueParser.parse("He was on a carpet.", suspect = 2)
        )
        assertEquals(
            listOf(MurdokuClue(3, MurdokuClueType.ON_OBJECT, other = car())),
            MurdokuClueParser.parse("She was in the car.", suspect = 3)
        )
        // "not on" darf nicht zusaetzlich als ON_OBJECT geparst werden
        assertEquals(
            listOf(MurdokuClue(5, MurdokuClueType.NOT_ON_OBJECT, other = carpet())),
            MurdokuClueParser.parse("He was not on a carpet.", suspect = 5)
        )
    }

    @Test
    fun `beside Objekt wird zu NEXT_TO_OBJECT_TYPE`() {
        val tree = MurdokuObject.TREE.ordinal + 1
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = tree)),
            MurdokuClueParser.parse("He was beside a tree.", suspect = 1)
        )
        // "beside the same tree" bezieht sich auf eine andere Person -> nicht parsen
        assertTrue(MurdokuClueParser.parse("Someone north of him was beside the same tree.", suspect = 1).isEmpty())
    }

    @Test
    fun `only person beside a plant wird zu ALONE_NEXT_TO_OBJECT_TYPE`() {
        val plant = MurdokuObject.PLANT.ordinal + 1
        assertEquals(
            listOf(MurdokuClue(4, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, other = plant)),
            MurdokuClueParser.parse("He was the only person beside a plant.", suspect = 4)
        )
    }

    @Test
    fun `only person next to a shrub wird zu ALONE_NEXT_TO_OBJECT_TYPE`() {
        val shrub = MurdokuObject.SHRUB.ordinal + 1
        assertEquals(
            listOf(MurdokuClue(2, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, other = shrub)),
            MurdokuClueParser.parse("He was the only person next to a shrub.", suspect = 2)
        )
    }

    @Test
    fun `only person beside a plant erzeugt kein einfaches NEXT_TO_OBJECT_TYPE`() {
        val clues = MurdokuClueParser.parse("He was the only person beside a plant.", suspect = 4)
        assertTrue(clues.none { it.type == MurdokuClueType.NEXT_TO_OBJECT_TYPE })
    }

    @Test
    fun `Zeilen und Spalten werden geparst`() {
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.IN_COL, value = 4)),
            MurdokuClueParser.parse("She was in the fifth column.", suspect = 1)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.LAST_COL)),
            MurdokuClueParser.parse("She was in the last column.", suspect = 1)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.TOP_ROW)),
            MurdokuClueParser.parse("He was in the top row.", suspect = 1)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.BOTTOM_ROW)),
            MurdokuClueParser.parse("He was in the bottom row.", suspect = 1)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 2)),
            MurdokuClueParser.parse("She was in the third row.", suspect = 1)
        )
    }

    @Test
    fun `allein und Ecke werden geparst`() {
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.ALONE_IN_AREA)),
            MurdokuClueParser.parse("He was alone.", suspect = 1)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.CORNER)),
            MurdokuClueParser.parse("He was in a corner of her area.", suspect = 1)
        )
    }

    @Test
    fun `Raum-Clues mit Raumliste werden zu IN_AREA bzw NOT_IN_AREA`() {
        val rooms = listOf("kitchen", "desert")
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.IN_AREA, other = 0)),
            MurdokuClueParser.parse("She was in the kitchen.", suspect = 1, roomNames = rooms)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.NOT_IN_AREA, other = 1)),
            MurdokuClueParser.parse("He was not in the desert.", suspect = 1, roomNames = rooms)
        )
        // Disjunktion mit "or" wird zu ANY_OF beider Raeume
        assertEquals(
            listOf(
                MurdokuClue(
                    1, MurdokuClueType.ANY_OF,
                    alternatives = listOf(
                        MurdokuClue(1, MurdokuClueType.IN_AREA, other = 0),
                        MurdokuClue(1, MurdokuClueType.IN_AREA, other = 1)
                    )
                )
            ),
            MurdokuClueParser.parse("She was in the kitchen or in the desert.", suspect = 1, roomNames = rooms)
        )
    }

    @Test
    fun `Raumname schlaegt Objektwort - bonsai exhibit ist der Raum, nicht das Objekt`() {
        val rooms = listOf("bonsai exhibit")
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.IN_AREA, other = 0)),
            MurdokuClueParser.parse("He was in the Bonsai Exhibit.", suspect = 1, roomNames = rooms)
        )
    }

    @Test
    fun `Richtung und exakter Offset gegen Personennamen werden geparst`() {
        val names = listOf("cameron", "france", "addison")
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.SOUTH_OF, other = 1)),
            MurdokuClueParser.parse("She was south of cameron.", suspect = 1, personNames = names)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.EXACT_ROW_OFFSET, other = 2, value = -1)),
            MurdokuClueParser.parse("He was exactly one row north of france.", suspect = 1, personNames = names)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.EXACT_COL_OFFSET, other = 3, value = -1)),
            MurdokuClueParser.parse("She was one column west of addison.", suspect = 1, personNames = names)
        )
    }

    @Test
    fun `gleicher Bereich wie Personenname wird geparst`() {
        val names = listOf("ali", "benedito", "aldous")
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.SAME_AREA_AS, other = 1)),
            MurdokuClueParser.parse("He was in the same area as ali.", suspect = 1, personNames = names)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.DIFF_AREA_FROM, other = 2)),
            MurdokuClueParser.parse("She was not in the same area as benedito.", suspect = 1, personNames = names)
        )
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.SAME_DIAGONAL, other = 3)),
            MurdokuClueParser.parse("She was in the same diagonal as aldous.", suspect = 1, personNames = names)
        )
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

    @Test
    fun `or-Disjunktion neben Objekttypen wird zu ANY_OF`() {
        val shrub = MurdokuObject.SHRUB.ordinal + 1
        val plant = MurdokuObject.PLANT.ordinal + 1
        val clues = MurdokuClueParser.parse("She was either beside a shrub or a plant.", suspect = 5)
        assertEquals(
            listOf(
                MurdokuClue(
                    5, MurdokuClueType.ANY_OF,
                    alternatives = listOf(
                        MurdokuClue(5, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = shrub),
                        MurdokuClue(5, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = plant)
                    )
                )
            ),
            clues
        )
    }

    @Test
    fun `or-Disjunktion Zeilen Spalte wird zu ANY_OF`() {
        val clues = MurdokuClueParser.parse("She was either in the first or the last column.", suspect = 2)
        assertEquals(
            listOf(
                MurdokuClue(
                    2, MurdokuClueType.ANY_OF,
                    alternatives = listOf(
                        MurdokuClue(2, MurdokuClueType.FIRST_COL),
                        MurdokuClue(2, MurdokuClueType.LAST_COL)
                    )
                )
            ),
            clues
        )
    }

    @Test
    fun `or-Disjunktion mit Raumnamen wird zu ANY_OF`() {
        val rooms = listOf("Bedroom", "Sunroom")
        val clues = MurdokuClueParser.parse("She was in the bedroom or in the sunroom.", suspect = 3, roomNames = rooms)
        assertEquals(
            listOf(
                MurdokuClue(
                    3, MurdokuClueType.ANY_OF,
                    alternatives = listOf(
                        MurdokuClue(3, MurdokuClueType.IN_AREA, other = 0),
                        MurdokuClue(3, MurdokuClueType.IN_AREA, other = 1)
                    )
                )
            ),
            clues
        )
    }

    @Test
    fun `unklare or-Disjunktion bleibt ohne Clue`() {
        // "not in the first or in the last column" ist KEINE Disjunktion (De Morgan) – konservativ ueberspringen.
        val clues = MurdokuClueParser.parse("He was not in the first or in the last column.", suspect = 1)
        assertTrue(clues.isEmpty())
    }

    @Test
    fun `or-Disjunktion on-in mit verschiedenen Praepositionen wird zu ANY_OF`() {
        val clues = MurdokuClueParser.parse("She was in the car or on the bed.", suspect = 2)
        assertEquals(
            listOf(
                MurdokuClue(
                    2, MurdokuClueType.ANY_OF,
                    alternatives = listOf(
                        MurdokuClue(2, MurdokuClueType.ON_OBJECT, other = car()),
                        MurdokuClue(2, MurdokuClueType.ON_OBJECT, other = bed())
                    )
                )
            ),
            clues
        )
    }

    @Test
    fun `or-Disjunktion top or bottom row wird zu ANY_OF`() {
        val clues = MurdokuClueParser.parse("She was in the top or in the bottom row.", suspect = 2)
        assertEquals(
            listOf(
                MurdokuClue(
                    2, MurdokuClueType.ANY_OF,
                    alternatives = listOf(
                        MurdokuClue(2, MurdokuClueType.TOP_ROW),
                        MurdokuClue(2, MurdokuClueType.BOTTOM_ROW)
                    )
                )
            ),
            clues
        )
    }

    @Test
    fun `or-Disjunktion mit Rubble wird zu ANY_OF`() {
        val statue = MurdokuObject.STATUE.ordinal + 1
        val rubble = MurdokuObject.RUBBLE.ordinal + 1
        val clues = MurdokuClueParser.parse("He was either beside a statue or some rubble.", suspect = 1)
        assertEquals(
            listOf(
                MurdokuClue(
                    1, MurdokuClueType.ANY_OF,
                    alternatives = listOf(
                        MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = statue),
                        MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = rubble)
                    )
                )
            ),
            clues
        )
    }

    @Test
    fun `dreifache or-Disjunktion wird zu ANY_OF mit drei Alternativen`() {
        val clues = MurdokuClueParser.parse("He was in the first or second or last column.", suspect = 1)
        assertEquals(
            listOf(
                MurdokuClue(
                    1, MurdokuClueType.ANY_OF,
                    alternatives = listOf(
                        MurdokuClue(1, MurdokuClueType.FIRST_COL),
                        MurdokuClue(1, MurdokuClueType.IN_COL, value = 1),
                        MurdokuClue(1, MurdokuClueType.LAST_COL)
                    )
                )
            ),
            clues
        )
    }

    @Test
    fun `or-Satz mit unbekannter Alternative bleibt komplett Freitext`() {
        assertTrue(MurdokuClueParser.parse("He was in the kitchen or on the moon.", suspect = 1, roomNames = listOf("Kitchen")).isEmpty())
    }

    @Test
    fun `not beside a tree wird zu NOT_NEXT_TO_OBJECT_TYPE`() {
        val tree = MurdokuObject.TREE.ordinal + 1
        val clues = MurdokuClueParser.parse("She was not beside a tree.", suspect = 4)
        assertEquals(listOf(MurdokuClue(4, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, other = tree)), clues)
    }

    @Test
    fun `not in a corner wird zu NOT_CORNER`() {
        val clues = MurdokuClueParser.parse("He was not in a corner.", suspect = 6)
        assertEquals(listOf(MurdokuClue(6, MurdokuClueType.NOT_CORNER)), clues)
    }
}
