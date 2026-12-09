package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuClueEvalTest {

    // 5x5-Szenario: Person p steht in Zeile p-1, Spalte (p*2)%5
    // p1 -> (0,0)=0, p2 -> (1,2)=7, p3 -> (2,4)=14, p4 -> (3,1)=16, p5 -> (4,3)=23
    private val size = 5
    private val solution = IntArray(25).also {
        it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5
    }
    private val victimCell = 23
    private val regions = IntArray(25) { 0 }.also {
        it[16] = 1  // p4 teilt das Gebiet mit dem Opfer (p5)
        it[23] = 1
    }

    private fun holds(clue: MurdokuClue) =
        MurdokuClueEval.holds(clue, solution, size, regions, victimCell)

    private fun violated(clue: MurdokuClue) =
        MurdokuClueEval.violated(clue, solution, size, regions, victimCell)

    @Test
    fun `IN_ROW und IN_COL`() {
        assertTrue(holds(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1)))
        assertFalse(holds(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0)))
        assertTrue(holds(MurdokuClue(2, MurdokuClueType.IN_COL, value = 2)))
        assertFalse(holds(MurdokuClue(2, MurdokuClueType.IN_COL, value = 0)))
    }

    @Test
    fun `Gebiets-Clues`() {
        // p4 (Zelle 16) und Opfer (Zelle 23) teilen Gebiet 1
        assertTrue(holds(MurdokuClue(4, MurdokuClueType.SAME_AREA_AS, other = 5)))
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.SAME_AREA_AS, other = 5)))
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.DIFF_AREA_FROM, other = 5)))
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_AREA_OF_VICTIM)))
        assertFalse(holds(MurdokuClue(4, MurdokuClueType.NOT_AREA_OF_VICTIM)))
    }

    @Test
    fun `Nachbarschafts-Clues`() {
        // Opfer auf Zelle 23 = (4,3); Nachbarn: 18 (3,3), 22 (4,2)
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_VICTIM)))   // (0,0)
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_NEXT_TO_VICTIM)))
        // p2 auf (1,2)=7: Nachbar von (0,2)=2? p1 ist auf 0=(0,0) -> nicht benachbart
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.NEXT_TO, other = 2)))
        // p1 (0,0) und Zelle 1 (0,1) wären benachbart, aber dort steht niemand;
        // p4 (3,1)=16 und p5 (4,3)=23 nicht benachbart
        assertFalse(holds(MurdokuClue(4, MurdokuClueType.NEXT_TO, other = 5)))
    }

    @Test
    fun `Zeile-Spalte-des-Opfers-Clues`() {
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_IN_ROW_OF_VICTIM)))  // Zeile 0 != 4
        assertFalse(holds(MurdokuClue(5, MurdokuClueType.NOT_IN_ROW_OF_VICTIM))) // Opfer selbst in Zeile 4
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_IN_COL_OF_VICTIM)))  // Spalte 0 != 3
    }

    @Test
    fun `Ecke und Wand (raumbasiert wie in der Referenz)`() {
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.CORNER)))   // (0,0): Brettecke
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.EDGE)))
        assertFalse(holds(MurdokuClue(2, MurdokuClueType.CORNER)))  // (1,2): innen, keine Wand
        assertFalse(holds(MurdokuClue(2, MurdokuClueType.EDGE)))
        assertTrue(holds(MurdokuClue(3, MurdokuClueType.EDGE)))    // (2,4): Brettrand = Wand, keine Ecke
        assertFalse(holds(MurdokuClue(3, MurdokuClueType.CORNER)))
        // p4 (3,1) bildet ein Ein-Zellen-Gebiet (nur Zelle 16 und das nicht
        // angrenzende Opfer-Feld 23): alle vier Seiten sind Waende ->
        // innere Ecke UND Wand (Referenz: Board.isCorner/isAtWall).
        assertTrue(holds(MurdokuClue(4, MurdokuClueType.CORNER)))
        assertTrue(holds(MurdokuClue(4, MurdokuClueType.EDGE)))
    }

    @Test
    fun `NEXT_TO_OBJECT`() {
        // p1 auf Zelle 0 = (0,0). Objekte: Tisch (Typ 1) auf Zelle 1, Stuhl (Typ 2) auf Zelle 7.
        val objects = IntArray(25).also { it[1] = 1; it[7] = 2 }
        assertTrue(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 1), solution, size, regions, victimCell, objects))
        assertFalse(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 7), solution, size, regions, victimCell, objects))
        assertTrue(MurdokuClueEval.violated(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 7), solution, size, regions, victimCell, objects))
        assertFalse(MurdokuClueEval.violated(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 1), solution, size, regions, victimCell, objects))
        // Typ-Semantik wie angezeigt („neben einem Stuhl“): JEDER Stuhl zählt, nicht nur
        // die im Clue referenzierte Zelle – ein zweiter Stuhl neben p1 erfüllt den Clue.
        val secondChair = objects.copyOf().also { it[5] = 2 } // (1,0) ist Nachbar von p1
        assertTrue(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 7), solution, size, regions, victimCell, secondChair))
        assertFalse(MurdokuClueEval.violated(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 7), solution, size, regions, victimCell, secondChair))
        // Ohne Objekt-Daten ist der Clue nicht erfüllbar (wie bei den anderen Objekt-Clues).
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 1)))
    }

    @Test
    fun `violated bei Teilbelegung nur wenn Verdächtiger platziert`() {
        val empty = IntArray(25)
        // noch niemand platziert -> nichts verletzt
        assertFalse(MurdokuClueEval.violated(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0), empty, size, regions, victimCell))
        // p2 falsch platziert (Zeile 0 statt 1)
        val wrong = IntArray(25).also { it[3] = 2 }
        assertTrue(MurdokuClueEval.violated(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1), wrong, size, regions, victimCell))
        // relationaler Clue mit unplatzierter Bezugsperson ist nicht verletzt
        val partial = IntArray(25).also { it[0] = 1 }
        assertFalse(MurdokuClueEval.violated(MurdokuClue(1, MurdokuClueType.SAME_AREA_AS, other = 4), partial, size, regions, victimCell))
    }

    @Test
    fun `Rand-Clues TOP_ROW BOTTOM_ROW FIRST_COL LAST_COL`() {
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.TOP_ROW)))       // (0,0)
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.FIRST_COL)))
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.BOTTOM_ROW)))
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.LAST_COL)))
        assertTrue(holds(MurdokuClue(5, MurdokuClueType.BOTTOM_ROW)))    // (4,3)
        assertFalse(holds(MurdokuClue(5, MurdokuClueType.LAST_COL)))     // (4,3) -> Spalte 3, letzte Spalte bei size 5 ist 4
        assertTrue(holds(MurdokuClue(3, MurdokuClueType.LAST_COL)))      // (2,4)
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.BOTTOM_ROW)))
    }

    @Test
    fun `Gebiets-Clues IN_AREA NOT_IN_AREA`() {
        // p4 (Zelle 16) und Opfer (23) sind in Gebiet 1, alle anderen in Gebiet 0
        assertTrue(holds(MurdokuClue(4, MurdokuClueType.IN_AREA, other = 1)))
        assertFalse(holds(MurdokuClue(4, MurdokuClueType.IN_AREA, other = 0)))
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_IN_AREA, other = 1)))
        assertTrue(violated(MurdokuClue(4, MurdokuClueType.NOT_IN_AREA, other = 1)))
    }

    @Test
    fun `ALONE_IN_AREA und ALONE_IN_AREA_WITH`() {
        // Gebiet 0 enthält p1,p2,p3; Gebiet 1 enthält p4 + Opfer p5
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.ALONE_IN_AREA)))
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.ALONE_IN_AREA)))
        assertTrue(holds(MurdokuClue(4, MurdokuClueType.ALONE_IN_AREA_WITH, other = 5))) // Gebiet 1 hat genau 2 Personen
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.ALONE_IN_AREA_WITH, other = 2))) // Gebiet 0 hat 3 Personen
        // p4 und p5 sind nicht im selben Gebiet wie p1
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.ALONE_IN_AREA_WITH, other = 4)))
    }

    @Test
    fun `Richtungs-Clues NORTH_SOUTH_EAST_WEST`() {
        // p1 (0,0), p2 (1,2), p5 Opfer (4,3)
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.SOUTH_OF, other = 2)))  // p1 ist nördlich von p2
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NORTH_OF, other = 2)))
        assertTrue(holds(MurdokuClue(2, MurdokuClueType.SOUTH_OF, other = 1)))
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.WEST_OF, other = 2)))    // Spalte 0 < 2
        assertTrue(holds(MurdokuClue(2, MurdokuClueType.EAST_OF, other = 1)))
        // relativ zum Opfer: p1 (0,0) ist nördlich und westlich vom Opfer (4,3)
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NORTH_OF, other = 5)))
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.WEST_OF, other = 5)))
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.SOUTH_OF, other = 5)))
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.EAST_OF, other = 5)))
    }

    @Test
    fun `Exakte Offsets und Diagonale`() {
        // p1 (0,0), p3 (2,4): dr=2, dc=4 -> nicht gleiche Diagonale
        assertTrue(holds(MurdokuClue(3, MurdokuClueType.EXACT_ROW_OFFSET, other = 1, value = 2)))
        assertFalse(holds(MurdokuClue(3, MurdokuClueType.EXACT_ROW_OFFSET, other = 1, value = 1)))
        assertTrue(holds(MurdokuClue(3, MurdokuClueType.EXACT_COL_OFFSET, other = 1, value = 4)))
        assertFalse(holds(MurdokuClue(3, MurdokuClueType.SAME_DIAGONAL, other = 1)))
        // p2 (1,2) zu p4 (3,1): dr=2, dc=-1 -> nicht diagonal; p1 (0,0) zu hypothetical (2,2) wäre diagonal
        // konstruierter Diagonal-Fall: p1 (0,0) und Zelle (2,2)=12 - dort steht niemand; nutze p3 (2,4)? nein.
        // Diagonale p1 (0,0) -> (4,4)=24: leer. Wir prüfen violated mit Bezug auf p3: |dr|=2, |dc|=4 -> nicht diagonal
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.SAME_DIAGONAL, other = 3)))
    }

    @Test
    fun `SAME_DIAGONAL positiv`() {
        // p1 (0,0); platziere p2 temporär diagonal: (2,2)=12
        val diag = solution.copyOf().also { it[7] = 0; it[12] = 2 }
        assertTrue(MurdokuClueEval.holds(MurdokuClue(2, MurdokuClueType.SAME_DIAGONAL, other = 1), diag, size, regions, victimCell))
        assertFalse(MurdokuClueEval.holds(MurdokuClue(2, MurdokuClueType.SAME_DIAGONAL, other = 3), diag, size, regions, victimCell))
    }

    @Test
    fun `ON_OBJECT und NEXT_TO_OBJECT mit Gebietsgrenze`() {
        // begehbares Objekt (Bett = ordinal 2 -> Wert 3) auf Zelle 0, wo p1 steht
        val objects = IntArray(25).also { it[0] = 3; it[1] = 1 }
        assertTrue(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.ON_OBJECT, other = 3), solution, size, regions, victimCell, objects))
        assertFalse(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.ON_OBJECT, other = 1), solution, size, regions, victimCell, objects))
        assertTrue(MurdokuClueEval.violated(MurdokuClue(1, MurdokuClueType.ON_OBJECT, other = 1), solution, size, regions, victimCell, objects))
        // NEXT_TO_OBJECT: Zelle 1 ist orthogonal benachbart zu Zelle 0, deren Objekt (Tisch,
        // Typ 1) im selben Gebiet liegt -> erfüllt
        assertTrue(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 1), solution, size, regions, victimCell, objects))
        // Gebietsgrenze: Zelle 5 = (1,0) ist benachbart zu 0, liegt aber in Gebiet 1 –
        // das dortige Objekt zählt nicht als „neben“.
        val regions2 = regions.copyOf().also { it[5] = 1 }
        val objects2 = objects.copyOf().also { it[5] = 4 }
        assertFalse(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 5), solution, size, regions2, victimCell, objects2))
    }

    @Test
    fun `COUNT_IN_AREA exakt und mindestens`() {
        // Gebiet 1 hat 2 Personen (p4 + Opfer), Gebiet 0 hat 3
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.COUNT_IN_AREA, other = 1, value = 2, value2 = 2)))
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.COUNT_IN_AREA, other = 1, value = 2, value2 = -1)))
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.COUNT_IN_AREA, other = 1, value = 3, value2 = -1)))
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.COUNT_IN_AREA, other = 0, value = 3, value2 = 3)))
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.COUNT_IN_AREA, other = 1, value = 2, value2 = 1))) // max 1 < 2
        // Teilbelegung: Gebiet 1 hat 1 platzierte Person, 4 unplatziert -> min 6 unerreichbar
        val partial = IntArray(25).also { it[23] = 5 }
        assertTrue(MurdokuClueEval.violated(MurdokuClue(1, MurdokuClueType.COUNT_IN_AREA, other = 1, value = 6, value2 = -1), partial, size, regions, victimCell))
        // min 2 in Gebiet 1 mit nur Opfer platziert: 1 + 4 unplatziert >= 2 -> nicht verletzt
        assertFalse(MurdokuClueEval.violated(MurdokuClue(1, MurdokuClueType.COUNT_IN_AREA, other = 1, value = 2, value2 = -1), partial, size, regions, victimCell))
    }

    @Test
    fun `COUNT_OBJECT_IN_AREA`() {
        // Objekt Typ 1 (Tisch) auf Zelle 1 und 6, beide Gebiet 0
        val objects = IntArray(25).also { it[1] = 1; it[6] = 1; it[16] = 2 }
        assertTrue(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.COUNT_OBJECT_IN_AREA, other = 0, value = 1, value2 = 1), solution, size, regions, victimCell, objects))
        assertTrue(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.COUNT_OBJECT_IN_AREA, other = 0, value = 1, value2 = 2), solution, size, regions, victimCell, objects))
        assertFalse(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.COUNT_OBJECT_IN_AREA, other = 0, value = 1, value2 = 3), solution, size, regions, victimCell, objects))
        // Gebiet 1 hat nur Objekt Typ 2
        assertFalse(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.COUNT_OBJECT_IN_AREA, other = 1, value = 1, value2 = 1), solution, size, regions, victimCell, objects))
    }

    @Test
    fun `NOT_CORNER holds an Nicht-Ecke und violated in Ecke`() {
        // p1 auf Zelle 0 (Ecke), p2 auf Zelle 7 (innen)
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.NOT_CORNER)))
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.NOT_CORNER)))
        assertTrue(holds(MurdokuClue(2, MurdokuClueType.NOT_CORNER)))
        assertFalse(violated(MurdokuClue(2, MurdokuClueType.NOT_CORNER)))
    }

    @Test
    fun `ANY_OF mit leerer Alternativenliste ist weder erfuellt noch verletzt`() {
        val anyOf = MurdokuClue(2, MurdokuClueType.ANY_OF, alternatives = emptyList())
        assertFalse(holds(anyOf))
        assertFalse(violated(anyOf))
    }

    @Test
    fun `ANY_OF partiell erfuellt - eine Alternative verletzt reicht nicht`() {
        // p2 steht in Zeile 1, Spalte 2: Alternative IN_ROW(1) erfuellt, IN_COL(0) verletzt
        val anyOf = MurdokuClue(
            2, MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
                MurdokuClue(2, MurdokuClueType.IN_COL, value = 0)
            )
        )
        assertTrue(holds(anyOf))
        assertFalse(violated(anyOf))
    }

    @Test
    fun `ANY_OF violated wenn alle Alternativen verletzt - p2 in Zeile 1, Spalte 2`() {
        val anyOf = MurdokuClue(
            2, MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0),
                MurdokuClue(2, MurdokuClueType.IN_COL, value = 0)
            )
        )
        assertFalse(holds(anyOf))
        assertTrue(violated(anyOf))
    }

    @Test
    fun `ANY_OF violated nicht wenn Verdächtiger nicht platziert`() {
        val empty = IntArray(25) { 0 }
        val anyOf = MurdokuClue(
            2, MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0),
                MurdokuClue(2, MurdokuClueType.IN_COL, value = 0)
            )
        )
        assertFalse(MurdokuClueEval.violated(anyOf, empty, size, regions, victimCell))
    }

    @Test
    fun `offender von ANY_OF ist der Verdächtige selbst`() {
        val anyOf = MurdokuClue(
            2, MurdokuClueType.ANY_OF,
            alternatives = listOf(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0))
        )
        assertEquals(2, MurdokuClueEval.offender(anyOf, solution, size, regions))
    }
}
