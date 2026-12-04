package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.ui.murdokuDebugState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Absicherung des per JSON importierten Levels „24-Hour Delivery“
 * (1:1 von murdoku.com übernommen, liegt unter levels/ bzw. assets/levels/).
 * Die JSON liefert nur Layout und Optik – Spiellogik kommt nicht aus der JSON.
 */
class MurdokuLevelsTest {

    private val level = MurdokuLevelJson.parse(
        File("../levels/puzzle-24h-delivery-easy.json").readText()
    )

    @Test
    fun `Level ist konsistent aufgebaut`() {
        val cells = level.size * level.size
        assertEquals(6, level.size)
        assertEquals(cells, level.regions.size)
        assertEquals(cells, level.objects.size)
        // Die JSON führt 9 Charakter-Einträge, das Grid nutzt Personen 1..6
        assertTrue(level.personNames.size >= level.size)
        assertTrue(level.clueTexts.size >= level.size)
    }

    @Test
    fun `Objekt-Farben aus der JSON werden geparst (BGR nach RGB)`() {
        val carpet = level.objectColors[MurdokuObject.CARPET.ordinal + 1]
        assertTrue("Teppich-Farben fehlen", carpet != null)
        // obj_color_0_5 = 10874621 (BGR) -> RGB 0xFDEEA5
        assertEquals(0xFDEEA5L, carpet!!.first)
    }

    @Test
    fun `Bett, Pflanze und Strauch haben die Ebenen vertauscht - hell (weiß im Sprite) nimmt color_1`() {
        // Pflanze (Sprite-ID 1): obj_color_0_1 = 6398460 (BGR) -> 0xFCA161, obj_color_1_1 = 10604409 -> 0x79CFA1
        val plant = level.objectColors[MurdokuObject.PLANT.ordinal + 1]
        assertTrue("Pflanzen-Farben fehlen", plant != null)
        assertEquals(0x79CFA1L, plant!!.first)  // Ebene 0 (weiß im Sprite) = color_1
        assertEquals(0xFCA161L, plant.second)     // Ebene 1 (dunkel/Löcher) = color_0
        // Strauch (Sprite-ID 37): obj_color_0_37 = 5556034 (BGR) -> 0x42C754, obj_color_1_37 = 11460239 -> 0x8FDEAE
        val shrub = level.objectColors[MurdokuObject.SHRUB.ordinal + 1]
        assertTrue("Strauch-Farben fehlen", shrub != null)
        assertEquals(0x8FDEAEL, shrub!!.first)
        assertEquals(0x42C754L, shrub.second)
    }

    @Test
    fun `altes JSON-Format (Grid-Keys in CHARACTERS statt GRID) wird geparst`() {
        // car-repair-easy.json: PROPERTIES + CHARACTERS, alle Grid-Keys liegen in CHARACTERS.
        val old = MurdokuLevelJson.parse(
            File("src/main/assets/levels/car-repair-easy.json").readText()
        )
        assertEquals("Car Repair", old.title)
        assertEquals(6, old.size)
        assertEquals(36, old.regions.size)
        assertEquals(36, old.objects.size)
        assertTrue(old.objects.any { it != 0 })
        assertEquals(6, old.personNames.size)
        assertTrue(old.roomNames.any { it.isNotBlank() })
    }

    @Test
    fun `Debug-State aus JSON-Level ist vollstaendig indexierbar (kein Absturz beim Oeffnen)`() {
        val old = MurdokuLevelJson.parse(
            File("src/main/assets/levels/car-repair-easy.json").readText()
        )
        val state = murdokuDebugState(old)
        for (i in 0 until state.cellCount) {
            state.givens[i]; state.solution[i]; state.values[i]; state.regions[i]; state.objects[i]
        }
    }

    @Test
    fun `room_color_sat wirkt gekreuzt - sat_1 auf color_0 (Basis roh), sat_0 auf color_1 (Textur)`() {
        // Porch (Region 0): sat_1_0 = 255 -> Basis unverändert, room_color_0_0 = 9419227 (BGR) -> 0xDBB98F
        assertEquals(0xDBB98FL, level.regionFillColors[0])
        // Bedroom (Region 4): sat_1_4 = 255 -> unverändert, room_color_0_4 = 10939902 (BGR) -> 0xFEEDA6
        assertEquals(0xFEEDA6L, level.regionFillColors[4])
        // Porch Textur-Farbe: sat_0_0 = 66.378866 skaliert S auf 26%, room_color_1_0 = 7045008 (BGR) -> 0x908C86
        assertEquals(0x908C86L, level.regionEdgeColors[0])
        // Front Yard Textur-Farbe: sat_0_1 = 90.695876, room_color_1_1 = 11583098 (BGR) -> 0xA6BEB9
        assertEquals(0xA6BEB9L, level.regionEdgeColors[1])
    }
}
