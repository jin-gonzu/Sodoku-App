package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuBoardFeatures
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
    val walkable: Set<Int> = emptySet(),
    /**
     * Bewegliches Opfer (Issue #57): victimPerson > 0 behandelt das Opfer wie eine
     * normale Person – opfer-relative Clues werden gegen die aktuelle Opferzelle
     * ausgewertet, ihre absoluten Varianten nicht mehr vorbefiltert, und jede
     * vollständige Belegung muss „genau ein Verdächtiger im Opfer-Raum“ erfüllen
     * ([MurdokuRules.culprit] >= 0). victimPerson = 0 = altes Fix-Modell: das Opfer
     * liegt über [givens] fest auf [victimCell].
     */
    val victimPerson: Int = 0,
    /** Merkmale pro Person (Index = Person), leer = keine (Trait-Clues dann ohne Wirkung). */
    val attributes: IntArray = IntArray(0),
    /** Brett-Features (Fenster/Türen/Außen-Gebiete, Referenz: Board/Room.outside). */
    val features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
) {
    var nodeLimit: Long = 1_000_000L
    var aborted: Boolean = false
        private set

    /** Suchknoten des letzten Laufs (Referenz SearchSolver.nodes, Diagnose). */
    var nodes: Long = 0
        private set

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

    /**
     * Basis-Domäne pro Person (1..size): strukturell mögliche Zellen, geschnitten mit
     * den Kandidatenmengen ([MurdokuClueEval.candidateCells]) JESES Clues der Person.
     * Issue #58: Die eigene absolute-Clue-Vorfilterung (duplizierte Semantik) ist
     * entfallen – absolute Clues filtern statisch über ihr Prädikat, relationale
     * bleiben offen, bis die Bezugsperson steht (dann greft das Forward-Checking).
     */
    private fun computeBaseDomain(p: Int): IntArray {
        val myClues = clues.filter { it.suspect == p }
        val cells = mutableListOf<Int>()
        for (cell in 0 until size * size) {
            if (blocked[cell]) continue
            val g = givens[cell]
            if (g != 0 && g != p) continue
            if (personGivenRow[p] >= 0 && cell / size != personGivenRow[p]) continue
            if (personGivenCol[p] >= 0 && cell % size != personGivenCol[p]) continue
            cells.add(cell)
        }
        var allowed = cells.toIntArray()
        for (clue in myClues) {
            val candidates = MurdokuClueEval.candidateCells(
                clue, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features
            )
            allowed = allowed.filter { it in candidates }.toIntArray()
        }
        return allowed
    }

    /** Findet bis zu [limit] Lösungen. Bricht nach [nodeLimit] Knoten ab ([aborted]). */
    fun findSolutions(limit: Int): List<IntArray> {
        val out = mutableListOf<IntArray>()
        backtrack(limit, out)
        return out
    }

    /** Referenz SearchSolver.isUnique: genau eine Lösung (bis Limit 2 gesucht). */
    fun isUnique(): Boolean = findSolutions(2).size == 1 && !aborted

    /** Referenz SearchSolver.countSolutions: Anzahl Lösungen bis [limit]. */
    fun countSolutions(limit: Int = 2): Int = findSolutions(limit).size

    /** Referenz SearchSolver.firstSolution: erste vollständige Lösung oder null. */
    fun firstSolution(): IntArray? = findSolutions(1).firstOrNull()

    /** Referenz SearchSolver.allSolutions: alle Lösungen bis [limit]. */
    fun allSolutions(limit: Int = 100): List<IntArray> = findSolutions(limit)

    /**
     * Referenz SearchSolver.hasSolutionWith: Existiert mindestens eine vollständige
     * Lösung, in der die gegebenen Personen fest auf ihren Zellen stehen? Personen
     * werden wie Vorgaben gepinnt (Zeile/Spalte belegt); Konflikte oder Zellen
     * außerhalb der Basisdomäne bedeuten sofort „keine Lösung“.
     */
    fun hasSolutionWith(forced: Map<Int, Int>): Boolean {
        val probe = MurdokuSolver(
            size, regions, victimCell, givens, clues, objects, walkable,
            victimPerson, attributes, features
        )
        probe.nodeLimit = nodeLimit
        for ((p, cell) in forced) {
            if (p !in 1..size || cell !in values.indices) return false
            if (cell !in probe.baseDomain[p]) return false
            val occupant = probe.values[cell]
            if (occupant != 0 && occupant != p) return false
            if (probe.personCell[p] >= 0 && probe.personCell[p] != cell) return false
            if (occupant == 0) {
                if (probe.rowUsed[cell / size] || probe.colUsed[cell % size]) return false
                probe.values[cell] = p
                probe.personCell[p] = cell
                probe.rowUsed[cell / size] = true
                probe.colUsed[cell % size] = true
            }
        }
        return probe.findSolutions(1).isNotEmpty()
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
                    MurdokuClueEval.holds(it, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features)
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
                MurdokuClueEval.violated(it, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features)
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
