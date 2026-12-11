package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.VOID_REGION
/**
 * CSP-Backtracking-Solver für Murdoku: platziert size Personen so, dass jede Zeile
 * und jede Spalte genau eine Person enthält, die Vorgaben (givens) respektiert,
 * blockierte Objekt-Felder meidet und alle Clues erfüllt. Zählt Lösungen bis zu einem Limit.
 *
 * Strategie (Referenz SearchSolver, bitset-propagiert): Domänen pro Person sind
 * Bitsets über Zell-Indizes; ihre Basis entsteht aus den absoluten Clues. Personen
 * werden per MRV (kleinste Domäne) belegt; jede Platzierung streicht mit einer
 * vorberechneten forbid-Maske (Zeile + Spalte) die ganze Reihe/Spalte aus allen
 * offenen Domänen (Forward-Checking, ein AND pro Person), verengt anschließend
 * relationale Clues, deren Bezugsperson gerade platziert wurde (in beide
 * Richtungen), streicht Räume für Allein-/Merkmal-Restriktoren und verwirft den
 * Zweig, sobald ein Clue definitiv verletzt ist ([MurdokuClueEval.violated] –
 * nur definitive Verstöße, daher ist jedes Streichen lösungserhaltend).
 * Am vollständigen Blatt gelten alle Clues abschließend ([MurdokuClueEval.holds]).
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
    val features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
    /** Breite des Bretts in Spalten (Default quadratisch = [size]); [size] bleibt Personenzahl. */
    val width: Int = size,
    /** Hoehe des Bretts in Zeilen (Default quadratisch = [size]). */
    val height: Int = size,
    /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3; leer = keine Boden-Objekte). */
    ground: IntArray = IntArray(0)
) {
    var nodeLimit: Long = 1_000_000L
    var aborted: Boolean = false
        private set

    /** Suchknoten des letzten Laufs (Referenz SearchSolver.nodes, Diagnose). */
    var nodes: Long = 0
        private set

    private val objects: IntArray = if (objects.size == width * height) objects else IntArray(width * height)
    private val ground: IntArray = if (ground.size == width * height) ground else IntArray(width * height)
    private val blocked: BooleanArray = BooleanArray(width * height) { i ->
        regions[i] == VOID_REGION || (this.objects[i] != 0 && i !in walkable)
    }
    private val values = IntArray(width * height)
    private val personCell = IntArray(size + 1) { -1 }
    private val personGivenRow = IntArray(size + 1) { -1 }
    private val personGivenCol = IntArray(size + 1) { -1 }
    /** Basis-Domäne pro Person (1..size): durch absolute Clues und Vorgaben eingeschränkte Zellen. */
    private val baseDomain: List<IntArray>
    /** Bitset-Domäne pro Person (Referenz SearchSolver.initialDomains), aus [baseDomain]. */
    private val initialDomain: Array<CellBitSet>
    /** forbid[cell] = jede Zelle derselben Zeile oder Spalte, inklusive der Zelle selbst (Referenz forbid). */
    private val forbid: Array<CellBitSet>
    /** Relationale Clue-Links pro Person (Referenz relationalLinks). */
    private val links: Array<List<RelLink>>
    /** Raum-Restriktoren pro Person (Referenz restrictors). */
    private val restrictors: Array<List<MurdokuClue>>

    init {
        for (i in givens.indices) {
            val p = givens[i]
            if (p != 0) {
                personGivenRow[p] = i / width
                personGivenCol[p] = i % width
            }
        }
        baseDomain = List(size + 1) { p -> computeBaseDomain(p) }
        val n = width * height
        forbid = Array(n) { cell ->
            val mask = CellBitSet.empty(n)
            val row = cell / width
            val col = cell % width
            for (c in 0 until width) mask.add(row * width + c)
            for (r in 0 until height) mask.add(r * width + col)
            mask
        }
        initialDomain = Array(size + 1) { p ->
            val set = CellBitSet.empty(n)
            for (cell in baseDomain[p]) set.add(cell)
            set
        }
        links = Array(size + 1) { p ->
            if (p == 0) emptyList()
            else buildList { for (clue in clues) if (clue.suspect == p) collectLinks(this, clue) }
        }
        restrictors = Array(size + 1) { p ->
            if (p == 0) emptyList()
            else buildList { for (clue in clues) if (clue.suspect == p) collectRestrictors(this, clue) }
        }
        // vorgegebene Personen direkt setzen
        for (i in givens.indices) {
            val p = givens[i]
            if (p != 0) {
                values[i] = p
                personCell[p] = i
            }
        }
    }

    /**
     * Basis-Domäne pro Person (1..size): strukturell mögliche Zellen, geschnitten mit
     * den Kandidatenmengen ([MurdokuClueEval.candidateCells]) JEDES Clues der Person.
     * Issue #58: Die eigene absolute-Clue-Vorfilterung (duplizierte Semantik) ist
     * entfallen – absolute Clues filtern statisch über ihr Prädikat, relationale
     * bleiben offen, bis die Bezugsperson steht (dann greift das Forward-Checking).
     */
    private fun computeBaseDomain(p: Int): IntArray {
        val myClues = clues.filter { it.suspect == p }
        val cells = mutableListOf<Int>()
        for (cell in 0 until width * height) {
            if (blocked[cell]) continue
            val g = givens[cell]
            if (g != 0 && g != p) continue
            if (personGivenRow[p] >= 0 && cell / width != personGivenRow[p]) continue
            if (personGivenCol[p] >= 0 && cell % width != personGivenCol[p]) continue
            cells.add(cell)
        }
        var allowed = cells.toIntArray()
        for (clue in myClues) {
            val candidates = MurdokuClueEval.candidateCells(
                clue, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features, width, height, ground
            )
            allowed = allowed.filter { it in candidates }.toIntArray()
        }
        return allowed
    }

    /**
     * Bezugsperson des Clues (0 = keine). Nur Typen mit Personen-Bezug; opfer-relative
     * Typen zielen auf das bewegliche Opfer (victimPerson, im Fix-Modell 0 = kein Link).
     */
    private fun relationalTarget(clue: MurdokuClue): Int = when (clue.type) {
        MurdokuClueType.SAME_AREA_AS, MurdokuClueType.DIFF_AREA_FROM, MurdokuClueType.NEXT_TO,
        MurdokuClueType.ALONE_IN_AREA_WITH, MurdokuClueType.ALONE_WITH, MurdokuClueType.SAME_DIAGONAL,
        MurdokuClueType.INSIDE_XOR, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS,
        MurdokuClueType.NORTH_OF, MurdokuClueType.SOUTH_OF, MurdokuClueType.EAST_OF, MurdokuClueType.WEST_OF,
        MurdokuClueType.NE_OF, MurdokuClueType.SE_OF, MurdokuClueType.SW_OF, MurdokuClueType.NW_OF,
        MurdokuClueType.EXACT_ROW_OFFSET, MurdokuClueType.EXACT_COL_OFFSET -> clue.other
        MurdokuClueType.NEXT_TO_VICTIM, MurdokuClueType.NOT_NEXT_TO_VICTIM,
        MurdokuClueType.NOT_AREA_OF_VICTIM, MurdokuClueType.NOT_IN_ROW_OF_VICTIM,
        MurdokuClueType.NOT_IN_COL_OF_VICTIM -> victimPerson
        else -> 0
    }

    /**
     * Relationale Links eines Clues (Referenz relationalLinks): Clues mit Bezugs-
     * person; AND_OF wird in seine Kinder zerlegt. ANY_OF/NOT_OF bleiben außen vor
     * – bei Disjunktion/Negation darf kein einzelnes Alternativ-Prädikat streichen.
     */
    private fun collectLinks(out: MutableList<RelLink>, clue: MurdokuClue) {
        if (clue.type == MurdokuClueType.AND_OF) {
            for (child in clue.alternatives) collectLinks(out, child)
            return
        }
        val target = relationalTarget(clue)
        if (target in 1..size) out.add(RelLink(clue, target))
    }

    /**
     * Raum-Restriktoren pro Person (Referenz restrictors): Clues, die einschränken,
     * wer sonst noch im Gebiet des Verdächtigen stehen darf. ROOM_ATTRIBUTE zählt
     * nur im none-Quantifier (value2 = 0) – nur dann ist [MurdokuClueEval.violated]
     * vor vollständiger Belegung definitiv.
     */
    private fun collectRestrictors(out: MutableList<MurdokuClue>, clue: MurdokuClue) {
        when (clue.type) {
            MurdokuClueType.AND_OF -> for (child in clue.alternatives) collectRestrictors(out, child)
            MurdokuClueType.ALONE_IN_AREA,
            MurdokuClueType.ROOM_COMPANION -> out.add(clue)
            MurdokuClueType.ROOM_ATTRIBUTE -> if (clue.value2 == 0) out.add(clue)
            else -> {}
        }
    }

    /** Findet bis zu [limit] Lösungen. Bricht nach [nodeLimit] Knoten ab ([aborted]). */
    fun findSolutions(limit: Int): List<IntArray> {
        val out = mutableListOf<IntArray>()
        val domains = Array(size + 1) { p -> if (p == 0) CellBitSet.empty(0) else initialDomain[p].copy() }
        // platzierte Personen (Vorgaben, Pins) streichen ihre Zeile/Spalte aus allen offenen Domänen
        for (p in 1..size) {
            val cell = personCell[p]
            if (cell < 0) continue
            val mask = forbid[cell]
            for (q in 1..size) {
                if (q != p && personCell[q] < 0) domains[q].andNot(mask)
            }
        }
        nodes = 0
        aborted = false
        search(domains, limit, out)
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
     * werden wie Vorgaben gepinnt; Konflikte oder Zellen außerhalb der Basisdomäne
     * bedeuten sofort „keine Lösung“ (Zeilen/Spalten-Konflikte leert die gepinnte
     * Domäne über die forbid-Propagation).
     */
    fun hasSolutionWith(forced: Map<Int, Int>): Boolean {
        val probe = MurdokuSolver(
            size, regions, victimCell, givens, clues, objects, walkable,
            victimPerson, attributes, features, width, height
        )
        probe.nodeLimit = nodeLimit
        for ((p, cell) in forced) {
            if (p !in 1..size || cell !in values.indices) return false
            if (cell !in probe.baseDomain[p]) return false
            val occupant = probe.values[cell]
            if (occupant != 0 && occupant != p) return false
            if (probe.personCell[p] >= 0 && probe.personCell[p] != cell) return false
            if (occupant == 0) {
                probe.values[cell] = p
                probe.personCell[p] = cell
            }
        }
        return probe.findSolutions(1).isNotEmpty()
    }

    /**
     * true, wenn irgendein Clue angesichts der aktuellen Teilbelegung definitiv
     * verletzt ist – dasselbe Pruning wie das bisherige Kandidaten-Feasibility-
     * Filtering, nur nach der Platzierung statt in einem Vorlauf.
     */
    private fun anyViolated(): Boolean = clues.any {
        MurdokuClueEval.violated(it, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features, width, height, ground)
    }

    /** Vollständige Belegung: alle Clues halten, und im beweglichen Opfer-Modell steht genau ein Verdächtiger beim Opfer. */
    private fun leafHolds(): Boolean =
        clues.all {
            MurdokuClueEval.holds(it, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features, width, height, ground)
        } && (victimPerson !in 1..size ||
            MurdokuRules.culprit(values, size, regions, personCell[victimPerson], victimPerson) >= 0)

    private fun search(domains: Array<CellBitSet>, limit: Int, out: MutableList<IntArray>) {
        if (aborted || out.size >= limit) return
        if (++nodes > nodeLimit) {
            aborted = true
            return
        }
        // MRV: Person mit der kleinsten verbleibenden Domäne zuerst
        var pick = -1
        var best = Int.MAX_VALUE
        for (p in 1..size) {
            if (personCell[p] >= 0) continue
            val count = domains[p].count()
            if (count < best) {
                best = count
                pick = p
            }
        }
        if (pick == -1) {
            // alle Personen platziert: abschließende Vollprüfung
            if (leafHolds()) out.add(values.copyOf())
            return
        }
        if (best == 0) return // Sackgasse
        val cells = ArrayList<Int>(best)
        domains[pick].collectCells(cells)
        for (cell in cells) {
            values[cell] = pick
            personCell[pick] = cell
            // Clone-on-Write: jede offene Domäne klonen, nach dem Ast wiederherstellen
            val savedQ = ArrayList<Int>(size)
            val savedOriginals = ArrayList<CellBitSet>(size)
            for (q in 1..size) {
                if (q == pick || personCell[q] >= 0) continue
                savedQ.add(q)
                savedOriginals.add(domains[q])
                domains[q] = domains[q].copy()
            }
            // Forward-Checking: Zeile + Spalte der Platzierung streichen (ein AND pro Person)
            var dead = false
            val forbidMask = forbid[cell]
            for (i in savedQ.indices) {
                val domain = domains[savedQ[i]]
                domain.andNot(forbidMask)
                if (domain.isEmpty()) dead = true
            }
            if (!dead) dead = propagateRelational(pick, domains)
            if (!dead) dead = propagateRoomRestrictors(pick, domains)
            if (!dead && !anyViolated()) search(domains, limit, out)
            for (i in savedQ.indices) domains[savedQ[i]] = savedOriginals[i]
            values[cell] = 0
            personCell[pick] = -1
            if (aborted || out.size >= limit) return
        }
    }

    /**
     * Beide Richtungen jedes relationalen Clues der gerade platzierten Person
     * (Referenz propagateRelational): Subjekte eingrenzen, deren Bezugsperson nun
     * steht, und die noch offenen Bezugspersonen der eigenen Clues eingrenzen.
     * Liefert true, wenn eine Domäne leer wurde.
     */
    private fun propagateRelational(placed: Int, domains: Array<CellBitSet>): Boolean {
        var dead = false
        // Subjekte, deren Bezugsperson gerade platziert wurde → Subjekt eingrenzen
        for (subject in 1..size) {
            if (personCell[subject] >= 0) continue
            for (link in links[subject]) {
                if (link.target != placed) continue
                if (narrow(subject, listOf(link.clue), domains)) dead = true
            }
        }
        // Die platzierte Person ist selbst Subjekt → ihre offenen Bezugspersonen eingrenzen
        for (link in links[placed]) {
            if (personCell[link.target] >= 0) continue
            if (narrow(link.target, listOf(link.clue), domains)) dead = true
        }
        return dead
    }

    /**
     * Räume streichen für Allein-/Merkmal-Restriktoren (Referenz
     * propagateRoomConstraints): neu bewertet wird die gerade platzierte Person
     * und jeder bereits platzierte Restriktor-Verdächtige im berührten Gebiet
     * (so schließt die N-te Übereinstimmung den Raum). Liefert true, wenn eine
     * Domäne leer wurde.
     */
    private fun propagateRoomRestrictors(placed: Int, domains: Array<CellBitSet>): Boolean {
        val placedCell = personCell[placed]
        val placedRoom = regions[placedCell]
        var dead = false
        for (subject in 1..size) {
            val subjectClues = restrictors[subject]
            if (subjectClues.isEmpty()) continue
            val subjectCell = personCell[subject]
            if (subjectCell < 0 || regions[subjectCell] != placedRoom) continue
            for (q in 1..size) {
                if (q == subject || personCell[q] >= 0) continue
                if (narrow(q, subjectClues, domains)) dead = true
            }
        }
        return dead
    }

    /**
     * Entfernt aus der Domäne von [person] jede Zelle, die [cluesToCheck] angesichts
     * der aktuellen Teilbelegung definitiv verletzt (Referenz narrow). Da
     * [MurdokuClueEval.violated] nur definitive Verstöße meldet, entfernt dies nie
     * eine Zelle einer gültigen Lösung. Liefert true, wenn die Domäne leer ist.
     */
    private fun narrow(person: Int, cluesToCheck: List<MurdokuClue>, domains: Array<CellBitSet>): Boolean {
        val domain = domains[person]
        val candidates = ArrayList<Int>(8)
        domain.collectCells(candidates)
        for (candidate in candidates) {
            values[candidate] = person
            personCell[person] = candidate
            val broken = cluesToCheck.any {
                MurdokuClueEval.violated(it, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features, width, height, ground)
            }
            values[candidate] = 0
            personCell[person] = -1
            if (broken) domain.remove(candidate)
        }
        return domain.isEmpty()
    }
}

/**
 * Feste Bit-Menge über Zell-Indizes (Referenz SearchSolver.BitSet): das Streichen
 * einer Zeile/Spalte ist ein AND über wenige Wörter, die Domänengröße ein popcount.
 */
private class CellBitSet(val words: IntArray) {

    fun copy(): CellBitSet = CellBitSet(words.copyOf())

    fun add(cell: Int) {
        words[cell ushr 5] = words[cell ushr 5] or (1 shl (cell and 31))
    }

    fun remove(cell: Int) {
        words[cell ushr 5] = words[cell ushr 5] and (1 shl (cell and 31)).inv()
    }

    fun andNot(other: CellBitSet) {
        for (k in words.indices) words[k] = words[k] and other.words[k].inv()
    }

    fun isEmpty(): Boolean {
        for (w in words) if (w != 0) return false
        return true
    }

    fun count(): Int {
        var c = 0
        for (w in words) c += Integer.bitCount(w)
        return c
    }

    /** Liest die Zellen in aufsteigender Reihenfolge nach [out] (stabile Kandidatenordnung). */
    fun collectCells(out: MutableList<Int>) {
        for (k in words.indices) {
            var bits = words[k]
            val base = k shl 5
            while (bits != 0) {
                val lowest = bits and -bits
                out.add(base + Integer.numberOfTrailingZeros(lowest))
                bits = bits xor lowest
            }
        }
    }

    companion object {
        fun empty(cellCount: Int): CellBitSet = CellBitSet(IntArray((cellCount + 31) ushr 5))
    }
}

/** Relationaler Clue mit Bezugsperson (Referenz RelationalLink). */
private class RelLink(val clue: MurdokuClue, val target: Int)
