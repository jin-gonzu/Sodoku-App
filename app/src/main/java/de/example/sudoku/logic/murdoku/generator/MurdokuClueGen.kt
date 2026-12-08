package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.MurdokuInstances
import de.example.sudoku.logic.murdoku.rules.ClueFamilies
import de.example.sudoku.logic.murdoku.rules.ClueFamily
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuObject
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
        // Objekt-Clues – ausschliesslich TYBASIERT wie im Referenzprojekt
        // (candidatesFor: onObject, nearObject, nearObjectAny, sameLineAsObject,
        // directionFromObject). Niemals Koordinaten-Anker: Die Referenz lehnt
        // „(Z7/S6)“-Kachel-Anker ausdruecklich ab (Generator.ts: „a repeated
        // object would need a (Z7/S6) anchor coordinate, which reads badly“) –
        // NEXT_TO_OBJECT (Zell-Index) und NEXT_TO_OBJECT_AT (Anker mit Koordinate)
        // werden daher nicht mehr angeboten.
        if (objects.size == size * size) {
            val typeCount = HashMap<Int, Int>()
            for (t in objects) if (t != 0) typeCount[t] = (typeCount[t] ?: 0) + 1
            val myType = objects[cell]
            if (myType != 0) {
                raw += MurdokuClue(suspect, MurdokuClueType.ON_OBJECT, other = myType)
                raw += MurdokuClue(suspect, MurdokuClueType.ALONE_ON_OBJECT, other = myType)
            }
            // neben: Typ-Menge statt Zell-Schleife (nearObject je Typ, nicht je Kachel)
            val nearTypes = sortedSetOf<Int>()
            for (oc in 0 until size * size) {
                val t = objects[oc]
                if (t == 0) continue
                // „nicht auf X“ nur fuer begehbare Typen (Referenz: standableTypes –
                // nicht begehbare Objekte sind nie besetzt, der Clue waere leer).
                if (myType != t && MurdokuObject.entries[t - 1].walkable) {
                    raw += MurdokuClue(suspect, MurdokuClueType.NOT_ON_OBJECT, other = t)
                }
                if (MurdokuGeometry.beside(cell, oc, size, regions)) nearTypes.add(t)
                else raw += MurdokuClue(suspect, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, other = t)
            }
            for (t in nearTypes) {
                raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = t)
                raw += MurdokuClue(suspect, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, other = t)
            }
            // nearObjectAny: Paare nebenstehender Typen (Referenz bietet jedes
            // Paar an; die volle Menge entfaellt – unser Praedikat kennt zwei Typen).
            val nearList = nearTypes.toList()
            for (i in nearList.indices) {
                for (j in i + 1 until nearList.size) {
                    raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = nearList[i], value = nearList[j])
                }
            }
            // sameRoomAsObject (Referenz): Gebiet des Verdaechtigen enthaelt den Typ;
            // alone-Variante nur, wenn sonst niemand (Opfer eingeschlossen) im Gebiet steht.
            // Negation fuer jeden Typ, der auf dem Brett vorkommt, aber NICHT im eigenen Gebiet.
            val roomTypes = sortedSetOf<Int>()
            val boardTypes = sortedSetOf<Int>()
            for (i in 0 until size * size) {
                val t = objects[i]
                if (t == 0) continue
                boardTypes.add(t)
                if (regions[i] == myRegion) roomTypes.add(t)
            }
            val aloneInRoom = countInRegion(solution, regions, size, myRegion) == 1
            for (t in roomTypes) {
                raw += MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS_OBJECT, other = t)
                if (aloneInRoom) raw += MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS_OBJECT, other = t, value2 = 1)
            }
            for (t in boardTypes) {
                if (t !in roomTypes) raw += MurdokuClue(suspect, MurdokuClueType.NOT_SAME_AREA_AS_OBJECT, other = t)
            }
            // sameLineAsObject + directionFromObject (Referenz) – degenerierte
            // Formen aussortieren: Eine Kandidatenmenge in EINER Zeile oder Spalte
            // ist ein getarnter Zeilen-/Spalten-Clue (Referenz: collapsesToLine).
            val victimCellIdx = solution.indexOf(victimPerson)
            fun collapsesToLine(clue: MurdokuClue): Boolean {
                val cells = MurdokuClueEval.candidateCells(
                    clue, solution, size, regions, victimCellIdx, objects,
                    personCell = null, victimPerson = victimPerson
                )
                if (cells.isEmpty()) return false
                val rows = cells.mapTo(mutableSetOf()) { MurdokuGeometry.rowOf(it, size) }
                val cols = cells.mapTo(mutableSetOf()) { MurdokuGeometry.colOf(it, size) }
                return rows.size == 1 || cols.size == 1
            }
            for ((t, count) in typeCount) {
                for (line in listOf(1, 2, 3)) {
                    val clue = MurdokuClue(suspect, MurdokuClueType.SAME_LINE_AS_OBJECT, other = t, value = line)
                    if (!collapsesToLine(clue)) raw += clue
                }
                // Negierte Formen (Referenz: not(sameLineAsObject)/not(directionFromObject)) –
                // NUR bei eindeutiger Instanz (Referenz-Regel gegen „(Z/S)“-Anker) und nur,
                // wenn der POSITIVE Clue nicht zu einer Linie kollabiert.
                if (count == 1) {
                    for (line in 1..3) {
                        val inner = MurdokuClue(suspect, MurdokuClueType.SAME_LINE_AS_OBJECT, other = t, value = line)
                        if (!collapsesToLine(inner)) {
                            raw += MurdokuClue(suspect, MurdokuClueType.NOT_SAME_LINE_AS_OBJECT, other = t, value = line)
                        }
                    }
                    for (dir in 0..3) {
                        val inner = MurdokuClue(suspect, MurdokuClueType.DIRECTION_FROM_OBJECT, other = t, value = dir)
                        if (!collapsesToLine(inner)) {
                            raw += MurdokuClue(suspect, MurdokuClueType.NOT_DIRECTION_FROM_OBJECT, other = t, value = dir)
                        }
                    }
                }
                // directionFromObject: EINDEUTIGE Instanz -> „von einem“ (Referenz:
                // ∃, weil ∃≡∀); mehrere Instanzen -> nur die ∀-Form „von jedem“.
                val every = count > 1
                for (dir in 0..3) {
                    val clue = MurdokuClue(
                        suspect, MurdokuClueType.DIRECTION_FROM_OBJECT, other = t, value = dir,
                        value2 = if (every) 1 else 0
                    )
                    if (!collapsesToLine(clue)) raw += clue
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
     * Objektseitig wie die Referenz: onObject, uniqueOnObject, nearObject und
     * deren Negationen – uniqueNearObject (ALONE_NEXT_TO_OBJECT_TYPE) fehlt dort
     * bewusst in der Easy-Menge.
     */
    val EASY_ALLOWED_TYPES: Set<MurdokuClueType> =
        (ClueFamilies.ABSOLUTE_TYPES + ClueFamilies.RELATIONAL_SIMPLE_TYPES - MurdokuClueType.NEXT_TO_SAME_OBJECT_AS) + setOf(
            MurdokuClueType.ON_OBJECT, MurdokuClueType.ALONE_ON_OBJECT,
            MurdokuClueType.NOT_ON_OBJECT,
            MurdokuClueType.NEXT_TO_OBJECT_TYPE,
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
