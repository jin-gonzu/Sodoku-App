package de.example.sudoku.logic.murdoku.rules

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Feines Familien-System des Referenz-Generators (Generator.ts):
 * leafTypes (AND flach, NOT entpackt), UNCAPPED_TYPES, cappedFamilies
 * ("line"/"direction" zusammenfassen), familyCap (line/direction 1, sonst 2)
 * und blattbasiertes isHardClue.
 */
class ClueFamiliesTest {

    private fun clue(type: MurdokuClueType, suspect: Int = 1) = MurdokuClue(suspect = suspect, type = type)
    private fun and(vararg children: MurdokuClue) = MurdokuClue(suspect = 1, type = MurdokuClueType.AND_OF, alternatives = children.toList())
    private fun not(inner: MurdokuClue) = MurdokuClue(suspect = 1, type = MurdokuClueType.NOT_OF, alternatives = listOf(inner))

    @Test
    fun `leafTypes klopft AND flach und entpackt NOT`() {
        assertEquals(
            listOf(MurdokuClueType.IN_ROW),
            ClueFamilies.leafTypes(clue(MurdokuClueType.IN_ROW))
        )
        assertEquals(
            listOf(MurdokuClueType.IN_ROW, MurdokuClueType.ON_OBJECT),
            ClueFamilies.leafTypes(and(clue(MurdokuClueType.IN_ROW), clue(MurdokuClueType.ON_OBJECT)))
        )
        assertEquals(
            listOf(MurdokuClueType.NORTH_OF),
            ClueFamilies.leafTypes(not(clue(MurdokuClueType.NORTH_OF)))
        )
        // verschachtelt: not(and(a, b)) -> [a, b]
        assertEquals(
            listOf(MurdokuClueType.IN_ROW, MurdokuClueType.IN_COL),
            ClueFamilies.leafTypes(not(and(clue(MurdokuClueType.IN_ROW), clue(MurdokuClueType.IN_COL))))
        )
    }

    @Test
    fun `cappedFamilyOf fasst Zeilen-Spalten und Richtungen zusammen`() {
        assertEquals("line", ClueFamilies.cappedFamilyOf(MurdokuClueType.IN_ROW))
        assertEquals("line", ClueFamilies.cappedFamilyOf(MurdokuClueType.IN_COL))
        assertEquals("line", ClueFamilies.cappedFamilyOf(MurdokuClueType.TOP_ROW))
        assertEquals("direction", ClueFamilies.cappedFamilyOf(MurdokuClueType.NORTH_OF))
        assertEquals("direction", ClueFamilies.cappedFamilyOf(MurdokuClueType.NW_OF))
        assertEquals("direction", ClueFamilies.cappedFamilyOf(MurdokuClueType.DIRECTION_FROM_ATTR))
        assertEquals("SAME_AREA_AS", ClueFamilies.cappedFamilyOf(MurdokuClueType.SAME_AREA_AS))
    }

    @Test
    fun `familyCap ist line-direction 1 sonst 2`() {
        assertEquals(1, ClueFamilies.familyCapOf("line"))
        assertEquals(1, ClueFamilies.familyCapOf("direction"))
        assertEquals(2, ClueFamilies.familyCapOf("SAME_AREA_AS"))
        assertEquals(2, ClueFamilies.familyCapOf("ON_OBJECT"))
    }

    @Test
    fun `fineFamilyCounts ignoriert UNCAPPED Brett-Clues und zaehlt Blaetter einzeln`() {
        // UNCAPPED: jede ON_OBJECT-Instanz zaehlt wie ein eigener Hinweis
        val uncapped = listOf(
            clue(MurdokuClueType.ON_OBJECT), clue(MurdokuClueType.ON_OBJECT, suspect = 2),
            clue(MurdokuClueType.IN_AREA), clue(MurdokuClueType.ALONE_ON_OBJECT)
        )
        assertTrue(ClueFamilies.fineFamilyCounts(uncapped).isEmpty())

        // line/direction fallen jeweils auf EINE Familie zusammen
        val lineDir = listOf(
            clue(MurdokuClueType.IN_ROW), clue(MurdokuClueType.IN_COL, suspect = 2),
            clue(MurdokuClueType.NORTH_OF, suspect = 3), clue(MurdokuClueType.DIRECTION_FROM_ATTR, suspect = 4)
        )
        assertEquals(mapOf("line" to 2, "direction" to 2), ClueFamilies.fineFamilyCounts(lineDir))

        // AND_OF zaehlt je Blatt, NOT_OF entpackt; Brett-Clues (suspect 0) uebersprungen
        val composite = listOf(
            and(clue(MurdokuClueType.SAME_AREA_AS), clue(MurdokuClueType.SAME_AREA_AS)),
            not(clue(MurdokuClueType.CORNER)),
            MurdokuClue(suspect = 0, type = MurdokuClueType.EMPTY_AREAS, value = 1)
        )
        assertEquals(mapOf("SAME_AREA_AS" to 2, "CORNER" to 1), ClueFamilies.fineFamilyCounts(composite))
    }

    @Test
    fun `familyCapOk und Cap-Verletzungen`() {
        val two = listOf(
            clue(MurdokuClueType.SAME_AREA_AS), clue(MurdokuClueType.SAME_AREA_AS, suspect = 2)
        )
        assertTrue(ClueFamilies.familyCapOk(two, 5))
        val three = two + clue(MurdokuClueType.SAME_AREA_AS, suspect = 3)
        assertFalse(ClueFamilies.familyCapOk(three, 5))
        // line: Cap 1 – zwei Line-Clues (auch von verschiedenen Verdächtigen) reissen den Cap
        val twoLines = listOf(
            clue(MurdokuClueType.IN_ROW), clue(MurdokuClueType.TOP_ROW, suspect = 2)
        )
        assertFalse(ClueFamilies.familyCapOk(twoLines, 5))
        // UNCAPPED sind von Caps ausgenommen
        assertTrue(ClueFamilies.familyCapOk(
            (1..5).map { clue(MurdokuClueType.ON_OBJECT, suspect = it) }, 5
        ))
    }

    @Test
    fun `HARD_CLUE_TYPES entspricht exakt den 8 Referenz-Familien`() {
        assertEquals(
            setOf(
                MurdokuClueType.NORTH_OF, MurdokuClueType.SOUTH_OF,
                MurdokuClueType.EAST_OF, MurdokuClueType.WEST_OF,
                MurdokuClueType.NE_OF, MurdokuClueType.SE_OF,
                MurdokuClueType.SW_OF, MurdokuClueType.NW_OF,
                MurdokuClueType.DIRECTION_FROM_ATTR,
                MurdokuClueType.NEXT_TO_SAME_OBJECT_AS,
                MurdokuClueType.ROOM_EXISTS,
                MurdokuClueType.ROOM_COMPANION,
                MurdokuClueType.ROOM_ATTRIBUTE,
                MurdokuClueType.SAME_AREA_AS,
                MurdokuClueType.INSIDE_XOR
            ),
            ClueFamilies.HARD_CLUE_TYPES
        )
        // Nicht hart: exakte Offsets, ANY_OF, lokale Zusatztypen
        for (t in listOf(
            MurdokuClueType.EXACT_ROW_OFFSET, MurdokuClueType.EXACT_COL_OFFSET,
            MurdokuClueType.ANY_OF, MurdokuClueType.SAME_DIAGONAL,
            MurdokuClueType.COUNT_IN_AREA, MurdokuClueType.ALONE_WITH
        )) {
            assertFalse("nicht hart: $t", ClueFamilies.HARD_CLUE_TYPES.contains(t))
        }
    }

    @Test
    fun `isHardClue ist blattbasiert wie die Referenz`() {
        assertTrue(ClueFamilies.isHardClue(clue(MurdokuClueType.ROOM_ATTRIBUTE)))
        // NOT_OF(NORTH_OF) zaehlt als hart (Referenz: leafTypes.some)
        assertTrue(ClueFamilies.isHardClue(not(clue(MurdokuClueType.NORTH_OF))))
        // AND_OF mit einem harten Blatt zaehlt ebenfalls
        assertTrue(ClueFamilies.isHardClue(and(clue(MurdokuClueType.IN_ROW), clue(MurdokuClueType.SAME_AREA_AS))))
        assertFalse(ClueFamilies.isHardClue(not(clue(MurdokuClueType.IN_ROW))))
        assertFalse(ClueFamilies.isHardClue(and(clue(MurdokuClueType.IN_ROW), clue(MurdokuClueType.ON_OBJECT))))
    }

    @Test
    fun `hardClueSuspects zaehlt Verdächtige mit hartem Clue-Blatt`() {
        val clues = listOf(
            clue(MurdokuClueType.ROOM_ATTRIBUTE, suspect = 1),
            clue(MurdokuClueType.ROOM_ATTRIBUTE, suspect = 1), // doppelt: zählt einmal
            not(clue(MurdokuClueType.NORTH_OF)).let { it.copy(suspect = 2) },
            clue(MurdokuClueType.IN_ROW, suspect = 3)
        )
        assertEquals(2, ClueFamilies.hardClueSuspects(clues))
    }
}
