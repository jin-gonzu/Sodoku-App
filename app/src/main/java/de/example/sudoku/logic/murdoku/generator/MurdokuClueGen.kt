package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType

/**
 * Erzeugt und wählt die Hinweise (Clues) eines Murdoku-Levels.
 * Vorgehen: pro Verdächtigem alle Clues, die in der Lösung wahr sind
 * (geprüft mit [MurdokuClueEval.holds]), dann je nach Schwierigkeit
 * einer davon auswählen.
 */
internal object MurdokuClueGen {

    /** Clue-Typen, die keine Objekte benötigen und damit immer verfügbar sind. */
    private val ABSOLUTE_TYPES = listOf(
        MurdokuClueType.IN_ROW, MurdokuClueType.IN_COL,
        MurdokuClueType.TOP_ROW, MurdokuClueType.BOTTOM_ROW,
        MurdokuClueType.FIRST_COL, MurdokuClueType.LAST_COL,
        MurdokuClueType.IN_AREA, MurdokuClueType.NOT_IN_AREA,
        MurdokuClueType.CORNER, MurdokuClueType.EDGE, MurdokuClueType.NOT_CORNER,
        MurdokuClueType.NOT_AREA_OF_VICTIM,
        MurdokuClueType.NOT_IN_ROW_OF_VICTIM, MurdokuClueType.NOT_IN_COL_OF_VICTIM
    )

    private val RELATIONAL_SIMPLE = listOf(
        MurdokuClueType.NEXT_TO_VICTIM, MurdokuClueType.NOT_NEXT_TO_VICTIM,
        MurdokuClueType.NEXT_TO, MurdokuClueType.SAME_AREA_AS, MurdokuClueType.DIFF_AREA_FROM,
        MurdokuClueType.ALONE_IN_AREA, MurdokuClueType.ALONE_IN_AREA_WITH
    )

    private val RELATIONAL_HARD = listOf(
        MurdokuClueType.NORTH_OF, MurdokuClueType.SOUTH_OF,
        MurdokuClueType.EAST_OF, MurdokuClueType.WEST_OF,
        MurdokuClueType.EXACT_ROW_OFFSET, MurdokuClueType.EXACT_COL_OFFSET,
        MurdokuClueType.SAME_DIAGONAL
    )

    private val COMPLEX_TYPES = listOf(
        MurdokuClueType.COUNT_IN_AREA, MurdokuClueType.ANY_OF
    )

    /**
     * Rang pro Clue-Typ fürs Pruning: höher = wird zuerst entfernt.
     * EASY/MEDIUM halten absolute/einfache Clues (werden zuletzt entfernt),
     * HARD/VERY_HARD halten komplexe Clues.
     */
    fun removalRank(difficulty: Difficulty): Map<MurdokuClueType, Int> {
        val (absRank, simpleRank, hardRank, complexRank) = when (difficulty) {
            Difficulty.EASY -> listOf(0, 1, 2, 3)
            Difficulty.MEDIUM -> listOf(0, 1, 2, 3)
            Difficulty.HARD -> listOf(3, 2, 1, 0)
            Difficulty.VERY_HARD -> listOf(3, 2, 1, 0)
        }
        return (ABSOLUTE_TYPES.map { it to absRank } +
            RELATIONAL_SIMPLE.map { it to simpleRank } +
            RELATIONAL_HARD.map { it to hardRank } +
            COMPLEX_TYPES.map { it to complexRank }).toMap()
    }

    /**
     * Alle Clues des Verdächtigen [suspect], die in der Lösung [solution] wahr sind.
     * [solution]: values[cell] = Person (1..size); [victimPerson] ist das Opfer.
     */
    fun candidatesFor(
        suspect: Int,
        solution: IntArray,
        size: Int,
        regions: IntArray,
        victimPerson: Int,
        rng: MurdokuRng
    ): List<MurdokuClue> {
        val cell = solution.indexOf(suspect)
        val victimCell = solution.indexOf(victimPerson)
        if (cell < 0 || victimCell < 0) return emptyList()
        val r = MurdokuGeometry.rowOf(cell, size)
        val c = MurdokuGeometry.colOf(cell, size)
        val rv = MurdokuGeometry.rowOf(victimCell, size)
        val cv = MurdokuGeometry.colOf(victimCell, size)
        val myRegion = regions[cell]

        val raw = mutableListOf<MurdokuClue>()
        // Absolute Clues
        raw += MurdokuClue(suspect, MurdokuClueType.IN_ROW, value = r)
        raw += MurdokuClue(suspect, MurdokuClueType.IN_COL, value = c)
        if (r == 0) raw += MurdokuClue(suspect, MurdokuClueType.TOP_ROW)
        if (r == size - 1) raw += MurdokuClue(suspect, MurdokuClueType.BOTTOM_ROW)
        if (c == 0) raw += MurdokuClue(suspect, MurdokuClueType.FIRST_COL)
        if (c == size - 1) raw += MurdokuClue(suspect, MurdokuClueType.LAST_COL)
        raw += MurdokuClue(suspect, MurdokuClueType.IN_AREA, other = myRegion)
        for (region in regions.distinct()) {
            if (region != myRegion) raw += MurdokuClue(suspect, MurdokuClueType.NOT_IN_AREA, other = region)
        }
        if (MurdokuGeometry.isCorner(cell, size)) raw += MurdokuClue(suspect, MurdokuClueType.CORNER)
        else raw += MurdokuClue(suspect, MurdokuClueType.NOT_CORNER)
        if (MurdokuGeometry.isEdge(cell, size)) raw += MurdokuClue(suspect, MurdokuClueType.EDGE)
        if (myRegion != regions[victimCell]) raw += MurdokuClue(suspect, MurdokuClueType.NOT_AREA_OF_VICTIM)
        if (r != rv) raw += MurdokuClue(suspect, MurdokuClueType.NOT_IN_ROW_OF_VICTIM)
        if (c != cv) raw += MurdokuClue(suspect, MurdokuClueType.NOT_IN_COL_OF_VICTIM)
        if (MurdokuGeometry.beside(cell, victimCell, size, regions)) {
            raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_VICTIM)
        } else {
            raw += MurdokuClue(suspect, MurdokuClueType.NOT_NEXT_TO_VICTIM)
        }
        // Relationale Clues gegen die übrigen Personen
        for (other in 1..size) {
            if (other == suspect || other == victimPerson) continue
            val oc = solution.indexOf(other)
            if (oc < 0) continue
            val or = MurdokuGeometry.rowOf(oc, size)
            val ocCol = MurdokuGeometry.colOf(oc, size)
            if (MurdokuGeometry.beside(cell, oc, size, regions)) raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO, other = other)
            if (regions[cell] == regions[oc]) raw += MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS, other = other)
            else raw += MurdokuClue(suspect, MurdokuClueType.DIFF_AREA_FROM, other = other)
            if (r < or) raw += MurdokuClue(suspect, MurdokuClueType.NORTH_OF, other = other)
            if (r > or) raw += MurdokuClue(suspect, MurdokuClueType.SOUTH_OF, other = other)
            if (c < ocCol) raw += MurdokuClue(suspect, MurdokuClueType.WEST_OF, other = other)
            if (c > ocCol) raw += MurdokuClue(suspect, MurdokuClueType.EAST_OF, other = other)
            raw += MurdokuClue(suspect, MurdokuClueType.EXACT_ROW_OFFSET, other = other, value = r - or)
            raw += MurdokuClue(suspect, MurdokuClueType.EXACT_COL_OFFSET, other = other, value = c - ocCol)
            if (kotlin.math.abs(r - or) == kotlin.math.abs(c - ocCol)) {
                raw += MurdokuClue(suspect, MurdokuClueType.SAME_DIAGONAL, other = other)
            }
            if (regions[cell] == regions[oc] && countInRegion(solution, regions, size, myRegion) == 2) {
                raw += MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA_WITH, other = other)
            }
        }
        if (countInRegion(solution, regions, size, myRegion) == 1) {
            raw += MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA, other = myRegion)
        }
        // Gebiets-Clues: exakte Personenzahl pro Gebiet
        for (region in regions.distinct()) {
            val count = countInRegion(solution, regions, size, region)
            raw += MurdokuClue(suspect, MurdokuClueType.COUNT_IN_AREA, other = region, value = count, value2 = count)
        }

        // Nur Clues behalten, die in der Lösung tatsächlich wahr sind.
        val objects = IntArray(size * size)
        return raw.filter {
            MurdokuClueEval.holds(it, solution, size, regions, victimCell, objects)
        }.let { valid ->
            // ANY_OF-Verknüpfung zweier gültiger Clues (für sehr schwere Level)
            if (valid.size >= 2) {
                val a = rng.pick(valid)
                val b = rng.pick(valid - a)
                valid + MurdokuClue(suspect, MurdokuClueType.ANY_OF, alternatives = listOf(a, b))
            } else valid
        }
    }

    private fun countInRegion(solution: IntArray, regions: IntArray, size: Int, region: Int): Int =
        (1..size).count { p -> solution.indexOf(p).let { it >= 0 && regions[it] == region } }

}
