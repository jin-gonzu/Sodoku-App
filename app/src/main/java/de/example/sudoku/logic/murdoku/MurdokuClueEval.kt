package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType

/**
 * Wertet textuelle Clues gegen eine (vollständige oder partielle) Belegung aus.
 * [holds] prüft eine vollständige Belegung, [violated] nur die definitive
 * Verletzung bei Teilbelegung (für Solver-Pruning).
 */
internal object MurdokuClueEval {

    fun holds(clue: MurdokuClue, values: IntArray, size: Int, regions: IntArray, victimCell: Int): Boolean {
        val cell = values.indexOf(clue.suspect)
        if (cell < 0) return false
        return when (clue.type) {
            MurdokuClueType.IN_ROW -> MurdokuGeometry.rowOf(cell, size) == clue.value
            MurdokuClueType.IN_COL -> MurdokuGeometry.colOf(cell, size) == clue.value
            MurdokuClueType.SAME_AREA_AS -> {
                val o = values.indexOf(clue.other)
                o >= 0 && regions[cell] == regions[o]
            }
            MurdokuClueType.DIFF_AREA_FROM -> {
                val o = values.indexOf(clue.other)
                o >= 0 && regions[cell] != regions[o]
            }
            MurdokuClueType.NOT_AREA_OF_VICTIM -> regions[cell] != regions[victimCell]
            MurdokuClueType.NEXT_TO_VICTIM -> MurdokuGeometry.areAdjacent(cell, victimCell, size)
            MurdokuClueType.NOT_NEXT_TO_VICTIM -> !MurdokuGeometry.areAdjacent(cell, victimCell, size)
            MurdokuClueType.NEXT_TO -> {
                val o = values.indexOf(clue.other)
                o >= 0 && MurdokuGeometry.areAdjacent(cell, o, size)
            }
            MurdokuClueType.NEXT_TO_OBJECT -> MurdokuGeometry.areAdjacent(cell, clue.other, size)
            MurdokuClueType.NOT_IN_ROW_OF_VICTIM ->
                MurdokuGeometry.rowOf(cell, size) != MurdokuGeometry.rowOf(victimCell, size)
            MurdokuClueType.NOT_IN_COL_OF_VICTIM ->
                MurdokuGeometry.colOf(cell, size) != MurdokuGeometry.colOf(victimCell, size)
            MurdokuClueType.CORNER -> MurdokuGeometry.isCorner(cell, size)
            MurdokuClueType.EDGE -> MurdokuGeometry.isEdge(cell, size)
        }
    }

    /**
     * true, wenn der Clue angesichts der Teilbelegung definitiv verletzt ist.
     * Ist der Verdächtige noch nicht platziert, kann nichts definitiv verletzt sein.
     * Ist die Bezugsperson noch nicht platziert, ist ein relationaler Clue ebenfalls
     * noch nicht verletzbar.
     */
    fun violated(clue: MurdokuClue, values: IntArray, size: Int, regions: IntArray, victimCell: Int): Boolean {
        val cell = values.indexOf(clue.suspect)
        if (cell < 0) return false
        return when (clue.type) {
            MurdokuClueType.IN_ROW -> MurdokuGeometry.rowOf(cell, size) != clue.value
            MurdokuClueType.IN_COL -> MurdokuGeometry.colOf(cell, size) != clue.value
            MurdokuClueType.SAME_AREA_AS -> {
                val o = values.indexOf(clue.other)
                o >= 0 && regions[cell] != regions[o]
            }
            MurdokuClueType.DIFF_AREA_FROM -> {
                val o = values.indexOf(clue.other)
                o >= 0 && regions[cell] == regions[o]
            }
            MurdokuClueType.NOT_AREA_OF_VICTIM -> regions[cell] == regions[victimCell]
            MurdokuClueType.NEXT_TO_VICTIM -> !MurdokuGeometry.areAdjacent(cell, victimCell, size)
            MurdokuClueType.NOT_NEXT_TO_VICTIM -> MurdokuGeometry.areAdjacent(cell, victimCell, size)
            MurdokuClueType.NEXT_TO -> {
                val o = values.indexOf(clue.other)
                o >= 0 && !MurdokuGeometry.areAdjacent(cell, o, size)
            }
            MurdokuClueType.NEXT_TO_OBJECT -> !MurdokuGeometry.areAdjacent(cell, clue.other, size)
            MurdokuClueType.NOT_IN_ROW_OF_VICTIM ->
                MurdokuGeometry.rowOf(cell, size) == MurdokuGeometry.rowOf(victimCell, size)
            MurdokuClueType.NOT_IN_COL_OF_VICTIM ->
                MurdokuGeometry.colOf(cell, size) == MurdokuGeometry.colOf(victimCell, size)
            MurdokuClueType.CORNER -> !MurdokuGeometry.isCorner(cell, size)
            MurdokuClueType.EDGE -> !MurdokuGeometry.isEdge(cell, size)
        }
    }
}
