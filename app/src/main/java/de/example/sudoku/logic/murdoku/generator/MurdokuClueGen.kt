package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.MurdokuInstances
import de.example.sudoku.logic.murdoku.rules.ClueFamilies
import de.example.sudoku.logic.murdoku.rules.ClueFamily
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

    // Single Source of Truth für Typ-Gruppen und Familien siehe [ClueFamilies] (Konzept §9.1)
    private val ABSOLUTE_TYPES get() = ClueFamilies.ABSOLUTE_TYPES
    private val RELATIONAL_SIMPLE get() = ClueFamilies.RELATIONAL_SIMPLE_TYPES
    private val RELATIONAL_HARD get() = ClueFamilies.RELATIONAL_HARD_TYPES
    private val COMPLEX_TYPES get() = ClueFamilies.COMPLEX_TYPES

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
        objects: IntArray,
        rng: MurdokuRng
    ): List<MurdokuClue> {
        val cell = solution.indexOf(suspect)
        val victimCell = solution.indexOf(victimPerson)
        if (cell < 0 || victimCell < 0) return emptyList()
        val r = MurdokuGeometry.rowOf(cell, size)
        val c = MurdokuGeometry.colOf(cell, size)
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
        // NOT_IN_ROW_OF_VICTIM / NOT_IN_COL_OF_VICTIM weglassen: wegen „eine Person pro
        // Zeile/Spalte“ steht nie jemand in der Zeile/Spalte des Opfers – der Clue wäre
        // immer wahr und damit inhaltslos.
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
            // „neben demselben Objekt“ (Issue #60): für jeden Typ, neben dessen
            // Instanz BOTH der Verdächtige und die Bezugsperson stehen.
            if (objects.size == size * size) {
                val instances = MurdokuInstances.instancesOf(objects, size)
                val mine = MurdokuInstances.instancesBeside(cell, objects, instances, size, regions)
                val theirs = MurdokuInstances.instancesBeside(oc, objects, instances, size, regions)
                for (id in mine) {
                    if (id !in theirs) continue
                    val t = objects[MurdokuInstances.cellsOf(instances, id).first()]
                    raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = other, value = t)
                }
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
        // Objekt-Clues (NEXT_TO_OBJECT: other = Objekt-Zelle; *_OBJECT_TYPE: other/value = Objekttyp ordinal+1)
        if (objects.size == size * size) {
            // Häufigkeit pro Objekttyp: Anker-/Universal-Clues nur bei mehrfach
            // vorkommendem Typ anbieten (bei einer Instanz wären sie semantisch
            // identisch mit NEXT_TO_OBJECT / NEXT_TO_OBJECT_TYPE – Duplikat-Prädikat).
            val typeCount = HashMap<Int, Int>()
            for (t in objects) if (t != 0) typeCount[t] = (typeCount[t] ?: 0) + 1
            val myType = objects[cell]
            if (myType != 0) {
                raw += MurdokuClue(suspect, MurdokuClueType.ON_OBJECT, other = myType)
                raw += MurdokuClue(suspect, MurdokuClueType.ALONE_ON_OBJECT, other = myType)
            }
            for (oc in 0 until size * size) {
                val t = objects[oc]
                if (t == 0) continue
                if (myType != t) raw += MurdokuClue(suspect, MurdokuClueType.NOT_ON_OBJECT, other = t)
                if (MurdokuGeometry.beside(cell, oc, size, regions)) {
                    raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT, other = oc)
                    raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = t)
                    raw += MurdokuClue(suspect, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, other = t)
                    // Anker-Clue: konkretes Objekt mit sichtbarer Koordinate (nur wenn
                    // der Typ mehrfach vorkommt – sonst identisch mit NEXT_TO_OBJECT).
                    if ((typeCount[t] ?: 0) > 1) {
                        raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_AT, other = oc)
                    }
                } else {
                    raw += MurdokuClue(suspect, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, other = t)
                }
            }
            // Universal-Clue: neben JEDER Instanz des Typs (Schnittmenge) – nur wenn
            // der Typ mehrfach vorkommt, sonst identisch mit NEXT_TO_OBJECT_TYPE.
            for ((t, count) in typeCount) {
                if (count < 2) continue
                val besideAll = (0 until size * size).all {
                    objects[it] != t || MurdokuGeometry.beside(cell, it, size, regions)
                }
                if (besideAll) raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_EVERY_OBJECT, other = t)
            }
            // Objektzahl pro Gebiet: other = Gebiet, value = Objekttyp, value2 = Mindestanzahl
            for (region in regions.distinct()) {
                for (t in objects.distinct()) {
                    if (t == 0) continue
                    val count = (0 until size * size).count { regions[it] == region && objects[it] == t }
                    if (count > 0) {
                        raw += MurdokuClue(suspect, MurdokuClueType.COUNT_OBJECT_IN_AREA, other = region, value = t, value2 = count)
                    }
                }
            }
        }

        // Nur Clues behalten, die in der Lösung tatsächlich wahr sind.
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

    /** Clue-Typen, die eine Achse exakt festlegen (Zeile oder Spalte) – „Line-Clues“. */
    val LINE_TYPES: Set<MurdokuClueType> get() = ClueFamilies.LINE_TYPES

    /** Clue-Typen, die eine Achse exakt pinnen (inkl. exakter Offset relativ zu einer Person). */
    val EXACT_AXIS_TYPES: Set<MurdokuClueType> get() = ClueFamilies.EXACT_AXIS_TYPES

    /**
     * Easy-Palette (analog EASY_ALLOWED_TYPES im Referenzprojekt): einfache,
     * für sich allein verständliche Clue-Typen – keine Richtungs-Offsets, keine
     * Diagonalen, keine Gebiets-Zählungen, keine ANY_OF-Verknüpfungen.
     */
    val EASY_ALLOWED_TYPES: Set<MurdokuClueType> =
        ClueFamilies.ABSOLUTE_TYPES + ClueFamilies.RELATIONAL_SIMPLE_TYPES + setOf(
            MurdokuClueType.ON_OBJECT, MurdokuClueType.ALONE_ON_OBJECT,
            MurdokuClueType.NOT_ON_OBJECT,
            MurdokuClueType.NEXT_TO_OBJECT_TYPE, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE,
            MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE
        )

    /**
     * Maximale Anzahl Clues derselben Familie im finalen Set (weich – wird per Score
     * bestraft, nicht hart erzwungen). Mindestens 3, damit kleine Level genug Clues
     * verteilen können; bei vielen Suspects entsprechend höher.
     */
    fun familyCapFor(suspectCount: Int): Int = ClueFamilies.familyCapFor(suspectCount)

    /** Ordnet einen Clue-Typ seiner Familie zu. */
    fun familyOf(type: MurdokuClueType): ClueFamily = ClueFamilies.familyOf(type)

    /** Zählt, wie oft jede Familie im Clue-Set vorkommt. */
    fun familyCounts(clues: List<MurdokuClue>): Map<ClueFamily, Int> = ClueFamilies.familyCounts(clues)

    /** true, wenn keine Familie öfter als [familyCapFor] vorkommt. */
    fun familyCapOk(clues: List<MurdokuClue>, suspectCount: Int): Boolean =
        ClueFamilies.familyCapOk(clues, suspectCount)

}
