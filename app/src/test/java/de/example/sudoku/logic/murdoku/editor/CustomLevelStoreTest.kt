package de.example.sudoku.logic.murdoku.editor

import de.example.sudoku.logic.murdoku.levelId
import de.example.sudoku.logic.murdoku.requireValid
import de.example.sudoku.logic.murdoku.toState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** CustomLevelStore: eigene Level als JSON-Dateien speichern/laden/löschen/parsen. */
class CustomLevelStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun sample(id: String = "fall-1"): CustomLevelJson {
        val state = emptyEditorState(4).copy(
            regions = IntArray(16) { if (it % 4 >= 2) 1 else 0 },
            windows = listOf(WallEdge(0, 1, EdgeSide.E))
        )
        return CustomLevelJson(id = id, title = "Mein Fall", difficulty = "hard", state = state)
    }

    @Test
    fun `save loadAll readJson delete roundtrip`() {
        val dir = tmp.newFolder("custom")
        CustomLevelStore.saveTo(dir, sample())
        CustomLevelStore.saveTo(dir, sample("fall-2"))
        val all = CustomLevelStore.loadAll(dir)
        assertEquals(listOf("fall-1", "fall-2"), all.map { it.id })
        assertEquals("Mein Fall", all[0].title)
        assertEquals("hard", all[0].difficulty)
        // Editor-Zustand kommt komplett zurück (Kanten, Regionen)
        assertEquals(listOf(WallEdge(0, 1, EdgeSide.E)), all[0].state.windows)
        assertTrue(all[0].state.regions.contentEquals(IntArray(16) { if (it % 4 >= 2) 1 else 0 }))
        // Roh-JSON lesbar + parse() identisch
        val raw = CustomLevelStore.readJson(dir, "fall-1")
        assertNotNull(raw)
        assertEquals(all[0], CustomLevelStore.parse(raw!!))
        // Löschen
        assertTrue(CustomLevelStore.delete(dir, "fall-1"))
        assertEquals(listOf("fall-2"), CustomLevelStore.loadAll(dir).map { it.id })
        assertFalse(CustomLevelStore.delete(dir, "fall-1"))
    }

    @Test
    fun `toBundled trägt custom-Level-ID und ist spielbar`() {
        val level = sample().toBundled()
        assertEquals("custom:fall-1", level.customLevelId)
        assertEquals("custom:fall-1", level.levelId())
        level.requireValid()
        val st = level.toState()
        assertEquals(4, st.size)
        assertEquals(4, st.victimPerson)
        // Fenster-Kante zweiseitig in den Zell-Flags
        assertTrue(st.windows[1])
        assertTrue(st.windows[2])
    }

    @Test
    fun `ungültige Dateien werden übersprungen`() {
        val dir = tmp.newFolder("broken")
        File(dir, "kaputt.json").writeText("{ keine Lust")
        CustomLevelStore.saveTo(dir, sample())
        assertEquals(1, CustomLevelStore.loadAll(dir).size)
    }
}
