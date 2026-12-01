package de.example.sudoku.logic.hint

import de.example.sudoku.logic.UnitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit-Tests für die Phase-2-Strategien: Naked Quad, Hidden Triple,
 * Hidden Quad, Swordfish und XY-Wing. Alle Fälle sind handgebaute
 * Kandidatenmuster auf einem weitgehend gefüllten Brett.
 */
class PhaseTwoStrategiesTest {

    private fun board(vararg empty: Int) =
        SudokuBoardState(List(81) { i -> if (i in empty) 0 else T.SOLUTION[i] })

    // ------------------------------------------------------------- Naked Quad

    @Test
    fun `Naked Quad mit korrekter Eliminierung`() {
        val b = board(0, 1, 2, 3, 4)
        // Vier Zellen mit Vereinigung {1,2,3,4}; Zelle 4 trägt {1,5}.
        val c = T.candidates(
            0 to T.mask(1, 2),
            1 to T.mask(2, 3),
            2 to T.mask(3, 4),
            3 to T.mask(1, 4),
            4 to T.mask(1, 5)
        )

        val h = NakedQuadStrategy().findHints(b, c).first { it.unit?.type == UnitType.ROW }

        assertEquals(Technique.NAKED_QUAD, h.technique)
        assertEquals(setOf(1, 2, 3, 4), h.numbers.toSet())
        assertEquals(4, h.patternCells.size)
        // Aus Zelle 4 wird die 1 gestrichen.
        assertEquals(setOf(4), h.eliminations.map { it.cell.index }.toSet())
        assertEquals(setOf(1), h.eliminations.map { it.candidate }.toSet())
    }

    @Test
    fun `Naked Quad ohne Eliminierung liefert keinen Hinweis`() {
        val b = board(0, 1, 2, 3, 4)
        val c = T.candidates(
            0 to T.mask(1, 2),
            1 to T.mask(2, 3),
            2 to T.mask(3, 4),
            3 to T.mask(1, 4),
            4 to T.mask(6, 9)
        )

        val hints = NakedQuadStrategy().findHints(b, c)

        assertTrue("Ohne Eliminierungen gibt es keinen Erkenntnisgewinn", hints.isEmpty())
    }

    // --------------------------------------------------------- Hidden Triple

    @Test
    fun `Hidden Triple streicht ueberfluessige Kandidaten`() {
        // Zeile 0: Ziffern {1,2,3} nur in den Zellen 0,1,2; diese tragen
        // jeweils zusätzlich die 4, die gestrichen wird.
        val b = board(0, 1, 2, 3, 4, 5, 6, 7, 8)
        val c = T.candidates(
            0 to T.mask(1, 4),
            1 to T.mask(2, 4),
            2 to T.mask(3, 4),
            3 to T.mask(5, 6),
            4 to T.mask(6, 7),
            5 to T.mask(7, 8),
            6 to T.mask(5, 8),
            7 to T.mask(6, 9),
            8 to T.mask(5, 9)
        )

        val h = HiddenTripleStrategy().findHints(b, c).first { it.unit?.type == UnitType.ROW && it.numbers.toSet() == setOf(1, 2, 3) }

        assertEquals(Technique.HIDDEN_TRIPLE, h.technique)
        assertEquals(setOf(1, 2, 3), h.numbers.toSet())
        assertEquals(setOf(0, 1, 2), h.patternCells.map { it.index }.toSet())
        // In den Muster-Zellen wird die 4 gestrichen.
        assertEquals(setOf(0, 1, 2), h.eliminations.map { it.cell.index }.toSet())
        assertEquals(setOf(4), h.eliminations.map { it.candidate }.toSet())
    }

    @Test
    fun `Ziffer ausserhalb der Musterzelle verhindert Hidden Triple`() {
        // Die 3 taucht auch in Zelle 5 auf -> {1,2,3} ist nicht auf 3 Zellen beschränkt.
        val b = board(0, 1, 2, 3, 4, 5, 6, 7, 8)
        val c = T.candidates(
            0 to T.mask(1, 4),
            1 to T.mask(2, 4),
            2 to T.mask(3, 4),
            3 to T.mask(5, 6),
            4 to T.mask(6, 7),
            5 to T.mask(3, 8),
            6 to T.mask(5, 8),
            7 to T.mask(6, 9),
            8 to T.mask(5, 9)
        )

        val hints = HiddenTripleStrategy().findHints(b, c)

        assertTrue(
            "Kein Hidden Triple {1,2,3} in Zeile 0, wenn die 3 außerhalb liegt",
            hints.none { it.unit?.type == UnitType.ROW && it.unit?.index == 0 && it.numbers.toSet() == setOf(1, 2, 3) }
        )
    }

    @Test
    fun `Ziffer die in der Einheit gar nicht mehr vorkommt ergibt keinen Hidden Triple`() {
        // Die 1 steht in Zeile 0 bereits fest in Zelle 7 -> {1,2,3} ist kein
        // versteckter Drilling, auch wenn 2 und 3 zusammen in 3 Zellen liegen.
        // Regression: Die 3 darf dann nicht aus den Musterzellen gestrichen werden.
        val b = board(0, 1, 2, 3, 4, 5, 6, 8)
        // Zelle 7 = 1 fest (in T.SOLUTION), Zeile 0 sonst leer.
        val c = T.candidates(
            0 to T.mask(4, 5),
            1 to T.mask(2, 5),
            2 to T.mask(3, 5),
            3 to T.mask(2, 3, 5),
            4 to T.mask(2, 3, 5),
            5 to T.mask(6, 7),
            6 to T.mask(6, 7),
            8 to T.mask(8, 9)
        )

        val hints = HiddenTripleStrategy().findHints(b, c)

        assertTrue(
            "Kein Hidden Triple mit Ziffer 1, die in Zeile 0 bereits feststeht",
            hints.none { it.unit?.type == UnitType.ROW && it.unit?.index == 0 && 1 in it.numbers }
        )
    }

    // ----------------------------------------------------------- Hidden Quad

    @Test
    fun `Hidden Quad streicht ueberfluessige Kandidaten`() {
        // Zeile 0: Ziffern {1,2,3,4} nur in Zellen 0-3; dort jeweils zusätzlich die 5.
        val b = board(0, 1, 2, 3, 4, 5, 6, 7, 8)
        val c = T.candidates(
            0 to T.mask(1, 5),
            1 to T.mask(2, 5),
            2 to T.mask(3, 5),
            3 to T.mask(4, 5),
            4 to T.mask(6, 7),
            5 to T.mask(6, 8),
            6 to T.mask(7, 8),
            7 to T.mask(7, 9),
            8 to T.mask(8, 9)
        )

        val h = HiddenQuadStrategy().findHints(b, c).first { it.unit?.type == UnitType.ROW && it.numbers.toSet() == setOf(1, 2, 3, 4) }

        assertEquals(Technique.HIDDEN_QUAD, h.technique)
        assertEquals(setOf(1, 2, 3, 4), h.numbers.toSet())
        assertEquals(setOf(0, 1, 2, 3), h.patternCells.map { it.index }.toSet())
        assertEquals(setOf(5), h.eliminations.map { it.candidate }.toSet())
        assertEquals(4, h.eliminations.size)
    }

    // -------------------------------------------------------------- Swordfish

    @Test
    fun `Swordfish in Zeilen mit drei Deckungsspalten`() {
        // Die 8 in Zeile 1 (Zelle 0,1), Zeile 2 (Zelle 10,11) und Zeile 3 (Zelle 18,20):
        // Cover-Spalten {0,1,2}. Eliminierung: Zelle 28 (Spalte 1, Zeile 4).
        val b = board(0, 1, 10, 11, 18, 20, 28)
        val c = T.candidates(
            0 to T.mask(8),
            1 to T.mask(8),
            10 to T.mask(8),
            11 to T.mask(8),
            18 to T.mask(8),
            20 to T.mask(8),
            28 to T.mask(8)
        )

        val hints = SwordfishStrategy().findHints(b, c)

        assertEquals(1, hints.size)
        val h = hints.first()
        assertEquals(Technique.SWORDFISH, h.technique)
        assertEquals(8, h.numbers.first())
        assertEquals(6, h.patternCells.size)
        assertEquals(setOf(28), h.eliminations.map { it.cell.index }.toSet())
        assertEquals(setOf(8), h.eliminations.map { it.candidate }.toSet())
    }

    @Test
    fun `Position ausserhalb der Deckungsspalten verhindert Swordfish`() {
        // Zeile 3 nutzt Spalte 5 statt 2 -> Cover-Spalten {0,1,5} in Zeile 3
        // verletzt die Deckung nur wenn Positionen in 3 Zeilen 3 Spalten nutzen.
        val b = board(0, 1, 10, 11, 18, 23, 30)
        val c = T.candidates(
            0 to T.mask(8),
            1 to T.mask(8),
            10 to T.mask(8),
            11 to T.mask(8),
            18 to T.mask(8),
            23 to T.mask(8),
            30 to T.mask(8)
        )

        val hints = SwordfishStrategy().findHints(b, c)

        assertTrue("Cover {0,1,2,5} ist zu groß – kein Swordfish", hints.isEmpty())
    }

    // ----------------------------------------------------------------- XY-Wing

    @Test
    fun `XY Wing streicht die gemeinsame Ziffer`() {
        // Pivot Zelle 0 {1,2}; Pinzetten Zelle 1 {1,3} und Zelle 9 {2,3}.
        // Zelle 2 sieht beide Pinzetten und trägt die 3.
        val b = board(0, 1, 9, 2)
        val c = T.candidates(
            0 to T.mask(1, 2),
            1 to T.mask(1, 3),
            9 to T.mask(2, 3),
            2 to T.mask(3, 5)
        )

        val hints = XYWingStrategy().findHints(b, c)

        assertEquals(1, hints.size)
        val h = hints.first()
        assertEquals(Technique.XY_WING, h.technique)
        assertEquals(0, h.patternCells.first().index)
        assertEquals(setOf(1, 9), h.patternCells.drop(1).map { it.index }.toSet())
        // Die 3 wird aus Zelle 2 gestrichen.
        assertEquals(setOf(2), h.eliminations.map { it.cell.index }.toSet())
        assertEquals(setOf(3), h.eliminations.map { it.candidate }.toSet())
    }

    @Test
    fun `Zelle die nur eine Pinzette sieht wird nicht eliminiert`() {
        // Zelle 3 (R1C4) sieht Pinzette 1 (gleiche Zeile), aber nicht
        // Pinzette 9 (R2C1) -> keine Eliminierung, daher kein Hinweis.
        val b = board(0, 1, 9, 3)
        val c = T.candidates(
            0 to T.mask(1, 2),
            1 to T.mask(1, 3),
            9 to T.mask(2, 3),
            3 to T.mask(3, 5)
        )

        val hints = XYWingStrategy().findHints(b, c)

        assertTrue("Ohne gültige Eliminierung kein XY-Wing-Hinweis", hints.isEmpty())
    }
}
