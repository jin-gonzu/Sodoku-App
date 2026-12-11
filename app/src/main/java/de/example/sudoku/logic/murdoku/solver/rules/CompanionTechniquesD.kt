package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.besideObjectOfType
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuTraits

/**
 * Referenz-Techniken Batch C2 (Teil 2): CompanionRoomFit, CompanionPairing,
 * ObjectPigeonhole.
 */

/** Passt Person [p] zur WHO-Bindung eines ROOM_EXISTS-Clues (Person überschreibt Merkmal)? */
private fun matchesWho(state: DeductionState, clue: MurdokuClue, p: Int): Boolean =
    if (clue.other != 0) p == clue.other
    else clue.other2 == 0 || MurdokuTraits.matches(state.attributes.getOrElse(p) { 0 }, clue.other2, clue.value)

/** Qualifiziert Zelle [cell] die Positions-Relation des ROOM_EXISTS-Clues? */
private fun roomExistsCellOk(state: DeductionState, clue: MurdokuClue, cell: Int): Boolean = when (clue.value2) {
    0 -> state.objects.getOrElse(cell) { 0 } == clue.value3 ||
            state.ground.getOrElse(cell) { 0 } == clue.value3
    1 -> besideObjectOfType(cell, clue.value3, state.width, state.height, state.regions, state.objects, state.ground)
    2 -> MurdokuGeometry.isCorner(cell, state.width, state.height, state.regions)
    3 -> MurdokuGeometry.isAtWall(cell, state.width, state.height, state.regions)
    4 -> state.features.hasWindow(cell)
    5 -> state.features.hasDoor(cell)
    else -> true
}

/**
 * Referenz: CompanionRoomFitTechnique (difficulty 4) – Within-room-Feasibility:
 * Braucht ein Hinweis N passende Mitbewerber im Gebiet, ist eine Kandidatenzelle
 * unmöglich, wenn sich diese N Personen dort nicht platzieren lassen (verschiedene
 * Zeilen UND Spalten, innerhalb ihrer Domänen, auf qualifizierenden Zellen).
 */
internal object CompanionRoomFitRule : DeductionRule {
    override val id = "companion_fit"
    override val description = "Nötige Begleiter müssen physisch ins Gebiet passen – sonst entfällt die Zelle."
    override val difficultyWeight = 4

    private class Demand(val count: Int, val matches: (Int) -> Boolean, val cellOk: (Int) -> Boolean)

    private fun demandsOf(state: DeductionState, clue: MurdokuClue, subject: Int): List<Demand> = when {
        clue.type == MurdokuClueType.ROOM_COMPANION -> listOf(
            Demand(clue.value2, { p ->
                p != subject && p != state.victimPerson &&
                    MurdokuTraits.matches(state.attributes.getOrElse(p) { 0 }, clue.other, clue.value)
            }, { true })
        )
        clue.type == MurdokuClueType.ROOM_EXISTS -> listOf(
            Demand(1, { p -> p != subject && matchesWho(state, clue, p) }, { c -> roomExistsCellOk(state, clue, c) })
        )
        clue.type == MurdokuClueType.ROOM_ATTRIBUTE &&
            clue.value2 == 1 && clue.other2 == 1 && maxOf(1, clue.value3) >= 2 -> listOf(
            Demand(maxOf(1, clue.value3), { p ->
                p != subject && p != state.victimPerson &&
                    MurdokuTraits.matches(state.attributes.getOrElse(p) { 0 }, clue.other, clue.value)
            }, { true })
        )
        clue.type == MurdokuClueType.AND_OF -> clue.alternatives.flatMap { demandsOf(state, it, subject) }
        else -> emptyList()
    }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        for (clue in state.clues) {
            if (clue.isBoardClue) continue
            val subject = clue.suspect
            if (cache.cellOf(subject) >= 0) continue
            val demands = demandsOf(state, clue, subject)
            if (demands.isEmpty()) continue
            val bad = state.candidates[subject].filter { cell ->
                val room = state.regions[cell]
                demands.any { !canSeat(cache, state, subject, cell, room, it) }
            }
            val step = eliminationStep(
                state, id, difficultyWeight, subject, bad,
                state.clueIndicesOf(subject),
                "Die nötigen Begleiter von Person $subject passen neben dieser Zelle nicht ins Gebiet.", stepIndex
            )
            if (step != null) return step
        }
        return null
    }

    /** Passen [Demand.count] passende Begleiter neben dem Subjekt auf [subjCell] ins Gebiet? */
    private fun canSeat(
        cache: DomainCache, state: DeductionState, subject: Int, subjCell: Int, room: Int, d: Demand
    ): Boolean {
        if (d.count <= 0) return true
        val subRow = subjCell / state.width
        val subCol = subjCell % state.width
        var need = d.count
        for (p in 1..state.size) {
            if (p == subject || !d.matches(p)) continue
            val pc = cache.cellOf(p)
            if (pc >= 0 && state.regions[pc] == room && d.cellOk(pc)) need--
        }
        if (need <= 0) return true
        data class Seat(val person: Int, val cell: Int, val row: Int, val col: Int)
        val seats = mutableListOf<Seat>()
        for (p in cache.unplaced()) {
            if (p == subject || !d.matches(p)) continue
            for (cell in cache.domain(p)) {
                if (state.regions[cell] != room || cell == subjCell) continue
                val row = cell / state.width
                val col = cell % state.width
                if (row == subRow || col == subCol) continue
                if (!d.cellOk(cell)) continue
                seats.add(Seat(p, cell, row, col))
            }
        }
        val usedP = mutableSetOf<Int>()
        val usedR = mutableSetOf<Int>()
        val usedC = mutableSetOf<Int>()
        fun pick(from: Int, need: Int): Boolean {
            if (need == 0) return true
            for (i in from until seats.size) {
                val s = seats[i]
                if (s.person in usedP || s.row in usedR || s.col in usedC) continue
                usedP.add(s.person); usedR.add(s.row); usedC.add(s.col)
                if (pick(i + 1, need - 1)) {
                    usedP.remove(s.person); usedR.remove(s.row); usedC.remove(s.col)
                    return true
                }
                usedP.remove(s.person); usedR.remove(s.row); usedC.remove(s.col)
            }
            return false
        }
        return pick(0, need)
    }
}

/**
 * Referenz: CompanionPairingTechnique (difficulty 5) – Taubenschlag über ein
 * knappes Merkmal: Mehrere Verdächtige brauchen je eine passende Person in
 * PAARWEISE VERSCHIEDENEN Gebieten; können genau so viele passende Personen
 * dorthin wie Demandenten, ist jede davon auf diese Gebiete festgelegt.
 */
internal object CompanionPairingRule : DeductionRule {
    override val id = "companion_pairing"
    override val description = "Knappe Merkmals-Träger sind genau so viele wie Bedarf – sie sind festgelegt."
    override val difficultyWeight = 5

    private class Demand(val attr: Int, val value: Int, val exclusive: MutableList<Int>, val shared: MutableList<Int>)

    private fun demands(state: DeductionState): List<Demand> {
        val map = LinkedHashMap<Pair<Int, Int>, Demand>()
        fun get(attr: Int, value: Int): Demand =
            map.getOrPut(attr to value) { Demand(attr, value, mutableListOf(), mutableListOf()) }
        for (c in state.clues) {
            if (c.isBoardClue) continue
            when (c.type) {
                MurdokuClueType.ROOM_COMPANION ->
                    if (c.value2 == 1) get(c.other, c.value).exclusive.add(c.suspect)
                MurdokuClueType.ROOM_EXISTS ->
                    if (c.other2 != 0) get(c.other2, c.value).shared.add(c.suspect)
                MurdokuClueType.AND_OF -> {
                    for (inner in c.alternatives) {
                        if (inner.type == MurdokuClueType.ROOM_COMPANION && inner.value2 == 1) {
                            get(inner.other, inner.value).exclusive.add(c.suspect)
                        } else if (inner.type == MurdokuClueType.ROOM_EXISTS && inner.other2 != 0) {
                            get(inner.other2, inner.value).shared.add(c.suspect)
                        }
                    }
                }
                else -> {}
            }
        }
        return map.values.toList()
    }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        val victim = state.victimPerson
        for (d in demands(state)) {
            // Opfer als moeglicher Erfüller -> Demand überspringen (Referenz).
            if (victim > 0 && MurdokuTraits.matches(state.attributes.getOrElse(victim) { 0 }, d.attr, d.value)) continue

            val consumers = if (d.shared.size <= 1) d.exclusive + d.shared else d.exclusive
            fun placedSatisfies(id: Int): Boolean {
                val rooms = cache.roomsOf(id)
                for (pid in 1..state.size) {
                    if (pid == victim || pid == id) continue
                    val pc = cache.cellOf(pid)
                    if (pc < 0) continue
                    if (MurdokuTraits.matches(state.attributes.getOrElse(pid) { 0 }, d.attr, d.value) &&
                        state.regions[pc] in rooms
                    ) return true
                }
                return false
            }
            val open = consumers.filter { cache.cellOf(it) < 0 && !placedSatisfies(it) }
            if (open.size < 2) continue

            val consumerRooms = open.flatMapTo(HashSet()) { cache.roomsOf(it) }
            val available = cache.unplaced().filter { p ->
                p != victim && p !in open &&
                    MurdokuTraits.matches(state.attributes.getOrElse(p) { 0 }, d.attr, d.value) &&
                    cache.roomsOf(p).any { it in consumerRooms }
            }
            if (available.size != open.size) continue

            for (pid in available) {
                val step = eliminationStep(
                    state, id, difficultyWeight, pid,
                    state.candidates[pid].filter { state.regions[it] !in consumerRooms },
                    emptyList(),
                    "Genau so viele Merkmals-Träger wie Bedarf – Person $pid gehört in die Gebiete der Bedarfs-Verdächtigen.",
                    stepIndex
                )
                if (step != null) return step
            }
        }
        return null
    }
}

/**
 * Referenz: ObjectPigeonholeTechnique (difficulty 5) – Taubenschlag auf einem
 * begehbaren Objekt-Typ: Mehrere sicher DRAUF stehende Personen (onObject-
 * Verdächtige + höchstens ein anonymer roomExists-on-Beleger) brauchen eine
 * nicht-konfligierende (Zeile/Spalte) Platzierung auf den Objektzellen. Eine
 * Objektzelle, deren Belegung die Platzierung zerstören würde, bleibt leer.
 */
internal object ObjectPigeonholeRule : DeductionRule {
    override val id = "object_pigeonhole"
    override val description = "Sicher auf dem Objekt stehende Personen brauchen nicht-konfligierende Zellen."
    override val difficultyWeight = 5

    private fun onObjectTypes(state: DeductionState): Set<Int> =
        state.clues.flatMapTo(HashSet()) { c ->
            when {
                c.isBoardClue -> emptyList()
                c.type == MurdokuClueType.ON_OBJECT -> listOf(c.other)
                c.type == MurdokuClueType.ROOM_EXISTS && c.value2 == 0 && c.value3 > 0 -> listOf(c.value3)
                c.type == MurdokuClueType.AND_OF -> c.alternatives.flatMap {
                    if (it.type == MurdokuClueType.ON_OBJECT) listOf(it.other)
                    else emptyList()
                }
                else -> emptyList()
            }
        }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        for (type in onObjectTypes(state).sorted()) {
            val step = applyType(state, cache, type, stepIndex)
            if (step != null) return step
        }
        return null
    }

    private fun applyType(state: DeductionState, cache: DomainCache, type: Int, stepIndex: Int): DeductionStep? {
        val objCells = (0 until state.cellCount).filter {
            state.objects.getOrElse(it) { 0 } == type || state.ground.getOrElse(it) { 0 } == type
        }
        if (objCells.isEmpty()) return null

        val demands = mutableListOf<List<Int>>()
        val onObjSuspects = mutableListOf<Int>()
        // (1) Verdächtige mit onObject-Clue (unplatziert) – konkrete Demand-Personen.
        for (p in state.suspects()) {
            if (cache.cellOf(p) >= 0) continue
            val onClue = state.clues.any {
                !it.isBoardClue && it.suspect == p && (
                    it.type == MurdokuClueType.ON_OBJECT ||
                        (it.type == MurdokuClueType.AND_OF && it.alternatives.any { a -> a.type == MurdokuClueType.ON_OBJECT })
                    )
            }
            if (!onClue) continue
            val cells = cache.domain(p).filter { it in objCells }
            if (cells.isEmpty()) return null
            demands.add(cells)
            onObjSuspects.add(p)
        }
        // (2) Höchstens EIN anonymer Beleger aus roomExists(… on type).
        var anonAdded = false
        for (clue in state.clues) {
            if (anonAdded) break
            if (clue.isBoardClue || clue.type != MurdokuClueType.ROOM_EXISTS) continue
            if (clue.value2 != 0 || clue.value3 != type) continue
            val e = clue.suspect
            if (onObjSuspects.any { matchesWho(state, clue, it) }) continue
            val eCells = if (cache.cellOf(e) >= 0) setOf(cache.cellOf(e)) else cache.domain(e)
            val rooms = eCells.mapTo(HashSet()) { state.regions[it] }
            val matchers = state.suspects().filter { it != e && matchesWho(state, clue, it) }
            if (matchers.isEmpty()) continue
            val mCells = objCells.filter { c ->
                c in objCells && state.regions[c] in rooms &&
                    matchers.any { m ->
                        if (cache.cellOf(m) >= 0) cache.cellOf(m) == c else c in cache.domain(m)
                    }
            }
            if (mCells.isNotEmpty()) {
                demands.add(mCells)
                anonAdded = true
            }
        }
        if (demands.size < 2) return null

        // Nicht-konfligierende Platzierung der Demand-Personen, keine auf forb.
        fun feasible(people: List<List<Int>>, forb: (Int) -> Boolean): Boolean {
            fun go(i: Int, rows: MutableSet<Int>, cols: MutableSet<Int>): Boolean {
                if (i == people.size) return true
                for (c in people[i]) {
                    if (forb(c)) continue
                    val r = c / state.width
                    val col = c % state.width
                    if (r in rows || col in cols) continue
                    rows.add(r); cols.add(col)
                    if (go(i + 1, rows, cols)) {
                        rows.remove(r); cols.remove(col)
                        return true
                    }
                    rows.remove(r); cols.remove(col)
                }
                return false
            }
            return go(0, mutableSetOf(), mutableSetOf())
        }

        val occupied = (0 until state.cellCount).filter { state.values[it] != 0 }.toSet()
        for (c0 in objCells) {
            if (c0 in occupied) continue
            if (cache.unplaced().none { c0 in cache.domain(it) }) continue
            val r0 = c0 / state.width
            val col0 = c0 % state.width
            val forb: (Int) -> Boolean = { c -> c == c0 || c / state.width == r0 || c % state.width == col0 }
            if (feasible(demands, forb)) continue
            // Darf wenigstens eine Demand-Person selbst dort stehen?
            var canOccupy = false
            for (i in demands.indices) {
                if (c0 !in demands[i]) continue
                if (feasible(demands.filterIndexed { j, _ -> j != i }, forb)) {
                    canOccupy = true
                    break
                }
            }
            if (canOccupy) continue
            for (p in cache.unplaced()) {
                val step = eliminationStep(
                    state, id, difficultyWeight, p, listOf(c0), emptyList(),
                    "Die sicher auf dem Objekt stehenden Personen brauchen ihre Zellen – Zelle $c0 bleibt dafuer leer.",
                    stepIndex
                )
                if (step != null) return step
            }
        }
        return null
    }
}
