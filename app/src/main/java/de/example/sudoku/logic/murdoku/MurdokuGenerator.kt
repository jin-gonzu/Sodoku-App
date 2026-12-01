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
    val regionNames: List<Int>,
    val victimCell: Int,
    val victimPerson: Int,
    val givens: List<Int>,
    val clues: List<MurdokuClue>,
    val objects: List<Int>,
    val walkable: List<Int>,
    val names: List<Int>,
    val solution: List<Int>
) {
    val givenCount: Int get() = givens.count { it != 0 }
}

/**
 * Erzeugt Murdoku-Rätsel: size Personen (eine pro Zeile/Spalte), benannte Gebiete
 * (Regionen), ein Opfer in einem Gebiet mit genau einer zweiten Person (dem Täter),
 * Objekte (blockierend oder begehbar) und Clues pro Verdächtigem. Vorgaben + Clues
 * ergeben garantiert eine eindeutige Lösung; Gebiet-Clues, die den Täter verraten
 * würden, werden nicht erzeugt.
 */
internal object MurdokuGenerator {

    private const val MAX_ATTEMPTS = 12
    private const val MAX_REGION_TRIES = 25
    private const val NAME_COUNT = 24
    private const val AREA_COUNT = 16

    /** Knotenlimit pro Solver-Lauf – durch MRV-Solver selten erreicht. */
    private fun nodeLimitFor(size: Int): Long = if (size >= 12) 2_000_000L else 1_000_000L

    /** Läuft am besten auf Dispatchers.Default und ist abbrechbar. */
    suspend fun generate(difficulty: Difficulty): GeneratedMurdoku {
        repeat(MAX_ATTEMPTS) {
            currentCoroutineContext().ensureActive()
            val candidate = tryGenerate(sizeFor(difficulty), difficulty)
            if (candidate != null) return candidate
        }
        // Fallback: kleinste Stufe, dafür garantiert eindeutig.
        return tryGenerate(5, Difficulty.EASY)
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

    private suspend fun tryGenerate(size: Int, difficulty: Difficulty): GeneratedMurdoku? {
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
        val regionCount = reg.max() + 1

        // 2b. Gebiets-Namen (eindeutige Indizes in R.array.murdoku_area_names)
        val regionNames = (0 until AREA_COUNT).shuffled().take(regionCount)

        // 2c. Personen-Namen (eindeutige Indizes in R.array.murdoku_names)
        val names = (0 until NAME_COUNT).shuffled().take(size)

        // 3. Objekte: blockierende Möbel auf Zellen ohne Person; begehbare Objekte
        //    (Bett/Stuhl) dürfen auf Personen-Zellen stehen ("auf dem Bett").
        val objects = IntArray(size * size)
        val walkable = mutableListOf<Int>()
        val walkableTypes = MurdokuObject.entries.filter { it.walkable }.map { it.ordinal + 1 }
        val blockingTypes = MurdokuObject.entries.filter { !it.walkable }.map { it.ordinal + 1 }
        val objectCount = (size * size) / 12
        for (cell in (0 until size * size).filter { solution[it] == 0 }.shuffled().take(objectCount)) {
            objects[cell] = blockingTypes.random()
        }
        val walkablePersons = (1..size).filter { it != victimPerson }.shuffled().take((size / 5).coerceAtLeast(1))
        for (p in walkablePersons) {
            val cell = solution.indexOf(p)
            objects[cell] = walkableTypes.random()
            walkable.add(cell)
        }

        // 4. Clues für jeden Verdächtigen (alle Personen außer dem Opfer).
        val suspects = (1..size).filter { it != victimPerson }
        val cluePools = suspects.associateWith {
            allTrueClues(it, solution, reg, victimCell, victimPerson, objects, size)
        }
        val clues = mutableListOf<MurdokuClue>()
        for (s in suspects) clues += initialClues(cluePools.getValue(s), difficulty)

        // 5. Vorgaben: nur das Opfer ist gesetzt. Clues schrittweise ergänzen, bis die
        //    Eindeutigkeitsprüfung greift. Mehrdeutigkeit wird vom Solver schnell erkannt
        //    (zwei Lösungen genügen); die teure Eindeutigkeits-Probe läuft erst, wenn die
        //    Clues das Brett weitgehend festlegen.
        val givens = IntArray(size * size)
        givens[victimCell] = victimPerson

        fun remainingClues(suspect: Int): List<MurdokuClue> =
            cluePools.getValue(suspect).filter { c -> clues.none { it == c } }

        fun clueCount(suspect: Int): Int = clues.count { it.suspect == suspect }

        // Pro Verdächtigem nur begrenzt viele Clues, sonst wird die Karte unleserlich.
        val maxCluesPerSuspect = when (difficulty) {
            Difficulty.EASY, Difficulty.MEDIUM -> 4
            Difficulty.HARD -> 5
            Difficulty.VERY_HARD -> 6
        }

        var iterations = 0
        val maxIterations = size * 4 + 12
        while (iterations++ < maxIterations) {
            currentCoroutineContext().ensureActive()
            // Sonde: enges Limit genügt – Mehrdeutigkeit zeigt sich schnell (2 Lösungen),
            // ein Abbruch wird wie Mehrdeutigkeit behandelt und führt zu weiteren Clues.
            val solver = MurdokuSolver(size, reg, victimCell, givens, clues, objects, walkable.toSet())
                .also { it.nodeLimit = 5_000L }
            val found = solver.findSolutions(2)
            if (!solver.aborted && found.size == 1) break // eindeutig -> fertig
            // nächsten Clue für den Verdächtigen mit den wenigsten Clues – stärkste zuerst
            val s = suspects.filter { clueCount(it) < maxCluesPerSuspect }
                .minByOrNull { clueCount(it) }
            val rem = s?.let { remainingClues(it).sortedByDescending { clueStrength(it) } }
            if (rem != null && rem.isNotEmpty()) {
                clues += rem.first()
            } else {
                // Clue-Budget erschöpft: notfalls eine Verdächtigen-Vorgabe (Budget beachten)
                val g = suspects.firstOrNull { givens[solution.indexOf(it)] == 0 } ?: break
                if (givens.count { it != 0 } - 1 >= maxSuspectGivens(size)) return null
                givens[solution.indexOf(g)] = g
            }
        }
        val suspectGivens = givens.count { it != 0 } - 1
        if (suspectGivens > maxSuspectGivens(size)) return null

        // 6. Abschlussprüfung: eindeutig lösbar und die gefundene Lösung ist unsere.
        //    Hier darf das Limit großzügig sein – mit den accumulated Clues ist die
        //    Vorwärtspruning stark, die Eindeutigkeits-Probe läuft schnell durch.
        val check = MurdokuSolver(size, reg, victimCell, givens, clues, objects, walkable.toSet())
            .also { it.nodeLimit = if (size >= 12) 5_000_000L else 10_000_000L }
        val found = check.findSolutions(2)
        if (check.aborted || found.size != 1 || !found[0].contentEquals(solution)) return null

        return GeneratedMurdoku(
            size = size,
            regions = reg.toList(),
            regionNames = regionNames,
            victimCell = victimCell,
            victimPerson = victimPerson,
            givens = givens.toList(),
            clues = clues,
            objects = objects.toList(),
            walkable = walkable,
            names = names,
            solution = solution.toList()
        )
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
     * Alle wahren Clues für einen Verdächtigen. Clues, die das Gebiet des Opfers
     * positiv beschreiben (IN_AREA/ALONE_IN_AREA_WITH/COUNT mit Opfer-Gebiet < 2),
     * werden vermieden, damit der Täter nicht direkt verraten wird.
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
        if (r == 0) pool += MurdokuClue(suspect, MurdokuClueType.TOP_ROW)
        if (r == size - 1) pool += MurdokuClue(suspect, MurdokuClueType.BOTTOM_ROW)
        if (c == 0) pool += MurdokuClue(suspect, MurdokuClueType.FIRST_COL)
        if (c == size - 1) pool += MurdokuClue(suspect, MurdokuClueType.LAST_COL)

        // Gebiets-Clues (nie positiv über das Opfer-Gebiet -> Täter-Leck vermeiden)
        if (regions[cell] != regions[victimCell]) {
            pool += MurdokuClue(suspect, MurdokuClueType.IN_AREA, other = regions[cell])
            pool += MurdokuClue(suspect, MurdokuClueType.NOT_AREA_OF_VICTIM)
        }
        val otherRegion = (0..regions.max()).filter { it != regions[cell] }.randomOrNull()
        if (otherRegion != null) pool += MurdokuClue(suspect, MurdokuClueType.NOT_IN_AREA, other = otherRegion)
        val personsInOwnRegion = (0 until size * size).count { regions[it] == regions[cell] && solution[it] != 0 }
        if (personsInOwnRegion == 1) pool += MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA)

        val others = (1..size).filter { it != suspect && it != victimPerson }
        if (others.isNotEmpty()) {
            val o = others.random()
            val oc = solution.indexOf(o)
            pool += if (regions[cell] == regions[oc]) {
                MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS, other = o)
            } else {
                MurdokuClue(suspect, MurdokuClueType.DIFF_AREA_FROM, other = o)
            }
            // allein zu zweit im Gebiet?
            if (regions[cell] == regions[oc] && personsInOwnRegion == 2) {
                pool += MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA_WITH, other = o)
            }
            // Richtungen (streng, beliebige Gegenachse) und exakte Offsets
            val dr = r - MurdokuGeometry.rowOf(oc, size)
            val dc = c - MurdokuGeometry.colOf(oc, size)
            pool += if (dr < 0) MurdokuClue(suspect, MurdokuClueType.NORTH_OF, other = o)
            else MurdokuClue(suspect, MurdokuClueType.SOUTH_OF, other = o)
            pool += if (dc < 0) MurdokuClue(suspect, MurdokuClueType.WEST_OF, other = o)
            else MurdokuClue(suspect, MurdokuClueType.EAST_OF, other = o)
            pool += MurdokuClue(suspect, MurdokuClueType.EXACT_ROW_OFFSET, other = o, value = dr)
            pool += MurdokuClue(suspect, MurdokuClueType.EXACT_COL_OFFSET, other = o, value = dc)
            if (dr != 0 && dr * dr == dc * dc) {
                pool += MurdokuClue(suspect, MurdokuClueType.SAME_DIAGONAL, other = o)
            }
        }
        // Richtungen relativ zum Opfer
        val vdr = r - MurdokuGeometry.rowOf(victimCell, size)
        val vdc = c - MurdokuGeometry.colOf(victimCell, size)
        pool += if (vdr < 0) MurdokuClue(suspect, MurdokuClueType.NORTH_OF, other = victimPerson)
        else MurdokuClue(suspect, MurdokuClueType.SOUTH_OF, other = victimPerson)
        pool += if (vdc < 0) MurdokuClue(suspect, MurdokuClueType.WEST_OF, other = victimPerson)
        else MurdokuClue(suspect, MurdokuClueType.EAST_OF, other = victimPerson)
        if (MurdokuGeometry.beside(cell, victimCell, size, regions)) {
            pool += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_VICTIM)
        } else {
            pool += MurdokuClue(suspect, MurdokuClueType.NOT_NEXT_TO_VICTIM)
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
        // Objekt-Clues: neben einem Möbelstück (orthogonal, dasselbe Gebiet) oder auf einem begehbaren Objekt
        for (oc in MurdokuGeometry.neighbors(cell, size)) {
            if (objects[oc] != 0 && MurdokuGeometry.beside(cell, oc, size, regions)) {
                pool += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT, other = oc)
            }
        }
        if (objects[cell] != 0) {
            pool += MurdokuClue(suspect, MurdokuClueType.ON_OBJECT, other = objects[cell])
        }
        // Mengen-Clues: Personenanzahl pro Gebiet (Opfer-Gebiet hat immer 2 -> nicht als <2-Clue)
        for (reg in 0..regions.max()) {
            val cnt = (0 until size * size).count { regions[it] == reg && solution[it] != 0 }
            if (cnt >= 2) {
                pool += MurdokuClue(suspect, MurdokuClueType.COUNT_IN_AREA, other = reg, value = cnt, value2 = cnt)
                pool += MurdokuClue(suspect, MurdokuClueType.COUNT_IN_AREA, other = reg, value = cnt, value2 = -1)
            }
            // Objekt-Anzahl pro Gebiet (statisch aus dem Brett ablesbar)
            val presentTypes = (0 until size * size)
                .filter { regions[it] == reg && objects[it] != 0 }
                .map { objects[it] }
                .distinct()
            for (t in presentTypes) {
                pool += MurdokuClue(suspect, MurdokuClueType.COUNT_OBJECT_IN_AREA, other = reg, value = t, value2 = 1)
            }
        }

        return pool
    }

    /** Stärke eines Clues für die Generierung: absolute Clues pinning am stärksten. */
    private fun clueStrength(clue: MurdokuClue): Int = when (clue.type) {
        MurdokuClueType.IN_ROW, MurdokuClueType.IN_COL,
        MurdokuClueType.TOP_ROW, MurdokuClueType.BOTTOM_ROW,
        MurdokuClueType.FIRST_COL, MurdokuClueType.LAST_COL -> 10
        MurdokuClueType.EXACT_ROW_OFFSET, MurdokuClueType.EXACT_COL_OFFSET -> 9
        MurdokuClueType.SAME_DIAGONAL -> 8
        MurdokuClueType.NORTH_OF, MurdokuClueType.SOUTH_OF,
        MurdokuClueType.EAST_OF, MurdokuClueType.WEST_OF -> 7
        MurdokuClueType.IN_AREA, MurdokuClueType.ON_OBJECT -> 6
        MurdokuClueType.NEXT_TO_OBJECT, MurdokuClueType.NEXT_TO,
        MurdokuClueType.NEXT_TO_VICTIM -> 5
        MurdokuClueType.SAME_AREA_AS, MurdokuClueType.DIFF_AREA_FROM,
        MurdokuClueType.ALONE_IN_AREA, MurdokuClueType.ALONE_IN_AREA_WITH -> 4
        MurdokuClueType.CORNER, MurdokuClueType.EDGE -> 3
        MurdokuClueType.COUNT_IN_AREA, MurdokuClueType.COUNT_OBJECT_IN_AREA -> 2
        else -> 1 // NOT_*-Clues
    }

    private fun isAbsolute(clue: MurdokuClue): Boolean = clueStrength(clue) >= 6

    /**
     * Start-Auswahl pro Verdächtigem nach Schwierigkeit: immer mindestens ein absoluter
     * Clue (Zeile/Spalte/Rand/Gebiet), darüber hinaus weitere nach Schwierigkeit.
     */
    private fun initialClues(pool: List<MurdokuClue>, difficulty: Difficulty): List<MurdokuClue> {
        val absolutes = pool.filter { isAbsolute(it) }
        val (minCount, maxCount) = when (difficulty) {
            Difficulty.EASY -> 3 to 4
            Difficulty.MEDIUM -> 3 to 3
            Difficulty.HARD -> 2 to 3
            Difficulty.VERY_HARD -> 2 to 3
        }
        val count = Random.nextInt(minCount, maxCount + 1)
        val chosen = mutableListOf<MurdokuClue>()
        if (absolutes.isNotEmpty()) chosen += absolutes.random()
        val rest = pool.filter { it !in chosen }.sortedByDescending { clueStrength(it) }.shuffled()
        for (clue in rest) {
            if (chosen.size >= count) break
            if (chosen.size > 0 && isAbsolute(clue) && Random.nextBoolean()) continue
            chosen += clue
        }
        return chosen.shuffled()
    }
}
