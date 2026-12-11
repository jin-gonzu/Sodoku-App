package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.MurdokuInstances
import de.example.sudoku.model.MurdokuClue

/**
 * Geteilte Bausteine der Clue-Semantik (Issue #58): Nur über [CluePredicate]-
 * Implementierungen nutzbar – eine zweite Auswertungsstelle gibt es nicht.
 */
internal object ClueSemantics {

    /** Offene Zellen für den Verdächtigen: frei oder seine eigene aktuelle Zelle. */
    fun openCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
        (0 until ctx.values.size).filterTo(HashSet()) { ctx.values[it] == 0 || ctx.values[it] == clue.suspect }

    /** Alle platzierten Personen in einem Gebiet. */
    fun personsInRegion(values: IntArray, regions: IntArray, region: Int): List<Int> =
        (0 until values.size).mapNotNull { if (regions[it] == region) values[it].takeIf { it != 0 } else null }

    /** Alle platzierten Personen auf Zellen mit Objekttyp [type] (Top- oder Boden-Ebene). */
    fun personsOnObjectType(values: IntArray, objects: IntArray, type: Int, ground: IntArray = IntArray(0)): List<Int> =
        (0 until values.size).mapNotNull {
            if (objects.getOrElse(it) { 0 } == type || ground.getOrElse(it) { 0 } == type)
                values[it].takeIf { it != 0 } else null
        }

    /**
     * NEXT_TO_OBJECT_TYPE: Neben der Zelle [cell] liegt (orthogonal, dasselbe Gebiet)
     * ein Objekt, dessen Typ in {clue.other, clue.value} ist (value 0 = nur other).
     */
    fun nextToObjectType(cell: Int, clue: MurdokuClue, width: Int, height: Int, regions: IntArray, objects: IntArray, ground: IntArray = IntArray(0)): Boolean =
        (clue.types.isNotEmpty() && clue.types.any { besideObjectOfType(cell, it, width, height, regions, objects, ground) }) ||
            besideObjectOfType(cell, clue.other, width, height, regions, objects, ground) ||
            (clue.value != 0 && besideObjectOfType(cell, clue.value, width, height, regions, objects, ground))

    /**
     * „Neben einem Objekt des Typs [type]“ (Referenz: Board.cellsNearObject):
     * orthogonale Nachbarschaft zu einer gleichartigen Objektzelle im selben
     * Gebiet – die Person darf dabei NICHT selbst auf einem gleichartigen
     * Objekt stehen („on the object ⇒ not beside it“).
     */
    fun besideObjectOfType(cell: Int, type: Int, width: Int, height: Int, regions: IntArray, objects: IntArray, ground: IntArray = IntArray(0)): Boolean =
        objects.getOrElse(cell) { 0 } != type && ground.getOrElse(cell) { 0 } != type &&
            MurdokuGeometry.neighbors(cell, width, height).any { nb ->
                (objects.getOrElse(nb) { 0 } == type || ground.getOrElse(nb) { 0 } == type) &&
                    regions[nb] == regions[cell]
            }

    /** Alle platzierten Personen, deren Zelle neben einem Objekt des Clue-Typs liegt. */
    fun personsNextToObjectType(
        values: IntArray,
        objects: IntArray,
        clue: MurdokuClue,
        width: Int,
        height: Int,
        regions: IntArray,
        ground: IntArray = IntArray(0)
    ): List<Int> =
        (0 until values.size).mapNotNull { c ->
            val p = values[c]
            if (p != 0 && nextToObjectType(c, clue, width, height, regions, objects, ground)) p else null
        }

    /**
     * „Neben jedem Objekt des Typs“ (Universal-Clue): Die Zelle [cell] liegt neben
     * JEDER Zelle mit Objekttyp [type]. Ohne Instanz des Typs nicht erfüllt.
     */
    fun besideEveryObjectOfType(cell: Int, type: Int, width: Int, regions: IntArray, objects: IntArray, ground: IntArray = IntArray(0)): Boolean =
        (0 until objects.size).any { objects[it] == type || ground.getOrElse(it) { 0 } == type } &&
            (0 until objects.size).all {
                objects[it] != type && ground.getOrElse(it) { 0 } != type || MurdokuGeometry.beside(cell, it, width, regions)
            }

    /**
     * „Neben demselben Objekt“ (Instanz-Semantik, Issue #60): Es gibt eine Instanz
     * des Typs [type], neben der BOTH [cellA] und [cellB] stehen.
     */
    fun besideSameInstanceOf(
        cellA: Int,
        cellB: Int,
        type: Int,
        width: Int,
        height: Int,
        regions: IntArray,
        objects: IntArray,
        ground: IntArray = IntArray(0)
    ): Boolean {
        val instances = MurdokuInstances.instancesOf(objects, width, height, regions, ground)
        val besideA = MurdokuInstances.instancesBeside(cellA, objects, instances, width, regions, type, ground)
        if (besideA.isEmpty()) return false
        val besideB = MurdokuInstances.instancesBeside(cellB, objects, instances, width, regions, type, ground)
        return besideA.any { it in besideB }
    }
}
