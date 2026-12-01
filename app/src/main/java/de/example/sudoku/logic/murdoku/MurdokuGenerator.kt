package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.random.Random

internal class GeneratedMurdoku(
    val size: Int,
    val regions: List<Int>,
    val victimCell: Int,
    val victimPerson: Int,
    val givens: List<Int>,
    val clues: List<MurdokuClue>,
    val objects: List<Int>,
    val solution: List<Int>
) {
    val givenCount: Int get() = givens.count { it != 0 }
}

/**
 * Erzeugt Murdoku-Rätsel: size Personen (eine pro Zeile/Spalte), unregelmäßige
 * Gebiete (Regionen), ein Opfer in einem Gebiet mit genau einer zweiten Person
 * (dem Täter) und textuelle Clues pro Verdächtigem. Vorgaben + Clues ergeben
 * garantiert eine eindeutige Lösung.
 */
internal object MurdokuGenerator {

    private const val MAX_ATTEMPTS = 12
    private const val MAX_REGION_TRIES = 25
    private const val NODE_LIMIT = 200_000L

    /** Läuft am besten auf Dispatchers.Default und ist abbrechbar. */
    suspend fun generate(difficulty: Difficulty): GeneratedMurdoku {
        repeat(MAX_ATTEMPTS) {
            currentCoroutineContext().ensureActive()
            val candidate = tryGenerate(sizeFor(difficulty))
            if (candidate != null) return candidate
        }
        // Fallback: kleinste Stufe, dafür garantiert eindeutig.
        return tryGenerate(5)
            ?: error("MurdokuGenerator konnte kein Rätsel erzeugen")
    }

    /** Größenbereich pro Schwierigkeit (murdoku.com: 5x5 bis 16x16). */
    internal fun sizeFor(difficulty: Difficulty): Int = when (difficulty) {
        Difficulty.EASY -> Random.nextInt(5, 7)        // 5..6
        Difficulty.MEDIUM -> Random.nextInt(7, 10)     // 7..9
        Difficulty.HARD -> Random.nextInt(10, 13)      // 10..12
        Difficulty.VERY_HARD -> Random.nextInt(13, 17) // 13..16
    }

    /**
     * Anzahl der als Vorgabe platzierten Verdächtigen (ohne das Opfer).
     * Primär keine: nur das Opfer ist gesetzt; weitere Vorgaben entstehen nur,
     * wenn die Clues allein die Lösung nicht eindeutig machen (Carving prüft das).
     */
    private const val TARGET_SUSPECT_GIVENS = 0

    /** Maximal so viele Verdächtigen-Vorgaben akzeptieren (nur das Opfer ist sicher gesetzt). */
    private fun maxSuspectGivens(size: Int): Int = (size / 4).coerceAtLeast(2)

    private suspend fun tryGenerate(size: Int): GeneratedMurdoku? {
        // 1. Lösung: Permutation – jede Person steht in einer eigenen Zeile und Spalte.
        val rows = (0 until size).shuffled()
        val cols = (0 until size).shuffled()
        val solution = IntArray(size * size)
        for (p in 1..size) solution[rows[p - 1] * size + cols[p - 1]] = p

        // 2. Regionen erzeugen, bis ein Gebiet genau 2 Personen enthält (Opfer + Täter).
        var regions: IntArray? = null
        var victimCell = -1
        var victimPerson = -1
        repeat(MAX_REGION_TRIES) {
            currentCoroutineContext().ensureActive()
            val r = randomRegions(size)
            val personsByRegion = HashMap<Int, MutableList<Int>>()
            for (i in 0 until size * size) {
                val p = solution[i]
                if (p != 0) personsByRegion.getOrPut(r[i]) { mutableListOf() }.add(p)
            }
            val twoPersonRegions = personsByRegion.filterValues { it.size == 2 }
            if (twoPersonRegions.isNotEmpty()) {
                val persons = twoPersonRegions.values.random()
                victimPerson = persons.random()
                victimCell = solution.indexOf(victimPerson)
                regions = r
                return@repeat
            }
        }
        if (regions == null) return null
        val reg = regions!!

        // 3. Objekte (Möbel) auf Zellen ohne Person – blockieren das Feld.
        val objects = IntArray(size * size)
        val objectCount = (size * size) / 12
        for (cell in (0 until size * size).filter { solution[it] == 0 }.shuffled().take(objectCount)) {
            objects[cell] = Random.nextInt(1, MurdokuObject.entries.size + 1)
        }

        // 4. Clues für jeden Verdächtigen (alle Personen außer dem Opfer).
        val suspects = (1..size).filter { it != victimPerson }
        val cluePools = suspects.associateWith { allTrueClues(it, solution, reg, victimCell, victimPerson, objects, size) }
        val clues = mutableListOf<MurdokuClue>()
        for (s in suspects) clues += initialClues(cluePools.getValue(s), size)

        // 5. Vorgaben: Opfer + alle Verdächtigen, dann per Carving (mehrere Passes bis
        //    zum Fixpunkt) reduzieren, solange Vorgaben + Clues eindeutig bleiben.
        val givens = IntArray(size * size)
        givens[victimCell] = victimPerson
        for (s in suspects) givens[solution.indexOf(s)] = s

        suspend fun carve() {
            var improved = true
            while (improved) {
                improved = false
                for (s in suspects.shuffled()) {
                    currentCoroutineContext().ensureActive()
                    if (givens.count { it != 0 } - 1 <= TARGET_SUSPECT_GIVENS) break
                    val cell = solution.indexOf(s)
                    if (givens[cell] == 0) continue
                    givens[cell] = 0
                    val solver = MurdokuSolver(size, reg, victimCell, givens, clues).also { it.nodeLimit = NODE_LIMIT }
                    val found = solver.findSolutions(2)
                    if (solver.aborted || found.size != 1) {
                        givens[cell] = s
                    } else {
                        improved = true
                    }
                }
            }
        }
        carve()

        // 6. Primär keine Personen vorgeben: solange noch Verdächtigen-Vorgaben nötig sind,
        //    weitere wahre Clues hinzufügen und erneut carven.
        var rounds = 0
        while (givens.count { it != 0 } - 1 > TARGET_SUSPECT_GIVENS && rounds < size * 2) {
            currentCoroutineContext().ensureActive()
            repeat(2) {
                val s = suspects.random()
                val remaining = cluePools.getValue(s).filter { c -> clues.none { it == c } }
                if (remaining.isNotEmpty()) clues += remaining.random()
            }
            carve()
            rounds++
        }
        val suspectGivens = givens.count { it != 0 } - 1
        if (suspectGivens > maxSuspectGivens(size)) return null

        // 7. Abschlussprüfung: eindeutig lösbar und die gefundene Lösung ist unsere.
        val check = MurdokuSolver(size, reg, victimCell, givens, clues).also { it.nodeLimit = NODE_LIMIT * 5 }
        val found = check.findSolutions(2)
        if (check.aborted || found.size != 1 || !found[0].contentEquals(solution)) return null

        return GeneratedMurdoku(size, reg.toList(), victimCell, victimPerson, givens.toList(), clues, objects.toList(), solution.toList())
    }

    /**
     * Zufällige, zusammenhängende Partition des Gitters in etwa [size] Regionen
     * (Wachstum von zufälligen Startzellen aus).
     */
    private fun randomRegions(size: Int): IntArray {
        val cellCount = size * size
        val regionCount = size.coerceAtLeast(3)
        val regions = IntArray(cellCount) { -1 }
        val assigned = BooleanArray(cellCount)
        val seeds = (0 until cellCount).shuffled().take(regionCount)
        val frontier = ArrayList<Int>()
        seeds.forEachIndexed { idx, cell ->
            regions[cell] = idx
            assigned[cell] = true
            frontier.add(cell)
        }
        var remaining = cellCount - seeds.size
        while (remaining > 0) {
            var placed = false
            for (f in frontier.shuffled()) {
                val free = MurdokuGeometry.neighbors(f, size).filter { !assigned[it] }
                if (free.isEmpty()) continue
                val cell = free.random()
                val adjacentRegions = MurdokuGeometry.neighbors(cell, size)
                    .map { regions[it] }
                    .filter { it >= 0 }
                    .distinct()
                regions[cell] = adjacentRegions.random()
                assigned[cell] = true
                frontier.add(cell)
                remaining--
                placed = true
                break
            }
            if (!placed) {
                // Unerreichbar auf einem zusammenhängenden Gitter, aber defensiv:
                val cell = (0 until cellCount).first { !assigned[it] }
                regions[cell] = Random.nextInt(regionCount)
                assigned[cell] = true
                frontier.add(cell)
                remaining--
            }
        }
        // Regions-IDs kompakt auf 0..k-1 umnummerieren
        val map = HashMap<Int, Int>()
        var next = 0
        return IntArray(cellCount) { map.getOrPut(regions[it]) { next++ } }
    }

    /**
     * Alle wahren Clues für einen Verdächtigen (inkl. Zeile/Spalte). Direkte
     * Gebiets-Clues zum Opfer werden vermieden, damit der Täter nicht direkt verraten wird.
     */
    private fun allTrueClues(
        suspect: Int,
        solution: IntArray,
        regions: IntArray,
        victimCell: Int,
        victimPerson: Int,
        objects: IntArray,
        size: Int
    ): List<MurdokuClue> {
        val cell = solution.indexOf(suspect)
        val r = MurdokuGeometry.rowOf(cell, size)
        val c = MurdokuGeometry.colOf(cell, size)
        val pool = mutableListOf(
            MurdokuClue(suspect, MurdokuClueType.IN_ROW, value = r),
            MurdokuClue(suspect, MurdokuClueType.IN_COL, value = c)
        )

        val others = (1..size).filter { it != suspect && it != victimPerson }
        if (others.isNotEmpty()) {
            val o = others.random()
            pool += if (regions[cell] == regions[solution.indexOf(o)]) {
                MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS, other = o)
            } else {
                MurdokuClue(suspect, MurdokuClueType.DIFF_AREA_FROM, other = o)
            }
            val o2 = others.random()
            if (MurdokuGeometry.areAdjacent(cell, solution.indexOf(o2), size)) {
                pool += MurdokuClue(suspect, MurdokuClueType.NEXT_TO, other = o2)
            }
        }
        if (regions[cell] != regions[victimCell]) {
            pool += MurdokuClue(suspect, MurdokuClueType.NOT_AREA_OF_VICTIM)
        }
        pool += if (MurdokuGeometry.areAdjacent(cell, victimCell, size)) {
            MurdokuClue(suspect, MurdokuClueType.NEXT_TO_VICTIM)
        } else {
            MurdokuClue(suspect, MurdokuClueType.NOT_NEXT_TO_VICTIM)
        }
        if (r != MurdokuGeometry.rowOf(victimCell, size)) {
            pool += MurdokuClue(suspect, MurdokuClueType.NOT_IN_ROW_OF_VICTIM)
        }
        if (c != MurdokuGeometry.colOf(victimCell, size)) {
            pool += MurdokuClue(suspect, MurdokuClueType.NOT_IN_COL_OF_VICTIM)
        }
        if (MurdokuGeometry.isCorner(cell, size)) {
            pool += MurdokuClue(suspect, MurdokuClueType.CORNER)
        } else if (MurdokuGeometry.isEdge(cell, size)) {
            pool += MurdokuClue(suspect, MurdokuClueType.EDGE)
        }
        // Objekt-Clues: Verdächtiger steht direkt neben einem Möbelstück
        for (oc in MurdokuGeometry.neighbors(cell, size)) {
            if (objects[oc] != 0) pool += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT, other = oc)
        }

        return pool
    }

    /**
     * Start-Auswahl: mindestens ein absoluter Clue (Zeile oder Spalte), damit möglichst
     * ohne Verdächtigen-Vorgaben eindeutig lösbar ist; dazu 1-2 weitere Clues.
     */
    private fun initialClues(pool: List<MurdokuClue>, size: Int): List<MurdokuClue> {
        val absolutes = pool.filter { it.type == MurdokuClueType.IN_ROW || it.type == MurdokuClueType.IN_COL }
        val absoluteClue = absolutes.random()
        val extra = if (size <= 6) 2 else 1
        var others = pool.filter { it != absoluteClue }.shuffled().take(extra)
        // Objekt-Clues (neben dem Möbelstück) gelegentlich mit aufnehmen, wie auf murdoku.com
        val objClues = pool.filter { it.type == MurdokuClueType.NEXT_TO_OBJECT && it !in others }
        if (objClues.isNotEmpty() && Random.nextBoolean()) {
            others = (others + objClues.random()).distinct()
        }
        return (listOf(absoluteClue) + others).shuffled()
    }
}
