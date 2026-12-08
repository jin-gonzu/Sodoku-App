package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
/**
 * CSP-Backtracking-Solver für Murdoku: platziert size Personen so, dass jede Zeile
 * und jede Spalte genau eine Person enthält, die Vorgaben (givens) respektiert,
 * blockierte Objekt-Felder meidet und alle Clues erfüllt. Zählt Lösungen bis zu einem Limit.
 *
 * Strategie: Domänen pro Person aus den absoluten Clues vorfiltern, dann Personen
 * per MRV (wenigste verbleibende Kandidaten) belegen und nach jeder Belegung alle
 * Clues per zentraler Auswertung ([MurdokuClueEval.violated]) prüfen.
 */
internal class MurdokuSolver(
    val size: Int,
    val regions: IntArray,
    val victimCell: Int,
    val givens: IntArray,
    val clues: List<MurdokuClue>,
    objects: IntArray = IntArray(0),
    walkable: Set<Int> = emptySet(),
    /**
     * Bewegliches Opfer (Issue #57): victimPerson > 0 behandelt das Opfer wie eine
     * normale Person – opfer-relative Clues werden gegen die aktuelle Opferzelle
     * ausgewertet, ihre absoluten Varianten nicht mehr vorbefiltert, und jede
     * vollständige Belegung muss „genau ein Verdächtiger im Opfer-Raum“ erfüllen
     * ([MurdokuRules.culprit] >= 0). victimPerson = 0 = altes Fix-Modell: das Opfer
     * liegt über [givens] fest auf [victimCell].
     */
    val victimPerson: Int = 0
) {
    var nodeLimit: Long = 1_000_000L
    var aborted: Boolean = false
        private set
    private var nodes = 0L

    private val objects: IntArray = if (objects.size == size * size) objects else IntArray(size * size)
    private val blocked: BooleanArray = BooleanArray(size * size) { i ->
        this.objects[i] != 0 && i !in walkable
    }
    private val values = IntArray(size * size)
    private val personCell = IntArray(size + 1) { -1 }
    private val rowUsed = BooleanArray(size)
    private val colUsed = BooleanArray(size)
    private val personGivenRow = IntArray(size + 1) { -1 }
    private val personGivenCol = IntArray(size + 1) { -1 }
    /** Basis-Domäne pro Person (1..size): durch absolute Clues und Vorgaben eingeschränkte Zellen. */
    private val baseDomain: List<IntArray>

    init {
        for (i in givens.indices) {
            val p = givens[i]
            if (p != 0) {
                personGivenRow[p] = i / size
                personGivenCol[p] = i % size
            }
        }
        baseDomain = List(size + 1) { p -> computeBaseDomain(p) }
        // vorgegebene Personen direkt setzen
        for (i in givens.indices) {
            val p = givens[i]
            if (p != 0) {
                values[i] = p
                personCell[p] = i
                rowUsed[i / size] = true
                colUsed[i % size] = true
            }
        }
    }

    /** Absolute, personenbezogene Clues filtern die Domäne vor. */
    private fun computeBaseDomain(p: Int): IntArray {
        val myClues = clues.filter { it.suspect == p }
        val cells = mutableListOf<Int>()
        for (cell in 0 until size * size) {
            if (blocked[cell]) continue
            val g = givens[cell]
            if (g != 0 && g != p) continue
            if (personGivenRow[p] >= 0 && cell / size != personGivenRow[p]) continue
            if (personGivenCol[p] >= 0 && cell % size != personGivenCol[p]) continue
            if (!absoluteClueAllows(myClues, cell)) continue
            cells.add(cell)
        }
        return cells.toIntArray()
    }

    private fun absoluteClueAllows(myClues: List<MurdokuClue>, cell: Int): Boolean {
        val r = MurdokuGeometry.rowOf(cell, size)
        val c = MurdokuGeometry.colOf(cell, size)
        // Bewegliches Opfer: opfer-relative Clues hängen an der aktuellen Opferzelle
        // und werden bei der Belegung geprüft – nicht vorbefiltert (Issue #57).
        val movableVictim = victimPerson in 1..size
        for (clue in myClues) {
            when (clue.type) {
                MurdokuClueType.IN_ROW -> if (r != clue.value) return false
                MurdokuClueType.IN_COL -> if (c != clue.value) return false
                MurdokuClueType.TOP_ROW -> if (r != 0) return false
                MurdokuClueType.BOTTOM_ROW -> if (r != size - 1) return false
                MurdokuClueType.FIRST_COL -> if (c != 0) return false
                MurdokuClueType.LAST_COL -> if (c != size - 1) return false
                MurdokuClueType.IN_AREA -> if (regions[cell] != clue.other) return false
                MurdokuClueType.NOT_IN_AREA -> if (regions[cell] == clue.other) return false
                MurdokuClueType.NOT_AREA_OF_VICTIM ->
                    if (!movableVictim && regions[cell] == regions[victimCell]) return false
                MurdokuClueType.NOT_IN_ROW_OF_VICTIM ->
                    if (!movableVictim && r == MurdokuGeometry.rowOf(victimCell, size)) return false
                MurdokuClueType.NOT_IN_COL_OF_VICTIM ->
                    if (!movableVictim && c == MurdokuGeometry.colOf(victimCell, size)) return false
                MurdokuClueType.NEXT_TO_VICTIM ->
                    if (!movableVictim && !MurdokuGeometry.beside(cell, victimCell, size, regions)) return false
                MurdokuClueType.NOT_NEXT_TO_VICTIM ->
                    if (!movableVictim && MurdokuGeometry.beside(cell, victimCell, size, regions)) return false
                MurdokuClueType.NEXT_TO_OBJECT -> {
                    // Typ-Semantik wie angezeigt („neben einem <Objektname>“): jedes
                    // gleichartige Objekt zählt, nicht nur die im Clue referenzierte Zelle.
                    val type = objects[clue.other]
                    if (MurdokuGeometry.neighbors(cell, size).none { nb ->
                            objects[nb] != 0 && objects[nb] == type && regions[nb] == regions[cell]
                        }) return false
                }
                MurdokuClueType.ON_OBJECT -> if (objects[cell] != clue.other) return false
                MurdokuClueType.NOT_ON_OBJECT -> if (objects[cell] == clue.other) return false
                MurdokuClueType.ALONE_ON_OBJECT -> if (objects[cell] != clue.other) return false
                MurdokuClueType.NEXT_TO_OBJECT_AT ->
                    if (!MurdokuGeometry.beside(cell, clue.other, size, regions)) return false
                MurdokuClueType.NEXT_TO_EVERY_OBJECT -> {
                    // Schnittmenge: Zelle muss neben JEDER Instanz des Typs liegen.
                    val anyInstance = (0 until size * size).any { objects[it] == clue.other }
                    if (anyInstance && (0 until size * size).any {
                            objects[it] == clue.other && !MurdokuGeometry.beside(cell, it, size, regions)
                        }) return false
                }
                MurdokuClueType.CORNER -> if (!MurdokuGeometry.isCorner(cell, size)) return false
                MurdokuClueType.EDGE -> if (!MurdokuGeometry.isEdge(cell, size)) return false
                else -> {} // relationale Clues und Mengen werden bei Belegung geprüft
            }
        }
        return true
    }

    /** Findet bis zu [limit] Lösungen. Bricht nach [nodeLimit] Knoten ab ([aborted]). */
    fun findSolutions(limit: Int): List<IntArray> {
        val out = mutableListOf<IntArray>()
        backtrack(limit, out)
        return out
    }

    private fun backtrack(limit: Int, out: MutableList<IntArray>) {
        if (aborted || out.size >= limit) return
        if (++nodes > nodeLimit) {
            aborted = true
            return
        }
        // MRV: Person mit den wenigsten verbleibenden Kandidaten zuerst
        var bestPerson = -1
        var bestCells: List<Int>? = null
        for (p in 1..size) {
            if (personCell[p] >= 0) continue
            val domain = baseDomain[p]
            val free = ArrayList<Int>(domain.size)
            for (cell in domain) {
                if (values[cell] != 0) continue
                if (rowUsed[cell / size] || colUsed[cell % size]) continue
                free.add(cell)
            }
            if (bestCells == null || free.size < bestCells.size) {
                bestPerson = p
                bestCells = free
                if (free.isEmpty()) return // Sackgasse
            }
        }
        if (bestPerson == -1) {
            // alle Personen platziert: alle Clues vollständig prüfen; beim beweglichen
            // Opfer zusätzlich die Kern-Bedingung „genau ein Verdächtiger im Opfer-Raum“
            if (clues.all {
                    MurdokuClueEval.holds(it, values, size, regions, victimCell, objects, personCell, victimPerson)
                } && (victimPerson !in 1..size ||
                    MurdokuRules.culprit(values, size, regions, personCell[victimPerson], victimPerson) >= 0)) {
                out.add(values.copyOf())
            }
            return
        }
        // Forward-Checking: Kandidaten der gewählten Person per Clue-Feasibility filtern
        val feasible = ArrayList<Int>(bestCells!!.size)
        for (cell in bestCells) {
            values[cell] = bestPerson
            personCell[bestPerson] = cell
            val ok = clues.none {
                MurdokuClueEval.violated(it, values, size, regions, victimCell, objects, personCell, victimPerson)
            }
            values[cell] = 0
            personCell[bestPerson] = -1
            if (ok) feasible.add(cell)
        }
        if (feasible.isEmpty()) return // Sackgasse
        for (cell in feasible) {
            values[cell] = bestPerson
            personCell[bestPerson] = cell
            rowUsed[cell / size] = true
            colUsed[cell % size] = true
            backtrack(limit, out)
            values[cell] = 0
            personCell[bestPerson] = -1
            rowUsed[cell / size] = false
            colUsed[cell % size] = false
            if (aborted || out.size >= limit) return
        }
    }
}
