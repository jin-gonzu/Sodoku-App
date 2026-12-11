package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType

/**
 * Raum-Techniken der Referenz (Batch C, Teil 1): MurderTechnique (voll),
 * RoomCoverageTechnique, RoomCapacityTechnique, RoomAssignmentTechnique.
 */

/** Verdächtige (nie das Opfer) – Referenz puzzle.suspects. */
internal fun DeductionState.suspects(): List<Int> =
    (1..size).filter { it != victimPerson }

/** Kapazität eines Gebiets: min(distinct Zeilen, distinct Spalten) – Referenz roomsCapacity. */
internal fun DeductionState.capacityOf(area: Int): Int {
    val rows = HashSet<Int>()
    val cols = HashSet<Int>()
    for (c in 0 until cellCount) {
        if (regions[c] == area) {
            rows.add(c / width)
            cols.add(c % width)
        }
    }
    return minOf(rows.size, cols.size)
}

/**
 * Referenz: MurderTechnique (difficulty 5) – die Kernregel: Das Opfer war allein
 * mit dem Täter, also teilt genau EIN Verdächtiger das Gebiet des Opfers.
 *  - Ist das Opfer-Gebiet bekannt und ein Verdächtiger sicher dort, IST er der
 *    Täter: jeder andere Verdächtige verlässt das Gebiet.
 *  - Kann nur noch EIN Verdächtiger dorthin, MUSS er der Täter sein (confine).
 *  - Ein Gebiet mit zwei sicher darin stehenden Verdächtigen kann nicht das
 *    Opfer-Gebiet sein (Opfer-Zellen dort entfallen).
 *  - roomFill: Bei zwei Gebieten füllt das Opfer-Gebiet genau 2 Personen und das
 *    andere N-2 – ist ein Gebiet damit voll, sind seine Ein-Zellen-Linien belegt.
 *  - feasibility: Eine Zelle ist unmöglich, wenn ihre Belegung dem Opfer keinen
 *    Mörder mehr lassen würde (Trial + murderPossible, budgetiert wie Referenz).
 */
internal object MurderRule : DeductionRule {
    override val id = "murder_rule"
    override val description = "Das Opfer war allein mit dem Täter – genau einer teilt sein Gebiet."
    override val difficultyWeight = 5

    /** Das (einzige) sichere Gebiet einer Person oder null. */
    private fun sole(cache: DomainCache, state: DeductionState, p: Int): Int? {
        val rooms = cache.roomsOf(p)
        return if (rooms.size == 1) rooms.first() else null
    }

    /** Referenz SolveContext.murderPossible auf einem Trial-Werte-Array. */
    private fun murderPossible(cache: DomainCache, state: DeductionState, placed: Map<Int, Int>): Boolean {
        val victimRooms: Set<Int> = when {
            victimPerson(state) == 0 -> setOf(state.regions[state.victimCell])
            placed.containsKey(victimPerson(state)) ->
                setOf(state.regions[placed[victimPerson(state)]!!])
            else -> cache.roomsOf(victimPerson(state))
        }
        for (room in victimRooms) {
            var locked = 0
            var possible = 0
            for (p in state.suspects()) {
                val rooms = when (placed[p]) {
                    null -> cache.roomsOf(p)
                    else -> setOf(state.regions[placed[p]!!])
                }
                if (room !in rooms) continue
                possible++
                if (rooms.size == 1) locked++
            }
            if (locked <= 1 && possible >= 1) return true
        }
        return false
    }

    private fun victimPerson(state: DeductionState): Int = state.victimPerson

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        val suspects = state.suspects()
        val victimUnplaced = state.victimPerson > 0 && cache.cellOf(state.victimPerson) < 0
        val victimRoom: Int? = when {
            state.victimPerson > 0 && !victimUnplaced -> state.regions[cache.cellOf(state.victimPerson)]
            state.victimPerson > 0 -> sole(cache, state, state.victimPerson)
            state.victimCell >= 0 -> state.regions[state.victimCell]
            else -> null
        }

        if (victimRoom != null) {
            // Täter identifiziert: jeder andere Verdächtige verlässt das Opfer-Gebiet.
            val murderer = suspects.firstOrNull { sole(cache, state, it) == victimRoom }
            if (murderer != null) {
                for (other in cache.unplaced()) {
                    if (other == murderer || other == state.victimPerson) continue
                    val step = eliminationStep(
                        state, id, difficultyWeight, other,
                        state.candidates[other].filter { state.regions[it] == victimRoom },
                        emptyList(),
                        "Person $murderer ist sicher im Opfer-Gebiet – sie ist der Täter, also kann Person $other dort nicht stehen.",
                        stepIndex
                    )
                    if (step != null) return step
                }
            }
            // Nur ein Verdächtiger kann ins Opfer-Gebiet -> er muss der Täter sein.
            val canBeThere = suspects.filter { victimRoom in cache.roomsOf(it) }
            if (canBeThere.size == 1 && cache.cellOf(canBeThere[0]) < 0) {
                val p = canBeThere[0]
                val step = eliminationStep(
                    state, id, difficultyWeight, p,
                    state.candidates[p].filter { state.regions[it] != victimRoom },
                    emptyList(),
                    "Nur Person $p kann im Opfer-Gebiet stehen – sie ist der Täter und muss dorthin.",
                    stepIndex
                )
                if (step != null) return step
            }
        }

        // Gebiet mit zwei sicheren Verdächtigen kann nicht das Opfer-Gebiet sein.
        if (victimUnplaced) {
            val sureCount = HashMap<Int, Int>()
            for (p in suspects) {
                val room = sole(cache, state, p)
                if (room != null) sureCount[room] = (sureCount[room] ?: 0) + 1
            }
            for ((room, count) in sureCount) {
                if (count < 2) continue
                val step = eliminationStep(
                    state, id, difficultyWeight, state.victimPerson,
                    state.candidates[state.victimPerson].filter { state.regions[it] == room },
                    emptyList(),
                    "In Gebiet $room stehen sicher zwei Verdächtige – das Opfer war allein mit nur EINEM, sein Gebiet ist es nicht.",
                    stepIndex
                )
                if (step != null) return step
            }
        }

        applyRoomFill(state, cache, stepIndex)?.let { return it }
        return applyFeasibility(state, cache, stepIndex)
    }

    /** Referenz applyRoomFill: zwei Gebiete, Opfer-Gebiet hält genau 2 Personen. */
    private fun applyRoomFill(state: DeductionState, cache: DomainCache, stepIndex: Int): DeductionStep? {
        if (!victimRoomKnown(state)) {
            // nur mit bekanntem/beweglichem Opfer-Modell: Opfer noch nicht platziert
        }
        val victimUnplaced = state.victimPerson > 0 && cache.cellOf(state.victimPerson) < 0
        if (!victimUnplaced) return null
        val areas = state.regions.distinct()
        if (areas.size != 2) return null
        val n = state.size
        for (area in areas) {
            val cap = state.capacityOf(area)
            val occ = listOf(2, n - 2).filter { it in 0..cap }.distinct()
            if (occ.size != 1 || occ[0] != cap) continue
            val cells = (0 until state.cellCount).filter { state.regions[it] == area }
            for (isRow in listOf(true, false)) {
                val byLine = cells.groupBy { if (isRow) it / state.width else it % state.width }
                if (byLine.size != cap) continue
                for (lineCells in byLine.values) {
                    if (lineCells.size != 1) continue
                    val cell = lineCells[0]
                    val occupants = (1..state.size).filter { p -> cell in cache.domain(p) }
                    if (occupants.size != 1 || cache.cellOf(occupants[0]) >= 0) continue
                    val p = occupants[0]
                    val step = eliminationStep(
                        state, id, difficultyWeight, p,
                        state.candidates[p].filter { it != cell },
                        emptyList(),
                        "Gebiet $area ist voll belegt – seine Einzel-Zelle $cell muss besetzt sein, und nur Person $p passt dort.",
                        stepIndex
                    )
                    if (step != null) return step
                }
            }
        }
        return null
    }

    private fun victimRoomKnown(state: DeductionState): Boolean =
        state.victimPerson > 0 || state.victimCell >= 0

    /** Referenz applyFeasibility: Trial-Platzierung + murderPossible (Budget 48). */
    private fun applyFeasibility(state: DeductionState, cache: DomainCache, stepIndex: Int): DeductionStep? {
        val order = cache.unplaced().sortedBy { cache.domain(it).size }
        var budget = 48
        for (p in order) {
            val cells = cache.domain(p).sorted()
            if (cells.size < 2 || budget - cells.size < 0) {
                if (cells.size >= 2) break
                continue
            }
            budget -= cells.size
            val bad = cells.filter { c ->
                !murderPossible(cache, state, mapOf(p to c))
            }
            if (bad.isEmpty() || bad.size == cells.size) continue
            val step = eliminationStep(
                state, id, difficultyWeight, p, bad, emptyList(),
                "Stünde Person $p dort, fände das Opfer keinen Mörder mehr – die Zelle ist unmöglich.",
                stepIndex
            )
            if (step != null) return step
        }
        return null
    }
}

/**
 * Referenz: RoomCoverageTechnique (difficulty 4) – „kein leeres Gebiet“ plus
 * genau so viele Verdächtige wie Gebiete erzwingen eine 1:1-Zuteilung:
 * ein Verdächtiger mit sicherem Gebiet reserviert es; ein Gebiet, das nur
 * EIN Verdächtiger erreichen kann, confinet ihn.
 */
internal object RoomCoverageRule : DeductionRule {
    override val id = "room_coverage"
    override val description = "Kein leeres Gebiet und gleich viele Verdächtige wie Gebiete – 1:1."
    override val difficultyWeight = 4

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val noEmpty = state.clues.any { it.type == MurdokuClueType.EMPTY_AREAS && it.value == 0 }
        val suspects = state.suspects()
        if (!noEmpty || suspects.size != state.regions.distinct().size) return null
        val cache = DomainCache(state)

        // (1) Reservierung: sicheres Gebiet gehört dem Verdächtigen allein.
        for (sid in suspects) {
            val room = cache.guaranteedRoomOf(sid) ?: continue
            for (other in cache.unplaced()) {
                if (other == sid || other == state.victimPerson) continue
                if (cache.guaranteedRoomOf(other) == room) continue
                val step = eliminationStep(
                    state, id, difficultyWeight, other,
                    state.candidates[other].filter { state.regions[it] == room },
                    emptyList(),
                    "Jedes Gebiet hält genau einen Verdächtigen – Gebiet $room gehört Person $sid, Person $other scheidet dort aus.",
                    stepIndex
                )
                if (step != null) return step
            }
        }

        // (2) Nur ein Verdächtiger erreicht das Gebiet -> er gehört hinein.
        val taken = suspects.mapNotNull { cache.guaranteedRoomOf(it) }.toSet()
        for (room in state.regions.distinct()) {
            if (room in taken) continue
            val possible = cache.unplaced().filter { it != state.victimPerson && room in cache.roomsOf(it) }
            if (possible.size == 1) {
                val p = possible[0]
                val step = eliminationStep(
                    state, id, difficultyWeight, p,
                    state.candidates[p].filter { state.regions[it] != room },
                    emptyList(),
                    "Nur Person $p kann Gebiet $room belegen – kein Gebiet bleibt leer, also steht sie dort.",
                    stepIndex
                )
                if (step != null) return step
            }
        }
        return null
    }
}

/**
 * Referenz: RoomCapacityTechnique (difficulty 4) – Latin-Square-Kapazität:
 * Ein Gebiet fasst höchstens min(Zeilen, Spalten) Personen (jede Zeile/Spalte
 * nur einmal belegt). Rule A: volles Gebiet sperrt für alle anderen; Rule B:
 * Ein sameRoom-Paar passt nicht in ein Gebiet ohne zwei freie Plätze.
 */
internal object RoomCapacityRule : DeductionRule {
    override val id = "room_capacity"
    override val description = "Ein Gebiet fasst nur so viele Personen wie Zeilen/Spalten – volle Gebiete sperren."
    override val difficultyWeight = 4

    private fun sameRoomPairs(state: DeductionState): List<Pair<Int, Int>> =
        state.clues.flatMap { c ->
            when {
                c.isBoardClue -> emptyList()
                c.type == MurdokuClueType.SAME_AREA_AS -> listOf(c.suspect to c.other)
                c.type == MurdokuClueType.AND_OF -> c.alternatives
                    .filter { it.type == MurdokuClueType.SAME_AREA_AS }
                    .flatMap { listOf(c.suspect to it.other) }
                else -> emptyList()
            }
        }

    /** Personen, die sicher in [room] stehen (platziert oder confined). */
    private fun forcedInRoom(cache: DomainCache, state: DeductionState, room: Int, exclude: Set<Int>): Int =
        (1..state.size).count { p ->
            p !in exclude && cache.guaranteedRoomOf(p) == room
        }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        if (sameRoomPairs(state).isEmpty()) return null
        val cache = DomainCache(state)

        // Rule A: volles Gebiet für alle anderen gesperrt.
        for (room in state.regions.distinct()) {
            val cap = state.capacityOf(room)
            if (forcedInRoom(cache, state, room, emptySet()) < cap) continue
            for (p in cache.unplaced()) {
                if (cache.guaranteedRoomOf(p) == room) continue
                val step = eliminationStep(
                    state, id, difficultyWeight, p,
                    state.candidates[p].filter { state.regions[it] == room },
                    emptyList(),
                    "Gebiet $room fasst hoechstens $cap Personen und ist voll – Person $p kann nicht mehr hinein.",
                    stepIndex
                )
                if (step != null) return step
            }
        }

        // Rule B: sameRoom-Paar braucht zwei freie Plaetze.
        for ((p, q) in sameRoomPairs(state)) {
            if (cache.cellOf(p) >= 0) continue
            val shared = cache.roomsOf(p).filter { it in cache.roomsOf(q) }
            for (room in shared) {
                if (forcedInRoom(cache, state, room, setOf(p, q)) + 2 <= state.capacityOf(room)) continue
                for (pid in listOf(p, q)) {
                    if (cache.cellOf(pid) >= 0) continue
                    val step = eliminationStep(
                        state, id, difficultyWeight, pid,
                        state.candidates[pid].filter { state.regions[it] == room },
                        emptyList(),
                        "Person $p und Person $q teilen ein Gebiet – Gebiet $room hat dafuer keinen Platz mehr.",
                        stepIndex
                    )
                    if (step != null) return step
                }
            }
        }
        return null
    }
}

/**
 * Referenz: RoomAssignmentTechnique (difficulty 4) – „genau N leere Gebiete“,
 * sobald die leeren Gebiete feststehen: Die N−(R−N) „Doppel-Verdächtigen“
 * muessen die durch Clues zum Teilen gezwungenen (never-alone) sein. Sind es
 * genau so viele, ist jeder andere Verdächtigte Allein-Beleger seines Gebiets:
 * Reservierung und Confine wie bei RoomCoverage.
 */
internal object RoomAssignmentRule : DeductionRule {
    override val id = "room_assignment"
    override val description = "Leere Gebiete fest + nie-allein-Verdächtige = Allein-Beleger-Bijektion."
    override val difficultyWeight = 4

    /** Referenz neverAlone: ein Clue, der zum Teilen eines Gebiets zwingt. */
    private fun neverAlone(state: DeductionState, clue: MurdokuClue): Boolean = when (clue.type) {
        MurdokuClueType.ROOM_COMPANION -> clue.value2 >= 1
        MurdokuClueType.NOT_ALONE, MurdokuClueType.SAME_AREA_AS,
        MurdokuClueType.ALONE_WITH, MurdokuClueType.ROOM_EXISTS -> true
        MurdokuClueType.ROOM_ATTRIBUTE ->
            clue.value2 == 1 && clue.other2 == 1 && maxOf(1, clue.value3) >= 1
        MurdokuClueType.AND_OF -> clue.alternatives.any { neverAlone(state, it) }
        else -> false
    }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val clue = state.clues.firstOrNull { it.type == MurdokuClueType.EMPTY_AREAS } ?: return null
        val cache = DomainCache(state)
        val suspects = state.suspects()
        val allRooms = state.regions.distinct()
        val reachable: (Int) -> Boolean = { room -> suspects.any { room in cache.roomsOf(it) } }
        val deadRooms = allRooms.filter { !reachable(it) }
        if (deadRooms.size != clue.value) return null
        val liveRooms = allRooms.filter(reachable)

        val surplus = suspects.size - liveRooms.size
        val wild = suspects.filter { s -> state.clues.any { it.suspect == s && neverAlone(state, it) } }
        if (surplus > 1 || wild.size != surplus) return null
        val isWild = wild.toSet()
        val core = suspects.filter { it !in isWild }
        if (core.size != liveRooms.size) return null

        // (1) Kern-Verdächtiger mit sicherem Gebiet reserviert es.
        for (sid in core) {
            val room = cache.guaranteedRoomOf(sid) ?: continue
            for (other in cache.unplaced()) {
                if (other == sid || other in isWild || other == state.victimPerson) continue
                val step = eliminationStep(
                    state, id, difficultyWeight, other,
                    state.candidates[other].filter { state.regions[it] == room },
                    listOf(state.clues.indexOf(clue)),
                    "Jedes belegte Gebiet hat einen eigenen Allein-Beleger – Gebiet $room gehört Person $sid.",
                    stepIndex
                )
                if (step != null) return step
            }
        }

        // (2) Gebiet mit genau einem Kern-Verdächtigen confinet ihn.
        for (room in liveRooms) {
            val reach = core.filter { cache.cellOf(it) < 0 && room in cache.roomsOf(it) }
            if (reach.size != 1) continue
            val p = reach[0]
            if (cache.roomsOf(p).size == 1) continue
            val step = eliminationStep(
                state, id, difficultyWeight, p,
                state.candidates[p].filter { state.regions[it] != room },
                listOf(state.clues.indexOf(clue)),
                "Nur Person $p kann Gebiet $room noch alleine belegen – es braucht einen Beleger, also steht sie dort.",
                stepIndex
            )
            if (step != null) return step
        }
        return null
    }
}
