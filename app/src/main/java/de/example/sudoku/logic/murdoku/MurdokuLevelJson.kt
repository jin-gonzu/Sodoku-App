package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * JSON-Level-Format: 1:1 das Schema der murdoku.com-Level-JSON
 * (PROPERTIES / CHARACTERS / OBJECT / GRID mit indizierten Flach-Keys),
 * ergänzt um den Abschnitt "SODOKU" mit der Spiellogik, die murdoku.com
 * nicht maschinenlesbar exportiert:
 *   - victimPerson / victimCell
 *   - structured clues (unser MurdokuClue-Modell)
 *   - solution (zeilen-major) und givens
 *   - walkable (Zellen mit begehbarem Objekt)
 *   - difficulty
 *
 * Layout und Optik werden vollständig aus dem murdoku-Teil gelesen:
 *   - room_code_{c}_{r}          → regions (transponiert: erst Spalte, dann Zeile)
 *   - room_objects_{c}_{r}       → Objekt pro Zelle (Sprite-ID, siehe SPRITE_IDS)
 *   - carpet_objects_{c}_{r}      → Teppich-Ebene (wird zu CARPET)
 *   - room_color_0_{i} / _1_{i}   → Flächen-/Randfarbe pro Raum
 *   - floor_type_{i}             → Boden-Textur pro Raum
 *   - room_name_{i}              → Raumnamen (als Freitext, Anzeige später)
 *   - title_en_                  → Level-Titel
 *   - player_hint_{n}_en         → Lösungsschritte
 *   - char_name_{i} / quote/subquote → Namen und Clue-Texte
 *
 * Damit sind Level einzelne JSON-Dateien: teilen, herunterladen, importieren.
 */
object MurdokuLevelJson {

    /** Lenient: murdoku.com-JSONs enthalten teils Trailing Commas. */
    private val jsonParser = Json {
        ignoreUnknownKeys = true
        allowTrailingComma = true
    }


    /** murdoku-Sprite-ID → unser Objekttyp (ordinal + 1). Aus dem 1:1-Abgleich mit „24-Hour Delivery“. */
    private val SPRITE_IDS: Map<Int, MurdokuObject> = mapOf(
        1 to MurdokuObject.PLANT,
        2 to MurdokuObject.CHAIR,
        4 to MurdokuObject.TABLE,
        6 to MurdokuObject.BED,
        37 to MurdokuObject.SHRUB,
        42 to MurdokuObject.BOX
    )

    /** Teppich-ID in der carpet_objects-Ebene. */
    private const val CARPET_ID = 5

    class LevelFormatException(message: String) : Exception(message)

    /**
     * Lädt alle Level-JSONs aus den Assets (Verzeichnis „levels“, Dateien mit
     * Endung „.json“), nach Dateiname sortiert. Ungültige Dateien werden übersprungen.
     */
    fun loadFromAssets(context: android.content.Context): List<BundledMurdokuLevel> {
        val names = context.assets.list("levels")
            ?.filter { it.endsWith(".json") }
            ?.sorted()
            .orEmpty()
        return names.mapNotNull { name ->
            runCatching {
                parse(context.assets.open("levels/$name").bufferedReader().use { it.readText() })
            }.getOrNull()
        }
    }

    /**
     * Parst eine Level-JSON (murdoku-Schema + "SODOKU"-Abschnitt) in ein
     * [BundledMurdokuLevel]. Wirft [LevelFormatException] bei ungültigen Daten.
     */
    fun parse(json: String): BundledMurdokuLevel {
        val root = jsonParser.parseToJsonElement(json).jsonObject
        val props = root.section("PROPERTIES")
        val grid = root.section("GRID")
        val chars = root.section("CHARACTERS")
        val sodoku = root.sectionOrNull("SODOKU")
            ?: throw LevelFormatException("Abschnitt \"SODOKU\" fehlt – Logik (Clues, Lösung, Opfer) ist erforderlich")

        val size = grid.intOrNull("grid_w") ?: props.int("grid_w").also { require(it > 0) { "grid_w ungültig" } }
        val cells = size * size

        // --- Layout (transponiert: Keys sind _{spalte}_{zeile}) ---
        val regions = IntArray(cells)
        val objects = IntArray(cells)
        val carpetFrames = IntArray(cells) { -1 }
        for (c in 0 until size) {
            for (r in 0 until size) {
                val i = r * size + c
                regions[i] = grid.int("room_code_${c}_$r")
                val objId = grid.int("room_objects_${c}_$r")
                val carpetId = grid.int("carpet_objects_${c}_$r")
                carpetFrames[i] = grid.intOrNull("carpet_objects_frame_${c}_$r") ?: -1
                objects[i] = when {
                    objId != 0 -> spriteToType(objId)
                    carpetId != 0 -> MurdokuObject.CARPET.ordinal + 1
                    else -> 0
                }
            }
        }

        // --- Optik pro Raum ---
        val regionIds = regions.distinct()
        val maxRegion = maxRegionIndex(regions)
        val floorTypes = regionIds.associateWith { grid.intOrNull("floor_type_$it") ?: 0 }
        val fillColors = regionIds.associateWith { grid.longOrNull("room_color_0_$it")?.let(::bgrToRgb) }
        val edgeColors = regionIds.associateWith { grid.longOrNull("room_color_1_$it")?.let(::bgrToRgb) }

        // Objekt-Farben: obj_color_0_{spriteId} / obj_color_1_{spriteId} (BGR),
        // umgerechnet auf unseren Objekttyp (ordinal + 1) als (Ebene0, Ebene1).
        val objectColors = mutableMapOf<Int, Pair<Long, Long>>()
        val objSection = root.sectionOrNull("OBJECT")
        if (objSection != null) {
            val keyPattern = Regex("obj_color_0_(\\d+)")
            for (key in objSection.keys) {
                val sid = keyPattern.matchEntire(key)?.groupValues?.get(1)?.toInt() ?: continue
                val type = when (sid) {
                    CARPET_ID -> MurdokuObject.CARPET.ordinal + 1
                    else -> SPRITE_IDS[sid]?.ordinal?.plus(1)
                } ?: continue
                val c0 = objSection.longOrNull(key)?.let(::bgrToRgb) ?: continue
                val c1 = objSection.longOrNull("obj_color_1_$sid")?.let(::bgrToRgb) ?: c0
                // Sessel: Ebenen vertauscht (weiß im PNG ist transparent, dunkles Grau trägt die Form)
                objectColors[type] = if (type == MurdokuObject.CHAIR.ordinal + 1) c1 to c0 else c0 to c1
            }
        }
        val roomNames = (0..maxRegion).map { i ->
            grid.stringOrNull("room_name_$i")?.takeIf { it.isNotBlank() } ?: ""
        }

        // --- Charaktere: Namen + Zitate (quote + subquote zusammen) ---
        val charNames = mutableListOf<String>()
        val clueTexts = mutableListOf<String>()
        var i = 0
        while (chars.contains("char_name_$i")) {
            val name = chars.string("char_name_$i")
            val quote = chars.stringOrNull("char_quote_en_$i").orEmpty()
            val subquote = chars.stringOrNull("char_subquote_en_$i").orEmpty()
            val text = listOf(quote, subquote).filter { it.isNotBlank() }.joinToString(" ")
            charNames.add(name)
            clueTexts.add(text)
            i++
        }
        if (charNames.size < size) throw LevelFormatException("Weniger Charaktere (${charNames.size}) als Grid-Größe ($size)")

        // --- player hints → Lösungsschritte ---
        val solutionHints = mutableListOf<String>()
        var h = 1
        while (props.contains("player_hint_${h}_en")) {
            props.stringOrNull("player_hint_${h}_en")?.let { solutionHints.add(it) }
            h++
        }

        // --- Titel ---
        val title = grid.stringOrNull("title_en_")?.takeIf { it.isNotBlank() }
            ?: throw LevelFormatException("title_en_ fehlt")

        // --- SODOKU-Logik-Abschnitt ---
        val victimPerson = sodoku.int("victimPerson")
        val victimCell = sodoku.int("victimCell")
        val difficulty = sodoku.stringOrNull("difficulty")?.let { runCatching { Difficulty.valueOf(it) }.getOrNull() }
            ?: Difficulty.EASY
        val clues = (sodoku["clues"] as? JsonArray)?.map { el ->
            val o = el.jsonObject
            MurdokuClue(
                suspect = o.int("suspect"),
                type = o.string("type").let { t ->
                    runCatching { MurdokuClueType.valueOf(t) }.getOrElse {
                        throw LevelFormatException("Unbekannter Clue-Typ: $t")
                    }
                },
                other = o.int("other"),
                value = o.intOrNull("value") ?: 0,
                value2 = o.intOrNull("value2") ?: -1
            )
        } ?: throw LevelFormatException("clues fehlen im SODOKU-Abschnitt")
        val solution = sodoku.intArray("solution", cells)
        val givens = sodoku.intArray("givens", cells)
        val walkable = (sodoku["walkable"] as? JsonArray)?.map { it.jsonPrimitive.content.toInt() } ?: emptyList()

        return BundledMurdokuLevel(
            id = sodoku.stringOrNull("id") ?: "json-level",
            title = title,
            difficulty = difficulty,
            size = size,
            regions = regions.toList(),
            regionNames = List(maxRegionIndex(regions) + 1) { 0 },
            victimCell = victimCell,
            victimPerson = victimPerson,
            givens = givens.toList(),
            clues = clues,
            objects = objects.toList(),
            walkable = walkable,
            carpetFrames = carpetFrames.toList(),
            names = emptyList(), // JSON-Level führen Eigennamen in personNames
            personNames = charNames,
            roomNames = roomNames,
            solution = solution.toList(),
            clueTexts = clueTexts,
            solutionHints = solutionHints,
            regionFloorTypes = List(maxRegion + 1) { floorTypes[it] ?: 0 },
            regionFillColors = List(maxRegion + 1) { fillColors[it] ?: -1L },
            regionEdgeColors = List(maxRegion + 1) { edgeColors[it] ?: -1L },
            objectColors = objectColors.toMap()
        )
    }

    /** Namen aus der JSON (Index = Charakter-Reihenfolge, Person 1..n). */

    private fun maxRegionIndex(regions: IntArray): Int = regions.maxOrNull() ?: 0

    /** murdoku.com speichert Farben als 0xBBGGRR (BGR) – hier nach 0xRRGGBB drehen. */
    private fun bgrToRgb(v: Long): Long =
        ((v and 0xFF) shl 16) or (v and 0xFF00) or ((v shr 16) and 0xFF)

    private fun spriteToType(id: Int): Int =
        SPRITE_IDS[id]?.let { it.ordinal + 1 }
            ?: throw LevelFormatException("Unbekannte murdoku-Sprite-ID: $id (Katalog in SPRITE_IDS ergänzen)")

    /* --- JsonObject-Helfer für die Flach-Keys --- */

    private fun JsonElement.section(name: String): JsonObject =
        (this as? JsonObject)?.get(name)?.let { it as? JsonObject }
            ?: throw LevelFormatException("Abschnitt \"$name\" fehlt")

    private fun JsonElement.sectionOrNull(name: String): JsonObject? =
        (this as? JsonObject)?.get(name) as? JsonObject

    private fun JsonObject.contains(key: String): Boolean = key in this

    private fun JsonObject.int(key: String): Int =
        intOrNull(key) ?: throw LevelFormatException("Feld \"$key\" fehlt oder ist keine Zahl")

    private fun JsonObject.intOrNull(key: String): Int? =
        get(key)?.let { runCatching { it.jsonPrimitive.content.toDouble().toInt() }.getOrNull() }

    private fun JsonObject.longOrNull(key: String): Long? =
        get(key)?.let { runCatching { it.jsonPrimitive.content.toDouble().toLong() }.getOrNull() }

    private fun JsonObject.string(key: String): String =
        stringOrNull(key) ?: throw LevelFormatException("Feld \"$key\" fehlt")

    private fun JsonObject.stringOrNull(key: String): String? =
        get(key)?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }

    private fun JsonObject.intArray(key: String, expected: Int): IntArray {
        val arr = (get(key) as? JsonArray)?.map { it.jsonPrimitive.content.toInt() }
            ?: throw LevelFormatException("Feld \"$key\" fehlt oder ist kein Array")
        require(arr.size == expected) { "Feld \"$key\": ${arr.size} Werte, erwartet $expected" }
        return arr.toIntArray()
    }

    /** grid_w steht mal in GRID, mal in PROPERTIES. */
}
