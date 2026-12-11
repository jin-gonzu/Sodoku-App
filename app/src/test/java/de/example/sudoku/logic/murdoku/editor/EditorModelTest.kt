package de.example.sudoku.logic.murdoku.editor

import de.example.sudoku.logic.murdoku.requireValid
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Editor-Modell: kantenweise Wände/Fenster/Türen (kanonische Kanten), Ebenen
 * (Räume/Boden/Objekte), Umrechnung in Engine-Flags und Level-Bau
 * (Referenz: editorModel.ts).
 */
class EditorModelTest {

    private fun state4(): EditorState = emptyEditorState(4)

    @Test
    fun `Kante toggelt von beiden Zellen auf dieselbe kanonische Kante`() {
        // Klick in Zelle (1,1) nahe der Süd-Kante == Klick in (2,1) nahe der Nord-Kante
        val a = toggleWallEdgeAt(emptyList(), 1, 1, 0.5f, 0.95f)
        val b = toggleWallEdgeAt(emptyList(), 2, 1, 0.5f, 0.05f)
        assertEquals(listOf(WallEdge(1, 1, EdgeSide.S)), a)
        assertEquals(a, b)
        // nochmal toggeln entfernt die Kante wieder
        assertEquals(emptyList<WallEdge>(), toggleWallEdgeAt(a, 2, 1, 0.5f, 0.05f))
    }

    @Test
    fun `WO Kanten kanonisieren auf linke obere Zelle mit E S`() {
        assertEquals(WallEdge(3, 2, EdgeSide.E), canonicalEdge(3, 3, EdgeSide.W))
        assertEquals(WallEdge(2, 2, EdgeSide.S), canonicalEdge(3, 2, EdgeSide.N))
        // am Brettrand bleibt die Klick-Seite erhalten (kein Anker außerhalb)
        assertEquals(WallEdge(0, 2, EdgeSide.N), canonicalEdge(0, 2, EdgeSide.N))
        assertEquals(WallEdge(3, 0, EdgeSide.W), canonicalEdge(3, 0, EdgeSide.W))
    }

    @Test
    fun `nearestSide wählt die nächste Seite`() {
        assertEquals(EdgeSide.N, nearestSide(0.5f, 0.1f))
        assertEquals(EdgeSide.S, nearestSide(0.5f, 0.9f))
        assertEquals(EdgeSide.W, nearestSide(0.1f, 0.5f))
        assertEquals(EdgeSide.E, nearestSide(0.9f, 0.5f))
    }

    @Test
    fun `pruneWallEdges entfernt Kanten die keine Wand mehr sind`() {
        val s = state4()
        // zwei Räume: links Region 0, rechts Region 1 -> Wand bei Spalte 2
        val regions = s.regions.copyOf()
        for (r in 0 until 4) for (c in 2 until 4) regions[r * 4 + c] = 1
        val windows = listOf(
            WallEdge(0, 1, EdgeSide.E),   // auf der Wand (0,1)|(0,2) -> bleibt
            WallEdge(0, 0, EdgeSide.E),   // mitten in Region 0 -> weg
            WallEdge(0, 0, EdgeSide.N)    // Brettrand -> bleibt
        )
        val doors = listOf(WallEdge(1, 0, EdgeSide.E)) // in Region 0 -> weg
        val (w, d) = pruneWallEdges(regions, 4, windows, doors)
        assertEquals(listOf(WallEdge(0, 1, EdgeSide.E), WallEdge(0, 0, EdgeSide.N)), w)
        assertEquals(emptyList<WallEdge>(), d)
    }

    @Test
    fun `edgesToCellFlags registriert beide Seiten zweiseitig`() {
        val flags = edgesToCellFlags(4, listOf(WallEdge(1, 1, EdgeSide.S), WallEdge(0, 2, EdgeSide.N)))
        // Innenkante (1,1)-S: Zellen (1,1) und (2,1)
        assertTrue(flags[1 * 4 + 1])
        assertTrue(flags[2 * 4 + 1])
        assertFalse(flags[1 * 4 + 0])
        // Randkante (0,2)-N: nur Zelle (0,2)
        assertTrue(flags[0 * 4 + 2])
        assertEquals(3, flags.count { it })
    }

    @Test
    fun `toBundledLevel baut gültiges Level mit Opfer als letzte Person`() {
        val s = state4().let { st ->
            st.copy(
                regions = IntArray(16) { if (it % 4 >= 2) 1 else 0 },
                top = setCellInt(st.top, 4, 0, 0, MurdokuObject.CHAIR.ordinal + 1),
                ground = setCellInt(st.ground, 4, 1, 1, MurdokuObject.CARPET.ordinal + 1),
                windows = listOf(WallEdge(0, 1, EdgeSide.E)),
                outdoorSlots = setOf(1),
                suspects = listOf(
                    st.suspects[0].copy(person = 1, name = "Anna", male = false, beard = true,
                        clue = ClueGroup(conditions = listOf(Condition(CondKind.LINE, axis = 0, lineIndex = 0)))),
                    st.suspects[1].copy(person = 2),
                    st.suspects[2].copy(person = 3)
                ),
                victim = EditorVictim("Otto", male = true),
                boardClues = listOf(MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 1))
            )
        }
        val level = toBundledLevel(s, "custom:test", "Testfall", "hard")
        level.requireValid() // muss bestehen
        assertEquals(4, level.size)
        assertEquals("Testfall", level.title)
        assertEquals("hard", level.difficulty)
        assertEquals("custom:test", level.customLevelId)
        assertEquals(4, level.bundledVictimPerson)
        // Top-Ebene und Boden-Ebene getrennt (Referenz Tile {ground, top}, E3):
        // Der Teppich bleibt neben dem Stuhl auf der Boden-Ebene erhalten.
        assertEquals(MurdokuObject.CHAIR.ordinal + 1, level.objects[0])
        assertEquals(MurdokuObject.CARPET.ordinal + 1, level.ground[1 * 4 + 1])
        assertEquals(0, level.objects[1 * 4 + 1])
        // Fenster-Kante (0,1)-E: Zellen (0,1) und (0,2)
        assertTrue(level.windows[1])
        assertTrue(level.windows[2])
        assertEquals(2, level.windows.count { it })
        // Außen-Slot 1 -> Region 1 draußen
        assertEquals(listOf(false, true), level.outsideRegions)
        // Clues: Verdächtiger 1 mit IN_ROW(0) + Brett-Clue
        val clueP1 = level.structuredClues.filter { it.suspect == 1 }
        assertEquals(1, clueP1.size)
        assertEquals(MurdokuClueType.IN_ROW, clueP1[0].type)
        assertEquals(0, clueP1[0].value)
        assertTrue(level.structuredClues.any { it.isBoardClue })
        // Namen + Merkmale
        assertEquals("Anna", level.personNames[0])
        assertEquals("Otto", level.personNames[3])
        assertTrue(MurdokuTraits.hasBeard(level.attributes[0]))
        assertFalse(MurdokuTraits.isMale(level.attributes[0]))
        assertTrue(MurdokuTraits.isMale(level.attributes[3]))
    }

    @Test
    fun `editorStateFromLevel ist die Inverse von toBundledLevel`() {
        val s = state4().let { st ->
            st.copy(
                regions = IntArray(16) { if (it / 4 >= 2) 1 else 0 },
                top = setCellInt(st.top, 4, 0, 0, MurdokuObject.TABLE.ordinal + 1),
                ground = setCellInt(st.ground, 4, 3, 3, MurdokuObject.CARPET.ordinal + 1),
                windows = listOf(WallEdge(0, 1, EdgeSide.S), WallEdge(1, 1, EdgeSide.E)),
                doors = listOf(WallEdge(0, 0, EdgeSide.N)),
                outdoorSlots = setOf(1),
                suspects = listOf(
                    st.suspects[0].copy(person = 1, name = "Anna", male = false, glasses = true),
                    st.suspects[1].copy(person = 2, name = "Bert"),
                    st.suspects[2].copy(person = 3, name = "Clara", hair = MurdokuTraits.HAIR_RED)
                ),
                victim = EditorVictim("Otto", male = true),
                boardClues = listOf(MurdokuClue(0, MurdokuClueType.EVERY_AREA_COUNT, value = 2))
            )
        }
        val back = editorStateFromLevel(toBundledLevel(s, "custom:rt", "RT", "easy"))
        assertEquals(4, back.size)
        assertTrue(back.regions.contentEquals(s.regions))
        assertTrue(back.ground.contentEquals(s.ground))
        assertTrue(back.top.contentEquals(s.top))
        assertEquals(s.outdoorSlots, back.outdoorSlots)
        assertEquals(s.boardClues, back.boardClues)
        // Fenster/Tür-Rückrechnung: Innenkanten gepaart, Randkante am Rand
        assertTrue(WallEdge(0, 1, EdgeSide.S) in back.windows)
        assertTrue(WallEdge(1, 1, EdgeSide.E) in back.windows)
        assertTrue(WallEdge(0, 0, EdgeSide.N) in back.doors)
        // Personen
        assertEquals(3, back.suspects.size)
        assertEquals("Anna", back.suspects[0].name)
        assertFalse(back.suspects[0].male)
        assertTrue(back.suspects[0].glasses)
        assertEquals(MurdokuTraits.HAIR_RED, back.suspects[2].hair)
        assertEquals("Otto", back.victim.name)
        assertTrue(back.victim.male)
    }

    @Test
    fun `usedRegions presentObjectTypes objectCellsOf`() {
        val s = state4().let { st ->
            st.copy(
                regions = IntArray(16) { if (it % 2 == 0) 0 else 2 },
                top = setCellInt(st.top, 4, 0, 0, MurdokuObject.CHAIR.ordinal + 1)
                    .let { setCellInt(it, 4, 1, 1, MurdokuObject.CHAIR.ordinal + 1) }
            )
        }
        assertEquals(listOf(0, 2), usedRegions(s))
        assertEquals(listOf(MurdokuObject.CHAIR.ordinal + 1), presentObjectTypes(s))
        assertEquals(listOf(0, 1 * 4 + 1), objectCellsOf(s, MurdokuObject.CHAIR.ordinal + 1))
    }

    @Test
    fun `editorBoardReady braucht mindestens zwei Räume`() {
        assertFalse(editorBoardReady(state4())) // nur Region 0
        val two = state4().copy(regions = IntArray(16) { if (it % 4 >= 2) 1 else 0 })
        assertTrue(editorBoardReady(two))
    }

    @Test
    fun `setCellInt schreibt an row col`() {
        val arr = setCellInt(IntArray(16) { 0 }, 4, 2, 3, 7)
        assertEquals(7, arr[2 * 4 + 3])
        assertEquals(0, arr[0])
    }
}
