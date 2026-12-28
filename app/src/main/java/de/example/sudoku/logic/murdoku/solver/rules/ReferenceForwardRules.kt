package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.MurdokuInstances
import de.example.sudoku.logic.murdoku.clues.CluePredicates
import de.example.sudoku.logic.murdoku.clues.EvalContext
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuTraits

/**
 * Forward-Techniken aus dem Referenzprojekt (forward.ts / techniques/), Port
 * auf die lokale DeductionRule-Architektur. Jede Regel entfernt nur bewiesen
 * unmögliche Zellen; die echte Lösung überlebt immer.
 *
 * Reihenfolge wie in createForwardTechniques: uniqueConstraint (1),
 * hiddenSingle-row/col (2), forcedCell (1), relational (3), sameObject (3)
 * und nakedGroup-row/col (3, siehe [GroupUnitRule] – exhaustiv wie die
 * Referenz, k = 1..min(4, n-1)).
 */

/** Achse einer Zeile/Spalte. */
internal const val AXIS_ROW = 0
internal const val AXIS_COL = 1

/** Anzahl der Linien einer Achse: Zeilen = height, Spalten = width (rechteckige Bretter, E2). */
internal fun axisCount(state: DeductionState, axis: Int): Int =
    if (axis == AXIS_ROW) state.height else state.width

internal fun axisOf(cell: Int, axis: Int, size: Int): Int =
    if (axis == AXIS_ROW) MurdokuGeometry.rowOf(cell, size) else MurdokuGeometry.colOf(cell, size)

/** Effektive (clue-gefilterte) Domäne einer Person, gecachet pro Regelaufruf. */
/**
 * Domaenen-Zugriff wie in der Referenz (SolveContext.domain): der gepflegte
 * Kandidatenzustand [DeductionState.candidates] – ClueEliminationRule hat die
 * clue-unmoeglichen Zellen im Fixpunkt bereits entfernt, bevor die spaeteren
 * Regeln feuern (Referenz: Seeding ueber clueCandidates, Rang 0).
 */
internal class DomainCache(private val state: DeductionState) {
    private val cache = HashMap<Int, Set<Int>>()

    /** Kandidatenzellen der Person aus dem Kandidatenzustand. */
    fun domain(p: Int): Set<Int> = cache.getOrPut(p) { state.candidates[p].toSet() }

    /** Zelle einer platzierten Person oder -1. */
    fun cellOf(p: Int): Int = state.values.indexOf(p)

    /** Zeilen/Spalten, die die Person noch belegen kann (platziert: ihre Zeile/Spalte). */
    fun linesOf(p: Int, axis: Int): Set<Int> {
        val cell = cellOf(p)
        if (cell >= 0) return setOf(axisOf(cell, axis, state.width))
        return domain(p).mapTo(HashSet()) { axisOf(it, axis, state.width) }
    }

    /** Gebiete, die die Person noch belegen kann (platziert: ihres). */
    fun roomsOf(p: Int): Set<Int> {
        val cell = cellOf(p)
        if (cell >= 0) return setOf(state.regions[cell])
        return domain(p).mapTo(HashSet()) { state.regions[it] }
    }

    /** Gebiet, in dem die Person sicher steht (platziert oder ganze Domäne in einem Gebiet). */
    fun guaranteedRoomOf(p: Int): Int? {
        val cell = cellOf(p)
        if (cell >= 0) return state.regions[cell]
        val rooms = roomsOf(p)
        return if (rooms.size == 1) rooms.first() else null
    }

    /** Unplatzierte Personen (bewegliches Opfer mitgerechnet, Referenz allIds). */
    fun unplaced(): List<Int> = (1..state.size).filter { cellOf(it) < 0 }

    /** Belegte Zeilen/Spalten (inkl. fixem Opfer im Fix-Modell). */
    fun usedLines(axis: Int): Set<Int> {
        val out = HashSet<Int>()
        for (i in state.values.indices) {
            if (state.values[i] != 0) out.add(axisOf(i, axis, state.width))
        }
        if (state.victimPerson == 0 && state.victimCell >= 0) {
            out.add(axisOf(state.victimCell, axis, state.width))
        }
        return out
    }
}

/** Entfernt [cells] aus den strukturellen Kandidaten von [p] – null, wenn nichts entfernt wird. */
internal fun eliminationStep(
    state: DeductionState, ruleId: String, weight: Int, p: Int, cells: Collection<Int>,
    refClues: List<Int>, explanation: String, stepIndex: Int
): DeductionStep? {
    val hit = cells.filter { it in state.candidates[p] }.toSortedSet()
    if (hit.isEmpty()) return null
    return DeductionStep(
        ruleId = ruleId, kind = DeductionKind.ELIMINATE, affectedPerson = p,
        eliminatedCells = hit,
        remainingCells = (state.effectiveCandidatesOf(p) - hit).toSet(),
        referencedClues = refClues,
        explanation = explanation,
        difficultyWeight = weight, stepIndex = stepIndex
    )
}

/**
 * Referenz: UniqueConstraintTechnique (difficulty 1) – „einzige Person“-Clues
 * monopolisieren ihre Zellmenge ([CluePredicate.forbiddenForOthers]); jede
 * andere unplatzierte Person verliert diese Zellen.
 */
internal object UniqueConstraintRule : DeductionRule {
    override val id = "unique_constraint"
    override val description = "„Einzige Person“-Clues sperren ihre Zellen für alle anderen."
    override val difficultyWeight = 1

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val obj = if (state.objects.size == state.cellCount) state.objects else IntArray(state.cellCount)
        val ground = if (state.ground.size == state.cellCount) state.ground else IntArray(state.cellCount)
        val personCell = IntArray(state.size + 1) { -1 }
        for (i in state.values.indices) if (state.values[i] != 0) personCell[state.values[i]] = i
        val ctx = EvalContext(
            state.values, state.size, state.regions, state.width, state.height, state.victimCell, obj,
            state.attributes, personCell, state.victimPerson, state.features, ground
        )
        for ((idx, clue) in state.clues.withIndex()) {
            if (clue.isBoardClue) continue
            val forbidden = CluePredicates.of(clue.type).forbiddenForOthers(clue, ctx) ?: continue
            if (forbidden.isEmpty()) continue
            for (other in 1..state.size) {
                if (other == clue.suspect || state.isPlaced(other)) continue
                val step = eliminationStep(
                    state, id, difficultyWeight, other,
                    state.candidates[other].filter { it in forbidden },
                    listOf(idx),
                    "Person ${clue.suspect} ist die einzige Person in einer exklusiven Zellmenge – " +
                        "dort kann niemand sonst stehen, also auch Person $other nicht.",
                    stepIndex
                )
                if (step != null) return step
            }
        }
        return null
    }
}

/**
 * Referenz: HiddenSingleTechnique (difficulty 2) – eine Zeile/Spalte, die nur
 * EINE unplatzierte Person erreichen kann, gehört dieser Person; alle ihre
 * Kandidaten außerhalb der Zeile/Spalte entfallen.
 */
internal abstract class HiddenSingleRule(
    override val id: String,
    private val axis: Int,
    private val axisName: String
) : DeductionRule {
    override val description = "Nur eine Person kann eine Zeile/Spalte noch erreichen – sie gehört ihr."
    override val difficultyWeight = 2

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        val used = cache.usedLines(axis)
        val unplaced = cache.unplaced()
        for (line in 0 until axisCount(state, axis)) {
            if (line in used) continue
            val fitting = unplaced.filter { p -> cache.domain(p).any { axisOf(it, axis, state.width) == line } }
            if (fitting.size != 1) continue
            val p = fitting[0]
            val outside = state.candidates[p].filter { axisOf(it, axis, state.width) != line }
            val step = eliminationStep(
                state, id, difficultyWeight, p, outside,
                state.clueIndicesOf(p),
                "Nur Person $p kann noch in $axisName ${line + 1} stehen – jede andere Zelle entfällt.",
                stepIndex
            )
            if (step != null) return step
        }
        return null
    }
}

internal object HiddenSingleRowRule : HiddenSingleRule("hidden_single_row", AXIS_ROW, "Zeile")
internal object HiddenSingleColRule : HiddenSingleRule("hidden_single_col", AXIS_COL, "Spalte")

/**
 * Referenz: ForcedCellTechnique (difficulty 1) – hat eine Zeile/Spalte nur
 * noch EINE offene Zelle, muss dort jemand stehen; die senkrechte
 * Zeile/Spalte dadurch ist verbraucht – ihre übrigen Zellen sterben für alle.
 */
internal object ForcedCellRule : DeductionRule {
    override val id = "forced_cell"
    override val description = "Eine Zeile/Spalte hat nur eine offene Zelle – die senkrechte Linie ist belegt."
    override val difficultyWeight = 1

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        val unplaced = cache.unplaced()
        for (axis in listOf(AXIS_ROW, AXIS_COL)) {
            val used = cache.usedLines(axis)
            for (line in 0 until axisCount(state, axis)) {
                if (line in used) continue
                val open = sortedSetOf<Int>()
                for (p in unplaced) {
                    for (c in cache.domain(p)) if (axisOf(c, axis, state.width) == line) open.add(c)
                }
                if (open.size != 1) continue
                val cell = open.first()
                val perp = if (axis == AXIS_ROW) AXIS_COL else AXIS_ROW
                val perpLine = axisOf(cell, perp, state.width)
                for (p in unplaced) {
                    val removed = state.candidates[p].filter {
                        it != cell && axisOf(it, perp, state.width) == perpLine
                    }
                    val step = eliminationStep(
                        state, id, difficultyWeight, p, removed,
                        emptyList(),
                        "In ${if (axis == AXIS_ROW) "Zeile" else "Spalte"} ${line + 1} bleibt nur Zelle $cell – " +
                            "dort muss jemand stehen, also ist ${if (perp == AXIS_ROW) "Zeile" else "Spalte"} " +
                            "${perpLine + 1} für Person $p verbraucht.",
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
 * Referenz: RelationalTechnique (difficulty 3) – Bound-Propagation relationaler
 * Clues: Himmelsrichtungen (Halbebenen pro Achse), exakte Offsets, sameRoom
 * (gegenseitige Gebiets-Beschneidung) und not(sameRoom) (Gebiets-Ausschluss
 * bei sicherem Gebiet einer Seite).
 */
internal object RelationalRule : DeductionRule {
    override val id = "relational"
    override val description = "Richtungs-, Offset- und Raum-Beziehungen schneiden Kandidaten gegenseitig zu."
    override val difficultyWeight = 3

    /** Richtungs- und Offset-Clues (auch innerhalb von AND_OF). */
    private fun relationalClues(clue: MurdokuClue, suspect: Int): List<Pair<MurdokuClue, Int>> {
        val type = clue.type
        if (type == MurdokuClueType.NORTH_OF || type == MurdokuClueType.SOUTH_OF ||
            type == MurdokuClueType.EAST_OF || type == MurdokuClueType.WEST_OF ||
            type == MurdokuClueType.NE_OF || type == MurdokuClueType.SE_OF ||
            type == MurdokuClueType.SW_OF || type == MurdokuClueType.NW_OF ||
            type == MurdokuClueType.EXACT_ROW_OFFSET || type == MurdokuClueType.EXACT_COL_OFFSET ||
            type == MurdokuClueType.SAME_AREA_AS || type == MurdokuClueType.DIRECTION_FROM_ATTR
        ) {
            return listOf(clue to suspect)
        }
        if (type == MurdokuClueType.AND_OF) {
            return clue.alternatives.flatMap { relationalClues(it, suspect) }
        }
        return emptyList()
    }

    /** not(sameRoom)-Ziele: DIFF_AREA_FROM oder NOT_OF(SAME_AREA_AS), auch in AND_OF. */
    private fun differentRoomTargets(clue: MurdokuClue, suspect: Int): List<Pair<Int, Int>> {
        if (clue.type == MurdokuClueType.DIFF_AREA_FROM) return listOf(clue.suspect to clue.other)
        if (clue.type == MurdokuClueType.NOT_OF) {
            val inner = clue.alternatives.firstOrNull()
            if (inner != null && inner.type == MurdokuClueType.SAME_AREA_AS) {
                return listOf(clue.suspect to inner.other)
            }
            return emptyList()
        }
        if (clue.type == MurdokuClueType.AND_OF) {
            return clue.alternatives.flatMap { differentRoomTargets(it, suspect) }
        }
        return emptyList()
    }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        for (clue in state.clues) {
            if (clue.isBoardClue) continue
            for ((rel, subject) in relationalClues(clue, clue.suspect)) {
                val step = when (rel.type) {
                    MurdokuClueType.SAME_AREA_AS -> applySameRoom(state, cache, subject, rel.other, rel, stepIndex)
                    MurdokuClueType.EXACT_ROW_OFFSET -> applyOffset(state, cache, subject, rel.other, AXIS_ROW, rel.value, stepIndex)
                    MurdokuClueType.EXACT_COL_OFFSET -> applyOffset(state, cache, subject, rel.other, AXIS_COL, rel.value, stepIndex)
                    MurdokuClueType.DIRECTION_FROM_ATTR -> applyDirectionAttr(state, cache, subject, rel, stepIndex)
                    else -> applyDirection(state, cache, subject, rel, stepIndex)
                }
                if (step != null) return step
            }
        }
        // „Anderes Gebiet“: eine sicher bekannte Seite hält die andere aus dem Gebiet fern.
        for (clue in state.clues) {
            if (clue.isBoardClue) continue
            for ((subject, target) in differentRoomTargets(clue, clue.suspect)) {
                val step = applyDifferentRoom(state, cache, subject, target, clue, stepIndex)
                if (step != null) return step
            }
        }
        return null
    }

    /** Eine Halbebene einer Richtung: Subjekt muss die Ziellinie schlagen (greater = süd/öst). */
    private fun applyHalfPlane(
        state: DeductionState, cache: DomainCache, subject: Int, target: Int,
        axis: Int, greater: Boolean, refClues: List<Int>, stepIndex: Int
    ): DeductionStep? {
        val subj = cache.linesOf(subject, axis)
        val tgt = cache.linesOf(target, axis)
        if (subj.isEmpty() || tgt.isEmpty()) return null
        if (greater) {
            val tgtMin = tgt.min()
            val subjMax = subj.max()
            val s = eliminationStep(
                state, id, difficultyWeight, subject,
                state.candidates[subject].filter { axisOf(it, axis, state.width) <= tgtMin },
                refClues, "Richtungs-Bedingung: Person $subject muss hinter Person $target liegen.", stepIndex
            )
            if (s != null) return s
            return eliminationStep(
                state, id, difficultyWeight, target,
                state.candidates[target].filter { axisOf(it, axis, state.width) >= subjMax },
                refClues, "Richtungs-Bedingung: Person $target muss vor Person $subject liegen.", stepIndex
            )
        }
        val tgtMax = tgt.max()
        val subjMin = subj.min()
        val s = eliminationStep(
            state, id, difficultyWeight, subject,
            state.candidates[subject].filter { axisOf(it, axis, state.width) >= tgtMax },
            refClues, "Richtungs-Bedingung: Person $subject muss vor Person $target liegen.", stepIndex
        )
        if (s != null) return s
        return eliminationStep(
            state, id, difficultyWeight, target,
            state.candidates[target].filter { axisOf(it, axis, state.width) <= subjMin },
            refClues, "Richtungs-Bedingung: Person $target muss hinter Person $subject liegen.", stepIndex
        )
    }

    private fun directionConstraints(type: MurdokuClueType): List<Pair<Int, Boolean>> =
        when (type) {
            MurdokuClueType.NORTH_OF -> listOf(AXIS_ROW to false)
            MurdokuClueType.SOUTH_OF -> listOf(AXIS_ROW to true)
            MurdokuClueType.EAST_OF -> listOf(AXIS_COL to true)
            MurdokuClueType.WEST_OF -> listOf(AXIS_COL to false)
            MurdokuClueType.NE_OF -> listOf(AXIS_ROW to false, AXIS_COL to true)
            MurdokuClueType.SE_OF -> listOf(AXIS_ROW to true, AXIS_COL to true)
            MurdokuClueType.SW_OF -> listOf(AXIS_ROW to true, AXIS_COL to false)
            MurdokuClueType.NW_OF -> listOf(AXIS_ROW to false, AXIS_COL to false)
            else -> emptyList()
        }

    private fun applyDirection(
        state: DeductionState, cache: DomainCache, subject: Int, clue: MurdokuClue, stepIndex: Int
    ): DeductionStep? {
        for ((axis, greater) in directionConstraints(clue.type)) {
            val step = applyHalfPlane(state, cache, subject, clue.other, axis, greater, state.clueIndicesOf(subject), stepIndex)
            if (step != null) return step
        }
        return null
    }

    /** directionFromAttr: 'all' beidseitig pro Matcher, 'some' einseitig (Referenz). */
    private fun applyDirectionAttr(
        state: DeductionState, cache: DomainCache, subject: Int, clue: MurdokuClue, stepIndex: Int
    ): DeductionStep? {
        val axis = if (clue.value2 == 0 || clue.value2 == 2) AXIS_ROW else AXIS_COL
        val greater = clue.value2 == 2 || clue.value2 == 3 // süd oder ost
        val matchers = (1..state.size).filter {
            it != subject && MurdokuTraits.matches(state.attributes.getOrElse(it) { 0 }, clue.other, clue.value)
        }
        if (matchers.isEmpty()) return null
        val subj = cache.linesOf(subject, axis)
        if (subj.isEmpty()) return null
        val refs = state.clueIndicesOf(subject)
        if (clue.other2 == 1) { // 'all': Konjunktion – beidseitiger Bound pro Matcher
            val subjMax = subj.max()
            val subjMin = subj.min()
            for (m in matchers) {
                val step = applyHalfPlane(state, cache, subject, m, axis, greater, refs, stepIndex)
                if (step != null) return step
            }
            return null
        }
        // 'some': einseitig gegen die kleinste/größte erreichbare Matcher-Linie.
        val lines = matchers.flatMapTo(HashSet()) { cache.linesOf(it, axis) }
        if (lines.isEmpty()) return null
        return if (greater) {
            val tgtMin = lines.min()
            eliminationStep(
                state, id, difficultyWeight, subject,
                state.candidates[subject].filter { axisOf(it, axis, state.width) <= tgtMin },
                refs, "Richtungs-Clue: Person $subject muss hinter dem nähesten Merkmals-Träger liegen.", stepIndex
            )
        } else {
            val tgtMax = lines.max()
            eliminationStep(
                state, id, difficultyWeight, subject,
                state.candidates[subject].filter { axisOf(it, axis, state.width) >= tgtMax },
                refs, "Richtungs-Clue: Person $subject muss vor dem nähesten Merkmals-Träger liegen.", stepIndex
            )
        }
    }

    private fun applyOffset(
        state: DeductionState, cache: DomainCache, subject: Int, target: Int,
        axis: Int, delta: Int, stepIndex: Int
    ): DeductionStep? {
        val subj = cache.linesOf(subject, axis)
        val tgt = cache.linesOf(target, axis)
        if (subj.isEmpty() || tgt.isEmpty()) return null
        val allowedSubj = tgt.mapTo(HashSet()) { it + delta }
        val allowedTarget = subj.mapTo(HashSet()) { it - delta }
        val refs = state.clueIndicesOf(subject)
        val s = eliminationStep(
            state, id, difficultyWeight, subject,
            state.candidates[subject].filter { axisOf(it, axis, state.width) !in allowedSubj },
            refs, "Exakter Offset: Person $subject passt nur in bestimmte ${if (axis == AXIS_ROW) "Zeilen" else "Spalten"}.", stepIndex
        )
        if (s != null) return s
        return eliminationStep(
            state, id, difficultyWeight, target,
            state.candidates[target].filter { axisOf(it, axis, state.width) !in allowedTarget },
            refs, "Exakter Offset: Person $target passt nur in bestimmte ${if (axis == AXIS_ROW) "Zeilen" else "Spalten"}.", stepIndex
        )
    }

    private fun applySameRoom(
        state: DeductionState, cache: DomainCache, subject: Int, target: Int,
        clue: MurdokuClue, stepIndex: Int
    ): DeductionStep? {
        val subjRooms = cache.roomsOf(subject)
        val tgtRooms = cache.roomsOf(target)
        if (subjRooms.isEmpty() || tgtRooms.isEmpty()) return null
        val refs = state.clueIndicesOf(subject)
        val s = eliminationStep(
            state, id, difficultyWeight, subject,
            state.candidates[subject].filter { state.regions[it] !in tgtRooms },
            refs, "Gleicher Raum: Person $subject kommt nur noch in den Gebieten von Person $target unter.", stepIndex
        )
        if (s != null) return s
        return eliminationStep(
            state, id, difficultyWeight, target,
            state.candidates[target].filter { state.regions[it] !in subjRooms },
            refs, "Gleicher Raum: Person $target kommt nur noch in den Gebieten von Person $subject unter.", stepIndex
        )
    }

    private fun applyDifferentRoom(
        state: DeductionState, cache: DomainCache, subject: Int, target: Int,
        clue: MurdokuClue, stepIndex: Int
    ): DeductionStep? {
        val subjRoom = cache.guaranteedRoomOf(subject)
        val targetRoom = cache.guaranteedRoomOf(target)
        val refs = state.clueIndicesOf(subject)
        if (subjRoom != null && !state.isPlaced(target)) {
            val s = eliminationStep(
                state, id, difficultyWeight, target,
                state.candidates[target].filter { state.regions[it] == subjRoom },
                refs, "Anderes Gebiet: Person $target kann nicht im sicheren Gebiet von Person $subject stehen.", stepIndex
            )
            if (s != null) return s
        }
        if (targetRoom != null && !state.isPlaced(subject)) {
            return eliminationStep(
                state, id, difficultyWeight, subject,
                state.candidates[subject].filter { state.regions[it] == targetRoom },
                refs, "Anderes Gebiet: Person $subject kann nicht im sicheren Gebiet von Person $target stehen.", stepIndex
            )
        }
        return null
    }
}

/**
 * Referenz: SameObjectTechnique (difficulty 3) – „neben demselben Objekt wie …“:
 *  - Subjekt-Schnitt: eine Zelle überlebt nur, wenn neben einer erreichbaren
 *    Instanz auch ein möglicher Mate auf einer ANDEREN Zelle stehen kann
 *    (nie in Zeile/Spalte des Subjekts, nie auf der Subjekt-Zelle).
 *  - Partner-Zwang: steht das Subjekt, und genau EIN Verdächtiger kann noch
 *    die Partner-Rolle übernehmen, muss er es – er wird auf die Partner-Zellen
 *    beschränkt.
 *  - Namentlicher Mate: symmetrischer Schnitt auf den Instanzen des Subjekts.
 */
internal object SameObjectRule : DeductionRule {
    override val id = "same_object"
    override val description = "„Neben demselben Objekt“: Subjekt- und Mate-Zellen schneiden sich gegenseitig zu."
    override val difficultyWeight = 3

    /** Zellen neben jeder Instanz des Objekt-Typs (Referenz besideCells). */
    private fun besideSets(state: DeductionState, type: Int): List<Set<Int>> {
        val instances = MurdokuInstances.instancesOf(state.objects, state.width, state.height, state.regions, state.ground)
        val out = mutableListOf<Set<Int>>()
        val maxId = instances.maxOrNull() ?: return out
        for (id in 1..maxId) {
            val cells = MurdokuInstances.cellsOf(instances, id)
            if (cells.isEmpty()) continue
            val cellType = state.objects.getOrElse(cells.first()) { 0 }.let {
                if (it != 0) it else state.ground.getOrElse(cells.first()) { 0 }
            }
            if (cellType == 0 || MurdokuInstances.mergeKeyOf(cellType) != MurdokuInstances.mergeKeyOf(type)) continue
            val beside = mutableSetOf<Int>()
            for (c in cells) {
                for (nb in MurdokuGeometry.neighbors(c, state.width, state.height)) {
                    if (nb !in cells && state.regions[nb] == state.regions[c]) beside.add(nb)
                }
            }
            out.add(beside)
        }
        return out
    }

    /** Mate-Personen (Referenz mates: nie Opfer, nie Subjekt). */
    private fun mates(state: DeductionState, clue: MurdokuClue, subject: Int): List<Int> =
        (1..state.size).filter { p ->
            p != subject && p != state.victimPerson &&
                (clue.other == 0 || p == clue.other) &&
                (clue.other2 == 0 || MurdokuTraits.matches(state.attributes.getOrElse(p) { 0 }, clue.other2, clue.value2))
        }

    /** Gültige Partner-Zelle [d] zum Subjekt auf [subjectCell] (Referenz validPartner). */
    private fun validPartner(state: DeductionState, clue: MurdokuClue, subjectCell: Int, d: Int): Boolean {
        if (d == subjectCell) return false
        if (MurdokuGeometry.rowOf(subjectCell, state.width) == MurdokuGeometry.rowOf(d, state.width) ||
            MurdokuGeometry.colOf(subjectCell, state.width) == MurdokuGeometry.colOf(d, state.width)
        ) return false
        if (clue.value3 > 0 && !de.example.sudoku.logic.murdoku.clues.ObjectCluePredicates.inDirection8(
                clue.value3 - 1, subjectCell, d, state.width)
        ) return false
        return true
    }

    private fun besideClues(state: DeductionState): List<Pair<MurdokuClue, Int>> =
        state.clues.flatMap { c ->
            when {
                c.isBoardClue -> emptyList()
                c.type == MurdokuClueType.NEXT_TO_SAME_OBJECT_AS -> listOf(c to c.suspect)
                c.type == MurdokuClueType.AND_OF -> c.alternatives
                    .filter { it.type == MurdokuClueType.NEXT_TO_SAME_OBJECT_AS }
                    .map { it to c.suspect }
                else -> emptyList()
            }
        }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        for ((clue, subject) in besideClues(state)) {
            val type = clue.value
            if (type <= 0) continue
            val sets = besideSets(state, type)
            val mateIds = mates(state, clue, subject)

            fun cellsOfPerson(p: Int): Set<Int> =
                cache.cellOf(p).takeIf { it >= 0 }?.let { setOf(it) } ?: cache.domain(p)

            if (!state.isPlaced(subject)) {
                // Subjekt-Schnitt: Zelle braucht einen möglichen Mate neben derselben Instanz.
                val removed = state.candidates[subject].filter { c ->
                    val touching = sets.filter { c in it }
                    touching.none { set ->
                        mateIds.any { m -> cellsOfPerson(m).any { d -> d in set && validPartner(state, clue, c, d) } }
                    }
                }
                val step = eliminationStep(
                    state, id, difficultyWeight, subject, removed,
                    state.clueIndicesOf(subject),
                    "Neben derselben Objekt-Instanz braucht Person $subject einen möglichen Partner – allein nicht erreichbare Zellen entfallen.",
                    stepIndex
                )
                if (step != null) return step
            }

            // Partner-Zwang: Subjekt platziert, genau ein möglicher Mate bleibt.
            val subjectCell = cache.cellOf(subject)
            if (subjectCell >= 0) {
                val partnerCells = mutableSetOf<Int>()
                for (set in sets.filter { subjectCell in it }) {
                    for (d in set) if (validPartner(state, clue, subjectCell, d)) partnerCells.add(d)
                }
                if (partnerCells.isNotEmpty()) {
                    val satisfied = mateIds.any { m -> cache.cellOf(m) >= 0 && cache.cellOf(m) in partnerCells }
                    if (!satisfied) {
                        val possible = mateIds.filter {
                            cache.cellOf(it) < 0 && cellsOfPerson(it).any { d -> d in partnerCells }
                        }
                        if (possible.size == 1) {
                            val partner = possible[0]
                            val step = eliminationStep(
                                state, id, difficultyWeight, partner,
                                state.candidates[partner].filter { it !in partnerCells },
                                state.clueIndicesOf(subject),
                                "Person $subject steht neben einer bestimmten Objekt-Instanz – nur Person $partner kann der Partner sein und muss auf deren Nachbarzellen stehen.",
                                stepIndex
                            )
                            if (step != null) return step
                        }
                    }
                }
            }

            // Namentlicher Mate: nur neben Instanzen, die das Subjekt noch erreicht.
            if (clue.other != 0 && !state.isPlaced(clue.other)) {
                val removed = state.candidates[clue.other].filter { d ->
                    val touching = sets.filter { d in it }
                    touching.none { set ->
                        cellsOfPerson(subject).any { c -> c in set && validPartner(state, clue, c, d) }
                    }
                }
                val step = eliminationStep(
                    state, id, difficultyWeight, clue.other, removed,
                    state.clueIndicesOf(subject),
                    "Person ${clue.other} kann nur neben Objekt-Instanzen stehen, die Person $subject noch erreicht.",
                    stepIndex
                )
                if (step != null) return step
            }
        }
        return null
    }
}
