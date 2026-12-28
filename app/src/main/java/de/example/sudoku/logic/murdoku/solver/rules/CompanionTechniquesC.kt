package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuTraits

/**
 * Referenz-Techniken Batch C2: RoomBijection, GroupRoom (allein-mit-Gruppe),
 * CompanionRoomFit, CompanionPairing, ObjectPigeonhole.
 */

/** Referenz combinations.ts – alle k-Teilmengen in stabiler Reihenfolge. */
internal fun combinationsOf(items: List<Int>, k: Int): List<List<Int>> {
    if (k == 0) return listOf(emptyList())
    if (items.size < k) return emptyList()
    val out = mutableListOf<List<Int>>()
    for (i in 0..items.size - k) {
        for (rest in combinationsOf(items.drop(i + 1), k - 1)) {
            out.add(listOf(items[i]) + rest)
        }
    }
    return out
}

/** Ist der Clue am Zell-Paar (Subjekt auf [cp], Ziel auf [cq]) definitiv verletzt? */
internal fun violatedAtPair(
    state: DeductionState, clue: MurdokuClue, subject: Int, cp: Int, target: Int, cq: Int
): Boolean {
    val trial = state.values.copyOf()
    val personCell = IntArray(state.size + 1) { -1 }
    for (i in trial.indices) if (trial[i] != 0) personCell[trial[i]] = i
    trial[cp] = subject
    personCell[subject] = cp
    if (target != subject) {
        trial[cq] = target
        personCell[target] = cq
    }
    return MurdokuClueEval.violated(
        clue, trial, state.size, state.regions, state.victimCell, state.objects,
        personCell, state.victimPerson, attributes = state.attributes, features = state.features,
        width = state.width, height = state.height, ground = state.ground
    )
}

/** Richtungs-/Offset-Beziehungen zwischen zwei VERDÄCHTIGEN (auch in AND_OF). */
internal fun positionalRelations(state: DeductionState): List<Triple<Int, Int, MurdokuClue>> {
    val suspects = state.suspects().toSet()
    fun relOf(clue: MurdokuClue, subject: Int): List<Pair<Int, MurdokuClue>> = when (clue.type) {
        MurdokuClueType.NORTH_OF, MurdokuClueType.SOUTH_OF,
        MurdokuClueType.EAST_OF, MurdokuClueType.WEST_OF,
        MurdokuClueType.NE_OF, MurdokuClueType.SE_OF,
        MurdokuClueType.SW_OF, MurdokuClueType.NW_OF,
        MurdokuClueType.EXACT_ROW_OFFSET, MurdokuClueType.EXACT_COL_OFFSET ->
            listOf(clue.other to clue)
        MurdokuClueType.AND_OF -> clue.alternatives.flatMap { relOf(it, subject) }
        else -> emptyList()
    }
    return state.clues.flatMap { c ->
        if (c.isBoardClue) emptyList() else relOf(c, c.suspect)
    }.filter { (target, clue) -> target in suspects && clue.suspect in suspects }
        .map { (target, clue) -> Triple(clue.suspect, target, clue) }
}

/**
 * Referenz: RoomBijectionTechnique (difficulty 4) – „kein leeres Gebiet“ plus
 * geschlossene Gruppe von k Verdächtigen auf genau k Gebieten (kein Außenstehender
 * erreicht sie): Die Gruppe füllt die Gebiete 1:1. Eine Mitgliedszelle ist
 * unmöglich, wenn KEINE Zuteilung der Gruppe – mit dem Mitglied in ihrem Gebiet –
 * alle Richtungs-Beziehungen zwischen Mitgliedern erfüllen kann.
 */
internal object RoomBijectionRule : DeductionRule {
    override val id = "room_bijection"
    override val description = "Geschlossene Gruppe füllt ihre Gebiete 1:1 – Richtungs-Beziehungen schneiden Zellen."
    override val difficultyWeight = 4

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        if (state.clues.none { it.type == MurdokuClueType.EMPTY_AREAS && it.value == 0 }) return null
        val relations = positionalRelations(state)
        if (relations.isEmpty()) return null
        val cache = DomainCache(state)
        val suspects = state.suspects()
        val unplaced = cache.unplaced().filter { it != state.victimPerson }
        val maxK = minOf(4, unplaced.size - 1)
        for (k in 2..maxK) {
            for (group in combinationsOf(unplaced, k)) {
                val rooms = mutableSetOf<Int>()
                for (g in group) rooms.addAll(cache.roomsOf(g))
                if (rooms.size != k) continue
                val outsiderInside = suspects.any { s ->
                    s !in group && cache.roomsOf(s).any { it in rooms }
                }
                if (outsiderInside) continue
                val step = resolve(state, cache, group, rooms.toList(), relations, stepIndex)
                if (step != null) return step
            }
        }
        return null
    }

    private fun resolve(
        state: DeductionState, cache: DomainCache, group: List<Int>, rooms: List<Int>,
        relations: List<Triple<Int, Int, MurdokuClue>>, stepIndex: Int
    ): DeductionStep? {
        val inGroup = group.toSet()
        val couplings = relations.filter { it.first in inGroup && it.second in inGroup }
        if (couplings.isEmpty()) return null
        for (g in group) {
            for (room in cache.roomsOf(g)) {
                if (matchable(state, cache, group, rooms, couplings, mapOf(g to room))) continue
                val step = eliminationStep(
                    state, id, difficultyWeight, g,
                    state.candidates[g].filter { state.regions[it] == room },
                    emptyList(),
                    "Personen ${group.joinToString(", ")} füllen die Gebiete ${rooms.sorted().joinToString(", ")} 1:1 – " +
                        "die Beziehung von Person $g verbietet Gebiet $room.",
                    stepIndex
                )
                if (step != null) return step
            }
        }
        return null
    }

    /** Erfüllt IRGENDEINE Zuteilung der Gruppe auf verschiedene Gebiete alle Kopplungen? */
    private fun matchable(
        state: DeductionState, cache: DomainCache, group: List<Int>, rooms: List<Int>,
        couplings: List<Triple<Int, Int, MurdokuClue>>, fixed: Map<Int, Int>
    ): Boolean {
        val assign = HashMap(fixed)
        val used = HashSet(fixed.values)
        val rest = group.filter { it !in assign }
        fun allHold(): Boolean = couplings.all { (subject, target, clue) ->
            val rp = assign[subject] ?: return@all false
            val rq = assign[target] ?: return@all false
            compatible(state, cache, subject, rp, target, rq, clue)
        }
        fun bt(i: Int): Boolean {
            if (i == rest.size) return allHold()
            val g = rest[i]
            for (room in rooms) {
                if (room in used) continue
                assign[g] = room
                used.add(room)
                if (bt(i + 1)) return true
                assign.remove(g)
                used.remove(room)
            }
            return false
        }
        return bt(0)
    }

    /** Kann die Kopplung mit Subjekt in [rp] und Ziel in [rq] halten? */
    private fun compatible(
        state: DeductionState, cache: DomainCache, subject: Int, rp: Int,
        target: Int, rq: Int, clue: MurdokuClue
    ): Boolean {
        fun cellsOf(p: Int, room: Int): List<Int> =
            (if (cache.cellOf(p) >= 0) setOf(cache.cellOf(p)) else cache.domain(p))
                .filter { state.regions[it] == room }
        val pCells = cellsOf(subject, rp)
        val qCells = cellsOf(target, rq)
        for (cp in pCells) {
            for (cq in qCells) {
                if (cp == cq) continue
                if (!violatedAtPair(state, clue, subject, cp, target, cq)) return true
            }
        }
        return false
    }
}

/**
 * Referenz: GroupRoomTechnique (difficulty 5) – „allein mit [Person] und N
 * Merkmals-Extras“: Subjekt + namentliche Person + Extras bilden EINE Gruppe.
 * Lokale Clue-Form: ALONE_WITH(other = Person, other2/value = Extra-Merkmal,
 * value2 = Extra-Anzahl, value3 = Richtung).
 */
internal object GroupRoomRule : DeductionRule {
    override val id = "group_room"
    override val description = "allein-mit-Gruppe: Gebiets-Ausschluss, Sättigung, Extra-Identifikation, Richtung."
    override val difficultyWeight = 5

    private fun aloneWithClues(state: DeductionState): List<MurdokuClue> =
        state.clues.flatMap { c ->
            when {
                c.isBoardClue -> emptyList()
                c.type == MurdokuClueType.ALONE_WITH -> listOf(c)
                c.type == MurdokuClueType.AND_OF -> c.alternatives.filter { it.type == MurdokuClueType.ALONE_WITH }
                else -> emptyList()
            }
        }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val clues = aloneWithClues(state)
        if (clues.isEmpty()) return null
        val cache = DomainCache(state)
        for (clue in clues) {
            val step = applyRoomExclusion(state, cache, clue, stepIndex)
                ?: applyRoomSaturation(state, cache, clue, stepIndex)
                ?: applyMemberIdentification(state, cache, clue, stepIndex)
                ?: applyDirFeasibility(state, cache, clue, stepIndex)
            if (step != null) return step
        }
        return null
    }

    /** Mögliche Extra-Personen (Merkmal passt, nicht in der Gruppe, nie Opfer). */
    private fun extraCandidates(state: DeductionState, clue: MurdokuClue): List<Int> =
        state.suspects().filter { p ->
            p != clue.suspect && p != clue.other &&
                (clue.other2 == 0 || MurdokuTraits.matches(state.attributes.getOrElse(p) { 0 }, clue.other2, clue.value))
        }

    private fun canBeIn(cache: DomainCache, state: DeductionState, p: Int, room: Int): Boolean =
        (if (cache.cellOf(p) >= 0) setOf(cache.cellOf(p)) else cache.domain(p)).any { state.regions[it] == room }

    private fun certainRoom(cache: DomainCache, p: Int): Int? = cache.guaranteedRoomOf(p)

    /** Regel 1: Gebiete streichen, die die Gruppe nachweislich nicht belegen kann. */
    private fun applyRoomExclusion(
        state: DeductionState, cache: DomainCache, clue: MurdokuClue, stepIndex: Int
    ): DeductionStep? {
        val members = listOf(clue.suspect, clue.other)
        val groupSize = members.size + clue.value2
        val extras = extraCandidates(state, clue)
        val rooms = mutableSetOf<Int>()
        for (m in members) rooms.addAll(cache.roomsOf(m))

        for (room in rooms) {
            // Mitglied ohne Zelle im Gebiet erledigt die ganze Gruppe.
            if (members.any { !canBeIn(cache, state, it, room) }) {
                return eliminateFromMembers(state, cache, members, room, clue,
                    "Ein Mitglied der Gruppe kann Gebiet $room nicht erreichen – die ganze Gruppe scheidet dort aus.", stepIndex)
            }
            // Jemand Fremdes ist sicher im Gebiet (Opfer oder nicht passender Outsider
            // oder mehr garantierte Matcher als Slots).
            var guaranteedExtras = 0
            for (p in 1..state.size) {
                if (p in members) continue
                if (certainRoom(cache, p) != room) continue
                if (p == state.victimPerson || p !in extras) {
                    return eliminateFromMembers(state, cache, members, room, clue,
                        "In Gebiet $room steht sicher jemand, der nicht zur Gruppe gehört.", stepIndex)
                }
                if (++guaranteedExtras > clue.value2) {
                    return eliminateFromMembers(state, cache, members, room, clue,
                        "In Gebiet $room stehen bereits mehr garantierte Extras als frei sind.", stepIndex)
                }
            }
            // Zu wenige mögliche Extras erreichen das Gebiet.
            if (extras.count { canBeIn(cache, state, it, room) } < clue.value2) {
                return eliminateFromMembers(state, cache, members, room, clue,
                    "Zu wenige mögliche Extras können Gebiet $room erreichen.", stepIndex)
            }
            // Das Gebiet fasst die Gruppe geometrisch nicht.
            if (state.capacityOf(room) < groupSize) {
                return eliminateFromMembers(state, cache, members, room, clue,
                    "Gebiet $room fasst hoechstens ${state.capacityOf(room)} Personen – die Gruppe braucht $groupSize.", stepIndex)
            }
        }
        return null
    }

    private fun eliminateFromMembers(
        state: DeductionState, cache: DomainCache, members: List<Int>, room: Int,
        clue: MurdokuClue, why: String, stepIndex: Int
    ): DeductionStep? {
        for (m in members) {
            if (cache.cellOf(m) >= 0) continue
            val step = eliminationStep(
                state, id, difficultyWeight, m,
                state.candidates[m].filter { state.regions[it] == room },
                state.clueIndicesOf(clue.suspect), why, stepIndex
            )
            if (step != null) return step
        }
        return null
    }

    /** Regel 5: Subjekt-Gebiet sicher und alle Extra-Slots garantiert besetzt → Fremde raus. */
    private fun applyRoomSaturation(
        state: DeductionState, cache: DomainCache, clue: MurdokuClue, stepIndex: Int
    ): DeductionStep? {
        val room = certainRoom(cache, clue.suspect) ?: return null
        val extras = extraCandidates(state, clue)
        val guaranteed = extras.filter { certainRoom(cache, it) == room }
        if (guaranteed.size < clue.value2) return null
        val keep = setOf(clue.suspect, clue.other) + guaranteed
        for (other in cache.unplaced()) {
            if (other in keep) continue
            val step = eliminationStep(
                state, id, difficultyWeight, other,
                state.candidates[other].filter { state.regions[it] == room },
                state.clueIndicesOf(clue.suspect),
                "Das Gebiet von Person ${clue.suspect} ist mit seiner Gruppe voll – Person $other kann nicht hinein.",
                stepIndex
            )
            if (step != null) return step
        }
        return null
    }

    /** Regeln 2+3: Subjekt-Gebiet sicher → Extras identifizieren (+ Richtung). */
    private fun applyMemberIdentification(
        state: DeductionState, cache: DomainCache, clue: MurdokuClue, stepIndex: Int
    ): DeductionStep? {
        if (clue.value2 <= 0) return null
        val room = certainRoom(cache, clue.suspect) ?: return null
        val possible = extraCandidates(state, clue).filter { canBeIn(cache, state, it, room) }
        if (possible.size != clue.value2) return null
        for (p in possible) {
            if (cache.cellOf(p) >= 0) continue
            val step = eliminationStep(
                state, id, difficultyWeight, p,
                state.candidates[p].filter { state.regions[it] != room },
                state.clueIndicesOf(clue.suspect),
                "Nur ${possible.size} mögliche Extras bleiben für Person ${clue.suspect} – Person $p steht sicher im Gebiet $room.",
                stepIndex
            )
            if (step != null) return step
        }
        // Richtung: genau ein Extra, eins von beiden platziert → das andere entlang der Achse schneiden.
        if (clue.value3 > 0 && clue.value2 == 1) {
            val extra = possible[0]
            val step = applyDirection(state, clue, clue.suspect, extra, false, stepIndex)
                ?: applyDirection(state, clue, extra, clue.suspect, true, stepIndex)
            if (step != null) return step
        }
        return null
    }

    /** Extra/Subject-Richtung: Anker platziert → Beweglicher entlang der Halbebene schneiden. */
    private fun applyDirection(
        state: DeductionState, clue: MurdokuClue, subject: Int, extra: Int,
        anchorIsExtra: Boolean, stepIndex: Int
    ): DeductionStep? {
        val anchor = if (anchorIsExtra) extra else subject
        val movable = if (anchorIsExtra) subject else extra
        val anchorCell = state.values.indexOf(anchor)
        if (anchorCell < 0 || state.values.indexOf(movable) >= 0) return null
        val dir = clue.value3 - 1
        val removed = state.candidates[movable].filter { c ->
            val ok = de.example.sudoku.logic.murdoku.clues.ObjectCluePredicates.inDirection8(
                dir, if (anchorIsExtra) c else anchorCell, if (anchorIsExtra) anchorCell else c, state.width
            )
            !ok
        }
        return eliminationStep(
            state, id, difficultyWeight, movable, removed,
            state.clueIndicesOf(clue.suspect),
            "Richtungs-Bedingung des allein-mit-Hinweises schneidet Zellen von Person $movable.", stepIndex
        )
    }

    /** Regel 4: Richtungs-Machbarkeit im sicheren Subjekt-Gebiet (genau ein Extra). */
    private fun applyDirFeasibility(
        state: DeductionState, cache: DomainCache, clue: MurdokuClue, stepIndex: Int
    ): DeductionStep? {
        if (clue.value3 <= 0 || clue.value2 != 1) return null
        val room = certainRoom(cache, clue.suspect) ?: return null
        val extras = extraCandidates(state, clue)
        val dir = clue.value3 - 1
        fun dirOk(extraCell: Int, subjectCell: Int): Boolean =
            de.example.sudoku.logic.murdoku.clues.ObjectCluePredicates.inDirection8(dir, subjectCell, extraCell, state.width)
        fun clashes(a: Int, b: Int): Boolean =
            a == b || MurdokuGeometry.rowOf(a, state.width) == MurdokuGeometry.rowOf(b, state.width) ||
                MurdokuGeometry.colOf(a, state.width) == MurdokuGeometry.colOf(b, state.width)

        fun cellsOf(p: Int): Set<Int> = if (cache.cellOf(p) >= 0) setOf(cache.cellOf(p)) else cache.domain(p)
        val subjectCells = cellsOf(clue.suspect).filter { state.regions[it] == room }

        // (a) Extra-Zelle im Gebiet braucht ein nicht-konfligierendes Subjekt-Feld in Richtung.
        for (p in extras) {
            if (cache.cellOf(p) >= 0) continue
            val removed = state.candidates[p].filter { c ->
                state.regions[c] == room &&
                    subjectCells.none { b -> !clashes(b, c) && dirOk(c, b) }
            }
            val step = eliminationStep(
                state, id, difficultyWeight, p, removed,
                state.clueIndicesOf(clue.suspect),
                "In Gebiet $room könnte Person $p dem Richtungs-Hinweis nie genügen – die Zelle entfällt.", stepIndex
            )
            if (step != null) return step
        }

        // (b) Subjekt-Zelle braucht ein mögliches Extra-Feld in Richtung.
        if (cache.cellOf(clue.suspect) < 0) {
            val removed = state.candidates[clue.suspect].filter { b ->
                extras.none { p ->
                    cellsOf(p).any { c -> state.regions[c] == room && !clashes(b, c) && dirOk(c, b) }
                }
            }
            val step = eliminationStep(
                state, id, difficultyWeight, clue.suspect, removed,
                state.clueIndicesOf(clue.suspect),
                "Von dieser Zelle aus könnte kein Extra die Richtung erfüllen – sie entfällt.", stepIndex
            )
            if (step != null) return step
        }
        return null
    }
}
