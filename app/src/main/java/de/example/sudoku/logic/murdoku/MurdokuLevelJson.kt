package de.example.sudoku.logic.murdoku

import android.util.Log
import de.example.sudoku.model.MurdokuObject
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * JSON-Level-Formate: 1:1 das Schema der murdoku.com-Level-JSON mit indizierten
 * Flach-Keys. Zwei Varianten werden unterstützt:
 *   - neu: PROPERTIES / CHARACTERS / OBJECT / GRID (Grid-Keys in GRID, obj_color_* in OBJECT)
 *   - alt: PROPERTIES / CHARACTERS (alle Grid-Keys inkl. obj_color_* und title_en_ in CHARACTERS)
 *
 * Layout und Optik werden vollständig aus dem Grid-Teil gelesen:
 *   - room_code_{c}_{r}          → regions (transponiert: erst Spalte, dann Zeile)
 *   - room_objects_{c}_{r}       → Objekt pro Zelle (Sprite-ID, siehe SPRITE_IDS)
 *   - carpet_objects_{c}_{r}      → Teppich-Ebene (wird zu CARPET)
 *   - room_color_0_{i} / _1_{i}   → zwei Farben pro Raum (BGR); im Board ist color_0
 *     die Basis, color_1 die Textur-Tönung (deckende Maskenanteile).
 *   - room_color_sat_0/1_{i}       → Sättigungsfaktor 0–255, gekreuzt wie die Farben:
 *     sat_1 wirkt auf color_0 (Basis, im Level überall 255 = unverändert),
 *     sat_0 wirkt auf color_1 (Textur-Tönung). Faktor sat/255 auf S (HSV).
 *   - floor_type_{i}             → Boden-Textur pro Raum
 *   - room_name_{i}              → Raumnamen (als Freitext, Anzeige später)
 *   - title_en_                  → Level-Titel
 *   - player_hint_{n}_en         → Lösungsschritte
 *   - char_name_{i} / quote/subquote → Namen und Clue-Texte
 *
 * Damit sind Level einzelne JSON-Dateien: teilen, herunterladen, importieren.
 */
object MurdokuLevelJson {

    /**
     * Raumnamen-Schlüsselwörter für Außenbereiche (Referenz: Room.outside –
     * „pasture/yard/garden“; die Quelle hat kein Flag, daher Namensheuristik
     * wie die Referenz-Wasserheuristik in rooms.ts).
     */
    private val OUTDOOR_NAME_WORDS = listOf(
        "garden", "yard", "terrace", "patio", "balcony", "porch", "pool",
        "roof", "pasture", "courtyard", "driveway", "deck", "beach", "outdoor"
    )

    /** Lenient: murdoku.com-JSONs enthalten teils Trailing Commas. */
    private val jsonParser = Json {
        ignoreUnknownKeys = true
        allowTrailingComma = true
    }


    /**
     * murdoku-Sprite-ID → unser Objekttyp (ordinal + 1). Abgeglichen mit dem offiziellen
     * Asset-Katalog (asset-library/objects.json: 7 = Bett obj_bed_top, 10 = Baum obj_tree,
     * 21/22 = Auto obj_car/obj_car_reverse, 34 = Pfütze obj_puddle); 3 (TV) und 13 (Regal)
     * zusätzlich per Hinweistext in „Netflix and Kill“ verifiziert.
     */
    private val SPRITE_IDS: Map<Int, MurdokuObject> = mapOf(
        1 to MurdokuObject.PLANT,
        2 to MurdokuObject.CHAIR,
        3 to MurdokuObject.TV,
        4 to MurdokuObject.TABLE,
        6 to MurdokuObject.BED,
        7 to MurdokuObject.BED_TOP, // Bett andere Ausrichtung (obj_bed_top, "nach unten")
        10 to MurdokuObject.TREE,
        13 to MurdokuObject.SHELF,
        21 to MurdokuObject.CAR,  // Auto (obj_car)
        22 to MurdokuObject.CAR,  // Auto gedreht (obj_car_reverse)
        32 to MurdokuObject.BARREL, // Weinkeller/Minigolf: "beside a barrel"
        34 to MurdokuObject.OIL,  // Pfütze (obj_puddle, wie 138)
        37 to MurdokuObject.SHRUB,
        42 to MurdokuObject.BOX,
        86 to MurdokuObject.PIANO, // The Piano Lesson: "beside the piano"
        138 to MurdokuObject.OIL,
        150 to MurdokuObject.LAMPOST, // Midnight Rain: "beside a lamppost"
        // Übrige IDs aus den gebündelten Leveln, per Hinweistext/Thema zugeordnet
        // (Original-Katalog hat thematische Varianten, daher mehrere IDs pro Objekt möglich).
        8 to MurdokuObject.WINDOW,
        9 to MurdokuObject.RAFT,
        11 to MurdokuObject.PALMTREE,
        12 to MurdokuObject.PYROFIRE,  // Fireside Beach
        14 to MurdokuObject.TRASHCAN,  // Book Kiosk/CEO's Office: "beside a trashcan"
        15 to MurdokuObject.HORSE,     // "on the horse"
        16 to MurdokuObject.CACTUS,
        19 to MurdokuObject.EASEL,     // Art School
        20 to MurdokuObject.STATUE,    // Panic Room/Date Night: "beside a statue"
        23 to MurdokuObject.CAMERA,
        24 to MurdokuObject.REGISTER,
        25 to MurdokuObject.ROWBOAT,   // Swimming with the Fishes
        26 to MurdokuObject.SHARK,     // Super Island/Summer Isles
        27 to MurdokuObject.SHELL,
        28 to MurdokuObject.BONSAI,    // Flower Store: "beside the bonsai"
        30 to MurdokuObject.TEDDY_BEAR, // Holiday Shopping
        33 to MurdokuObject.ROPE,      // Hiking Trip
        35 to MurdokuObject.HOUSE,
        39 to MurdokuObject.RUBBLE,    // Movie Studio
        40 to MurdokuObject.OLD_REGISTER,
        41 to MurdokuObject.CAMERA,
        43 to MurdokuObject.FLOWERS,
        44 to MurdokuObject.PUMPKIN,
        46 to MurdokuObject.PUNCHING_BAG, // Solitary Confinement
        47 to MurdokuObject.PAINTING,
        48 to MurdokuObject.SACK,
        52 to MurdokuObject.LION,      // The Zoo
        53 to MurdokuObject.BEAR,      // Grizzly Night: "beside the bear"
        54 to MurdokuObject.ELEPHANT,  // The Zoo
        55 to MurdokuObject.CROCODILE, // The Zoo
        56 to MurdokuObject.BUS,       // Bus Stop: "inside the bus"
        57 to MurdokuObject.LILY_PAD,  // Main Street: Fountain
        58 to MurdokuObject.SIGN,      // Golf Course: "on the flag"
        60 to MurdokuObject.HAMMOCK,   // Fireside Beach
        71 to MurdokuObject.GOLF_CART, // "in a cart"/"golf cart"
        72 to MurdokuObject.TEE,       // Golf Course: "on a golf tee"
        75 to MurdokuObject.BOULDER,   // The Beach: "beside the boulder"
        76 to MurdokuObject.BOAT,      // Lake Fishing: "on the last boat"
        78 to MurdokuObject.HOLE,
        79 to MurdokuObject.FLOWERS,
        80 to MurdokuObject.PRESENT,
        81 to MurdokuObject.PAINTING,
        82 to MurdokuObject.CAMERA,    // The Movie Studio
        83 to MurdokuObject.REGISTER,  // Frontier Town
        89 to MurdokuObject.OLD_REGISTER,
        90 to MurdokuObject.CARRIAGE,  // River Crossing: "in a carriage"
        94 to MurdokuObject.CACTUS,
        135 to MurdokuObject.TEDDY_BEAR,
        137 to MurdokuObject.HORSE_REVERSE, // Horse Racing
        139 to MurdokuObject.EASEL,    // Fresh Paint
        142 to MurdokuObject.PIG,      // The Pigsty
        145 to MurdokuObject.DRUMSET,  // Garage Band: "beside the drum set"
        146 to MurdokuObject.STATUE,   // Secret Lab: "beside a statue"
        148 to MurdokuObject.SPEAKER,  // Garage Band
        149 to MurdokuObject.SIGN      // Waterstones Bookshop: "sign"
    )

    /** Teppich-ID in der carpet_objects-Ebene. */
    private const val TAG = "MurdokuLevelJson"
    private const val CARPET_ID = 5

    class LevelFormatException(message: String) : Exception(message)

    /**
     * Lädt alle Level-JSONs aus den Assets (Verzeichnis „levels“ inkl. Unterordnern –
     * pro Unterordner eine Schwierigkeitsstufe, z. B. „levels/easy/…json“).
     * Sortiert nach Schwierigkeit (siehe [BundledMurdokuLevel.DIFFICULTY_ORDER]), dann Titel.
     * Ungültige Dateien werden übersprungen.
     */
    fun loadFromAssets(context: android.content.Context): List<BundledMurdokuLevel> =
        runBlocking { loadFromAssetsAsync(context) }

    /**
     * Wie [loadFromAssets], aber suspend-fähig und die Dateien werden parallel geparst
     * (auf Dispatchers.Default/IO ausführen, damit der Main Thread nicht blockiert).
     */
    suspend fun loadFromAssetsAsync(context: android.content.Context): List<BundledMurdokuLevel> = coroutineScope {
        fun collect(path: String, difficulty: String): List<Pair<String, String>> {
            val entries = context.assets.list(path).orEmpty()
            return entries.flatMap { name ->
                val child = "$path/$name"
                // Erst auf .json prüfen: list() liefert für Dateien je nach Android-Version
                // ein leeres Array statt null – sonst landet jede Datei in der Rekursion.
                if (name.endsWith(".json")) listOf(child to difficulty)
                else if (context.assets.list(child) != null) collect(child, name) // Unterordner = Schwierigkeit
                else emptyList()
            }
        }
        val order = BundledMurdokuLevel.DIFFICULTY_ORDER
        collect("levels", BundledMurdokuLevel.UNCATEGORIZED)
            .map { (path, difficulty) ->
                async {
                    runCatching {
                        parse(context.assets.open(path).bufferedReader().use { it.readText() })
                            .copy(difficulty = difficulty)
                            .also { it.requireValid() } // Issue #38: unspielbare Level überspringen
                    }.onFailure { Log.w(TAG, "Level-Datei übersprungen: $path", it) }.getOrNull()
                }
            }
            .awaitAll()
            .filterNotNull()
            .sortedWith(compareBy({ order.indexOf(it.difficulty).let { i -> if (i < 0) order.size else i } }, { it.title }))
    }

    /**
     * Parst eine Level-JSON (murdoku.com-Schema) in ein [BundledMurdokuLevel].
     * Wirft [LevelFormatException] bei ungültigen Daten.
     */
    fun parse(json: String): BundledMurdokuLevel {
        val root = jsonParser.parseToJsonElement(json).jsonObject
        val props = root.section("PROPERTIES")
        val chars = root.section("CHARACTERS")
        // Zwei JSON-Varianten: neu mit GRID-Block, alt mit allen Grid-Keys im CHARACTERS-Block.
        // Achtung: Die Key-Reihenfolge ist je Format verschieden – neu _{spalte}_{zeile},
        // alt _{zeile}_{spalte} (verifiziert an Car Repair: Stuhl laut Hinweis in R1 C2).
        val oldFormat = root.sectionOrNull("GRID") == null
        val grid = root.sectionOrNull("GRID") ?: chars

        val width = (grid.intOrNull("grid_w") ?: props.int("grid_w")).also { require(it > 0) { "grid_w ungültig" } }
        val height = (grid.intOrNull("grid_h") ?: props.intOrNull("grid_h") ?: width).also { require(it > 0) { "grid_h ungültig" } }
        // Rechteckige Bretter (E2, Referenz Board.ts width x height): Personen =
        // min(width, height) – jede Person braucht eigene Zeile UND Spalte, alle
        // 4 rechteckigen murdoku.com-Level führen genau so viele Charaktere.
        val size = minOf(width, height)
        val cells = width * height

        // --- Layout (neu: Keys _{spalte}_{zeile}; altes Format wird transponiert) ---
        val regions = IntArray(cells)
        val objIds = IntArray(cells)
        val carpetIds = IntArray(cells)
        val carpetFrames = IntArray(cells) { -1 }
        val objectFrames = IntArray(cells) { -1 }
        // Ein Durchlauf über alle Grid-Keys statt 5 Lookups pro Zelle (schneller Parse).
        var roomCodeCount = 0
        for ((key, el) in grid.entries) {
            // Längere Präfixe zuerst: room_objects_frame_ fällt sonst unter room_objects_.
            when {
                key.startsWith("room_code_") -> {
                    regions[cellIndex(key, key.substring(10), oldFormat, width, height)] =
                        el.jsonPrimitive.content.toDoubleOrNull()?.toInt() ?: 0
                    roomCodeCount++
                }
                key.startsWith("room_objects_frame_") ->
                    objectFrames[cellIndex(key, key.substring(19), oldFormat, width, height)] =
                        el.jsonPrimitive.content.toDoubleOrNull()?.toInt() ?: -1
                key.startsWith("room_objects_") ->
                    objIds[cellIndex(key, key.substring(13), oldFormat, width, height)] =
                        el.jsonPrimitive.content.toDoubleOrNull()?.toInt() ?: 0
                key.startsWith("carpet_objects_frame_") ->
                    carpetFrames[cellIndex(key, key.substring(21), oldFormat, width, height)] =
                        el.jsonPrimitive.content.toDoubleOrNull()?.toInt() ?: -1
                key.startsWith("carpet_objects_") ->
                    carpetIds[cellIndex(key, key.substring(15), oldFormat, width, height)] =
                        el.jsonPrimitive.content.toDoubleOrNull()?.toInt() ?: 0
            }
        }
        require(roomCodeCount == cells) { "room_code fehlt für nicht alle $cells Zellen" }
        // Zwei Ebenen wie die Referenz Tile {ground, top}: room_objects ist die
        // Top-Ebene, carpet_objects die Boden-Ebene – ein Objekt ÜBER einem
        // Teppich verwirft den Teppich nicht mehr (E3).
        val objects = IntArray(cells) { i -> if (objIds[i] != 0) spriteToType(objIds[i]) else 0 }
        val ground = IntArray(cells) { i -> if (carpetIds[i] != 0) MurdokuObject.CARPET.ordinal + 1 else 0 }

        // 2-Zellen-Objekte mit Anker-Sprite (Bett = Sprite 6, Auto = Sprite 22): immer genau
        // 2 Zellen – Ankerzelle + eine Nachbarzelle. BED_TOP (Sprite 7, obj_bed_top) immer
        // vertikal nach UNTEN, sonst horizontal nach rechts, hilfsweise die andere Richtung.
        // Die belegte zweite Zelle darf nicht selbst zum Anker werden, sonst spreizt
        // das Objekt über alle freien Zellen der Zeile.
        val twoCellTypes = setOf(MurdokuObject.BED.ordinal + 1, MurdokuObject.BED_TOP.ordinal + 1, MurdokuObject.CAR.ordinal + 1)
        val covered = BooleanArray(cells)
        for (i in objects.indices) {
            if (objects[i] !in twoCellTypes || covered[i]) continue
            val r = i / width
            val c = i % width
            val second = when {
                objects[i] == MurdokuObject.BED_TOP.ordinal + 1 && r < height - 1 && objects[i + width] == 0 -> i + width
                c < width - 1 && objects[i + 1] == 0 -> i + 1
                r < height - 1 && objects[i + width] == 0 -> i + width
                else -> -1
            }
            if (second >= 0) {
                objects[second] = objects[i]
                covered[i] = true
                covered[second] = true
            }
        }

        // --- Optik pro Raum ---
        val regionIds = regions.distinct()
        val maxRegion = maxRegionIndex(regions)
        // Neue Variante: floor_type_{i} im GRID-Block; alte Variante: room_texture_{i} in CHARACTERS.
        val floorTypes = regionIds.associateWith { grid.intOrNull("floor_type_$it") ?: grid.intOrNull("room_texture_$it") ?: 0 }
        // sat ist gekreuzt zugewiesen: sat_1 -> color_0 (Basis), sat_0 -> color_1 (Textur)
        val fillColors = regionIds.associateWith { id ->
            grid.longOrNull("room_color_0_$id")?.let { raw ->
                applySaturationFactor(bgrToRgb(raw), grid.floatOrNull("room_color_sat_1_$id") ?: 255f)
            }
        }
        val edgeColors = regionIds.associateWith { id ->
            grid.longOrNull("room_color_1_$id")?.let { raw ->
                applySaturationFactor(bgrToRgb(raw), grid.floatOrNull("room_color_sat_0_$id") ?: 255f)
            }
        }
        // Textur-Musterfarbe pro Raum (hex #RRGGBB): room_color_0_{i}/room_color_1_{i} sind dagegen
        // oft identisch – ohne room_texture_color wäre die Bodentextur unsichtbar (Car Repair).
        val textureColors = regionIds.associateWith { id -> grid.hexColorOrNull("room_texture_color_$id") }

        // Objekt-Farben, zwei Varianten:
        //   neu: obj_color_0_{spriteId} / obj_color_1_{spriteId} als BGR-Zahl im OBJECT-Block
        //   alt: obj_color_base_{spriteId} / obj_color_overlay_{spriteId} als #RRGGBB im Grid-Block
        // Umgerechnet auf unseren Objekttyp (ordinal + 1) als (Ebene0, Ebene1).
        val objectColors = mutableMapOf<Int, Pair<Long, Long>>()
        val objSection = root.sectionOrNull("OBJECT") ?: grid
        if (objSection != null) {
            // Sprite-IDs per Präfix statt Regex pro Key (schneller Parse).
            val spriteIds = objSection.keys.mapNotNullTo(HashSet()) { key ->
                when {
                    key.startsWith("obj_color_0_") -> key.substringAfterLast('_').toIntOrNull()
                    key.startsWith("obj_color_base_") -> key.substringAfterLast('_').toIntOrNull()
                    else -> null
                }
            }
            for (sid in spriteIds) {
                val type = when (sid) {
                    CARPET_ID -> MurdokuObject.CARPET.ordinal + 1
                    else -> spriteToType(sid)
                }
                val c0 = objSection.longOrNull("obj_color_0_$sid")?.let(::bgrToRgb)
                    ?: objSection.hexColorOrNull("obj_color_base_$sid")
                    ?: objSection.hexColorOrNull("obj_color_overlay_$sid") ?: continue
                val c1 = objSection.longOrNull("obj_color_1_$sid")?.let(::bgrToRgb)
                    ?: objSection.hexColorOrNull("obj_color_overlay_$sid") ?: c0
                // Ebene 0 (first) = Basis-Sprite (obj_color_0/base), Ebene 1 (second) = _02-Overlay
                // (obj_color_1/overlay), das im Board NACH dem Basis-Sprite darüber gemalt wird.
                objectColors[type] = c0 to c1
            }
        }
        val roomNames = (0..maxRegion).map { i ->
            grid.stringOrNull("room_name_$i")?.takeIf { it.isNotBlank() } ?: ""
        }

        // Brett-Features (Referenz: Board windows/doors, Room.outside). Im
        // murdoku.com-Format ist ein Fenster ein blockierendes Objekt IN der Wand –
        // eine Person steht „neben dem Fenster“, wenn ihre Zelle orthogonal an die
        // Fenster-Zelle grenzt und im selben Gebiet liegt (Referenz: Fenster gehören
        // der deklarierenden Zelle; hier ist das die Wand-Zelle selbst). Türen gibt es
        // im Quellformat nicht (leer). Außenbereiche: ohne Flag in der Quelle, daher
        // über den Raumnamen (wie die Referenz-Wasserheuristik in rooms.ts).
        val windowCells = BooleanArray(cells)
        for (i in objects.indices) {
            if (objects[i] == MurdokuObject.WINDOW.ordinal + 1) {
                val r = i / width
                val c = i % width
                for ((dr, dc) in listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) {
                    val nr = r + dr
                    val nc = c + dc
                    if (nr in 0 until height && nc in 0 until width) {
                        val nb = nr * width + nc
                        if (regions[nb] == regions[i]) windowCells[nb] = true
                    }
                }
            }
        }
        val outsideRegions = (0..maxRegion).map { i ->
            val n = roomNames.getOrElse(i) { "" }.lowercase()
            OUTDOOR_NAME_WORDS.any { n.contains(it) }
        }

        // Label-Positionen der Raumnamen: Original-Koordinaten (room_name_xpos/ypos) relativ zum
        // Grid (grid_rx/grid_ry, grid_w*cellsize x grid_h*cellsize) auf 0..1 normiert.
        val cellsize = props.floatOrNull("cellsize") ?: 0f
        val gridRx = props.floatOrNull("grid_rx") ?: 0f
        val gridRy = props.floatOrNull("grid_ry") ?: 0f
        val boardW = (grid.intOrNull("grid_w") ?: width) * cellsize
        val boardH = (grid.intOrNull("grid_h") ?: height) * cellsize
        val roomLabelPositions = mutableMapOf<Int, Pair<Float, Float>>()
        if (boardW > 0f && boardH > 0f) {
            for (i in 0..maxRegion) {
                val xp = grid.floatOrNull("room_name_xpos_$i") ?: continue
                val yp = grid.floatOrNull("room_name_ypos_$i") ?: continue
                roomLabelPositions[i] =
                    ((xp - gridRx) / boardW).coerceIn(0f, 1f) to ((yp - gridRy) / boardH).coerceIn(0f, 1f)
            }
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
        // Mehr Charaktere als die Grid-Größe: überzählige verwerfen (Issue #50).
        // Die Grid-Personen sind die ersten size Einträge; die Quotes der übrigen
        // gehören nicht zum Rätsel (z. B. das Opfer). Als Clues würden sie nie
        // erfüllbare Verdächtige (suspect > size) erzeugen und das Level still
        // unabschließbar machen – holds() liefert für nicht existierende
        // Verdächtige immer false.
        if (charNames.size > size) {
            charNames.subList(size, charNames.size).clear()
            clueTexts.subList(size, clueTexts.size).clear()
        }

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

        // --- Autor (Referenz LevelJson.author): optionaler Kredit „Ein Fall von …“ ---
        val author = props.stringOrNull("author")?.takeIf { it.isNotBlank() }
            ?: root.stringOrNull("author")?.takeIf { it.isNotBlank() }
            ?: ""

        return BundledMurdokuLevel(
            title = title,
            author = author,
            size = size,
            width = width,
            height = height,
            regions = regions.toList(),
            regionNames = List(maxRegionIndex(regions) + 1) { 0 },
            objects = objects.toList(),
            ground = ground.toList(),
            carpetFrames = carpetFrames.toList(),
            objectFrames = objectFrames.toList(),
            names = emptyList(), // JSON-Level führen Eigennamen in personNames
            personNames = charNames,
            roomNames = roomNames,
            roomLabelPositions = roomLabelPositions.toMap(),
            clueTexts = clueTexts,
            solutionHints = solutionHints,
            regionFloorTypes = List(maxRegion + 1) { floorTypes[it] ?: 0 },
            regionFillColors = List(maxRegion + 1) { fillColors[it] ?: -1L },
            regionEdgeColors = List(maxRegion + 1) { edgeColors[it] ?: -1L },
            regionTextureColors = List(maxRegion + 1) { textureColors[it] ?: -1L },
            objectColors = objectColors.toMap(),
            windows = windowCells.toList(),
            outsideRegions = outsideRegions
        )
    }

    /** Namen aus der JSON (Index = Charakter-Reihenfolge, Person 1..n). */

    private fun maxRegionIndex(regions: IntArray): Int = regions.maxOrNull() ?: 0

    /**
     * Zellenindex aus dem Key-Suffix "{a}_{b}": neues Format (Spalte, Zeile),
     * altes (Zeile, Spalte). Wirft [LevelFormatException] bei ungültigen
     * Koordinaten oder außerhalb des Grids (Issue #51) – statt roher
     * NumberFormat-/ArrayIndexOutOfBounds-Exceptions, und statt still eine
     * falsche, aber gültige Zelle zu treffen (z. B. "_0_7" auf 6x6 -> Index 7).
     */
    private fun cellIndex(key: String, suffix: String, oldFormat: Boolean, width: Int, height: Int): Int {
        val parts = suffix.split('_')
        if (parts.size != 2) throw LevelFormatException("Grid-Schlüssel \"$key\" ungültig (erwartet {a}_{b})")
        val first = parts[0].toIntOrNull()
            ?: throw LevelFormatException("Grid-Schlüssel \"$key\": Koordinate ist keine Zahl")
        val second = parts[1].toIntOrNull()
            ?: throw LevelFormatException("Grid-Schlüssel \"$key\": Koordinate ist keine Zahl")
        val c = if (oldFormat) second else first
        val r = if (oldFormat) first else second
        if (r !in 0 until height || c !in 0 until width) {
            throw LevelFormatException("Grid-Schlüssel \"$key\" liegt außerhalb des ${width}x$height-Grids (Zeile $r, Spalte $c)")
        }
        return r * width + c
    }

    /** murdoku.com speichert Farben als 0xBBGGRR (BGR) – hier nach 0xRRGGBB drehen. */
    private fun bgrToRgb(v: Long): Long =
        ((v and 0xFF) shl 16) or (v and 0xFF00) or ((v shr 16) and 0xFF)

    /**
     * room_color_sat (0–255) als Sättigungsfaktor: RGB → HSV, S mit sat/255
     * skalieren, zurück nach RGB. 255 = Farbe unverändert.
     * Reines Kotlin (kein android.graphics.Color), damit Unit-Tests laufen.
     */
    private fun applySaturationFactor(rgb: Long, sat255: Float): Long {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        var h = when {
            d == 0f -> 0f
            max == r -> 60f * (((g - b) / d) % 6f)
            max == g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        if (h < 0f) h += 360f
        val s = if (max == 0f) 0f else d / max
        val v = max
        val sNew = (s * sat255 / 255f).coerceIn(0f, 1f)
        val c = v * sNew
        val x = c * (1f - abs(h / 60f % 2f - 1f))
        val m = v - c
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun ch(f: Float) = (f.coerceIn(0f, 1f) * 255f).roundToLong()
        return (ch(r1 + m) shl 16) or (ch(g1 + m) shl 8) or ch(b1 + m)
    }

    /**
     * murdoku-Sprite-ID → Objekttyp. Unbekannte IDs (ältere Level nutzen einen anderen
     * Katalog) fallen auf BOX zurück, damit das Level ladbar bleibt.
     */
    private fun spriteToType(id: Int): Int =
        SPRITE_IDS[id]?.let { it.ordinal + 1 } ?: MurdokuObject.BOX.ordinal + 1

    /** Alte JSON-Variante: Farbe als „#RRGGBB“-String. */
    private fun JsonObject.hexColorOrNull(key: String): Long? =
        stringOrNull(key)?.takeIf { it.startsWith("#") }?.removePrefix("#")?.toLongOrNull(16)?.and(0xFFFFFF)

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

    private fun JsonObject.floatOrNull(key: String): Float? =
        get(key)?.let { runCatching { it.jsonPrimitive.content.toFloat() }.getOrNull() }

    private fun JsonObject.string(key: String): String =
        stringOrNull(key) ?: throw LevelFormatException("Feld \"$key\" fehlt")

    private fun JsonObject.stringOrNull(key: String): String? =
        get(key)?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }

    /** grid_w steht mal in GRID, mal in PROPERTIES. */
}
