package de.example.sudoku.logic.murdoku.editor

import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.logic.murdoku.generator.GeneratedMurdokuLevel
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.model.VOID_REGION
import kotlinx.serialization.Serializable

/**
 * Level-Editor – Modell (Referenz: src/game/editorModel.ts).
 *
 * Der Editor arbeitet mit VIER Ebenen: Räume (Regionen), Boden (Ground, z. B.
 * Teppich), Objekte (Top) und Globale Hinweise (Brett-Clues). Wände sind in
 * unserem Modell Gebietsgrenzen (Brett-Rand inklusive) – Fenster und Türen werden
 * KANTENWEISE bearbeitet: eine Kante (Zelle + Seite) ist kanonisch auf die
 * obere/linke Zelle mit Seite S/E verankert, damit ein Klick von beiden Seiten
 * dieselbe Kante trifft. Beim Bau des Levels werden die Kanten in die
 * zellweisen Flags der Engine ([MurdokuBoardFeatures]) umgerechnet – beide
 * Kanten-Enden werden registriert (zweiscardig wie in der Referenz).
 *
 * Personen laufen 1..size; die Person [EditorState.victimPerson] (immer `size`)
 * ist das Opfer, die übrigen size-1 sind Verdächtige.
 */

/** Brett-Seite einer Kante (Referenz: Side). */
@Serializable
enum class EdgeSide { N, S, W, E }

/** Kanonische Kante: Zelle (r,c) + Seite. N/W am linken/oberen Rand bleiben eigene Kanten. */
@Serializable
data class WallEdge(val r: Int, val c: Int, val side: EdgeSide)

/** Editor-Arbeitsmodus (Referenz: Mode – Fenster/Tür leben in der Objekte-Ebene). */
enum class EditorMode { ROOMS, GROUND, TOP, WINDOW, DOOR, GLOBAL }

/** Die vier bearbeitbaren Ebenen als Tabs (Fenster/Tür sind Untermodi von TOP). */
val EDITOR_LAYERS = listOf(EditorMode.ROOMS, EditorMode.GROUND, EditorMode.TOP, EditorMode.GLOBAL)

/** Anzahl der Raum-Slots im Editor (Referenz: ROOM_IDS, 15 Stück). */
const val ROOM_SLOTS = 15

/** Min./Max. Brettgröße im Editor (Referenz: MIN = 4, MAX = 11). */
const val EDITOR_MIN_SIZE = 4
const val EDITOR_MAX_SIZE = 11

/** Raum-Tönungen pro Slot (Referenz: ROOM_COLORS). */
val ROOM_COLORS: List<Long> = listOf(
    0xFFE8D8B0, 0xFFB9D0E6, 0xFFCFE0CF, 0xFFD8C0C0, 0xFFE6CDA0,
    0xFFE6C0D2, 0xFFC6C0E0, 0xFFC0E0C8, 0xFFE0C4A0, 0xFFA8C8E0,
    0xFFD8E0A8, 0xFFE0B0A8, 0xFFC8B0D8, 0xFFA8E0D0, 0xFFDED0E6
)

/** Standard-Raumnamen (Default-Theme „Wohnung“, Referenz: themeRooms). */
fun defaultRoomNames(): List<String> = de.example.sudoku.logic.murdoku.generator.MurdokuThemes.DEFAULT.rooms

/** Ein Verdächtiger im Editor: Identität + Merkmale + Clue-Gruppe (Referenz: EditorSuspect). */
@Serializable
data class EditorSuspect(
    val person: Int,               // 1..size-1
    val name: String = "",
    val male: Boolean = true,
    val beard: Boolean = false,
    val glasses: Boolean = false,
    val bald: Boolean = false,
    /** Haarfarbe (MurdokuTraits.HAIR_*), 0 = keine Angabe (Default braun). */
    val hair: Int = 0,
    val clue: ClueGroup = ClueGroup()
) {
    /** Gepacktes Merkmals-Int für die Engine. */
    fun packed(): Int = MurdokuTraits.pack(
        male, beard, glasses, bald,
        if (bald) 0 else (if (hair in 1..MurdokuTraits.HAIR_COUNT) hair else MurdokuTraits.HAIR_BROWN)
    )
}

/** Das Opfer im Editor (Referenz: EditorVictim). */
@Serializable
data class EditorVictim(
    val name: String = "Opfer",
    val male: Boolean = true
) {
    fun packed(): Int = MurdokuTraits.pack(male, false, false, false, MurdokuTraits.HAIR_BROWN)
}

/**
 * Vollständiger Editor-Zustand (Referenz: EditorState). Serialisierbar für den
 * Draft-Speicher und den Export/Import eigener Level.
 *
 * - [regions]: Raum-Slot (0..14) pro Zelle, zeilen-major; -1 = Void-Zelle
 *   (kein Raum, Referenz VOID_ROOM, E2) – nie betretbar, nackter Hintergrund.
 * - [ground] / [top]: Objekttyp (MurdokuObject.ordinal + 1) pro Zelle, 0 = leer;
 *   Top überdeckt Boden.
 * - [windows] / [doors]: Kanten-Features (kanonisch, siehe [WallEdge]).
 * - [boardClues]: globale Brett-Clues (suspect = 0).
 * - [suspects]: size-1 Verdächtige (Personen 1..size-1); [victim] = Person size.
 * - [roomNames]: Anzeigename pro Raum-Slot.
 * - [outdoorSlots]: Raum-Slots, die Außenbereiche sind (Referenz: Room.outside).
 */
@Serializable
data class EditorState(
    val size: Int = 8,
    val regions: IntArray = IntArray(0),
    val ground: IntArray = IntArray(0),
    val top: IntArray = IntArray(0),
    val windows: List<WallEdge> = emptyList(),
    val doors: List<WallEdge> = emptyList(),
    val boardClues: List<MurdokuClue> = emptyList(),
    val suspects: List<EditorSuspect> = emptyList(),
    val victim: EditorVictim = EditorVictim(),
    val roomNames: List<String> = emptyList(),
    val outdoorSlots: Set<Int> = emptySet()
) {
    /** Personen-ID des Opfers (immer die letzte Person). */
    val victimPerson: Int get() = size

    override fun equals(other: Any?): Boolean =
        other is EditorState && other.size == size && other.regions.contentEquals(regions) &&
            other.ground.contentEquals(ground) && other.top.contentEquals(top) &&
            other.windows == windows && other.doors == doors && other.boardClues == boardClues &&
            other.suspects == suspects && other.victim == victim && other.roomNames == roomNames &&
            other.outdoorSlots == outdoorSlots

    override fun hashCode(): Int =
        listOf(size, regions.contentHashCode(), ground.contentHashCode(), top.contentHashCode(),
            windows, doors, boardClues, suspects, victim, roomNames, outdoorSlots).hashCode()
}

/** Frischer Editor-Zustand: alles Raum 0, keine Objekte/Kanten/Clues, size-1 Verdächtige. */
fun emptyEditorState(size: Int, roomNames: List<String> = defaultRoomNames()): EditorState {
    val cells = size * size
    return EditorState(
        size = size,
        regions = IntArray(cells) { 0 },
        ground = IntArray(cells) { 0 },
        top = IntArray(cells) { 0 },
        suspects = (1 until size).map { p -> EditorSuspect(person = p, name = "Person ${letterOf(p, size)}") },
        victim = EditorVictim(),
        roomNames = List(ROOM_SLOTS) { i -> roomNames.getOrElse(i) { "Raum ${i + 1}" } }
    )
}

/** Buchstaben-Label einer Person (A, B, C …, „V“ fürs Opfer – wie [de.example.sudoku.model.personLabel]). */
fun letterOf(person: Int, victimPerson: Int): String =
    de.example.sudoku.model.personLabel(person, victimPerson)

/** Setzt ein Zeichen (Int-Wert) in ein IntArray an (row, col) – neue Kopie. */
fun setCellInt(map: IntArray, size: Int, row: Int, col: Int, value: Int): IntArray {
    val next = map.copyOf()
    next[row * size + col] = value
    return next
}

/* --- Kanten-Geometrie (Referenz: editorModel.ts nearestSide/canonicalEdge/toggleWallEdgeAt) --- */

private val SIDES = EdgeSide.entries
private val STEP: Map<EdgeSide, Pair<Int, Int>> = mapOf(
    EdgeSide.N to (-1 to 0), EdgeSide.S to (1 to 0), EdgeSide.W to (0 to -1), EdgeSide.E to (0 to 1)
)

/** Seite der Zelle, der der fraktionale Klick (fx, fy in 0..1) am nächsten liegt. */
fun nearestSide(fx: Float, fy: Float): EdgeSide {
    fun dist(side: EdgeSide) = when (side) {
        EdgeSide.N -> fy
        EdgeSide.S -> 1f - fy
        EdgeSide.W -> fx
        EdgeSide.E -> 1f - fx
    }
    return SIDES.minBy { dist(it) }
}

/**
 * Kanonische Kante: Innenkanten werden auf die obere/linke Zelle mit Seite S/E
 * verankert, damit ein Klick von beiden Seiten dieselbe Kante toggelt.
 * Randkanten (N am oberen / W am linken Rand) bleiben an der Klick-Zelle.
 */
fun canonicalEdge(r: Int, c: Int, side: EdgeSide): WallEdge = when (side) {
    EdgeSide.N -> if (r - 1 >= 0) WallEdge(r - 1, c, EdgeSide.S) else WallEdge(r, c, side)
    EdgeSide.W -> if (c - 1 >= 0) WallEdge(r, c - 1, EdgeSide.E) else WallEdge(r, c, side)
    else -> WallEdge(r, c, side)
}

/** Toggelt eine Kante in der Liste (hinzufügen/entfernen). */
fun toggleEdge(edges: List<WallEdge>, edge: WallEdge): List<WallEdge> =
    if (edges.any { it.r == edge.r && it.c == edge.c && it.side == edge.side })
        edges.filterNot { it.r == edge.r && it.c == edge.c && it.side == edge.side }
    else edges + edge

/**
 * Toggelt Fenster/Tür an der Kante, die dem fraktionalen Klick (fx, fy) in Zelle
 * (r, c) am nächsten liegt (Referenz: toggleWallEdgeAt).
 */
fun toggleWallEdgeAt(edges: List<WallEdge>, r: Int, c: Int, fx: Float, fy: Float): List<WallEdge> =
    toggleEdge(edges, canonicalEdge(r, c, nearestSide(fx, fy)))

/** Raum an (r, c); außerhalb des Bretts = -1 (Außenrand = Wand). */
private fun roomAt(regions: IntArray, size: Int, r: Int, c: Int): Int =
    if (r < 0 || r >= size || c < 0 || c >= size) -1 else regions[r * size + c]

/** Liegt die Kante auf einer Wand (Brett-Rand oder Gebietsgrenze)? */
fun edgeOnWall(regions: IntArray, size: Int, e: WallEdge): Boolean {
    val (dr, dc) = STEP[e.side]!!
    return roomAt(regions, size, e.r, e.c) != roomAt(regions, size, e.r + dr, e.c + dc)
}

/**
 * Wirft Fenster/Türen, die nach einem Raum-Neuzeichnen nicht mehr auf einer Wand
 * liegen (Referenz: pruneWallEdges).
 */
fun pruneWallEdges(
    regions: IntArray,
    size: Int,
    windows: List<WallEdge>,
    doors: List<WallEdge>
): Pair<List<WallEdge>, List<WallEdge>> =
    windows.filter { edgeOnWall(regions, size, it) } to doors.filter { edgeOnWall(regions, size, it) }

/**
 * Rechnet Kanten in die zellweisen Engine-Flags um (Referenz: LevelLoader buildEdges):
 * beide angrenzenden Zellen einer Kante werden registriert (zweiscardig), Randkanten
 * nur ihre eine on-board-Zelle.
 */
fun edgesToCellFlags(size: Int, edges: List<WallEdge>): BooleanArray {
    val flags = BooleanArray(size * size)
    for (e in edges) {
        fun add(r: Int, c: Int) {
            if (r in 0 until size && c in 0 until size) flags[r * size + c] = true
        }
        add(e.r, e.c)
        val (dr, dc) = STEP[e.side]!!
        add(e.r + dr, e.c + dc)
    }
    return flags
}

/** Unterschiedliche Raum-Slots auf dem Brett, in Reihenfolge des ersten Vorkommens. */
fun usedRegions(state: EditorState): List<Int> {
    val seen = linkedSetOf<Int>()
    for (r in state.regions) if (r != VOID_REGION) seen.add(r)
    return seen.toList()
}

/** Objekttypen (ordinal+1), die auf dem Brett vorkommen – erst Boden, dann Top. */
fun presentObjectTypes(state: EditorState): List<Int> {
    val out = linkedSetOf<Int>()
    for (i in state.ground.indices) {
        if (state.ground[i] != 0) out.add(state.ground[i])
        if (state.top[i] != 0) out.add(state.top[i])
    }
    return out.toList()
}

/** Zellen (row*size+col), auf denen ein Objekt des Typs [type] steht (beide Ebenen). */
fun objectCellsOf(state: EditorState, type: Int): List<Int> {
    val out = mutableListOf<Int>()
    for (r in 0 until state.size) for (c in 0 until state.size) {
        val i = r * state.size + c
        if (state.ground.getOrElse(i) { 0 } == type || state.top.getOrElse(i) { 0 } == type) out.add(i)
    }
    return out
}

/** Belegbare (begehbare) Objekttypen für die Palette (Referenz: OCCUPIABLE_OBJECT_TYPES). */
fun occupiableObjectTypes(): List<Int> =
    MurdokuObject.entries.mapIndexedNotNull { idx, o -> if (o.walkable) idx + 1 else null }

/** Alle Objekttypen als (ordinal+1), für die Palette. */
fun allObjectTypes(): List<Int> = MurdokuObject.entries.map { it.ordinal + 1 }

/** Boden-Ebene: nur der Teppich ist ein echtes Ground-Objekt (Rest ist Top). */
fun groundObjectTypes(): List<Int> = listOf(MurdokuObject.CARPET.ordinal + 1)

/**
 * Baut aus dem Editor-Zustand ein spielbares [BundledMurdokuLevel] (Referenz:
 * buildPlayableLevel). Alle Raum-Slots werden deklariert, damit jede bemalte
 * Zelle gültig ist; das Opfer ist die Person `size`.
 */
fun toBundledLevel(
    state: EditorState,
    id: String,
    title: String = "",
    difficulty: String = "medium"
): BundledMurdokuLevel {
    val size = state.size
    val cells = size * size
    require(regionsOk(state)) { "regions muss $cells Einträge haben" }
    // Zwei Ebenen wie die Referenz Tile {ground, top}: Der Boden (Teppich) bleibt
    // unter einem Top-Objekt erhalten (E3) – vorher ging er beim Flachenieren verloren.
    val objects = IntArray(cells) { i -> state.top[i] }
    val ground = IntArray(cells) { i -> state.ground[i] }
    val windows = edgesToCellFlags(size, state.windows)
    val doors = edgesToCellFlags(size, state.doors)
    val maxRegion = state.regions.maxOrNull() ?: 0
    val outsideRegions = BooleanArray(maxRegion + 1) { it in state.outdoorSlots }
    val clues = state.suspects.flatMap { groupToClues(it.clue, it.person) } + state.boardClues
    val attributes = List(size) { i ->
        val p = i + 1 // Index person-1
        if (p == state.victimPerson) state.victim.packed()
        else state.suspects.firstOrNull { it.person == p }?.packed() ?: 0
    }
    val personNames = state.suspects.sortedBy { it.person }.map { it.name.ifBlank { "Person ${letterOf(it.person, state.victimPerson)}" } } +
        listOf(state.victim.name.ifBlank { "Opfer" })
    val clueTexts = MutableList(size) { "" }
    clueTexts[size - 1] = GeneratedMurdokuLevel.VICTIM_CLUE
    return BundledMurdokuLevel(
        title = title.ifBlank { "Eigenes Level" },
        size = size,
        regions = state.regions.toList(),
        regionNames = List(maxRegion + 1) { 0 },
        objects = objects.toList(),
        ground = ground.toList(),
        names = emptyList(),
        personNames = personNames,
        roomNames = List(maxRegion + 1) { r -> state.roomNames.getOrElse(r) { "Raum ${r + 1}" } },
        attributes = attributes,
        clueTexts = clueTexts,
        structuredClues = clues,
        bundledVictimPerson = state.victimPerson,
        bundledVictimCell = -1,
        generated = true,
        customLevelId = id,
        difficulty = difficulty,
        windows = windows.toList(),
        doors = doors.toList(),
        outsideRegions = outsideRegions.toList()
    )
}

private fun regionsOk(state: EditorState): Boolean =
    state.regions.size == state.size * state.size && state.ground.size == state.regions.size &&
        state.top.size == state.regions.size &&
        state.regions.all { it == VOID_REGION || it in 0 until ROOM_SLOTS }

/**
 * Inverse von [toBundledLevel]: ein fertiges Level zurück in den Editor laden
 * („Im Editor öffnen“, Referenz: editorStateFromLevel). Raum-IDs werden in
 * Editor-Slots (0..14) in Reihenfolge des ersten Vorkommens umgerechnet; Teppich
 * landet auf der Boden-Ebene. Fenster/Tür-Flags (zellweise) werden heuristisch
 * auf Kanten zurückgerechnet: gepaarte Innenkanten (S/E) zuerst, Randkanten am
 * Brett-Rand, Rest als N-Kante der Zelle.
 */
fun editorStateFromLevel(level: BundledMurdokuLevel): EditorState {
    // Der Editor ist quadratisch (wie die Referenz, editorModel.ts „Assumes a square
    // board“): Rechteckige Asset-Level lassen sich verlustfrei nicht öffnen.
    require(level.width == level.height) {
        "Rechteckige Level (width ${level.width} != height ${level.height}) lassen sich im Editor nicht öffnen"
    }
    val size = level.size
    val cells = level.width * level.height
    // Raum-IDs → Slots (erste 15 in Vorkommensreihenfolge); Void bleibt Void
    val distinct = linkedSetOf<Int>()
    for (r in level.regions) if (r != VOID_REGION) distinct.add(r)
    val slotOf = HashMap<Int, Int>()
    distinct.take(ROOM_SLOTS).forEachIndexed { i, orig -> slotOf[orig] = i }
    val regions = IntArray(cells) { i ->
        if (level.regions[i] == VOID_REGION) VOID_REGION else slotOf[level.regions[i]] ?: (ROOM_SLOTS - 1)
    }
    val carpet = MurdokuObject.CARPET.ordinal + 1
    // Neue Level führen die Boden-Ebene separat (Referenz Tile.ground, E3);
    // ältere eigene Level haben den Teppich noch in objects gemischt.
    val levelGround = level.ground
    val ground = if (levelGround.isNotEmpty()) {
        IntArray(cells) { i -> levelGround.getOrElse(i) { 0 } }
    } else {
        IntArray(cells) { i -> if (level.objects.getOrElse(i) { 0 } == carpet) carpet else 0 }
    }
    val top = IntArray(cells) { i ->
        if (levelGround.isNotEmpty()) level.objects.getOrElse(i) { 0 }
        else level.objects.getOrElse(i) { 0 }.let { if (it == carpet) 0 else it }
    }

    fun flagsToEdges(flags: List<Boolean>): List<WallEdge> {
        if (flags.size < cells) return emptyList()
        val out = linkedSetOf<WallEdge>()
        for (i in 0 until cells) {
            if (!flags[i]) continue
            val r = i / size; val c = i % size
            var matched = false
            // Innenkanten: gepaarte Zellen nach S/E
            if (r + 1 < size && flags[i + size]) { out.add(WallEdge(r, c, EdgeSide.S)); matched = true }
            if (c + 1 < size && flags[i + 1]) { out.add(WallEdge(r, c, EdgeSide.E)); matched = true }
            if (!matched) {
                // Randkanten: Seite zum Brettrand
                if (r == 0) { out.add(WallEdge(r, c, EdgeSide.N)); matched = true }
                if (c == 0) { out.add(WallEdge(r, c, EdgeSide.W)); matched = true }
                if (!matched) out.add(WallEdge(r, c, EdgeSide.N)) // Fallback
            }
        }
        return out.toList()
    }
    val windows = flagsToEdges(level.windows)
    val doors = flagsToEdges(level.doors)

    val maxRegion = level.regions.maxOrNull() ?: 0
    val roomNames = List(ROOM_SLOTS) { slot ->
        val orig = distinct.elementAtOrNull(slot)
        (orig?.let { level.roomNames.getOrNull(it) })?.takeIf { it.isNotBlank() } ?: "Raum ${slot + 1}"
    }
    val outdoorSlots = (0..maxRegion).filter { level.outsideRegions.getOrElse(it) { false } }
        .mapNotNull { slotOf[it] }.toSet()

    val suspects = (1 until size).map { p ->
        val packed = level.attributes.getOrElse(p - 1) { 0 }
        EditorSuspect(
            person = p,
            name = level.personNames.getOrElse(p - 1) { "" },
            male = MurdokuTraits.isMale(packed),
            beard = MurdokuTraits.hasBeard(packed),
            glasses = MurdokuTraits.hasGlasses(packed),
            bald = MurdokuTraits.isBald(packed),
            hair = MurdokuTraits.hairOf(packed),
            clue = cluesToGroup(level.structuredClues.filter { it.suspect == p })
        )
    }
    val vp = level.bundledVictimPerson
    val vPacked = if (vp in 1..size) level.attributes.getOrElse(vp - 1) { 0 } else 0
    val victim = EditorVictim(
        name = level.personNames.getOrElse(vp - 1) { "Opfer" }.ifBlank { "Opfer" },
        male = MurdokuTraits.isMale(vPacked)
    )
    return EditorState(
        size = size,
        regions = regions,
        ground = ground,
        top = top,
        windows = windows,
        doors = doors,
        boardClues = level.structuredClues.filter { it.isBoardClue },
        suspects = suspects,
        victim = victim,
        roomNames = roomNames,
        outdoorSlots = outdoorSlots
    )
}
