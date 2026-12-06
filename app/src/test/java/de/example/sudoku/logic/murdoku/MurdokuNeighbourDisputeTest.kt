package de.example.sudoku.logic.murdoku

import de.example.sudoku.R
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.ui.murdokuMultiGroups
import de.example.sudoku.ui.regionTextures
import de.example.sudoku.ui.textureIndexForFloorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Fix-Absicherung für „puzzle-neighbour-dispute-medium":
 * - Pools (room_texture 12, hellblau #dcf8fe) müssen die Wasser-Textur bekommen
 *   (vorher Fallback auf woodentile).
 * - Bett (Sprite-ID 7) muss als BED_TOP geparst werden und mit obj_bed_top
 *   ("nach unten") gezeichnet werden.
 */
class MurdokuNeighbourDisputeTest {

    private val level = MurdokuLevelJson.parse(
        File("src/main/assets/levels/medium/puzzle-neighbour-dispute-medium.json").readText()
    )

    @Test
    fun `Textur-ID 12 (Pools) mappt auf texture_floor_water`() {
        assertEquals(
            regionTextures.indexOf(R.drawable.texture_floor_water),
            textureIndexForFloorType(12)
        )
    }

    @Test
    fun `Pool-Regionen im Level nutzen Textur-ID 12`() {
        val state = level.toState()
        // "Brie's Pool" (0) und "Arnold's Pool" (5) tragen room_texture_12
        assertEquals(12, state.regionFloorTypes[0])
        assertEquals(12, state.regionFloorTypes[5])
    }

    @Test
    fun `Bett (Sprite-ID 7) wird als BED_TOP mit obj_bed_top geparst`() {
        val state = level.toState()
        val bedTop = MurdokuObject.BED_TOP.ordinal + 1
        assertTrue(state.objects.any { it == bedTop })
        // Mehrzellen-Gruppe des Betts nutzt ebenfalls BED_TOP
        assertTrue(murdokuMultiGroups(state).any { it.type == bedTop })
        // ... und das Sprite dafür ist obj_bed_top ("nach unten")
        assertEquals(R.drawable.obj_bed_top, MurdokuObject.BED_TOP.drawableRes)
        assertTrue(MurdokuObject.BED_TOP.walkable)
    }

    @Test
    fun `BED_TOP-Bett geht von der Ankerzelle nach UNTEN ueber 2 Zellen`() {
        val state = level.toState()
        val n = state.size
        val bedTop = MurdokuObject.BED_TOP.ordinal + 1
        val group = murdokuMultiGroups(state).first { it.type == bedTop }
        assertEquals(2, group.cells.size)
        // vertikal: 2 Zeilen, 1 Spalte -> Anker + Zelle darunter
        assertEquals(2, group.rows(n).count())
        assertEquals(1, group.cols(n).count())
        val anchor = group.cells.min()
        assertEquals(anchor + n, group.cells.max())
    }
}
