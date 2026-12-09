package de.example.sudoku.logic.murdoku.validation

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Parität WP16: unsatisfiedClues (diagnose.ts) und startCoverage
 * (coverage.ts).
 */
class MurdokuDiagnosticsTest {

    private val size = 4
    private val regions = IntArray(size * size) { it / 4 / 2 }
    private val walkable = (0 until size * size).toSet()

    @Test
    fun `unsatisfiedClues listet jeden verletzten Clue einzeln`() {
        // p1: „nicht in Gebiet 0“, p2: „in Zeile 0“. Belegung verletzt BEIDE:
        // p1 steht in Gebiet 0, p2 nicht in Zeile 0. Die Kernregel (Opfer
        // allein mit genau einem Verdächtigen) hält hier: Opfer p4 in Gebiet 1
        // mit genau p3.
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.NOT_IN_AREA, value = 0),
            MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0)
        )
        // Zeile 0: p1 (Zelle 0), Zeile 1: p2 (Zelle 5), Zeile 2: p3 (10), Zeile 3: p4 (15)
        val values = IntArray(size * size).also {
            it[0] = 1; it[5] = 2; it[10] = 3; it[15] = 4
        }
        val failures = unsatisfiedClues(size, regions, victimCell = -1, clues, values, victimPerson = 4)
        // Beide Personen-Clues verletzt
        assertEquals(setOf(0, 1), failures.map { it.clueIndex }.toSet())
        assertEquals(setOf(1, 2), failures.mapNotNull { it.personId }.toSet())
        // Kernregel erfüllt: kein Regel-Fehler (personId == null) dabei
        assertTrue(failures.none { it.personId == null && it.clueIndex == -1 })
    }

    @Test
    fun `unsatisfiedClues meldet die verletzte Mord-Regel`() {
        // Gebiet 0 = Zeilen 0-2, Gebiet 1 = Zeile 3: p1 Zeile 0, p2 Zeile 1,
        // p3 Zeile 2, Opfer p4 Zeile 3 – das Opfer sitzt GANZ ALLEIN in Gebiet 1
        // (kein Verdächtiger im Opfer-Gebiet) -> Kernregel verletzt.
        val regionsMurder = IntArray(size * size) { if (it / 4 == 3) 1 else 0 }
        val clues = listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0))
        val values = IntArray(size * size).also {
            it[0] = 1; it[5] = 2; it[10] = 3; it[13] = 4
        }
        val failures = unsatisfiedClues(size, regionsMurder, victimCell = -1, clues, values, victimPerson = 4)
        val murderFailure = failures.first { it.clueIndex == -1 }
        assertEquals(null, murderFailure.personId)
        assertEquals(null, murderFailure.clue)
    }

    @Test
    fun `unsatisfiedClues meldet verletzte Brett-Clues mit personId null`() {
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 1)
        )
        // Beide Gebiete belegt -> EMPTY_AREAS 1 verletzt; p2 (nicht in Zeile 0)
        // fehlt im Clue-Set, aber die Belegung erfüllt p1-Zeile: nur Brett-Clue scheitert.
        val values = IntArray(size * size).also {
            it[0] = 1; it[5] = 2; it[10] = 3; it[15] = 4
        }
        val failures = unsatisfiedClues(size, regions, victimCell = -1, clues, values, victimPerson = 4)
        val boardFailures = failures.filter { it.personId == null && it.clueIndex >= 0 }
        assertEquals(listOf(1), boardFailures.map { it.clueIndex })
        assertEquals(MurdokuClueType.EMPTY_AREAS, boardFailures.first().clue!!.type)
    }

    @Test
    fun `gueltige Loesung hat keine Fehlschlaege`() {
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(2, MurdokuClueType.NOT_IN_AREA, value = 0)
        )
        // p1 Zeile 0, p2 nicht in Gebiet 0 (Zeile 1 = Gebiet 0? Zelle 5 liegt in
        // Zeile 1 -> Gebiet 0). p2 also in Zeile 1, Gebiet 0 – NOT_IN_AREA 0
        // verletzt. Korrektur: p2 nach Zelle 6 ist ebenfalls Gebiet 0 – nur
        // Zeilen 2/3 sind Gebiet 1. p2 -> Zelle 13 (Zeile 3).
        val values = IntArray(size * size).also {
            it[0] = 1; it[13] = 2; it[9] = 3; it[5] = 4
        }
        val failures = unsatisfiedClues(size, regions, victimCell = -1, clues, values, victimPerson = 4)
        assertEquals(emptyList<ClueFailure>(), failures)
    }

    @Test
    fun `startCoverage misst Union, beschraenkte Union und mittlere Breite`() {
        // p1: „in Zeile 0“ (Zellen 0-3), p2: „nicht in Gebiet 0“ (Zellen 8-15),
        // p3: „allein im Gebiet 1“ (pinnt nichts -> unbeschraenkt, Referenz:
        // trivial-ganzes-Brett). Opfer p4 bleibt unberuecksichtigt.
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(2, MurdokuClueType.NOT_IN_AREA, value = 0),
            MurdokuClue(3, MurdokuClueType.ALONE_IN_AREA, value = 1)
        )
        val report = startCoverage(
            size, regions, victimCell = -1, clues,
            objects = IntArray(size * size), walkable = walkable, victimPerson = 4
        )
        assertEquals(16, report.total)
        // p1 deckt 0-3, p2 deckt 8-15, p3 deckt alles 0-15 -> Union = 16/16
        assertEquals(1.0, report.ratio, 1e-9)
        // p1 und p2 sind beschraenkt (4 + 8 Zellen), p3 unbeschraenkt
        // -> constrainedUnion = {0..3} v {8..15} = 12 Zellen
        assertEquals(12.0 / 16, report.constrainedRatio, 1e-9)
        // Breiten: p1 = 4, p2 = 8, p3 = 16 -> Mittel = 28/3
        assertEquals((4 + 8 + 16) / 3.0 / 16, report.avgBreadth, 1e-9)
        assertEquals(4, report.minSuspectCells)
    }
}
