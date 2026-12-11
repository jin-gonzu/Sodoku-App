package de.example.sudoku.logic.murdoku

import de.example.sudoku.R
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.ui.ObjectLayer
import de.example.sudoku.ui.murdokuDebugState
import de.example.sudoku.ui.murdokuMultiGroups
import de.example.sudoku.ui.murdokuObjectLayers
import de.example.sudoku.ui.regionTextures
import de.example.sudoku.ui.textureIndexForFloorType
import org.junit.Assert.assertThrows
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
    fun `toState leitet begehbare Zellen aus den Objekten ab - Bett Stuhl Teppich begehbar, Tisch Pflanze TV blockiert`() {
        val state = level.toState()
        // Begehbar ist das OBERSTE Objekt (Referenz Tile.occupiable, E3): Top vor Boden.
        val expected = level.objects.indices
            .filter { i ->
                val o = if (level.objects[i] != 0) level.objects[i] else level.ground.getOrElse(i) { 0 }
                o != 0 && MurdokuObject.entries[o - 1].walkable
            }
        assertEquals(expected, state.walkable)
        for (i in level.objects.indices) {
            val o = if (level.objects[i] != 0) level.objects[i] else level.ground.getOrElse(i) { 0 }
            if (o == 0) continue
            // begehbare Objekte (Bett, Stuhl, Teppich, ...) blockieren nicht,
            // nicht-begehbare (Tisch, Pflanze, TV, ...) schon
            assertEquals("Zelle $i (Objekt $o)", !MurdokuObject.entries[o - 1].walkable, state.isBlocked(i))
        }
    }

    @Test
    fun `Objekt-Farben aus der JSON werden geparst (BGR nach RGB)`() {
        val carpet = level.objectColors[MurdokuObject.CARPET.ordinal + 1]
        assertTrue("Teppich-Farben fehlen", carpet != null)
        // obj_color_0_5 = 10874621 (BGR) -> RGB 0xFDEEA5
        assertEquals(0xFDEEA5L, carpet!!.first)
    }

    @Test
    fun `Pflanze und Strauch - Ebene 0 = color_0 (Basis-Sprite), Ebene 1 = color_1 (_02-Overlay)`() {
        // Pflanze (Sprite-ID 1): obj_color_0_1 = 6398460 (BGR) -> 0xFCA161, obj_color_1_1 = 10604409 -> 0x79CFA1
        val plant = level.objectColors[MurdokuObject.PLANT.ordinal + 1]
        assertTrue("Pflanzen-Farben fehlen", plant != null)
        assertEquals(0xFCA161L, plant!!.first)  // Ebene 0 (Basis-Sprite) = color_0
        assertEquals(0x79CFA1L, plant.second)     // Ebene 1 (_02-Overlay darüber) = color_1
        // Strauch (Sprite-ID 37): obj_color_0_37 = 5556034 (BGR) -> 0x42C754, obj_color_1_37 = 11460239 -> 0x8FDEAE
        val shrub = level.objectColors[MurdokuObject.SHRUB.ordinal + 1]
        assertTrue("Strauch-Farben fehlen", shrub != null)
        assertEquals(0x42C754L, shrub!!.first)
        assertEquals(0x8FDEAEL, shrub.second)
    }

    @Test
    fun `Freezing Rain - Sprite-IDs 7 10 34 fallen nicht auf BOX zurueck`() {
        // offizieller Katalog: 7 = Bett andere Ausrichtung (BED_TOP, obj_bed_top), 10 = Baum, 34 = Pfütze (Ölspur)
        val freezing = MurdokuLevelJson.parse(
            File("src/main/assets/levels/medium/puzzle-freezing-rain-medium.json").readText()
        )
        val bed = MurdokuObject.BED_TOP.ordinal + 1
        val tree = MurdokuObject.TREE.ordinal + 1
        val oil = MurdokuObject.OIL.ordinal + 1
        val box = MurdokuObject.BOX.ordinal + 1
        assertEquals(bed, freezing.objects[0 * 9 + 5])   // R1 C6
        assertEquals(bed, freezing.objects[1 * 9 + 8])   // R2 C9
        assertEquals(tree, freezing.objects[0 * 9 + 0])  // R1 C1
        assertEquals(tree, freezing.objects[1 * 9 + 3])  // R2 C4
        for (i in listOf(0 * 9 + 3, 1 * 9 + 2, 5 * 9 + 0, 6 * 9 + 1, 7 * 9 + 0)) {
            assertEquals("Zelle $i", oil, freezing.objects[i])
        }
        assertTrue("keine BOX-Fallbacks erwartet", freezing.objects.none { it == box })
    }

    @Test
    fun `altes JSON-Format (Grid-Keys in CHARACTERS statt GRID) wird geparst`() {
        // car-repair-easy.json: PROPERTIES + CHARACTERS, alle Grid-Keys liegen in CHARACTERS.
        val old = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/car-repair-easy.json").readText()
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
    fun `altes Format liest room_texture statt floor_type als Boden-Textur`() {
        val carRepair = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/car-repair-easy.json").readText()
        )
        // Garage=18, Waiting Area=16, Reception/Storage=0
        assertEquals(listOf(18, 16, 0, 0), carRepair.regionFloorTypes)

        val freezingRain = MurdokuLevelJson.parse(
            File("src/main/assets/levels/medium/puzzle-freezing-rain-medium.json").readText()
        )
        // Im 9x9-Grid kommen die Raum-Codes 0,1,3,4,5,6 vor (Driveway=2 nicht):
        // Basement=0, Bedroom=0, Yard=10, Living Room=1, Restroom=0, Kitchen=0
        assertEquals(listOf(0, 0, 0, 10, 1, 0, 0), freezingRain.regionFloorTypes)
    }

    @Test
    fun `room_texture_color wird als Textur-Musterfarbe geparst (Car Repair Garage = #814d99)`() {
        val carRepair = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/car-repair-easy.json").readText()
        )
        // room_color_0_0 == room_color_1_0 -> ohne room_texture_color waere die Textur unsichtbar
        assertEquals(carRepair.regionFillColors[0], carRepair.regionEdgeColors[0])
        assertEquals(0x814D99L, carRepair.regionTextureColors[0])
        assertEquals(0x957EADL, carRepair.regionTextureColors[1])
    }

    @Test
    fun `floor_type-IDs der gebündelten Level sind alle auf Texturen gemappt`() {
        // 0=Holz, 1=Quadratfliesen, 6=Kalkstein, 9=Minifliesen, 10=Gras, 16=Smalltiles, 18=Bigwood (Car Repair)
        assertEquals(regionTextures.indexOf(R.drawable.texture_floor_woodentile), textureIndexForFloorType(0))
        assertEquals(regionTextures.indexOf(R.drawable.texture_floor_squaretile), textureIndexForFloorType(1))
        assertEquals(regionTextures.indexOf(R.drawable.texture_floor_limestone), textureIndexForFloorType(6))
        assertEquals(regionTextures.indexOf(R.drawable.texture_floor_minitiles), textureIndexForFloorType(9))
        assertEquals(regionTextures.indexOf(R.drawable.texture_floor_grass), textureIndexForFloorType(10))
        assertEquals(regionTextures.indexOf(R.drawable.texture_floor_smalltiles), textureIndexForFloorType(16))
        assertEquals(regionTextures.indexOf(R.drawable.texture_floor_bigwood), textureIndexForFloorType(18))
        // Unbekannte ID -> Holz (0), nie ein beliebiger Index
        assertEquals(0, textureIndexForFloorType(99))
    }

    @Test
    fun `Car Repair - Auto (Sprite 22) ist 2 Zellen, Oelspur (Sprite 138) einzellig, kein Box-Fallback`() {
        // Verifiziert an den Hinweisen: Person 0 „in a car“ steht auf (row 5, col 4) –
        // das ist die rechte Auto-Hälfte; Person 1 „on an oil slick“ auf (row 4, col 3).
        val carRepair = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/car-repair-easy.json").readText()
        )
        val car = MurdokuObject.CAR.ordinal + 1
        val oil = MurdokuObject.OIL.ordinal + 1
        val box = MurdokuObject.BOX.ordinal + 1
        // Autos: Anker (row 4, col 1) + (row 5, col 3), jeweils + rechte Nachbarzelle.
        assertEquals(car, carRepair.objects[4 * 6 + 1])
        assertEquals(car, carRepair.objects[4 * 6 + 2])
        assertEquals(car, carRepair.objects[5 * 6 + 3])
        assertEquals(car, carRepair.objects[5 * 6 + 4])
        // Ölspuren: (row 4, col 3) und (row 5, col 1), einzeln.
        assertEquals(oil, carRepair.objects[4 * 6 + 3])
        assertEquals(oil, carRepair.objects[5 * 6 + 1])
        // Alle Sprite-IDs des Levels (1,2,3,4,13,22,138) haben ein Mapping -> kein BOX-Fallback.
        assertTrue(carRepair.objects.none { it == box })
    }

    @Test
    fun `benachbarte Regale bleiben Ein-Zellen-Objekte (kein Stretch ueber 2 Zellen)`() {
        // Car Repair: Sprite 13 an (row 3, col 3) und (row 3, col 4) – zwei Regale nebeneinander.
        val old = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/car-repair-easy.json").readText()
        )
        val state = old.toState()
        val shelf = MurdokuObject.SHELF.ordinal + 1
        assertEquals(shelf, state.objects[3 * old.size + 3])
        assertEquals(shelf, state.objects[3 * old.size + 4])
        // Kein Mehrzellen-Gruppe fürs Regal -> beide Zellen werden einzeln gezeichnet.
        assertTrue(murdokuMultiGroups(state).none { it.type == shelf })
        val layers = murdokuObjectLayers(state)
        assertTrue(layers.any { it is ObjectLayer.Single && it.cell == 3 * old.size + 3 })
        assertTrue(layers.any { it is ObjectLayer.Single && it.cell == 3 * old.size + 4 })
    }

    @Test
    fun `altes JSON-Format wird transponiert gelesen (Keys sind _{zeile}_{spalte})`() {
        // Verifiziert am Hinweistext: „einziger Stuhl an der Reception, in R1 C2“.
        val old = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/car-repair-easy.json").readText()
        )
        // Stuhl (Sprite 2) an R1 C2 -> 0-basiert (row 0, col 1) -> Index 1.
        assertEquals(MurdokuObject.CHAIR.ordinal + 1, old.objects[1])
        // Reception (Raum 2) liegt nach der Transponierung oben links.
        assertEquals(2, old.regions[0])
        // Garagen-Zelle unten rechts: Raum 0 an (row 5, col 5) -> Index 35.
        assertEquals(0, old.regions[35])
    }

    @Test
    fun `Debug-State aus JSON-Level ist vollstaendig indexierbar (kein Absturz beim Oeffnen)`() {
        val old = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/car-repair-easy.json").readText()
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

    @Test
    fun `Regal-Farben - Ebene 0 = color_0 (Basis-Sprite), Ebene 1 = color_1 (_02-Overlay)`() {
        // netflix-and-kill, Sprite 13: obj_color_0_13 = 9486545 (BGR) -> 0xD1C090 (Holzton,
        // Basis-Sprite), obj_color_1_13 = 13628156 (BGR) -> 0xFCF2CF (hell, _02-Overlay).
        val netflix = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/netflix-and-kill-easy.json").readText()
        )
        val shelf = netflix.objectColors[MurdokuObject.SHELF.ordinal + 1]
        assertTrue("Regal-Farben fehlen", shelf != null)
        assertEquals(0xD1C090L, shelf!!.first)
        assertEquals(0xFCF2CFL, shelf.second)
    }

    @Test
    fun `TV und Regal werden in Netflix-and-Kill nicht mehr als Box-Platzhalter gemappt`() {
        // Sprite 3 = TV an (r4,c5) – verifiziert ueber Hinweistext „beside the TV: R4 C6“.
        // Sprite 13 = Regal an (r5,c2) – verifiziert ueber „beside a shelf: R6 C4“.
        val netflix = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/netflix-and-kill-easy.json").readText()
        )
        val tv = MurdokuObject.TV.ordinal + 1
        val shelf = MurdokuObject.SHELF.ordinal + 1
        val box = MurdokuObject.BOX.ordinal + 1
        assertEquals(tv, netflix.objects[4 * netflix.size + 5])
        assertEquals(shelf, netflix.objects[5 * netflix.size + 2])
        // Alle Sprite-IDs des Levels (1,2,3,4,6,13) haben ein Mapping -> kein BOX-Fallback.
        assertTrue(netflix.objects.none { it == box })
    }

    @Test
    fun `Bett-Anker wird auf genau eine Nachbarzelle gespreizt (kein Weiterspreizen)`() {
        // netflix-and-kill-easy.json: Sprite 6 (Bett) nur an Ankerzelle (0,0) –
        // rechte Nachbarzelle (0,1) ist frei, danach kommen weitere Objekte.
        val netflix = MurdokuLevelJson.parse(
            File("src/main/assets/levels/easy/netflix-and-kill-easy.json").readText()
        )
        val bed = MurdokuObject.BED.ordinal + 1
        val bedCells = netflix.objects.withIndex().filter { it.value == bed }.map { it.index }
        assertEquals(listOf(0, 1), bedCells)

        // puzzle-24h-delivery-easy.json: Anker bei (3,0) -> Zellen 3 und 4.
        val bedCells24 = level.objects.withIndex().filter { it.value == bed }.map { it.index }
        assertEquals(listOf(3, 4), bedCells24)
    }

    @Test
    fun `toState baut spielbaren Zustand aus dem Level - Titel, Clues und Brett uebernommen`() {
        val state = level.toState()
        assertEquals(level.title, state.levelTitle)
        assertEquals(level.size, state.size)
        assertEquals(level.size * level.size, state.values.size)
        assertEquals(level.regions, state.regions)
        assertEquals(level.objects, state.objects)
        assertEquals(level.clueTexts, state.customClueTexts)
        assertEquals(level.solutionHints, state.solutionHints)
        assertEquals(level.personNames, state.personNames)
        assertEquals(level.roomNames, state.roomNames)
        assertEquals(false, state.isLoading)
        // Brett startet leer (JSON enthaelt keine Vorgaben/Lösung)
        assertTrue(state.values.all { it == 0 })
        assertTrue(state.givens.all { it == 0 })
    }

    @Test
    fun `requireValid akzeptiert das gebündelte Level ohne Ausnahme (Issue 38)`() {
        // das reale Asset-Level (inkl. mehr Charaktere als Grid-Größe, leere names)
        // muss die neue Validierung unverändert bestehen
        level.requireValid()
        level.toState()
    }

    @Test
    fun `toState wirft bei inkonsistentem Level statt kaputten Zustand zu bauen (Issue 38)`() {
        val cells = level.size * level.size
        // falsche regions-Länge
        assertThrows(IllegalArgumentException::class.java) {
            level.copy(regions = List(cells - 1) { 0 }).requireValid()
        }
        // size außerhalb des erlaubten Bereichs
        assertThrows(IllegalArgumentException::class.java) {
            level.copy(size = 0).requireValid()
        }
        // ungültige Objekt-ID
        assertThrows(IllegalArgumentException::class.java) {
            level.copy(objects = List(cells) { MurdokuObject.entries.size + 1 }).requireValid()
        }
        // falsch lange Lösung wurde vorher still durch Null-Liste ersetzt
        assertThrows(IllegalArgumentException::class.java) {
            level.copy(bundledSolution = List(cells + 1) { 0 }).requireValid()
        }
        // Opfer-Person außerhalb 1..size
        assertThrows(IllegalArgumentException::class.java) {
            level.copy(bundledVictimPerson = level.size + 5).requireValid()
        }
        // und toState selbst scheitert, statt einen kaputten Zustand zu bauen
        assertThrows(IllegalArgumentException::class.java) {
            level.copy(regions = emptyList()).toState()
        }
    }

    @Test
    fun `Mehr Charaktere als Grid-Groesse werden auf die Grid-Personen reduziert (Issue 50)`() {
        // Die JSON führt 9 Charaktere (u. a. das Opfer mit Quote „The Victim. She
        // was alone“), das Grid nutzt Personen 1..6. Ohne Reduktion erzeugte der
        // Quote des 9. Charakters Clues für Person 9 – nie erfüllbar (holds()
        // liefert für nicht existierende Verdächtige false), damit war das Level
        // still nicht abschließbar.
        assertEquals(6, level.size)
        assertEquals("überzählige Charaktere verwerfen (die ersten size bleiben)", 6, level.personNames.size)
        assertEquals(6, level.clueTexts.size)
        assertEquals(listOf("Alexander", "Bella", "Carol", "Dalia", "Evangeline", "Viraj"), level.personNames)
        val state = level.toState()
        assertTrue("keine Clues für Geister-Verdächtige", state.clues.all { it.suspect in 1..level.size })
    }

    @Test
    fun `toState verwirft Clues mit Geister-suspect ausserhalb des Grids (Issue 50)`() {
        // Defense in Depth: auch ein Level mit mehr clueTexts als size darf nie
        // Geister-Verdächtige in die Spiellogik lassen.
        val padded = level.copy(clueTexts = level.clueTexts + "I was beside the box.")
        val state = padded.toState()
        assertTrue(state.clues.all { it.suspect in 1..level.size })
    }

    /** Minimales valides 2x2-JSON (neues Format): GRID-Block, room_code für alle Zellen. */
    private fun minimalGridJson(vararg extra: Pair<String, String>): String {
        val entries = extra.joinToString(",") { "\"${it.first}\": \"${it.second}\"" }
        val prefix = if (entries.isEmpty()) "" else ","
        return "{\"PROPERTIES\": {\"grid_w\": 2}," +
            "\"CHARACTERS\": {\"char_name_0\": \"A\", \"char_quote_en_0\": \"x\"," +
            "\"char_name_1\": \"B\", \"char_quote_en_1\": \"x\"}," +
            "\"GRID\": {\"title_en_\": \"T\", \"room_code_0_0\": \"0\", \"room_code_1_0\": \"0\"," +
            "\"room_code_0_1\": \"0\", \"room_code_1_1\": \"0\"$prefix$entries}}"
    }

    @Test
    fun `Grid-Schluessel ausserhalb des Grids werfen LevelFormatException statt AIOOBE (Issue 51)`() {
        // valide Basis
        assertEquals(2, MurdokuLevelJson.parse(minimalGridJson()).size)
        // Koordinate außerhalb des 2x2-Grids: vorher rohe ArrayIndexOutOfBounds –
        // oder schlimmer, still eine falsche, gültige Zelle (_0_7 auf 6x6 -> Index 7)
        assertThrows(MurdokuLevelJson.LevelFormatException::class.java) {
            MurdokuLevelJson.parse(minimalGridJson("room_code_5_5" to "0"))
        }
        assertThrows(MurdokuLevelJson.LevelFormatException::class.java) {
            MurdokuLevelJson.parse(minimalGridJson("room_code_0_7" to "0"))
        }
    }

    @Test
    fun `Kaputte Grid-Schluessel werfen LevelFormatException statt Roh-Exceptions (Issue 51)`() {
        // Koordinate keine Zahl: vorher NumberFormatException
        assertThrows(MurdokuLevelJson.LevelFormatException::class.java) {
            MurdokuLevelJson.parse(minimalGridJson("room_code_a_0" to "0"))
        }
        // nur eine Koordinate: vorher ArrayIndexOutOfBoundsException in parts[1]
        assertThrows(MurdokuLevelJson.LevelFormatException::class.java) {
            MurdokuLevelJson.parse(minimalGridJson("room_code_0" to "0"))
        }
    }
}
