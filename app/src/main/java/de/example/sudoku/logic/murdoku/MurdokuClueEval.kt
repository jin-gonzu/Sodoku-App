package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.clues.CluePredicates
import de.example.sudoku.logic.murdoku.clues.EvalContext
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue

/**
 * Zentrale Auswertung aller Murdoku-Clues gegen eine (vollständige oder partielle) Belegung.
 * [holds] prüft eine vollständige Belegung, [violated] nur die definitive Verletzung bei
 * Teilbelegung (für Solver-Pruning und Prüfungen). Räumliche Semantik siehe
 * [de.example.sudoku.model.MurdokuClueType].
 *
 * Issue #58: Die Semantik JEDES Clue-Typs ist genau EINMAL definiert – im zugehörigen
 * [de.example.sudoku.logic.murdoku.clues.CluePredicate]. Diese Klasse ist nur noch der
 * kompatible Einstieg (gleiche Signatur für alle Aufrufer: Solver, Deduction, Prüfung,
 * Generator); sie delegiert an die Registry [CluePredicates].
 */
internal object MurdokuClueEval {

    fun holds(
        clue: MurdokuClue,
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray = IntArray(0),
        personCell: IntArray? = null,
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
        width: Int = size,
        height: Int = size,
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3; leer = keine Boden-Objekte). */
        ground: IntArray = IntArray(0)
    ): Boolean = CluePredicates.of(clue.type).holds(
        clue, EvalContext(values, size, regions, width, height, victimCell, objects, attributes, personCell, victimPerson, features, ground)
    )

    /**
     * true, wenn der Clue angesichts der Teilbelegung definitiv verletzt ist.
     * Ist der Verdächtige noch nicht platziert, kann nichts definitiv verletzt sein.
     * Ist die Bezugsperson noch nicht platziert, ist ein relationaler Clue ebenfalls
     * noch nicht verletzbar.
     */
    fun violated(
        clue: MurdokuClue,
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray = IntArray(0),
        personCell: IntArray? = null,
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
        width: Int = size,
        height: Int = size,
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3; leer = keine Boden-Objekte). */
        ground: IntArray = IntArray(0)
    ): Boolean = CluePredicates.of(clue.type).violated(
        clue, EvalContext(values, size, regions, width, height, victimCell, objects, attributes, personCell, victimPerson, features, ground)
    )

    /**
     * Kandidatenzellen des Verdächtigen: alle Zellen, auf denen eine Trial-Belegung
     * den Clue nicht definitiv verletzt (Issue #58: Kandidatenmengen-Arithmetik für
     * Constraint-Solver und Deduction Engine).
     */
    fun candidateCells(
        clue: MurdokuClue,
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray = IntArray(0),
        personCell: IntArray? = null,
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
        width: Int = size,
        height: Int = size,
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3; leer = keine Boden-Objekte). */
        ground: IntArray = IntArray(0)
    ): Set<Int> = CluePredicates.of(clue.type).candidateCells(
        clue, EvalContext(values, size, regions, width, height, victimCell, objects, attributes, personCell, victimPerson, features, ground)
    )

    /**
     * Person, deren Hinweis verletzt ist (für die Fehlermeldung): immer der Verdächtige
     * des Clues selbst – auch bei "einzige Person"-Clues (ALONE_ON_OBJECT,
     * ALONE_NEXT_TO_OBJECT_TYPE), wo eine andere Person den Verstoss verursacht hat.
     */
    fun offender(
        clue: MurdokuClue,
        values: IntArray,
        size: Int,
        regions: IntArray,
        objects: IntArray = IntArray(0)
    ): Int = clue.suspect
}
