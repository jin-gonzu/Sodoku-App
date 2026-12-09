package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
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
        // "beside the same tree" mit Richtung -> NEXT_TO_SAME_OBJECT_AS (Mate beliebig)
        assertEquals(
            listOf(MurdokuClue(1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 0, other2 = 0, value = tree, value3 = 1)),
            MurdokuClueParser.parse("Someone north of him was beside the same tree.", suspect = 1)
        )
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

    // --- WP19: Sozial-/Merkmal-Familien ---

    @Test
    fun `alone with Name wird zu ALONE_WITH`() {
        val clues = MurdokuClueParser.parse(
            "He was alone with Carl.", suspect = 1, personNames = listOf("ann", "carl", "bea")
        )
        assertEquals(listOf(MurdokuClue(1, MurdokuClueType.ALONE_WITH, other = 2, other2 = 0, value = 0, value2 = 0)), clues)
    }

    @Test
    fun `alone with a man wird zu ALONE_WITH mit Geschlecht`() {
        val clues = MurdokuClueParser.parse("She was alone with a man.", suspect = 2)
        assertEquals(
            listOf(
                MurdokuClue(
                    2, MurdokuClueType.ALONE_WITH, other = 0,
                    other2 = MurdokuTraits.ATTR_GENDER, value = MurdokuTraits.GENDER_M, value2 = 1
                )
            ),
            clues
        )
    }

    @Test
    fun `alone with someone who bleibt Freitext`() {
        // Die Begleiter-Bedingung darf nicht vereinfacht werden.
        assertTrue(MurdokuClueParser.parse("She was alone with someone who was on the bed.", suspect = 1).isEmpty())
        assertTrue(
            MurdokuClueParser.parse("He was alone with the only person sitting in a chair.", suspect = 1).isEmpty()
        )
    }

    @Test
    fun `was not alone wird zu NOT_ALONE`() {
        val clues = MurdokuClueParser.parse("He was beside a table. He was not alone.", suspect = 1)
        assertEquals(
            setOf(Pair(MurdokuClueType.NOT_ALONE, 0), Pair(MurdokuClueType.NEXT_TO_OBJECT_TYPE, 1)),
            clues.map { it.type to it.other }.toSet()
        )
    }

    @Test
    fun `There was a man in her area wird zu ROOM_ATTRIBUTE some`() {
        val clues = MurdokuClueParser.parse("There was a man in her area.", suspect = 2)
        assertEquals(
            listOf(
                MurdokuClue(
                    2, MurdokuClueType.ROOM_ATTRIBUTE,
                    other = MurdokuTraits.ATTR_GENDER, value = MurdokuTraits.GENDER_M, other2 = 1, value2 = 1
                )
            ),
            clues
        )
        val none = MurdokuClueParser.parse("There was no man in her area.", suspect = 2)
        assertEquals(1, none.size)
        assertEquals(0, none.first().value2)
    }

    @Test
    fun `No one in his area had a beard wird zu ROOM_ATTRIBUTE none`() {
        val clues = MurdokuClueParser.parse("No one in his area had a beard.", suspect = 3)
        assertEquals(
            listOf(
                MurdokuClue(
                    3, MurdokuClueType.ROOM_ATTRIBUTE,
                    other = MurdokuTraits.ATTR_BEARD, value = 1, other2 = 1, value2 = 0
                )
            ),
            clues
        )
    }

    @Test
    fun `Everyone there wore glasses wird zu ROOM_ATTRIBUTE all`() {
        val clues = MurdokuClueParser.parse("Everyone there wore glasses.", suspect = 3)
        assertEquals(
            listOf(
                MurdokuClue(
                    3, MurdokuClueType.ROOM_ATTRIBUTE,
                    other = MurdokuTraits.ATTR_GLASSES, value = 1, other2 = 1, value2 = 2
                )
            ),
            clues
        )
    }

    @Test
    fun `There was a woman on a chair in his area wird zu ROOM_EXISTS`() {
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val clues = MurdokuClueParser.parse("There was a woman sitting on a chair in her area.", suspect = 2)
        assertEquals(
            listOf(
                MurdokuClue(
                    2, MurdokuClueType.ROOM_EXISTS, other = 0,
                    other2 = MurdokuTraits.ATTR_GENDER, value = MurdokuTraits.GENDER_F,
                    value2 = 0, value3 = chair
                )
            ),
            clues
        )
    }

    @Test
    fun `in front of a door wird zu NEAR_DOOR`() {
        val clues = MurdokuClueParser.parse("He was in front of a door.", suspect = 1)
        assertEquals(listOf(MurdokuClue(1, MurdokuClueType.NEAR_DOOR)), clues)
    }

    @Test
    fun `was with Name wird zu SAME_AREA_AS`() {
        val clues = MurdokuClueParser.parse(
            "He was with the outlaw.", suspect = 2, personNames = listOf("ann", "bea", "outlaw")
        )
        assertEquals(listOf(MurdokuClue(2, MurdokuClueType.SAME_AREA_AS, other = 3)), clues)
        // "with someone who …" bleibt Freitext
        assertTrue(MurdokuClueParser.parse("She was with someone who was beside a tree.", suspect = 1).isEmpty())
    }

    @Test
    fun `who-Nebensaetze werden nicht dem Subjekt zugeschrieben`() {
        // "who was beside a table" ist Eigenschaft des BEGLEITERS – kein NEXT_TO_OBJECT_TYPE
        val clues = MurdokuClueParser.parse("He was in the Kitchen, alone with a woman who was beside a table.", suspect = 1)
        assertTrue(clues.none { it.type == MurdokuClueType.NEXT_TO_OBJECT_TYPE })
        assertTrue(clues.none { it.type == MurdokuClueType.ALONE_WITH })
    }
}
