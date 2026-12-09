package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuState
import de.example.sudoku.logic.murdoku.rules.CandidateSets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Paritaet der X-Semantik (WP21, Referenz useGameSession):
 * - X = ZELL-basiertes Ausschliessen (crosses/manualCrosses): das Feld ist fuer
 *   ALLE Personen unmoeglich (gespeichert als volle Bitmaske in marks).
 * - Platzieren einer Figur kreuzt automatisch die ganze Zeile und Spalte und
 *   loescht dort alle Notizen; beim Entfernen verschwinden die Auto-Kreuze wieder
 *   (nur die Anzeige folgt der Belegung), manuelle bleiben.
 * - Notizen sind auf gekreuzten Zellen verboten und verschwinden beim Kreuzen.
 */
class MurdokuCrossTest {

    private val size = 4
    private val cells = size * size

    private fun state(
        values: IntArray = IntArray(cells),
        marks: List<Int> = List(cells) { 0 }
    ) = MurdokuState(
        size = size,
        regions = List(cells) { it / 4 / 2 },
        victimCell = -1,
        victimPerson = size,
        givens = List(cells) { 0 },
        clues = emptyList(),
        solution = List(cells) { 0 },
        values = values.toList(),
        marks = marks,
        isLoading = false
    )

    @Test
    fun `toggleCross schaltet das zellbasierte Kreuz fuer alle Personen`() {
        val full = MurdokuRules.crossMask(size)
        assertEquals((1 shl size) - 1, full)
        var marks = List(cells) { 0 }
        assertFalse(MurdokuRules.isCrossedCell(marks, 5, size))
        marks = MurdokuRules.toggleCross(marks, 5, size, cells)
        assertTrue(MurdokuRules.isCrossedCell(marks, 5, size))
        // volle Maske: JEDE Person ist dort ausgeschlossen (Engine-Semantik bleibt)
        for (p in 1..size) assertTrue(MurdokuRules.isMarked(marks, 5, p))
        assertFalse(MurdokuRules.isCrossedCell(marks, 6, size))
        marks = MurdokuRules.toggleCross(marks, 5, size, cells)
        assertFalse(MurdokuRules.isCrossedCell(marks, 5, size))
    }

    @Test
    fun `notesClearedAround loescht alle Notizen in Zeile und Spalte`() {
        // Notizen: Person 1 auf Zelle 0 (gleiche Zeile wie 2), Person 2 auf 6 (gleiche Spalte),
        // Person 3 auf 10 (gleiche Spalte), Person 4 auf 7 (Zeile 1, Spalte 3 - unberuehrt)
        var notes = List(cells) { 0 }
        notes = MurdokuRules.toggleMark(notes, 0, 1, cells)
        notes = MurdokuRules.toggleMark(notes, 6, 2, cells)
        notes = MurdokuRules.toggleMark(notes, 10, 3, cells)
        notes = MurdokuRules.toggleMark(notes, 7, 4, cells)
        val cleared = MurdokuRules.notesClearedAround(notes, 2, size, cells)
        assertEquals(0, cleared[0]) // Zeile 0
        assertEquals(0, cleared[2]) // die gesetzte Zelle selbst
        assertEquals(0, cleared[6]) // Spalte 2
        assertEquals(0, cleared[10]) // Spalte 2
        assertTrue(MurdokuRules.isMarked(cleared, 7, 4)) // Zeile 1, Spalte 3: unberuehrt
    }

    @Test
    fun `isCrossed vereint manuelle und automatische Kreuze`() {
        // Ohne alles: nichts gekreuzt
        val plain = state()
        assertFalse(plain.isCrossed(5))

        // Manuell gekreuzt
        val manual = state(marks = MurdokuRules.toggleCross(List(cells) { 0 }, 5, size, cells))
        assertTrue(manual.isCrossed(5))

        // Automatisch: Person auf Zelle 1 (Zeile 0) kreuzt Zeile 0 und Spalte 1
        val auto = state(values = IntArray(cells).also { it[1] = 2 })
        assertTrue(auto.isAutoCrossed(0)) // gleiche Zeile
        assertTrue(auto.isAutoCrossed(9)) // gleiche Spalte (Zelle 9 = Zeile 2, Spalte 1)
        assertFalse(auto.isAutoCrossed(10))
        assertTrue(auto.isCrossed(0))
    }

    @Test
    fun `Auto-Kreuze verschwinden beim Entfernen der Figur`() {
        val withFigure = state(values = IntArray(cells).also { it[1] = 2 })
        assertTrue(withFigure.isCrossed(0))
        val withoutFigure = state(values = IntArray(cells))
        assertFalse(withoutFigure.isCrossed(0))
    }

    @Test
    fun `canNote verbietet Notizen auf gekreuzten Zellen`() {
        val manual = state(marks = MurdokuRules.toggleCross(List(cells) { 0 }, 5, size, cells))
        assertTrue(manual.canMark(5))
        assertFalse(manual.canNote(5))
        assertTrue(manual.canNote(6))
    }

    @Test
    fun `zellbasiertes Kreuz schraenkt die Kandidaten JEDER Person ein`() {
        val marks = MurdokuRules.toggleCross(List(cells) { 0 }, 5, size, cells)
        val blocked = CandidateSets.blockedCells(IntArray(cells), cells, emptySet())
        for (p in 1..size) {
            val candidates = CandidateSets.baseCandidates(
                p, IntArray(cells), size, IntArray(cells), blocked, marks
            )
            assertFalse("Person $p darf Zelle 5 nicht mehr erreichen", 5 in candidates)
            assertTrue(6 in candidates)
        }
    }
}
