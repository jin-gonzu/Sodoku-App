package de.example.sudoku.logic.murdoku

import de.example.sudoku.data.SavedMurdokuGame
import de.example.sudoku.logic.murdoku.editor.emptyEditorState
import de.example.sudoku.logic.murdoku.editor.editorStateFromLevel
import de.example.sudoku.logic.murdoku.editor.setCellInt
import de.example.sudoku.logic.murdoku.editor.toBundledLevel
import de.example.sudoku.logic.murdoku.editor.usedRegions
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.VOID_REGION
import de.example.sudoku.model.walkableCellsOf
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * E2 – Rechteckige Bretter (width x height) und Void-Zellen (Referenz: Board.ts,
 * VOID_ROOM '.'): [size] bleibt die Personenzahl (bei Asset-Leveln min(width,
 * height)), der Zeilen-major-Index läuft mit Breite [width].
 */
class MurdokuRectangularBoardTest {

    // Die vier rechteckigen murdoku.com-Level (9x10, 11x9, 12x14, 9x10).
    private val rectangularFiles = listOf(
        "puzzle-river-crossing-hard.json" to (9 to 10),
        "puzzle-sleeping-with-the-fishes-hard.json" to (11 to 9),
        "puzzle-the-hiking-trip-hard.json" to (12 to 14),
        "puzzle-the-stamps-collector-hard.json" to (9 to 10)
    )

    private fun parse(fileName: String): BundledMurdokuLevel =
        MurdokuLevelJson.parse(File("../levels/$fileName").readText())

    @Test
    fun `Rechteckige Asset-Level parsen mit width x height und size = min`() {
        for ((file, dims) in rectangularFiles) {
            val level = parse(file)
            assertEquals("$file width", dims.first, level.width)
            assertEquals("$file height", dims.second, level.height)
            assertEquals("$file size (Personen) = min(w,h)", minOf(dims.first, dims.second), level.size)
            assertEquals("$file Zellen", dims.first * dims.second, level.regions.size)
            assertEquals("$file Objekte", dims.first * dims.second, level.objects.size)
            level.requireValid()
            val state = level.toState()
            assertEquals(dims.first * dims.second, state.cellCount)
            assertEquals(dims.first, state.width)
            assertEquals(dims.second, state.height)
        }
    }

    @Test
    fun `Rechteckiges Level hat genau size Charaktere`() {
        for ((file, dims) in rectangularFiles) {
            val level = parse(file)
            assertEquals("$file Charaktere", minOf(dims.first, dims.second), level.personNames.size)
            assertEquals(minOf(dims.first, dims.second), level.clueTexts.size)
        }
    }

    @Test
    fun `conflicts prueft Zeilen und Spalten im rechteckigen Brett`() {
        // 9x10: Person 1 doppelt in Zeile 0 ((0,0) und (0,5)), Person 2 doppelt in
        // Spalte 3 ((1,3)=12 und (8,3)=75), Person 3 ohne Konflikt auf (5,7)=52.
        val w = 9
        val h = 10
        val values = IntArray(w * h).also { it[0] = 1; it[5] = 1; it[12] = 2; it[75] = 2; it[52] = 3 }
        val conflicts = MurdokuRules.conflicts(values, w, h)
        assertEquals(setOf(0, 5, 12, 75), conflicts)
        assertFalse(52 in conflicts)
        // quadratischer Default (height = width) bleibt unveraendert
        val squareValues = IntArray(25).also { it[0] = 1; it[5] = 1 }
        assertEquals(setOf(0, 5), MurdokuRules.conflicts(squareValues, 5))
    }

    @Test
    fun `isAutoCrossed und notesClearedAround nutzen die Breite als Zeilenschritt`() {
        val state = parse("puzzle-river-crossing-hard.json").toState()
        // Person auf (0,1): Zeile 0 und Spalte 1 sind automatisch gekreuzt –
        // Zelle 10 ist (1,1) [Breite 9], nicht (1,0) [quadratisch waere 9].
        val withPerson = state.copy(values = state.values.toMutableList().also { it[1] = 3 })
        assertTrue(withPerson.isAutoCrossed(8))   // (0,8) gleiche Zeile
        assertTrue(withPerson.isAutoCrossed(10))  // (1,1) gleiche Spalte
        assertFalse(withPerson.isAutoCrossed(9))  // (1,0): weder Zeile noch Spalte
        // Notizen: Platzierung auf (0,1) leert Zeile 0 und Spalte 1
        val notes = List(state.cellCount) { 1 }
        val cleared = MurdokuRules.notesClearedAround(notes, 1, state.width, state.cellCount)
        assertEquals(0, cleared[8])    // gleiche Zeile
        assertEquals(0, cleared[10])   // gleiche Spalte
        assertEquals(1, cleared[9])    // (1,0) bleibt
        assertEquals(1, cleared[89])   // letzte Zelle (9,8) bleibt
    }

    @Test
    fun `Solver plaziert size Personen im rechteckigen Brett mit eigenen Zeilen und Spalten`() {
        // 4x6-Brett (width=4, height=6): 4 Personen, eine pro Spalte, 4 der 6 Zeilen.
        val w = 4
        val h = 6
        val regions = IntArray(w * h)
        val solver = MurdokuSolver(4, regions, -1, IntArray(w * h), emptyList(), IntArray(0), emptySet(), width = w, height = h)
        val solutions = solver.allSolutions(limit = 20)
        assertTrue(solutions.isNotEmpty())
        for (sol in solutions) {
            val placed = sol.filter { it != 0 }
            assertEquals(4, placed.size)
            val rows = sol.withIndex().filter { it.value != 0 }.map { it.index / w }.toSet()
            val cols = sol.withIndex().filter { it.value != 0 }.map { it.index % w }.toSet()
            assertEquals("jede Person eigene Zeile", 4, rows.size)
            assertEquals("jede Person eigene Spalte", 4, cols.size)
        }
    }

    /* --------------------------------------------------------------- Void-Zellen */

    /** 5x5, alles Raum 0; Zelle 6 (1,1) ist Void mit begehbarem Objekt (Stuhl). */
    private fun voidLevel(): BundledMurdokuLevel {
        val size = 5
        val cells = size * size
        val regions = IntArray(cells)
        regions[6] = VOID_REGION
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val objects = IntArray(cells).also { it[6] = chair; it[0] = chair; it[18] = chair }
        return BundledMurdokuLevel(
            title = "Void-Test",
            size = size,
            regions = regions.toList(),
            regionNames = List(1) { 0 },
            objects = objects.toList(),
            names = emptyList(),
            personNames = List(size) { "P${it + 1}" },
            clueTexts = List(size) { "" },
            roomNames = listOf("Raum")
        )
    }

    @Test
    fun `Void-Zellen sind gueltig, nie begehbar und nie blockiert-frei`() {
        val level = voidLevel()
        level.requireValid()
        val state = level.toState()
        assertTrue(state.isVoid(6))
        assertFalse(state.isVoid(0))
        // Stuhl auf der Void-Zelle ist NICHT begehbar (Referenz: occupiable && kein Void)
        assertEquals(listOf(0, 18), state.walkable)
        assertTrue("Void blockiert immer", state.isBlocked(6))
        assertFalse("Stuhl ohne Void blockiert nicht", state.isBlocked(0))
        assertFalse(state.canEdit(6))
        assertFalse(state.canMark(6))
        // walkableCellsOf ohne regions: altes Verhalten (Objekt-Eigenschaft zaehlt)
        assertEquals(listOf(0, 6, 18), walkableCellsOf(level.objects))
    }

    @Test
    fun `Solver und Kandidaten meiden Void-Zellen selbst mit begehbarem Objekt`() {
        val level = voidLevel()
        val regions = level.regions.toIntArray()
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val objects = level.objects.toIntArray()
        val walkable = walkableCellsOf(objects = level.objects, ground = level.ground, regions = level.regions).toSet()
        assertEquals(setOf(0, 18), walkable)
        // blockedCells: Void schlaegt Objekt-Begehbarkeit
        val blocked = de.example.sudoku.logic.murdoku.rules.CandidateSets.blockedCells(objects, 25, walkable, regions)
        assertTrue(blocked[6])
        assertFalse(blocked[0])
        assertFalse(blocked[1])
        // Solver: keine Loesung stellt je eine Person auf die Void-Zelle
        val solver = MurdokuSolver(5, regions, -1, IntArray(25), emptyList(), objects, walkable)
        val solutions = solver.allSolutions(limit = 50)
        assertTrue(solutions.isNotEmpty())
        assertTrue(solutions.all { it[6] == 0 })
    }

    @Test
    fun `Editor malt und laedt Void-Zellen verlustfrei`() {
        val state = emptyEditorState(6)
        val withVoid = state.copy(regions = setCellInt(state.regions, 6, 1, 1, VOID_REGION))
        assertTrue(VOID_REGION in withVoid.regions)
        assertFalse(usedRegions(withVoid).contains(VOID_REGION))
        val level = toBundledLevel(withVoid, "void-test", "Void-Test")
        level.requireValid()
        assertEquals(VOID_REGION, level.regions[1 * 6 + 1])
        // zurueck in den Editor: Void bleibt Void
        val reloaded = editorStateFromLevel(level)
        assertEquals(VOID_REGION, reloaded.regions[1 * 6 + 1])
        assertFalse(usedRegions(reloaded).contains(VOID_REGION))
    }

    @Test
    fun `Spielstand persistiert width und height und laedt alte quadratische Staende`() {
        val level = parse("puzzle-river-crossing-hard.json")
        val state = level.toState()
        val saved = SavedMurdokuGame.from(state, elapsed = 42)
        assertEquals(9, saved.width)
        assertEquals(10, saved.height)
        val restored = saved.toState()
        assertEquals(9, restored.width)
        assertEquals(10, restored.height)
        assertEquals(90, restored.cellCount)
        // alter Spielstand ohne width/height (Default -1): quadratisch = size
        val square = parse("puzzle-24h-delivery-easy.json").toState()
        val legacy = SavedMurdokuGame.from(square, elapsed = 7).copy(width = -1, height = -1)
        val legacyState = legacy.toState()
        assertEquals(6, legacyState.size)
        assertEquals(6, legacyState.width)
        assertEquals(6, legacyState.height)
        assertEquals(36, legacyState.cellCount)
    }
}
