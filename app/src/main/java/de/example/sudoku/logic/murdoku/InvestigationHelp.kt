package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.clues.CluePredicates
import de.example.sudoku.logic.murdoku.clues.EvalContext
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuTraits

/**
 * Ermittlungshilfe beim Auswählen eines Verdächtigen (Referenz: GameScreen highlight /
 * refMarks / relatedCards, game/helpMarks.ts, engine/clues/clueRefs.ts).
 *
 * Modi (Referenz settings.helpMode: 'full' | 'reduced' | 'none'):
 * - FULL („Assistent“): Schnittmenge der strukturellen Kandidatenmengen aller Clues
 *   des Gewählten – blau hervorgehoben.
 * - REDUCED („Kommissar“): jede Clue markiert nur ihre REFERENZ auf dem Brett
 *   (gestrichelte Umrisse/Ringe, negiert rot).
 * - NONE („Meisterdetektiv“): keine Hilfe.
 *
 * Alles reine Funktionen – die UI leitet nur ab.
 */
internal object InvestigationHelp {

    /**
     * Referenz GameScreen `highlight`: Schnittmenge der strukturellen
     * Kandidatenmengen (`fixedCandidateCells`, Referenz Clue.candidateCells(board))
     * aller Clues des Verdächtigen; Clues ohne strukturelle Menge (relational/sozial)
     * werden übersprungen (Referenz: `if (!set) continue`). null, wenn kein Clue
     * eine Menge liefert.
     */
    fun candidateHighlight(suspect: Int, clues: List<MurdokuClue>, ctx: EvalContext): Set<Int>? {
        var acc: MutableSet<Int>? = null
        for (clue in clues) {
            if (clue.suspect != suspect) continue
            val set = CluePredicates.of(clue.type).fixedCandidateCells(clue, ctx) ?: continue
            if (acc == null) acc = HashSet(set) else acc.retainAll(set)
            if (acc.isEmpty()) return emptySet()
        }
        return acc
    }

    // ---------------------------------------------------------------- reduced marks

    /** Eine Area-/Zeilen-Referenz, als eigene gestrichelte Kontur gezeichnet. */
    data class AreaMark(val cells: Set<Int>, val neg: Boolean)

    /**
     * Referenz HelpMarks (helpMarks.ts): die Referenzen der Clues eines Verdächtigen.
     * areas = Zeilen/Spalten/Ecke/Rand/außen/same-line (je Clue eine eigene Kontur,
     * damit überlappende Flächen lesbar bleiben), ring = referenzierte Objekt-Zellen
     * (Kreide-Ring, ohne Füllung), rooms = Raum-Konturen, windows/doors = Fenster-/
     * Tür-Symbole leuchten auf; red* = dasselbe für negierte Clues in Rot.
     */
    data class HelpMarks(
        val areas: List<AreaMark> = emptyList(),
        val ring: Set<Int> = emptySet(),
        val rooms: Set<Int> = emptySet(),
        val windows: Boolean = false,
        val doors: Boolean = false,
        val redRing: Set<Int> = emptySet(),
        val redRooms: Set<Int> = emptySet(),
        val redWindows: Boolean = false,
        val redDoors: Boolean = false
    ) {
        fun isEmpty(): Boolean =
            areas.isEmpty() && ring.isEmpty() && rooms.isEmpty() && !windows && !doors &&
                redRing.isEmpty() && redRooms.isEmpty() && !redWindows && !redDoors
    }

    /** Negierte Typen (Referenz: NotClue → dieselbe Referenz in Rot). */
    private val NEGATED_TYPES: Set<MurdokuClueType> = setOf(
        MurdokuClueType.NOT_IN_AREA, MurdokuClueType.NOT_CORNER, MurdokuClueType.NOT_ON_OBJECT,
        MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, MurdokuClueType.NOT_SAME_AREA_AS_OBJECT,
        MurdokuClueType.NOT_SAME_LINE_AS_OBJECT, MurdokuClueType.NOT_DIRECTION_FROM_OBJECT,
        MurdokuClueType.NOT_NEXT_TO_VICTIM, MurdokuClueType.NOT_AREA_OF_VICTIM,
        MurdokuClueType.NOT_IN_ROW_OF_VICTIM, MurdokuClueType.NOT_IN_COL_OF_VICTIM
    )

    /** Referenz helpMarks(clues, board): alle Clues des Verdächtigen, zusammen aufgetragen. */
    fun helpMarks(clues: List<MurdokuClue>, suspect: Int, ctx: EvalContext): HelpMarks {
        val areas = mutableListOf<AreaMark>()
        val ring = HashSet<Int>()
        val rooms = HashSet<Int>()
        var windows = false
        var doors = false
        val redRing = HashSet<Int>()
        val redRooms = HashSet<Int>()
        var redWindows = false
        var redDoors = false
        for (clue in clues) {
            if (clue.suspect != suspect) continue
            addClue(
                clue, ctx, neg = false,
                areas = areas,
                ring = { if (it) redRing else ring },
                rooms = { if (it) redRooms else rooms },
                windows = { w, n -> if (n) redWindows = redWindows || w else windows = windows || w },
                doors = { d, n -> if (n) redDoors = redDoors || d else doors = doors || d }
            )
        }
        return HelpMarks(
            areas = areas,
            ring = ring,
            rooms = rooms,
            windows = windows,
            doors = doors,
            redRing = redRing,
            redRooms = redRooms,
            redWindows = redWindows,
            redDoors = redDoors
        )
    }

    private fun addClue(
        clue: MurdokuClue,
        ctx: EvalContext,
        neg: Boolean,
        areas: MutableList<AreaMark>,
        ring: (Boolean) -> MutableSet<Int>,
        rooms: (Boolean) -> MutableSet<Int>,
        windows: (Boolean, Boolean) -> Unit,
        doors: (Boolean, Boolean) -> Unit
    ) {
        when (clue.type) {
            // Referenz NotClue: Negation kippt das Vorzeichen
            MurdokuClueType.NOT_OF -> {
                for (child in clue.alternatives) addClue(child, ctx, !neg, areas, ring, rooms, windows, doors)
                return
            }
            MurdokuClueType.ANY_OF, MurdokuClueType.AND_OF -> {
                for (child in clue.alternatives) addClue(child, ctx, neg, areas, ring, rooms, windows, doors)
                return
            }
            else -> Unit
        }
        val n = neg || clue.type in NEGATED_TYPES
        when (clue.type) {
            // Zeilen/Spalten und Brett-Positionen: eigene Kontur (Referenz: areas.push)
            MurdokuClueType.IN_ROW ->
                areas.add(AreaMark(lineCells(ctx.width, ctx.height, row = clue.value, col = -1), n))
            MurdokuClueType.IN_COL ->
                areas.add(AreaMark(lineCells(ctx.width, ctx.height, row = -1, col = clue.value), n))
            MurdokuClueType.TOP_ROW ->
                areas.add(AreaMark(lineCells(ctx.width, ctx.height, row = 0, col = -1), n))
            MurdokuClueType.BOTTOM_ROW ->
                areas.add(AreaMark(lineCells(ctx.width, ctx.height, row = ctx.height - 1, col = -1), n))
            MurdokuClueType.FIRST_COL ->
                areas.add(AreaMark(lineCells(ctx.width, ctx.height, row = -1, col = 0), n))
            MurdokuClueType.LAST_COL ->
                areas.add(AreaMark(lineCells(ctx.width, ctx.height, row = -1, col = ctx.width - 1), n))
            MurdokuClueType.CORNER, MurdokuClueType.NOT_CORNER ->
                areas.add(AreaMark(cornerCells(ctx.width, ctx.height), n))
            MurdokuClueType.EDGE ->
                areas.add(AreaMark(edgeCells(ctx.width, ctx.height), n))
            MurdokuClueType.OUTSIDE, MurdokuClueType.UNIQUE_OUTSIDE ->
                areas.add(AreaMark(outsideCells(ctx), n))
            // same line as object: Kontur der Zeile(n)/Spalte(n) + Ring auf dem Objekt
            MurdokuClueType.SAME_LINE_AS_OBJECT, MurdokuClueType.NOT_SAME_LINE_AS_OBJECT -> {
                val objCells = objectCellsOf(ctx, clue.other)
                val line = HashSet<Int>()
                for (c in objCells) {
                    val r = c / ctx.width
                    val col = c % ctx.width
                    if (clue.value == 2 || clue.value == 3) line.addAll(lineCells(ctx.width, ctx.height, row = r, col = -1))
                    if (clue.value == 1 || clue.value == 3) line.addAll(lineCells(ctx.width, ctx.height, row = -1, col = col))
                }
                areas.add(AreaMark(line, n))
                ring(n).addAll(objCells)
            }
            // Objekt-Referenzen: nur die Objekt-Zellen als Ring (auch blockierte)
            MurdokuClueType.ON_OBJECT, MurdokuClueType.NOT_ON_OBJECT,
            MurdokuClueType.ALONE_ON_OBJECT,
            MurdokuClueType.NEXT_TO_SAME_OBJECT_AS,
            MurdokuClueType.DIRECTION_FROM_OBJECT, MurdokuClueType.NOT_DIRECTION_FROM_OBJECT ->
                ring(n).addAll(objectCellsOf(ctx, clue.other))
            MurdokuClueType.NEXT_TO_OBJECT -> {
                // other = Objekt-Zelle; nur deren Typ zählt (Top vor Boden, E3)
                val type = ctx.topOrGroundAt(clue.other)
                if (type != 0) ring(n).addAll(objectCellsOf(ctx, type))
            }
            MurdokuClueType.NEXT_TO_OBJECT_AT ->
                // Zellanker: nur diese Objekt-Zelle (Referenz directionFromObject at)
                if (clue.other in ctx.objects.indices) ring(n).add(clue.other)
            MurdokuClueType.NEXT_TO_OBJECT_TYPE, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE,
            MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE -> {
                val types = buildList {
                    if (clue.other != 0) add(clue.other)
                    if (clue.value != 0) add(clue.value)
                    addAll(clue.types)
                }
                for (t in types) ring(n).addAll(objectCellsOf(ctx, t))
            }
            // same room as object: Ring auf dem Objekt + Raum-Kontur
            MurdokuClueType.SAME_AREA_AS_OBJECT, MurdokuClueType.NOT_SAME_AREA_AS_OBJECT -> {
                val objCells = objectCellsOf(ctx, clue.other)
                ring(n).addAll(objCells)
                for (c in objCells) rooms(n).add(ctx.regions[c])
            }
            // in-room (inkl. alone): nur die Raum-Kontur
            MurdokuClueType.IN_AREA, MurdokuClueType.NOT_IN_AREA, MurdokuClueType.ALONE_IN_AREA ->
                if (clue.value in ctx.regions.indices) rooms(n).add(clue.value)
            MurdokuClueType.NEAR_WINDOW, MurdokuClueType.UNIQUE_NEAR_WINDOW -> windows(true, n)
            MurdokuClueType.NEAR_DOOR, MurdokuClueType.UNIQUE_NEAR_DOOR -> doors(true, n)
            // Relationale/soziale/Board-Clues: keine Referenz (wie im Full-Mode)
            else -> Unit
        }
    }

    private fun lineCells(width: Int, height: Int, row: Int, col: Int): Set<Int> {
        val out = HashSet<Int>()
        if (row >= 0) for (c in 0 until width) out.add(row * width + c)
        if (col >= 0) for (r in 0 until height) out.add(r * width + col)
        return out
    }

    private fun cornerCells(width: Int, height: Int): Set<Int> =
        setOf(0, width - 1, (height - 1) * width, width * height - 1)

    private fun edgeCells(width: Int, height: Int): Set<Int> {
        val out = HashSet<Int>()
        for (i in 0 until width) {
            out.add(i)
            out.add((height - 1) * width + i)
        }
        for (r in 0 until height) {
            out.add(r * width)
            out.add(r * width + width - 1)
        }
        return out
    }

    private fun outsideCells(ctx: EvalContext): Set<Int> {
        val out = HashSet<Int>()
        for (i in ctx.regions.indices) if (ctx.isOutside(i)) out.add(i)
        return out
    }

    /** ALLE Zellen des Objekttyps (auch blockierte – Referenz objectRef,
     *  Top- oder Boden-Ebene, Referenz Tile.hasObjectType, E3). */
    private fun objectCellsOf(ctx: EvalContext, type: Int): Set<Int> {
        val out = HashSet<Int>()
        for (i in ctx.objects.indices) if (ctx.hasObjectType(i, type)) out.add(i)
        return out
    }

    // ---------------------------------------------------------------- related suspects

    /**
     * Referenz relatedSuspects (clueRefs.ts): die ANDEREN Verdächtigen, auf die die
     * Clues des Gewählten verweisen – jede namentlich genannte Person plus jeder
     * Verdächtige, der ein erwähntes Merkmal trägt (Selbst und Opfer ausgenommen).
     * Steuert das Pulsieren der verwandten Karten. Reines Lesen der sichtbaren
     * Verdächtigen – verrät keine Positionen.
     */
    fun relatedSuspects(
        clues: List<MurdokuClue>,
        selfId: Int,
        size: Int,
        attributes: IntArray,
        victimPerson: Int
    ): Set<Int> {
        val persons = HashSet<Int>()
        val traits = mutableListOf<Pair<Int, Int>>() // (Merkmal-ID, Wert)
        for (clue in clues) {
            if (clue.suspect != selfId) continue
            collectRefs(clue, persons, traits)
        }
        val out = HashSet<Int>()
        for (p in persons) if (p != selfId && p != victimPerson && p in 1..size) out.add(p)
        if (traits.isNotEmpty() && attributes.isNotEmpty()) {
            for (p in 1..size) {
                if (p == selfId || p == victimPerson) continue
                val packed = attributes.getOrElse(p - 1) { 0 }
                if (traits.any { (attr, value) -> MurdokuTraits.matches(packed, attr, value) }) out.add(p)
            }
        }
        return out
    }

    private fun collectRefs(clue: MurdokuClue, persons: MutableSet<Int>, traits: MutableList<Pair<Int, Int>>) {
        when (clue.type) {
            MurdokuClueType.NOT_OF, MurdokuClueType.ANY_OF, MurdokuClueType.AND_OF -> {
                for (child in clue.alternatives) collectRefs(child, persons, traits)
                return
            }
            // namentliche Person als Bezug (Referenz: Direction/Offset/SameRoom/InsideXor.target)
            MurdokuClueType.NORTH_OF, MurdokuClueType.SOUTH_OF, MurdokuClueType.EAST_OF,
            MurdokuClueType.WEST_OF, MurdokuClueType.NE_OF, MurdokuClueType.SE_OF,
            MurdokuClueType.SW_OF, MurdokuClueType.NW_OF,
            MurdokuClueType.EXACT_ROW_OFFSET, MurdokuClueType.EXACT_COL_OFFSET,
            MurdokuClueType.SAME_AREA_AS, MurdokuClueType.DIFF_AREA_FROM,
            MurdokuClueType.NEXT_TO, MurdokuClueType.SAME_DIAGONAL,
            MurdokuClueType.ALONE_IN_AREA_WITH, MurdokuClueType.INSIDE_XOR,
            MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, MurdokuClueType.ALONE_WITH ->
                persons.add(clue.other)
            MurdokuClueType.ROOM_EXISTS -> {
                if (clue.other != 0) persons.add(clue.other)
                if (clue.other2 != 0) traits.add(clue.other2 to clue.value)
            }
            // Merkmal-Referenzen (Referenz: RoomAttribute/RoomCompanion/DirectionFromAttr)
            MurdokuClueType.ROOM_ATTRIBUTE, MurdokuClueType.ROOM_COMPANION, MurdokuClueType.DIRECTION_FROM_ATTR ->
                traits.add(clue.other to clue.value)
            else -> Unit
        }
        if (clue.type == MurdokuClueType.ALONE_WITH && clue.other2 != 0) traits.add(clue.other2 to clue.value)
    }
}
