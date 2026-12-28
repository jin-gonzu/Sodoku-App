package de.example.sudoku.logic.murdoku

import de.example.sudoku.data.SavedMurdokuGame
import de.example.sudoku.logic.murdoku.editor.EditorState
import de.example.sudoku.logic.murdoku.editor.editorStateFromLevel
import de.example.sudoku.logic.murdoku.editor.toBundledLevel
import de.example.sudoku.logic.murdoku.generator.GeneratedMurdokuLevel
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.splitGroundLayer
import de.example.sudoku.model.walkableCellsOf
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * E3 – Tile {ground, top} wie die Referenz: Der Teppich liegt auf der Boden-Ebene
 * und geht unter einem Top-Objekt (Stuhl, Tisch) NICHT mehr verloren. Begehbarkeit
 * entscheidet das oberste Objekt (Referenz Tile.occupiable), Clue-Objekt-Bezüge
 * gelten für Top- ODER Boden-Ebene (Referenz Tile.hasObjectType).
 */
class MurdokuGroundTopLayerTest {

    private val carpet = MurdokuObject.CARPET.ordinal + 1
    private val chair = MurdokuObject.CHAIR.ordinal + 1
    private val table = MurdokuObject.TABLE.ordinal + 1

    /* --- Parser: Teppich unter Top-Objekt bleibt erhalten --- */

    @Test
    fun `Parser - Teppich unter Top-Objekt wird nicht verworfen`() {
        // Book Club: 9 reine Teppich-Zellen + 1 Teppich UNTER einem Objekt (vorher verloren).
        val level = MurdokuLevelJson.parse(
            File("../levels/puzzle-book-club-very-easy.json").readText()
        )
        assertEquals(level.width * level.height, level.ground.size)
        assertEquals(10, level.ground.count { it == carpet })
        // die eine Teppich-unter-Objekt-Zelle: Top bleibt, Teppich liegt darunter
        val underTop = level.objects.indices.filter { level.objects[it] != 0 && level.ground[it] == carpet }
        assertEquals(1, underTop.size)
        // die Top-Ebene enthält keinen Teppich mehr (CARPET gehört auf den Boden)
        assertTrue(level.objects.none { it == carpet })
    }

    @Test
    fun `Parser - reine Teppich-Zellen wandern auf den Boden (24h Delivery)`() {
        val level = MurdokuLevelJson.parse(
            File("../levels/puzzle-24h-delivery-easy.json").readText()
        )
        // 6 Teppich-Zellen, alle ohne Top-Objekt: objects bleibt Top-only.
        assertEquals(6, level.ground.count { it == carpet })
        assertTrue(
            "kein Teppich unter Top-Objekt in diesem Level",
            level.objects.indices.none { level.objects[it] != 0 && level.ground[it] == carpet }
        )
    }

    /* --- Begehbarkeit vom obersten Objekt (Referenz Tile.occupiable) --- */

    /** 4x4: Zelle 0 Tisch über Teppich, Zelle 1 Stuhl über Teppich, Zelle 2 nur Teppich. */
    private fun layeredLevel(): BundledMurdokuLevel {
        val cells = 16
        val objects = IntArray(cells)
        val ground = IntArray(cells)
        objects[0] = table
        objects[1] = chair
        ground[0] = carpet
        ground[1] = carpet
        ground[2] = carpet
        return BundledMurdokuLevel(
            title = "Layer-Test",
            size = 4,
            regions = List(cells) { 0 },
            regionNames = listOf(0),
            objects = objects.toList(),
            ground = ground.toList(),
            names = emptyList(),
            clueTexts = emptyList()
        )
    }

    @Test
    fun `Begehbarkeit entscheidet das oberste Objekt`() {
        val state = layeredLevel().toState()
        // Tisch über Teppich blockiert (oberstes Objekt nicht begehbar)
        assertTrue("Tisch über Teppich blockiert", state.isBlocked(0))
        // Stuhl über Teppich bleibt begehbar
        assertFalse("Stuhl über Teppich begehbar", state.isBlocked(1))
        // Nur Teppich ist begehbar
        assertFalse("Teppich allein begehbar", state.isBlocked(2))
        // hasObjectType: beide Ebenen (Referenz Tile.hasObjectType)
        assertTrue(state.hasObjectType(1, carpet))
        assertTrue(state.hasObjectType(1, chair))
        assertTrue(state.hasObjectType(0, carpet))
        assertFalse(state.hasObjectType(2, chair))
    }

    @Test
    fun `walkableCellsOf - oberstes Objekt entscheidet, Teppich zählt`() {
        val level = layeredLevel()
        val walkable = walkableCellsOf(objects = level.objects, ground = level.ground)
        // Tisch blockiert, Stuhl und Teppich bleiben begehbar
        assertEquals(listOf(1, 2), walkable)
    }

    /* --- Clue-Auswertung über beide Ebenen (Referenz Tile.hasObjectType) --- */

    @Test
    fun `Clue auf Teppich gilt auch für Stuhl über dem Teppich`() {
        val level = layeredLevel()
        val objects = level.objects.toIntArray()
        val ground = level.ground.toIntArray()
        val regions = level.regions.toIntArray()
        val values = IntArray(16).also { it[1] = 2 } // Person 2 auf dem Stuhl über dem Teppich
        val onCarpet = MurdokuClue(2, MurdokuClueType.ON_OBJECT, other = carpet)
        val notOnCarpet = MurdokuClue(2, MurdokuClueType.NOT_ON_OBJECT, other = carpet)
        // mit Boden-Ebene: Person auf Stuhl-über-Teppich steht „auf dem Teppich“
        assertTrue(MurdokuClueEval.holds(onCarpet, values, 4, regions, -1, objects, ground = ground))
        assertFalse(MurdokuClueEval.violated(onCarpet, values, 4, regions, -1, objects, ground = ground))
        assertTrue(MurdokuClueEval.violated(notOnCarpet, values, 4, regions, -1, objects, ground = ground))
        // Kandidaten des on-carpet-Clues: alle Teppich-Zellen inkl. der Stuhl-Zelle
        val candidates = MurdokuClueEval.candidateCells(onCarpet, values, 4, regions, -1, objects, ground = ground)
        assertEquals(setOf(0, 1, 2), candidates)
    }

    @Test
    fun `Clue auf Teppich ohne Boden-Daten bleibt beim alten Verhalten`() {
        val level = layeredLevel()
        val objects = level.objects.toIntArray()
        val regions = level.regions.toIntArray()
        val values = IntArray(16).also { it[1] = 2 }
        val onCarpet = MurdokuClue(2, MurdokuClueType.ON_OBJECT, other = carpet)
        // ohne ground ist die Stuhl-Zelle kein Teppich
        assertFalse(MurdokuClueEval.holds(onCarpet, values, 4, regions, -1, objects))
    }

    /* --- Migration alter Spielstände (Teppich lag noch in objects) --- */

    @Test
    fun `splitGroundLayer - CARPET wandert von objects auf den Boden`() {
        val legacy = listOf(carpet, chair, carpet, 0)
        val (top, ground) = splitGroundLayer(legacy)
        assertEquals(listOf(0, chair, 0, 0), top)
        assertEquals(listOf(carpet, 0, carpet, 0), ground)
    }

    @Test
    fun `Alter Spielstand - Teppich aus objects wird beim Laden aufgeteilt`() {
        val legacy = SavedMurdokuGame(
            difficulty = Difficulty.EASY,
            size = 4,
            regions = List(16) { 0 },
            victimCell = -1,
            victimPerson = -1,
            givens = List(16) { 0 },
            clues = emptyList(),
            objects = IntArray(16).also {
                it[0] = carpet
                it[1] = chair
                it[2] = carpet
            }.toList(),
            walkable = emptyList(),
            solution = List(16) { 0 },
            values = List(16) { 0 }
        )
        val state = legacy.toState()
        assertEquals(chair, state.objectAt(1))
        assertEquals(0, state.objectAt(0))
        assertEquals(carpet, state.groundAt(0))
        assertEquals(carpet, state.groundAt(2))
        assertEquals(0, state.groundAt(1))
    }

    @Test
    fun `Neuer Spielstand - Boden-Ebene überlebt den Roundtrip`() {
        val state = layeredLevel().toState()
        val saved = SavedMurdokuGame.from(state, elapsed = 0)
        val restored = saved.toState()
        assertEquals(state.objects, restored.objects)
        assertEquals(state.ground, restored.ground)
        assertEquals(state.walkable, restored.walkable)
    }

    /* --- Editor: Boden bleibt unter Top beim Bauen und Zurückladen --- */

    @Test
    fun `Editor - Teppich unter Stuhl überlebt toBundledLevel und editorStateFromLevel`() {
        val editor = EditorState(
            size = 4,
            regions = IntArray(16),
            ground = IntArray(16).also { it[1] = carpet; it[2] = carpet },
            top = IntArray(16).also { it[1] = chair }
        )
        val level = toBundledLevel(editor, id = "custom:ground-top")
        assertEquals(chair, level.objects[1])
        assertEquals(carpet, level.ground[1])
        assertEquals(carpet, level.ground[2])
        // zurück in den Editor: beide Ebenen kommen getrennt an
        val back = editorStateFromLevel(level)
        assertEquals(chair, back.top[1])
        assertEquals(carpet, back.ground[1])
        assertEquals(carpet, back.ground[2])
    }

    /* --- Generator: carpetCells bleiben eigene Boden-Ebene --- */

    @Test
    fun `Generator - Teppich unter begehbarem Top-Objekt bleibt erhalten`() {
        val level = GeneratedMurdokuLevel(
            title = "Gen",
            size = 4,
            seed = 1L,
            difficulty = "easy",
            regions = List(16) { 0 },
            objects = IntArray(16).also { it[1] = chair }.toList(),
            carpetCells = List(16) { it == 1 || it == 5 },
            solution = List(16) { 0 },
            victimCell = 0,
            victimPerson = 4,
            clues = emptyList(),
            names = emptyList(),
            regionNames = emptyList()
        ).toBundled()
        assertEquals(chair, level.objects[1])
        assertEquals(carpet, level.ground[1])
        assertEquals(carpet, level.ground[5])
        assertEquals(0, level.objects[5])
        // State: Stuhl über Teppich bleibt begehbar
        val state: MurdokuState = level.toState()
        assertFalse(state.isBlocked(1))
    }
}
