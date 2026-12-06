package de.example.sudoku.logic.murdoku

import de.example.sudoku.R
import de.example.sudoku.ui.regionTextures
import de.example.sudoku.ui.textureIndexForFloorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Absicherung des Boden-Textur-Mappings: Jede in den gebündelten Leveln verwendete
 * floor_type/room_texture-ID muss explizit gemappt sein (nie Fallback auf Holz-ID 0),
 * und jede vorhandene texture_floor_*-Ressource soll auch wirklich vorkommen.
 */
class TextureMappingTest {

    private val levelsDir = File("src/main/assets/levels")

    private fun usedFloorTypeIds(includeWood: Boolean): Set<Int> {
        val ids = mutableSetOf<Int>()
        for (file in levelsDir.walkTopDown().filter { it.extension == "json" }) {
            val level = try {
                MurdokuLevelJson.parse(file.readText())
            } catch (e: Exception) {
                continue // defekte/inoffizielle Level werden uebersprungen
            }
            ids.addAll(level.regionFloorTypes.filter { includeWood || it != 0 })
        }
        return ids
    }

    @Test
    fun `jede verwendete Textur-ID ist explizit gemappt - kein Fallback auf Holz`() {
        val woodIndex = regionTextures.indexOf(R.drawable.texture_floor_woodentile)
        val used = usedFloorTypeIds(includeWood = false)
        assertTrue("keine Level gefunden?", used.isNotEmpty())
        for (id in used) {
            assertTrue(
                "floor_type $id faellt auf Fallback (Holz) zurueck",
                textureIndexForFloorType(id) != woodIndex
            )
        }
    }

    @Test
    fun `jede texture_floor_*-Ressource wird von mindestens einer verwendeten ID genutzt`() {
        val used = usedFloorTypeIds(includeWood = true)
        val mapped = used.map { textureIndexForFloorType(it) }.toSet()
        for (tex in regionTextures) {
            val idx = regionTextures.indexOf(tex)
            assertTrue("Textur-Index $idx ($tex) wird von keiner Level-ID genutzt", idx in mapped)
        }
    }

    @Test
    fun `Fallback-Landung ist nur noch fuer unbekannte IDs vorgesehen`() {
        // woodentile (ID 0) bleibt als Default fuer echte Holzraeume
        assertEquals(
            regionTextures.indexOf(R.drawable.texture_floor_woodentile),
            textureIndexForFloorType(0)
        )
        // eine Fantasie-ID landet weiterhin sicher auf Holz (nie auf einem beliebigen Index)
        assertEquals(
            regionTextures.indexOf(R.drawable.texture_floor_woodentile),
            textureIndexForFloorType(9999)
        )
    }
}
