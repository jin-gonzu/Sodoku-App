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

    /** Referenz HARD_CLUE_TYPES: direction, directionFromAttr, besideSameObject, roomExists, roomCompanion, roomAttribute, sameRoom. */
    val HARD_CLUE_TYPES: Set<MurdokuClueType> =
        RELATIONAL_HARD_TYPES + COMPLEX_TYPES + TRAIT_TYPES + setOf(
            MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, MurdokuClueType.SAME_AREA_AS
        )

    /** true, wenn der Clue-Typ zur harten Komposition gehört. */
    fun isHardClue(type: MurdokuClueType): Boolean = type in HARD_CLUE_TYPES

    /** Anzahl der Verdächtigen mit mindestens einem harten Clue. */
    fun hardClueSuspects(clues: List<MurdokuClue>): Int =
        clues.filter { isHardClue(it.type) }.map { it.suspect }.distinct().size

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
     * Maximale Anzahl Clues derselben Familie im finalen Set. Die Referenz kappt
     * FEINE Familien (1× Zeile/Richtung, 2× je Typ) – unsere Familien sind GROB
     * (5 statt ~20), deshalb ist der Cap hier auf unsere Granularitaet kalibriert:
     * max(3, Verdächtigenzahl) wirkt auf unserer Stufe wie 1–2 auf ihrer.
     * Hart erzwungen ueber die Cap-Reparatur im Generator (Issue #59).
     */
    fun familyCapFor(suspectCount: Int): Int = maxOf(3, suspectCount)

    /** true, wenn keine Familie öfter als [familyCapFor] vorkommt. */
    fun familyCapOk(clues: List<MurdokuClue>, suspectCount: Int): Boolean =
        familyCounts(clues).values.all { it <= familyCapFor(suspectCount) }
}
