package de.example.sudoku.logic.murdoku.editor

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * „Prüfen“ des Editors: Eindeutigkeitssuche mit Knoten-Budget, pure vs.
 * contradiction und Startabdeckung (Referenz: checkLevel mit budget + startCoverage).
 */
class EditorCheckTest {

    private val size = 4
    private val cells = 16

    /** 4×4, zwei Hälften (oben Region 0, unten Region 1), Opfer = Person 4. */
    private fun baseState(): EditorState =
        emptyEditorState(size).copy(regions = IntArray(cells) { if (it / size >= 2) 1 else 0 })

    /** Eindeutig lösbar: p1 (0,0), p2 (1,1), p3 (2,2), Opfer p4 (3,3); Täter = p3. */
    private fun uniqueLevel(): de.example.sudoku.logic.murdoku.BundledMurdokuLevel {
        val s = baseState().copy(
            suspects = (1 until size).map { p ->
                EditorSuspect(person = p, name = "P$p")
            }
        )
        val level = toBundledLevel(s, "custom:check-test", "CheckTest", "easy")
        // Clues direkt anhängen (mehrere pro Person – wie ein manuell gebauter Fall)
        return level.copy(
            structuredClues = level.structuredClues + listOf(
                MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
                MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
                MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
                MurdokuClue(2, MurdokuClueType.IN_COL, value = 1),
                MurdokuClue(3, MurdokuClueType.IN_ROW, value = 2),
                MurdokuClue(3, MurdokuClueType.IN_COL, value = 2)
            )
        )
    }

    @Test
    fun `eindeutiges Level ist OK mit Täter und Abdeckung`() {
        val result = checkEditorLevel(uniqueLevel())
        assertEquals(EditorCheckKind.OK, result.kind)
        assertEquals(3, result.culpritPerson)
        assertEquals("P3", result.culpritName)
        assertNotNull(result.pure)
        // Abdeckung: p1/p2/p3 je auf eine Zelle gepinnt -> constrainedUnion = 3/16
        assertEquals(3 * 100 / 16, result.coveragePercent)
        assertEquals(100 / 16, result.breadthPercent)
        assertTrue(result.nodes > 0)
    }

    @Test
    fun `Level ohne Clues ist mehrdeutig`() {
        val result = checkEditorLevel(toBundledLevel(baseState(), "custom:m", "M", "easy"))
        assertEquals(EditorCheckKind.MULTI, result.kind)
    }

    @Test
    fun `ein einzelner Raum ist widersprüchlich (Täter nie eindeutig)`() {
        val oneRoom = emptyEditorState(size) // nur Region 0
        val result = checkEditorLevel(toBundledLevel(oneRoom, "custom:n", "N", "easy"))
        assertEquals(EditorCheckKind.NONE, result.kind)
    }

    @Test
    fun `Knoten-Budget bricht ab`() {
        // Budget 0: der erste Backtrack-Knoten bricht sofort ab
        val result = checkEditorLevel(toBundledLevel(baseState(), "custom:a", "A", "easy"), budget = 0)
        assertEquals(EditorCheckKind.ABORTED, result.kind)
    }

    @Test
    fun `Prüfung nutzt Fenster-Kanten der Engine`() {
        // Fenster an der Kante (0,1)-E: Zellen 1 und 2 sind „neben Fenster“.
        // p1 mit NEAR_WINDOW und IN_ROW 0 + IN_COL 1 -> Zelle 1; p2 IN_ROW 1 + IN_COL 0 -> Zelle 4;
        // p3 IN_ROW 2 + IN_COL 2 -> Zelle 10; Opfer p4 -> (3,3)=15. Eindeutig, Täter p3 (Region 1).
        val s = baseState().copy(
            windows = listOf(WallEdge(0, 1, EdgeSide.E)),
            suspects = (1 until size).map { EditorSuspect(person = it, name = "P$it") }
        )
        val level = toBundledLevel(s, "custom:w", "W", "easy").copy(
            structuredClues = listOf(
                MurdokuClue(1, MurdokuClueType.NEAR_WINDOW),
                MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
                MurdokuClue(1, MurdokuClueType.IN_COL, value = 1),
                MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
                MurdokuClue(2, MurdokuClueType.IN_COL, value = 0),
                MurdokuClue(3, MurdokuClueType.IN_ROW, value = 2),
                MurdokuClue(3, MurdokuClueType.IN_COL, value = 2)
            )
        )
        val result = checkEditorLevel(level)
        assertEquals(EditorCheckKind.OK, result.kind)
        assertEquals(3, result.culpritPerson)
    }
}
