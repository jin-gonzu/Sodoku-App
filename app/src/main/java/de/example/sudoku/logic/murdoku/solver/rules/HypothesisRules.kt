package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.model.MurdokuClueType

/**
 * Hypothesen-Techniken der Referenz (Batch D): EmptyRoomForcingTechnique und
 * CaseSplitTechnique (die spielrelevanten Varianten convergentOnly und tight;
 * die tiefen Widerspruchs-Varianten und Forcing sind in der Referenz
 * Diagnose-only und bleiben bewusst außen vor).
 */

/**
 * Trial-Platzierung auf einer Zustandskopie (Referenz SolveContext.place):
 * die Zelle samt ihrer Zeile und Spalte faellt fuer jede andere unplatzierte
 * Person aus der Domne – jede Person belegt eine eigene Zeile UND Spalte.
 */
internal fun placeOnClone(state: DeductionState, person: Int, cell: Int): DeductionState {
    val next = state.copyState()
    next.values[cell] = person
    next.candidates[person] = mutableSetOf(cell)
    stripLineOf(state.width, next.candidates, person, cell)
    return next
}

/** Zelle + Zeile + Spalte aus allen anderen Kandidatenmengen entfernen. */
internal fun stripLineOf(size: Int, candidates: Array<MutableSet<Int>>, person: Int, cell: Int) {
    val row = MurdokuGeometry.rowOf(cell, size)
    val col = MurdokuGeometry.colOf(cell, size)
    for (q in 1..size) {
        if (q == person) continue
        candidates[q].removeAll { c ->
            c == cell || MurdokuGeometry.rowOf(c, size) == row || MurdokuGeometry.colOf(c, size) == col
        }
    }
}

/** Referenz SolveContext.deadReason: Widerspruch sichtbar? */
internal fun deadReason(cache: DomainCache, state: DeductionState): Boolean {
    for (p in 1..state.size) {
        if (state.isPlaced(p)) continue
        if (cache.domain(p).isEmpty()) return true
    }
    return !murderPossible(cache, state)
}

/** Referenz SolveContext.murderPossible. */
internal fun murderPossible(cache: DomainCache, state: DeductionState): Boolean {
    val victimUnplaced = state.victimPerson > 0 && cache.cellOf(state.victimPerson) < 0
    val victimRooms: Set<Int> = when {
        state.victimPerson == 0 ->
            if (state.victimCell >= 0) setOf(state.regions[state.victimCell]) else return false
        victimUnplaced -> cache.roomsOf(state.victimPerson)
        else -> setOf(state.regions[cache.cellOf(state.victimPerson)])
    }
    for (room in victimRooms) {
        var locked = 0
        var possible = 0
        for (p in state.suspects()) {
            val rooms = cache.roomsOf(p)
            if (room !in rooms) continue
            possible++
            if (rooms.size == 1) locked++
        }
        if (locked <= 1 && possible >= 1) return true
    }
    return false
}

/**
 * Referenz: EmptyRoomForcingTechnique (difficulty 5) – „Welches Gebiet bleibt
 * leer?“: Kann ein Gebiet nur von wenigen Verdächtigen erreicht werden und
 * stirbt JEDE denkbare Belegung schnell im Widerspruch, ist es eines der
 * leeren – niemand (auch das Opfer nicht) steht dort.
 */
internal class EmptyRoomForcingRule(
    private val base: List<DeductionRule>,
    private val maxSteps: Int
) : DeductionRule {
    override val id = "empty_room_forcing"
    override val description = "Jede Moeglichkeit, das Gebiet zu belegen, scheitert – es bleibt leer."
    override val difficultyWeight = 5

    companion object {
        /** Referenz MAX_SEATS: hoechstens so viele hypothetische Belegungen je Gebiet. */
        const val MAX_SEATS = 6
    }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        if (state.clues.none { it.type == MurdokuClueType.EMPTY_AREAS && it.value >= 1 }) return null
        val cache = DomainCache(state)
        val inner = de.example.sudoku.logic.murdoku.solver.DeductionEngine(base)

        for (room in state.regions.distinct()) {
            // Sicher belegtes Gebiet kann nicht das leere sein.
            val guaranteed = state.suspects().any { cache.guaranteedRoomOf(it) == room } ||
                state.suspects().any { p ->
                    val pc = cache.cellOf(p)
                    pc >= 0 && state.regions[pc] == room
                }
            if (guaranteed) continue

            val seats = mutableListOf<Pair<Int, Int>>()
            for (p in state.suspects()) {
                if (cache.cellOf(p) >= 0) continue
                for (cell in cache.domain(p)) {
                    if (state.regions[cell] == room) seats.add(p to cell)
                }
            }
            if (seats.isEmpty() || seats.size > MAX_SEATS) continue

            val canOccupy = seats.any { (p, cell) ->
                val trial = placeOnClone(state, p, cell)
                !runsDead(inner, trial, maxSteps)
            }
            if (canOccupy) continue

            // Jede Belegung stirbt -> Gebiet bleibt leer.
            for (q in cache.unplaced()) {
                val step = eliminationStep(
                    state, id, difficultyWeight, q,
                    state.candidates[q].filter { state.regions[it] == room },
                    state.clues.indices.filter { state.clues[it].type == MurdokuClueType.EMPTY_AREAS },
                    "Keine Moeglichkeit, Gebiet $room zu belegen, ueberlebt – es bleibt leer, auch fuer Person $q.",
                    stepIndex
                )
                if (step != null) return step
            }
        }
        return null
    }

    /** Referenz runsDead: Basisregeln propagieren, Widerspruch innerhalb des Budgets? */
    private fun runsDead(inner: de.example.sudoku.logic.murdoku.solver.DeductionEngine, trial: DeductionState, budget: Int): Boolean {
        var current = trial
        for (i in 0 until budget) {
            if (deadReason(DomainCache(current), current)) return true
            val step = inner.nextStep(current, i) ?: break
            if (step.kind == DeductionKind.CONTRADICTION) return true
            current = inner.apply(current, step)
        }
        return deadReason(DomainCache(current), current)
    }
}

/**
 * Referenz: CaseSplitTechnique (difficulty 5) – kurze, menschliche Fallanalyse:
 *  - convergentOnly: „egal wo Person X (2–3 Moeglichkeiten) steht, dieselben
 *    Zellen bleiben blockiert“ – reine Deduktion, niemals Widerspruchs-Beweis
 *    (ein toter Zweig sperrt die Person komplett).
 *  - tight: kurzer Widerspruch „Angenommen X steht hier -> jemand hat keinen
 *    Platz“ bei hoechstens 3 Kandidaten und 2 offensichtlichen Folgeschritten.
 */
internal class CaseSplitRule(
    private val base: List<DeductionRule>,
    private val convergentOnly: Boolean,
    private val tight: Boolean = false
) : DeductionRule {
    override val id = "case_split"
    override val description = "Fallunterscheidung: was in JEDEM Fall blockiert ist, ist ausgeschlossen."
    override val difficultyWeight = 5

    companion object {
        /** Referenz: nur Personen mit hoechstens so vielen Kandidaten probieren. */
        const val HUMAN_DOMAIN = 3
        const val TIGHT_DOMAIN = 3
        const val HUMAN_STEPS = 2
        const val TIGHT_STEPS = 2
        /** Referenz CONVERGENT_CAP: hoechstens so viele Zellen je Schritt streichen. */
        const val CONVERGENT_CAP = 3
    }

    private val maxTrials = if (convergentOnly) 64 else 48
    private val maxSteps = if (convergentOnly) HUMAN_STEPS else TIGHT_STEPS
    private val scanMaxDomain = if (convergentOnly) HUMAN_DOMAIN else TIGHT_DOMAIN
    private val inner = de.example.sudoku.logic.murdoku.solver.DeductionEngine(base)

    private class Case(val cell: Int, val trial: DeductionState)

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        val byConstraint = cache.unplaced()
            .filter { cache.domain(it).size in 2..scanMaxDomain }
            .sortedBy { cache.domain(it).size }

        var trials = 0
        for (p in byConstraint) {
            val cells = cache.domain(p).sorted()
            if (trials + cells.size > maxTrials) break
            trials += cells.size
            val cases = mutableListOf<Case>()
            var someCaseDied = false
            for (cell in cells) {
                // Referenz propagateBounded: die Faelle tragen die WEITER-
                // propagierten Zustaende (der Schnitt prueft deren Domaenen).
                val (propagated, dead) = propagateBounded(placeOnClone(state, p, cell), maxSteps)
                if (dead) {
                    if (!convergentOnly) {
                        // tight: der tote Zweig schließt den Kandidaten aus –
                        // als lesbare Widerspruchs-Kette aus den Trial-Daten.
                        return eliminationStep(
                            state, id, difficultyWeight, p, listOf(cell),
                            emptyList(),
                            CaseSplitChain.tight(state, p, cell, propagated),
                            stepIndex
                        )
                    }
                    someCaseDied = true
                }
                cases.add(Case(cell, propagated))
            }
            if (convergentOnly) {
                if (!someCaseDied) {
                    val step = intersect(state, cache, p, cases, stepIndex)
                    if (step != null) return step
                }
                continue
            }
            val step = intersect(state, cache, p, cases, stepIndex)
            if (step != null) return step
        }
        return null
    }

    /** Schließt die Zellen aus, die in JEDEM Fall der Fallunterscheidung unmoeglich sind. */
    private fun intersect(
        state: DeductionState, cache: DomainCache, p: Int, cases: List<Case>, stepIndex: Int
    ): DeductionStep? {
        val found = mutableListOf<Pair<Int, List<Int>>>()
        val distinct = sortedSetOf<Int>()
        for (other in cache.unplaced()) {
            if (other == p) continue
            val impossible = cache.domain(other).filter { cell ->
                cases.all { c ->
                    val placed = c.trial.values.indexOf(other)
                    if (placed >= 0) placed != cell else cell !in c.trial.candidates[other]
                }
            }
            if (impossible.isNotEmpty()) {
                found.add(other to impossible)
                distinct.addAll(impossible)
            }
        }
        if (distinct.isEmpty()) return null

        val allowed =
            if (convergentOnly && distinct.size > CONVERGENT_CAP) distinct.take(CONVERGENT_CAP).toSet()
            else null
        for ((other, cells) in found) {
            val target = allowed?.let { a -> cells.filter { it in a } } ?: cells
            if (target.isEmpty()) continue
            val step = eliminationStep(
                state, id, difficultyWeight, other, target,
                emptyList(),
                // Referenz: „egal wo X steht …“ – als lesbare Fall-Kette aus
                // den propagierten Trial-Zustaenden (A3).
                CaseSplitChain.convergent(
                    state, p,
                    cases.map { it.cell to it.trial },
                    target, other
                ),
                stepIndex
            )
            if (step != null) return step
        }
        return null
    }

    /**
     * Referenz propagateBounded: die Basisregeln laufen auf der Kopie, bis ein
     * Widerspruch sichtbar, das Schritt-Budget erschöpft oder kein Schritt
     * mehr moeglich ist. Liefert den propagierten Zustand plus Tod-Flag; der
     * Tod wird NUR am Schleifanfang geprueft (kein finaler Dead-Check wie beim
     * EmptyRoomForcing).
     */
    private fun propagateBounded(trial: DeductionState, budget: Int): Pair<DeductionState, Boolean> {
        var current = trial
        var steps = 0
        while (true) {
            if (deadReason(DomainCache(current), current)) return current to true
            if (steps >= budget) return current to false
            val step = inner.nextStep(current, steps) ?: return current to false
            if (step.kind == DeductionKind.CONTRADICTION) return current to true
            current = inner.apply(current, step)
            steps++
        }
    }
}
