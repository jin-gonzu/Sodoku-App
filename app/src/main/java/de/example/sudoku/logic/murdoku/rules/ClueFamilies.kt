package de.example.sudoku.logic.murdoku.rules

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType

/**
 * Single Source of Truth für Clue-Familien und Typ-Gruppen (Konzept §9.1):
 * Clue Generator, Constraint Solver, Human Solver, Hint-System und Validator
 * verwenden alle dieselbe Einteilung.
 */

/** Clue-Familien für die Vielfaltssteuerung. */
enum class ClueFamily {
    ABSOLUTE, RELATIONAL_SIMPLE, RELATIONAL_HARD, COMPLEX, OBJECT, TRAIT
}

internal object ClueFamilies {

    /** Clue-Typen, die keine Objekte benötigen und damit immer verfügbar sind. */
    val ABSOLUTE_TYPES: Set<MurdokuClueType> = setOf(
        MurdokuClueType.IN_ROW, MurdokuClueType.IN_COL,
        MurdokuClueType.TOP_ROW, MurdokuClueType.BOTTOM_ROW,
        MurdokuClueType.FIRST_COL, MurdokuClueType.LAST_COL,
        MurdokuClueType.IN_AREA, MurdokuClueType.NOT_IN_AREA,
        MurdokuClueType.CORNER, MurdokuClueType.EDGE, MurdokuClueType.NOT_CORNER,
        MurdokuClueType.NOT_AREA_OF_VICTIM,
        MurdokuClueType.NOT_IN_ROW_OF_VICTIM, MurdokuClueType.NOT_IN_COL_OF_VICTIM
    )

    val RELATIONAL_SIMPLE_TYPES: Set<MurdokuClueType> = setOf(
        MurdokuClueType.NEXT_TO_VICTIM, MurdokuClueType.NOT_NEXT_TO_VICTIM,
        MurdokuClueType.NEXT_TO, MurdokuClueType.SAME_AREA_AS, MurdokuClueType.DIFF_AREA_FROM,
        MurdokuClueType.ALONE_IN_AREA, MurdokuClueType.ALONE_IN_AREA_WITH,
        MurdokuClueType.NOT_ALONE, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS
    )

    val RELATIONAL_HARD_TYPES: Set<MurdokuClueType> = setOf(
        MurdokuClueType.NORTH_OF, MurdokuClueType.SOUTH_OF,
        MurdokuClueType.EAST_OF, MurdokuClueType.WEST_OF,
        MurdokuClueType.NE_OF, MurdokuClueType.SE_OF,
        MurdokuClueType.SW_OF, MurdokuClueType.NW_OF,
        MurdokuClueType.EXACT_ROW_OFFSET, MurdokuClueType.EXACT_COL_OFFSET,
        MurdokuClueType.SAME_DIAGONAL
    )

    val COMPLEX_TYPES: Set<MurdokuClueType> = setOf(
        MurdokuClueType.COUNT_IN_AREA, MurdokuClueType.ANY_OF,
        MurdokuClueType.NOT_OF, MurdokuClueType.AND_OF
    )

    /** Clue-Typen, die eine Achse exakt festlegen (Zeile oder Spalte) – „Line-Clues“. */
    val LINE_TYPES: Set<MurdokuClueType> = setOf(
        MurdokuClueType.IN_ROW, MurdokuClueType.IN_COL,
        MurdokuClueType.TOP_ROW, MurdokuClueType.BOTTOM_ROW,
        MurdokuClueType.FIRST_COL, MurdokuClueType.LAST_COL
    )

    /** Clue-Typen, die eine Achse exakt pinnen (inkl. exakter Offset relativ zu einer Person). */
    val EXACT_AXIS_TYPES: Set<MurdokuClueType> =
        LINE_TYPES + setOf(MurdokuClueType.EXACT_ROW_OFFSET, MurdokuClueType.EXACT_COL_OFFSET)

    /**
     * Harte Clue-Typen – das Kompositionsziel für HARD/VERY_HARD (analog
     * HARD_CLUE_TYPES im Referenzprojekt): breite relationale/soziale Clues, die
     * der Spieler nur durch Kreuzreferenzieren anderer Personen nutzen kann.
     */
    val TRAIT_TYPES: Set<MurdokuClueType> = setOf(
        MurdokuClueType.DIRECTION_FROM_ATTR, MurdokuClueType.ROOM_ATTRIBUTE,
        MurdokuClueType.ROOM_COMPANION, MurdokuClueType.ALONE_WITH, MurdokuClueType.ROOM_EXISTS
    )

    /**
     * Referenz HARD_CLUE_TYPES (Generator.ts) – EXAKT diese 8 Familien: breite
     * relationale/soziale Clues, die der Spieler nur durch Kreuzreferenzieren
     * ANDERER Personen nutzen kann (direction, directionFromAttr,
     * besideSameObject, roomExists, roomCompanion, roomAttribute, sameRoom,
     * insideXor). Exakte Offsets, ANY_OF/NOT_OF/AND_OF und lokale Zusatztypen
     * sind NICHT hart (wie in der Referenz).
     */
    val HARD_CLUE_TYPES: Set<MurdokuClueType> = setOf(
        MurdokuClueType.NORTH_OF, MurdokuClueType.SOUTH_OF,
        MurdokuClueType.EAST_OF, MurdokuClueType.WEST_OF,
        MurdokuClueType.NE_OF, MurdokuClueType.SE_OF,
        MurdokuClueType.SW_OF, MurdokuClueType.NW_OF,
        MurdokuClueType.DIRECTION_FROM_ATTR,
        MurdokuClueType.NEXT_TO_SAME_OBJECT_AS,
        MurdokuClueType.ROOM_EXISTS,
        MurdokuClueType.ROOM_COMPANION,
        MurdokuClueType.ROOM_ATTRIBUTE,
        MurdokuClueType.SAME_AREA_AS,
        MurdokuClueType.INSIDE_XOR
    )

    /** true, wenn der Clue zur harten Komposition gehört (Referenz: blattbasiert,
     *  ein NOT_OF/AND_OF mit hartem Blatt zaehlt ebenfalls). */
    fun isHardClue(clue: MurdokuClue): Boolean =
        leafTypes(clue).any { it in HARD_CLUE_TYPES }

    /** Anzahl der Verdächtigen mit mindestens einem harten Clue. */
    fun hardClueSuspects(clues: List<MurdokuClue>): Int =
        clues.filter { isHardClue(it) }.map { it.suspect }.distinct().size

    /** Ordnet einen Clue-Typ seiner Familie zu. */
    fun familyOf(type: MurdokuClueType): ClueFamily = when {
        type in ABSOLUTE_TYPES -> ClueFamily.ABSOLUTE
        type in RELATIONAL_SIMPLE_TYPES -> ClueFamily.RELATIONAL_SIMPLE
        type in RELATIONAL_HARD_TYPES -> ClueFamily.RELATIONAL_HARD
        type in COMPLEX_TYPES -> ClueFamily.COMPLEX
        type in TRAIT_TYPES -> ClueFamily.TRAIT
        else -> ClueFamily.OBJECT
    }

    /** Zählt, wie oft jede Familie im Clue-Set vorkommt. */
    fun familyCounts(clues: List<MurdokuClue>): Map<ClueFamily, Int> =
        clues.groupingBy { familyOf(it.type) }.eachCount()

    /**
     * Referenz UNCAPPED_TYPES: jede Instanz liest sich wie ein EIGENER Hinweis
     * (anderes Objekt, anderer Raum, Fenster vs. Tür) – Wiederholungen sind
     * nicht monoton, anders als eine Kette aus "nördlich von …".
     */
    val UNCAPPED_TYPES: Set<MurdokuClueType> = setOf(
        MurdokuClueType.ON_OBJECT, MurdokuClueType.ALONE_ON_OBJECT,
        MurdokuClueType.NEXT_TO_OBJECT_TYPE, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE,
        MurdokuClueType.IN_AREA,
        MurdokuClueType.NEAR_WINDOW, MurdokuClueType.UNIQUE_NEAR_WINDOW,
        MurdokuClueType.NEAR_DOOR, MurdokuClueType.UNIQUE_NEAR_DOOR
    )

    /** Blatt-Typen eines Clues: AND_OF flachklopfen, NOT_OF entpacken (Referenz leafTypes). */
    fun leafTypes(clue: MurdokuClue): List<MurdokuClueType> = when (clue.type) {
        MurdokuClueType.AND_OF -> clue.alternatives.flatMap { leafTypes(it) }
        MurdokuClueType.NOT_OF -> clue.alternatives.flatMap { leafTypes(it) }
        else -> listOf(clue.type)
    }

    /**
     * Referenz cappedFamilies: Zeile/Spalte-Clues fallen auf EINE "line"-Familie,
     * die beiden Richtungs-Clues (Person ODER Merkmal) auf EINE "direction"-Familie
     * (zwei Richtungen – auch vom selben Anker – lesen sich repetitiv).
     */
    fun cappedFamilyOf(type: MurdokuClueType): String = when {
        type in LINE_TYPES -> "line"
        type == MurdokuClueType.NORTH_OF || type == MurdokuClueType.SOUTH_OF ||
            type == MurdokuClueType.EAST_OF || type == MurdokuClueType.WEST_OF ||
            type == MurdokuClueType.NE_OF || type == MurdokuClueType.SE_OF ||
            type == MurdokuClueType.SW_OF || type == MurdokuClueType.NW_OF ||
            type == MurdokuClueType.DIRECTION_FROM_ATTR -> "direction"
        else -> type.name
    }

    /** Referenz familyCap: hoechstens 1 "line" und 1 "direction", sonst 2 je Familie. */
    fun familyCapOf(family: String): Int =
        if (family == "line" || family == "direction") 1 else 2

    /** Feine Familien-Zaehlung ueber die Blatt-Typen (Referenz famCounts). */
    fun fineFamilyCounts(clues: List<MurdokuClue>): Map<String, Int> {
        val m = HashMap<String, Int>()
        for (clue in clues) {
            if (clue.isBoardClue) continue
            for (t in leafTypes(clue)) {
                if (t in UNCAPPED_TYPES) continue
                val fam = cappedFamilyOf(t)
                m[fam] = (m[fam] ?: 0) + 1
            }
        }
        return m
    }

    /** Feiner Vielfalts-Cap: true, wenn keine gekappte Familie ihren Cap reisst. */
    fun familyCapOk(clues: List<MurdokuClue>, suspectCount: Int): Boolean =
        fineFamilyCounts(clues).all { (fam, n) -> n <= familyCapOf(fam) }
}
