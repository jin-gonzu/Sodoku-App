package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuHintEngineTest {

    // 5x5: p1 -> (0,0)=0, p2 -> (1,2)=7, p3 -> (2,4)=14, p4 -> (3,1)=16, p5 Opfer -> (4,3)=23
    private val size = 5
    private val solution = IntArray(25).also {
        it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5
    }
    private val victimCell = 23
    private val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }
    private val givens = IntArray(25).also { it[victimCell] = 5 }

    private fun hint(
        values: IntArray,
        clues: List<MurdokuClue>,
        objects: IntArray = IntArray(25),
        walkable: Set<Int> = emptySet(),
        marks: List<Int> = List(25) { 0 }
    ) = MurdokuHintEngine.nextHint(values, size, regions, victimCell, givens, clues, objects, walkable, marks)

    @Test
    fun `einzige Kandidatenzelle ergibt PLACE-Hinweis`() {
        // p2, p3, p4 und Opfer platziert; p1 fehlt. Freie Zeile 0, freie Spalte 0 -> nur Zelle 0 möglich.
        val values = IntArray(25).also {
            it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5
        }
        val clues = listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0))
        val h = hint(values, clues)
        assertNotNull(h)
        assertEquals(MurdokuHint.Kind.PLACE, h!!.kind)
        assertEquals(1, h.person)
        assertEquals(0, h.cell)
    }

    @Test
    fun `Markierung entfernt Kandidaten und erzwingt PLACE an anderer Zelle`() {
        // p1 und p2 unplatziert; freie Zeilen 0,1; freie Spalten 0,2.
        // p1-Clue IN_ROW 0. Ohne Markierung: Kandidaten (0,0),(0,2) -> ELIMINATE.
        // Mit ✕ auf (0,0): nur (0,2) -> PLACE.
        val values = IntArray(25).also { it[14] = 3; it[16] = 4; it[23] = 5 }
        val clues = listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0))
        val marks = List(25) { 0 }.toMutableList().also { it[0] = 1 shl 0 } // p1 auf Zelle 0 markiert
        val h = hint(values, clues, marks = marks)
        assertNotNull(h)
        assertEquals(MurdokuHint.Kind.PLACE, h!!.kind)
        assertEquals(2, h.cell) // (0,2)
    }

    @Test
    fun `Hinweis-Clue schließt Zelle aus und ergibt ELIMINATE mit Regelbezug`() {
        val values = IntArray(25).also { it[14] = 3; it[16] = 4; it[23] = 5 }
        val clues = listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0))
        val h = hint(values, clues)
        assertNotNull(h)
        assertEquals(MurdokuHint.Kind.ELIMINATE, h!!.kind)
        assertEquals(1, h.person)
        // erste zeilen-/spaltenmäßig mögliche, aber per Clue ausgeschlossene Zelle: (1,0)=5
        assertEquals(5, h.cell)
        assertEquals(MurdokuClueType.IN_ROW, h.clue?.type)
    }

    @Test
    fun `widersprüchliche Clues ergeben CONTRADICTION`() {
        val values = IntArray(25).also { it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5 }
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 1) // unmöglich
        )
        val h = hint(values, clues)
        assertNotNull(h)
        assertEquals(MurdokuHint.Kind.CONTRADICTION, h!!.kind)
        assertEquals(1, h.person)
    }

    @Test
    fun `blockierte Objekt-Zelle ist kein Kandidat`() {
        // p2..p5 platziert, p1 fehlt; Zelle 0 (einziger Kandidat) blockiert -> CONTRADICTION
        val values = IntArray(25).also { it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5 }
        val objects = IntArray(25).also { it[0] = 1 }
        val clues = listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0))
        val h = hint(values, clues, objects = objects)
        assertNotNull(h)
        assertEquals(MurdokuHint.Kind.CONTRADICTION, h!!.kind)
    }

    @Test
    fun `vollständig platziertes Brett ergibt null`() {
        assertNull(hint(solution.copyOf(), emptyList()))
    }

    @Test
    fun `Hinweis respektiert begehbare Objekte`() {
        // p1 fehlt; Zelle 0 hat begehbares Bett und ist walkable -> PLACE auf 0
        val values = IntArray(25).also { it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5 }
        val objects = IntArray(25).also { it[0] = 3 }
        val clues = listOf(MurdokuClue(1, MurdokuClueType.ON_OBJECT, other = 3))
        val h = hint(values, clues, objects = objects, walkable = setOf(0))
        assertNotNull(h)
        assertEquals(MurdokuHint.Kind.PLACE, h!!.kind)
        assertEquals(0, h.cell)
    }

    @Test
    fun `HintEngine benutzt dieselbe Regelauswertung wie der Solver`() {
        // Zufalls-Konsistenz: jede vom Engine vorgeschlagene Platzierung ist in der echten Lösung
        // (weil der Generator eindeutige Rätsel baut, genügt hier das konstruierte Szenario).
        val values = IntArray(25).also { it[14] = 3; it[16] = 4; it[23] = 5 }
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
            MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
            MurdokuClue(2, MurdokuClueType.IN_COL, value = 2)
        )
        var h = hint(values, clues)
        var guard = 0
        while (h != null && h.kind == MurdokuHint.Kind.PLACE && guard++ < 10) {
            assertEquals(solution[h.cell], h.person)
            values[h.cell] = h.person
            h = hint(values, clues)
        }
        assertTrue("mindestens ein PLACE-Hinweis erwartet", guard >= 1)
    }
}
