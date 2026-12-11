package de.example.sudoku.logic.murdoku.editor

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuTraits
import kotlinx.serialization.Serializable

/**
 * Clue-Builder des Level-Editors (Referenz: src/game/editorClues.ts).
 *
 * Der Hinweis eines Verdächtigen ist eine flache Liste von Bedingungen, die mit
 * EINEM Konnektor (UND/ODER) verknüpft sind; jede Bedingung kann negiert (NICHT)
 * sein. [groupToClues] erzeugt daraus die Engine-[MurdokuClue]s, [cluesToGroup]
 * ist die Umkehrung (nicht darstellbare Clues werden verworfen).
 *
 * Richtungs-Codierung: 0=N, 1=O, 2=S, 3=W, 4=NO, 5=SO, 6=SW, 7=NW
 * (Referenz inDirection8). Merkmal-IDs: [MurdokuTraits.ATTR_*].
 */

/** Bedingungs-Arten des Builders (Referenz: CondKind). */
@Serializable
enum class CondKind {
    ROOM,            // Raum-Hub: in Raum / allein / mit jemandem / jemand auf Objekt im Raum
    ALONE_WITH,      // allein mit namentlicher Person + N weiteren mit Merkmal
    ON_OBJECT,       // steht auf Objekt (+ einzig)
    NEAR_OBJECT,     // neben Objekt (+ einzig, Mehrfachauswahl)
    SAME_OBJECT,     // neben derselben Objekt-Instanz wie …
    SAME_LINE_AS_OBJECT, // gleiche Zeile/Spalte wie Objekt
    INOUT,           // innen/draußen (+ einzig)
    PORTAL,          // Fenster/Tür (+ einzig)
    LINE,            // Zeile/Spalte + Index
    BOARD_POS,       // Ecke / an der Wand
    DIRECTION,       // 8-Wege-Richtung von Person/Objekt/Merkmalsträger
    OFFSET,          // exakter Abstand in Kardinalrichtung von Person
    INSIDE_XOR       // innen XOR draußen mit Person
}

val COND_KINDS: List<CondKind> = CondKind.entries

/** UND/ODER-Konnektor der Gruppe. */
@Serializable
enum class Connector { AND, OR }

/** Quantor für Merkmal-Bedingungen (Referenz: Quantifier). */
const val QUANT_NONE = 0
const val QUANT_SOME = 1
const val QUANT_ALL = 2

/** Raum-Modus des Raum-Hubs (Referenz: roomMode). */
const val ROOM_MODE_IN = 0
const val ROOM_MODE_ALONE = 1
const val ROOM_MODE_WITH = 2
const val ROOM_MODE_ON_OBJECT = 3

/** Ziel der „mit“-Bedingung (Referenz: roomTarget). */
const val TARGET_PERSON = 0
const val TARGET_OBJECT = 1
const val TARGET_ATTR = 2
const val TARGET_ANYONE = 3

/** Richtung-Ziel (Referenz: dirTarget). */
const val DIR_TARGET_PERSON = 0
const val DIR_TARGET_OBJECT = 1
const val DIR_TARGET_ATTR = 2

/** sameObject-Ziel (Referenz: objTarget). */
const val OBJ_TARGET_ANY = 0
const val OBJ_TARGET_PERSON = 1
const val OBJ_TARGET_ATTR = 2

/** roomExists-Relation (Referenz: relation). */
const val REL_ON = 0
const val REL_NEAR = 1
const val REL_CORNER = 2
const val REL_WALL = 3
const val REL_WINDOW = 4
const val REL_DOOR = 5

/** Merkmal „irgendjemand“. */
const val ATTR_ANY = -1

/** Eine Bedingung (Referenz: Condition) – nur die zum [kind] passenden Felder sind belegt. */
@Serializable
data class Condition(
    var kind: CondKind,
    var not: Boolean = false,
    var room: Int = 0,                    // ROOM(in) – Raum-Slot
    var objectType: Int = 0,              // Objekt-Typ (ordinal+1)
    var objectTypes: List<Int> = emptyList(), // NEAR_OBJECT – Mehrfachauswahl
    var lineIndex: Int = 0,               // LINE – 0-basiert
    var other: Int = 0,                   // Bezugsperson
    var dir: Int = 0,                     // Richtung 0..7
    var at: Int = -1,                     // DIRECTION(object) – Zellanker, -1 = jede Instanz
    var quantifier: Int = QUANT_SOME,    // ROOM(attr) / DIRECTION – none/some/all
    var count: Int = 1,                  // ROOM(attr, some) – Anzahl Begleiter
    var exact: Boolean = false,          // ROOM(attr, some) – genau vs. mindestens
    var attribute: Int = ATTR_ANY,       // Merkmal-ID (ATTR_*), ATTR_ANY = irgendjemand
    var attrValue: Int = 1,               // Merkmal-Wert (boolesche Merkmale: 1)
    var line: Int = 1,                     // SAME_LINE_AS_OBJECT – 1 Spalte, 2 Zeile, 3 egal
    var roomRel: Int = 0,                  // 0 egal, 1 gleicher Raum, 2 anderer Raum
    var alone: Boolean = false,          // ROOM – allein-Variante
    var unique: Boolean = false,          // ON/NEAR_OBJECT, PORTAL, INOUT – „einzige Person“
    var portal: Int = 0,                    // PORTAL – 0 Fenster, 1 Tür
    var side: Int = 0,                     // INOUT – 0 innen, 1 draußen
    var axis: Int = 0,                     // LINE – 0 Zeile, 1 Spalte
    var roomMode: Int = ROOM_MODE_IN,
    var roomTarget: Int = TARGET_PERSON,
    var dist: Int = 1,                      // OFFSET – Abstand ≥ 1
    var extraCount: Int = 1,              // ALONE_WITH – weitere Personen mit Merkmal
    var aloneDir: Int = -1,                // ALONE_WITH – Kardinalrichtung 0..3, -1 = keine
    var objTarget: Int = OBJ_TARGET_ANY,  // SAME_OBJECT – wer sonst am Objekt steht
    var objDir: Int = -1,                   // SAME_OBJECT – Richtung des Partners, -1 = keine
    var objRel: Int = REL_ON,              // ROOM(onObject) – wo der andere stand
    var dirTarget: Int = DIR_TARGET_PERSON,
    var pos: Int = 0                      // BOARD_POS – 0 Ecke, 1 Wand
)

/** Eine Hinweis-Gruppe: Konnektor + flache Bedingungen (Referenz: ClueGroup). */
@Serializable
data class ClueGroup(
    val connector: Connector = Connector.AND,
    val conditions: List<Condition> = emptyList()
)

/** Boolesche Merkmale (kein Wert wählbar – Wert ist immer 1). */
val BOOL_ATTRS = listOf(MurdokuTraits.ATTR_BEARD, MurdokuTraits.ATTR_GLASSES, MurdokuTraits.ATTR_BALD)

/** Wertelose/ wertebehaftete Merkmale für die Palette. */
val ATTR_KINDS = listOf(
    MurdokuTraits.ATTR_GENDER, MurdokuTraits.ATTR_BEARD, MurdokuTraits.ATTR_GLASSES,
    MurdokuTraits.ATTR_BALD, MurdokuTraits.ATTR_HAIR
)

/** Erlaubte Werte pro Merkmal (für Dropdowns). */
fun attrValues(attr: Int): List<Int> = when (attr) {
    MurdokuTraits.ATTR_GENDER -> listOf(MurdokuTraits.GENDER_M, MurdokuTraits.GENDER_F)
    MurdokuTraits.ATTR_HAIR -> (1..MurdokuTraits.HAIR_COUNT).toList()
    else -> listOf(1)
}

/** Personen-Richtungs-Clues nach Richtung 0..7 (Referenz: DIRS8 → 8 Typen). */
private val DIR_PERSON_TYPES = listOf(
    MurdokuClueType.NORTH_OF, MurdokuClueType.EAST_OF, MurdokuClueType.SOUTH_OF, MurdokuClueType.WEST_OF,
    MurdokuClueType.NE_OF, MurdokuClueType.SE_OF, MurdokuClueType.SW_OF, MurdokuClueType.NW_OF
)

/** Merkmal-Wert einer Bedingung (boolesche Merkmale → 1). */
private fun attrValueOf(c: Condition): Int =
    if (c.attribute in BOOL_ATTRS) 1 else c.attrValue

/** NICHT-Wrapper (Referenz: not). */
private fun negate(suspect: Int, base: MurdokuClue, not: Boolean): MurdokuClue =
    if (not) MurdokuClue(suspect, MurdokuClueType.NOT_OF, alternatives = listOf(base)) else base

/**
 * Eine Bedingung in einen Engine-Clue umwandeln (ohne NICHT-Wrapper am
 * Gruppeneingang – der wird pro Bedingung applied). null = unvollständig.
 */
fun condToClue(c: Condition, suspect: Int): MurdokuClue? {
    val base: MurdokuClue = when (c.kind) {
        CondKind.ROOM -> when (c.roomMode) {
            ROOM_MODE_IN -> {
                if (c.room !in 0 until ROOM_SLOTS) return null
                if (c.alone) {
                    // allein/nicht-allein im Raum: NICHT faltet in die Occupancy
                    return MurdokuClue(suspect, MurdokuClueType.IN_AREA, other = c.room, value2 = if (c.not) 1 else 0)
                }
                val b = MurdokuClue(suspect, MurdokuClueType.IN_AREA, other = c.room, value2 = -1)
                return if (c.not) MurdokuClue(suspect, MurdokuClueType.NOT_IN_AREA, other = c.room) else b
            }
            ROOM_MODE_ALONE ->
                return if (c.not) MurdokuClue(suspect, MurdokuClueType.NOT_ALONE)
                else MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA)
            ROOM_MODE_WITH -> when (c.roomTarget) {
                TARGET_ANYONE ->
                    return if (c.not) MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA)
                    else MurdokuClue(suspect, MurdokuClueType.NOT_ALONE)
                TARGET_PERSON -> {
                    if (c.other == 0) return null
                    if (c.alone) return negate(suspect, MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA_WITH, other = c.other), c.not)
                    return negate(suspect, MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS, other = c.other), c.not)
                }
                TARGET_OBJECT -> {
                    if (c.objectType == 0) return null
                    val b = MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS_OBJECT, other = c.objectType, value2 = if (c.alone) 1 else -1)
                    return if (c.not) MurdokuClue(suspect, MurdokuClueType.NOT_SAME_AREA_AS_OBJECT, other = c.objectType) else b
                }
                else -> { // TARGET_ATTR
                    if (c.attribute == ATTR_ANY) return null
                    val attr = c.attribute
                    val value = attrValueOf(c)
                    return when {
                        c.quantifier == QUANT_NONE ->
                            negate(suspect, MurdokuClue(suspect, MurdokuClueType.ROOM_ATTRIBUTE, other = attr, value = value, value2 = 0, other2 = 1), c.not)
                        c.quantifier == QUANT_ALL ->
                            negate(suspect, MurdokuClue(suspect, MurdokuClueType.ROOM_ATTRIBUTE, other = attr, value = value, value2 = 2, other2 = 1), c.not)
                        c.alone -> // allein mit genau `count` Merkmalsträgern
                            negate(suspect, MurdokuClue(suspect, MurdokuClueType.ROOM_COMPANION, other = attr, value = value, value2 = c.count.coerceAtLeast(1)), c.not)
                        else ->
                            negate(
                                suspect,
                                MurdokuClue(
                                    suspect, MurdokuClueType.ROOM_ATTRIBUTE, other = attr, value = value,
                                    value2 = if (c.exact) 3 else 1, value3 = c.count.coerceAtLeast(1), other2 = 1
                                ),
                                c.not
                            )
                    }
                }
            }
            else -> { // ROOM_MODE_ON_OBJECT → roomExists
                val rel = c.objRel
                val needsObject = rel == REL_ON || rel == REL_NEAR
                if (needsObject && c.objectType == 0) return null
                val b = MurdokuClue(
                    suspect, MurdokuClueType.ROOM_EXISTS,
                    other = if (c.roomTarget == TARGET_PERSON) c.other else 0,
                    other2 = if (c.roomTarget == TARGET_ATTR && c.attribute != ATTR_ANY) c.attribute else 0,
                    value = if (c.roomTarget == TARGET_ATTR) attrValueOf(c) else 0,
                    value2 = rel,
                    value3 = if (needsObject) c.objectType else 0
                )
                return negate(suspect, b, c.not)
            }
        }
        CondKind.ALONE_WITH -> {
            if (c.other == 0) return null
            if (c.attribute == ATTR_ANY) return null
            negate(
                suspect,
                MurdokuClue(
                    suspect, MurdokuClueType.ALONE_WITH,
                    other = c.other, other2 = c.attribute, value = attrValueOf(c),
                    value2 = c.extraCount.coerceAtLeast(0),
                    value3 = if (c.aloneDir in 0..3) c.aloneDir + 1 else 0
                ),
                c.not
            )
        }
        CondKind.ON_OBJECT -> {
            if (c.objectType == 0) return null
            val b = if (c.unique) MurdokuClue(suspect, MurdokuClueType.ALONE_ON_OBJECT, other = c.objectType)
            else MurdokuClue(suspect, MurdokuClueType.ON_OBJECT, other = c.objectType)
            return if (c.not && !c.unique) MurdokuClue(suspect, MurdokuClueType.NOT_ON_OBJECT, other = c.objectType)
            else negate(suspect, b, c.not)
        }
        CondKind.NEAR_OBJECT -> {
            val objs = if (c.objectTypes.isNotEmpty()) c.objectTypes else listOf(c.objectType)
            if (objs.isEmpty() || objs.any { it == 0 }) return null
            return when {
                objs.size == 1 && c.unique ->
                    negate(suspect, MurdokuClue(suspect, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, other = objs[0]), c.not)
                objs.size == 1 ->
                    if (c.not) MurdokuClue(suspect, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, other = objs[0])
                    else MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = objs[0])
                else ->
                    if (c.not) MurdokuClue(suspect, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, other = objs[0], types = objs)
                    else MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = objs[0], types = objs)
            }
        }
        CondKind.SAME_OBJECT -> {
            if (c.objectType == 0) return null
            negate(
                suspect,
                MurdokuClue(
                    suspect, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS,
                    other = if (c.objTarget == OBJ_TARGET_PERSON) c.other else 0,
                    value = c.objectType,
                    other2 = if (c.objTarget == OBJ_TARGET_ATTR && c.attribute != ATTR_ANY) c.attribute else 0,
                    value2 = if (c.objTarget == OBJ_TARGET_ATTR) attrValueOf(c) else 0,
                    value3 = if (c.objDir in 0..7) c.objDir + 1 else 0
                ),
                c.not
            )
        }
        CondKind.SAME_LINE_AS_OBJECT -> {
            if (c.objectType == 0) return null
            val b = MurdokuClue(suspect, MurdokuClueType.SAME_LINE_AS_OBJECT, other = c.objectType, value = c.line, other2 = c.roomRel)
            return if (c.not) MurdokuClue(suspect, MurdokuClueType.NOT_SAME_LINE_AS_OBJECT, other = c.objectType, value = c.line, other2 = c.roomRel) else b
        }
        CondKind.INOUT -> {
            val b = when {
                c.side == 1 && c.unique -> MurdokuClue(suspect, MurdokuClueType.UNIQUE_OUTSIDE)
                c.side == 1 -> MurdokuClue(suspect, MurdokuClueType.OUTSIDE)
                c.unique -> MurdokuClue(suspect, MurdokuClueType.UNIQUE_INSIDE)
                else -> MurdokuClue(suspect, MurdokuClueType.INSIDE)
            }
            return negate(suspect, b, c.not)
        }
        CondKind.PORTAL -> {
            val b = when {
                c.portal == 1 && c.unique -> MurdokuClue(suspect, MurdokuClueType.UNIQUE_NEAR_DOOR)
                c.portal == 1 -> MurdokuClue(suspect, MurdokuClueType.NEAR_DOOR)
                c.unique -> MurdokuClue(suspect, MurdokuClueType.UNIQUE_NEAR_WINDOW)
                else -> MurdokuClue(suspect, MurdokuClueType.NEAR_WINDOW)
            }
            return negate(suspect, b, c.not)
        }
        CondKind.LINE ->
            if (c.axis == 1) negate(suspect, MurdokuClue(suspect, MurdokuClueType.IN_COL, value = c.lineIndex), c.not)
            else negate(suspect, MurdokuClue(suspect, MurdokuClueType.IN_ROW, value = c.lineIndex), c.not)
        CondKind.BOARD_POS -> {
            val b = if (c.pos == 1) MurdokuClue(suspect, MurdokuClueType.EDGE) else MurdokuClue(suspect, MurdokuClueType.CORNER)
            return if (c.not && c.pos != 1) MurdokuClue(suspect, MurdokuClueType.NOT_CORNER)
            else negate(suspect, b, c.not)
        }
        CondKind.DIRECTION -> when (c.dirTarget) {
            DIR_TARGET_OBJECT -> {
                if (c.objectType == 0) return null
                negate(
                    suspect,
                    MurdokuClue(
                        suspect, MurdokuClueType.DIRECTION_FROM_OBJECT, other = c.objectType, value = c.dir,
                        other2 = c.roomRel,
                        value2 = if (c.quantifier == QUANT_ALL) 1 else 0,
                        value3 = if (c.at >= 0) c.at + 1 else 0
                    ),
                    c.not
                )
            }
            DIR_TARGET_ATTR -> {
                if (c.attribute == ATTR_ANY) return null
                negate(
                    suspect,
                    MurdokuClue(
                        suspect, MurdokuClueType.DIRECTION_FROM_ATTR, other = c.attribute, value = attrValueOf(c),
                        value2 = c.dir, other2 = if (c.quantifier == QUANT_ALL) 1 else 0
                    ),
                    c.not
                )
            }
            else -> {
                if (c.other == 0 || c.dir !in 0..7) return null
                negate(suspect, MurdokuClue(suspect, DIR_PERSON_TYPES[c.dir], other = c.other), c.not)
            }
        }
        CondKind.OFFSET -> {
            if (c.other == 0 || c.dir !in 0..3) return null
            val d = c.dist.coerceAtLeast(1)
            val b = when (c.dir) {
                0 -> MurdokuClue(suspect, MurdokuClueType.EXACT_ROW_OFFSET, other = c.other, value = -d)
                2 -> MurdokuClue(suspect, MurdokuClueType.EXACT_ROW_OFFSET, other = c.other, value = d)
                3 -> MurdokuClue(suspect, MurdokuClueType.EXACT_COL_OFFSET, other = c.other, value = -d)
                else -> MurdokuClue(suspect, MurdokuClueType.EXACT_COL_OFFSET, other = c.other, value = d)
            }
            return negate(suspect, b, c.not)
        }
        CondKind.INSIDE_XOR -> {
            if (c.other == 0) return null
            negate(suspect, MurdokuClue(suspect, MurdokuClueType.INSIDE_XOR, other = c.other), c.not)
        }
    }
    return base
}

/** Eine Gruppe in die Clue-Liste eines Verdächtigen umwandeln (0 oder 1 Eintrag). */
fun groupToClues(group: ClueGroup, suspect: Int): List<MurdokuClue> {
    val parts = group.conditions.mapNotNull { condToClue(it, suspect) }
    if (parts.isEmpty()) return emptyList()
    if (parts.size == 1) return listOf(parts[0])
    return listOf(
        MurdokuClue(
            suspect,
            if (group.connector == Connector.OR) MurdokuClueType.ANY_OF else MurdokuClueType.AND_OF,
            alternatives = parts
        )
    )
}

/** Inverse von [condToClue] – null, wenn die flache Form den Clue nicht darstellen kann. */
fun clueToCond(clue: MurdokuClue): Condition? {
    var not = false
    var c = clue
    if (c.type == MurdokuClueType.NOT_OF) {
        not = true
        c = c.alternatives.firstOrNull() ?: return null
    }
    fun base(kind: CondKind, extra: Condition.() -> Unit = {}): Condition =
        Condition(kind = kind, not = not).apply(extra)
    return when (c.type) {
        MurdokuClueType.IN_AREA -> base(CondKind.ROOM) {
            roomMode = ROOM_MODE_IN; room = c.other
            if (c.value2 == 0) { alone = true; not = false }
            else if (c.value2 == 1) { alone = true; not = true }
        }
        MurdokuClueType.NOT_IN_AREA -> base(CondKind.ROOM) { roomMode = ROOM_MODE_IN; room = c.other; not = true }
        MurdokuClueType.ALONE_IN_AREA -> base(CondKind.ROOM) { roomMode = ROOM_MODE_ALONE }
        MurdokuClueType.NOT_ALONE -> base(CondKind.ROOM) { roomMode = ROOM_MODE_ALONE; not = true }
        MurdokuClueType.SAME_AREA_AS -> base(CondKind.ROOM) { roomMode = ROOM_MODE_WITH; roomTarget = TARGET_PERSON; other = c.other }
        MurdokuClueType.ALONE_IN_AREA_WITH -> base(CondKind.ROOM) { roomMode = ROOM_MODE_WITH; roomTarget = TARGET_PERSON; other = c.other; alone = true }
        MurdokuClueType.SAME_AREA_AS_OBJECT -> base(CondKind.ROOM) { roomMode = ROOM_MODE_WITH; roomTarget = TARGET_OBJECT; objectType = c.other; alone = c.value2 == 1 }
        MurdokuClueType.NOT_SAME_AREA_AS_OBJECT -> base(CondKind.ROOM) { roomMode = ROOM_MODE_WITH; roomTarget = TARGET_OBJECT; objectType = c.other; not = true }
        MurdokuClueType.ROOM_ATTRIBUTE -> base(CondKind.ROOM) {
            roomMode = ROOM_MODE_WITH; roomTarget = TARGET_ATTR
            attribute = c.other; attrValue = c.value
            when (c.value2) {
                0 -> quantifier = QUANT_NONE
                3 -> { quantifier = QUANT_SOME; exact = true; count = c.value3.coerceAtLeast(1) }
                1 -> { quantifier = QUANT_SOME; count = c.value3.coerceAtLeast(1) }
                else -> quantifier = QUANT_ALL
            }
        }
        MurdokuClueType.ROOM_COMPANION -> base(CondKind.ROOM) {
            roomMode = ROOM_MODE_WITH; roomTarget = TARGET_ATTR; alone = true
            quantifier = QUANT_SOME; count = c.value2.coerceAtLeast(1)
            attribute = c.other; attrValue = c.value
        }
        MurdokuClueType.ROOM_EXISTS -> base(CondKind.ROOM) {
            roomMode = ROOM_MODE_ON_OBJECT
            roomTarget = if (c.other != 0) TARGET_PERSON else if (c.other2 != 0) TARGET_ATTR else TARGET_ANYONE
            other = c.other; attribute = if (c.other2 != 0) c.other2 else ATTR_ANY; attrValue = c.value
            objRel = c.value2; objectType = c.value3
        }
        MurdokuClueType.ALONE_WITH -> base(CondKind.ALONE_WITH) {
            other = c.other; attribute = c.other2; attrValue = c.value
            extraCount = c.value2; aloneDir = if (c.value3 > 0) c.value3 - 1 else -1
        }
        MurdokuClueType.ON_OBJECT -> base(CondKind.ON_OBJECT) { objectType = c.other }
        MurdokuClueType.ALONE_ON_OBJECT -> base(CondKind.ON_OBJECT) { objectType = c.other; unique = true }
        MurdokuClueType.NOT_ON_OBJECT -> base(CondKind.ON_OBJECT) { objectType = c.other; not = true }
        MurdokuClueType.NEXT_TO_OBJECT_TYPE -> base(CondKind.NEAR_OBJECT) {
            objectTypes = if (c.types.isNotEmpty()) c.types else listOf(c.other)
            objectType = c.other
        }
        MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE -> base(CondKind.NEAR_OBJECT) { objectTypes = listOf(c.other); objectType = c.other; unique = true }
        MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE -> base(CondKind.NEAR_OBJECT) {
            objectTypes = if (c.types.isNotEmpty()) c.types else listOf(c.other); objectType = c.other; not = true
        }
        MurdokuClueType.NEXT_TO_SAME_OBJECT_AS -> base(CondKind.SAME_OBJECT) {
            objectType = c.value
            objTarget = if (c.other != 0) OBJ_TARGET_PERSON else if (c.other2 != 0) OBJ_TARGET_ATTR else OBJ_TARGET_ANY
            other = c.other; attribute = if (c.other2 != 0) c.other2 else ATTR_ANY; attrValue = c.value2
            objDir = if (c.value3 > 0) c.value3 - 1 else -1
        }
        MurdokuClueType.SAME_LINE_AS_OBJECT -> base(CondKind.SAME_LINE_AS_OBJECT) { objectType = c.other; line = c.value; roomRel = c.other2 }
        MurdokuClueType.NOT_SAME_LINE_AS_OBJECT -> base(CondKind.SAME_LINE_AS_OBJECT) { objectType = c.other; line = c.value; roomRel = c.other2; not = true }
        MurdokuClueType.INSIDE -> base(CondKind.INOUT) { side = 0 }
        MurdokuClueType.OUTSIDE -> base(CondKind.INOUT) { side = 1 }
        MurdokuClueType.UNIQUE_INSIDE -> base(CondKind.INOUT) { side = 0; unique = true }
        MurdokuClueType.UNIQUE_OUTSIDE -> base(CondKind.INOUT) { side = 1; unique = true }
        MurdokuClueType.INSIDE_XOR -> base(CondKind.INSIDE_XOR) { other = c.other }
        MurdokuClueType.NEAR_WINDOW -> base(CondKind.PORTAL) { portal = 0 }
        MurdokuClueType.UNIQUE_NEAR_WINDOW -> base(CondKind.PORTAL) { portal = 0; unique = true }
        MurdokuClueType.NEAR_DOOR -> base(CondKind.PORTAL) { portal = 1 }
        MurdokuClueType.UNIQUE_NEAR_DOOR -> base(CondKind.PORTAL) { portal = 1; unique = true }
        MurdokuClueType.IN_ROW -> base(CondKind.LINE) { axis = 0; lineIndex = c.value }
        MurdokuClueType.IN_COL -> base(CondKind.LINE) { axis = 1; lineIndex = c.value }
        MurdokuClueType.CORNER -> base(CondKind.BOARD_POS) { pos = 0 }
        MurdokuClueType.NOT_CORNER -> base(CondKind.BOARD_POS) { pos = 0; not = true }
        MurdokuClueType.EDGE -> base(CondKind.BOARD_POS) { pos = 1 }
        MurdokuClueType.NORTH_OF, MurdokuClueType.EAST_OF, MurdokuClueType.SOUTH_OF, MurdokuClueType.WEST_OF,
        MurdokuClueType.NE_OF, MurdokuClueType.SE_OF, MurdokuClueType.SW_OF, MurdokuClueType.NW_OF ->
            base(CondKind.DIRECTION) { dirTarget = DIR_TARGET_PERSON; dir = DIR_PERSON_TYPES.indexOf(c.type); other = c.other }
        MurdokuClueType.DIRECTION_FROM_OBJECT -> base(CondKind.DIRECTION) {
            dirTarget = DIR_TARGET_OBJECT; objectType = c.other; dir = c.value; roomRel = c.other2
            quantifier = if (c.value2 == 1) QUANT_ALL else QUANT_SOME
            at = if (c.value3 > 0) c.value3 - 1 else -1
        }
        MurdokuClueType.DIRECTION_FROM_ATTR -> base(CondKind.DIRECTION) {
            dirTarget = DIR_TARGET_ATTR; attribute = c.other; attrValue = c.value; dir = c.value2
            quantifier = if (c.other2 == 1) QUANT_ALL else QUANT_SOME
        }
        MurdokuClueType.EXACT_ROW_OFFSET -> base(CondKind.OFFSET) {
            other = c.other; dir = if (c.value < 0) 0 else 2; dist = kotlin.math.abs(c.value).coerceAtLeast(1)
        }
        MurdokuClueType.EXACT_COL_OFFSET -> base(CondKind.OFFSET) {
            other = c.other; dir = if (c.value < 0) 3 else 1; dist = kotlin.math.abs(c.value).coerceAtLeast(1)
        }
        else -> null
    }
}

/** Eine Clue-Liste zurück in eine Builder-Gruppe (Referenz: cluesToGroup). */
fun cluesToGroup(clues: List<MurdokuClue>): ClueGroup {
    if (clues.isEmpty()) return ClueGroup()
    val top = clues[0]
    if (top.type == MurdokuClueType.AND_OF || top.type == MurdokuClueType.ANY_OF) {
        val conds = top.alternatives.mapNotNull { clueToCond(it) }
        return ClueGroup(
            connector = if (top.type == MurdokuClueType.ANY_OF) Connector.OR else Connector.AND,
            conditions = conds
        )
    }
    val one = clueToCond(top) ?: return ClueGroup()
    return ClueGroup(connector = Connector.AND, conditions = listOf(one))
}

/** Kontext für Vorgabewerte einer neuen Bedingung. */
data class CondContext(
    val rooms: List<Int>,
    val objects: List<Int>,
    val others: List<Int>,   // andere Personen-IDs
    val hasWindows: Boolean = true,
    val hasDoors: Boolean = true
)

/** Frische Bedingung mit sinnvollen Vorgaben (Referenz: defaultCondition). */
fun defaultCondition(kind: CondKind, ctx: CondContext): Condition {
    val occupiable = occupiableObjectTypes()
    val obj = ctx.objects.firstOrNull { it in occupiable } ?: ctx.objects.firstOrNull() ?: 0
    return Condition(
        kind = kind,
        room = ctx.rooms.firstOrNull() ?: 0,
        objectType = if (kind == CondKind.ON_OBJECT || kind == CondKind.ROOM) obj else (ctx.objects.firstOrNull() ?: 0),
        objectTypes = if (kind == CondKind.NEAR_OBJECT) listOfNotNull(ctx.objects.firstOrNull()) else emptyList(),
        other = ctx.others.firstOrNull() ?: 0,
        portal = if (!ctx.hasWindows && ctx.hasDoors) 1 else 0
    )
}
