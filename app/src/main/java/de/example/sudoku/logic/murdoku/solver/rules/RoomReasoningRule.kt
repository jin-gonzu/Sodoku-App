package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuClueType

/**
 * Gebiets-Schluss aus Sozial-Clues (Gewichtung 4) – Port der alone/alone-with-Regeln
 * aus RoomReasoningTechnique des Referenzprojekts, übertragen auf unsere Clue-Typen
 * ALONE_IN_AREA („einzige Person im Gebiet“) und ALONE_IN_AREA_WITH („genau zu
 * zweit mit X im Gebiet“). Reine Vorwärts-Schlüsse:
 *
 *  1. Reservierung: Ist das Gebiet eines „allein“-Verdächtigen sicher (platziert
 *     oder alle Kandidaten in einem Gebiet), darf KEINE andere Person (auch nicht
 *     das Opfer) dorthin. Bei „allein mit X“ dürfen nur p und X dort stehen.
 *  2. Fremd-Gebiet: Steht ein anderer Verdächtiger q sicher in Gebiet A, kann ein
 *     „allein“-Verdächtiger p (bzw. „allein mit X“, wenn q ∉ {p, X}) nicht in A sein.
 *  3. Force: Ist das Gebiet A von p („allein mit X“) sicher und kann nur noch X
 *     hinein, steht X sicher in A – X' Zellen außerhalb scheiden aus.
 */
internal object RoomReasoningRule : DeductionRule {
    override val id = "room_reasoning"
    override val description = "Allein-Sein plus sicheres Gebiet erzwingt Ausschlüsse über Gebiete hinweg."
    override val difficultyWeight = 4

    /** Das sicher belegte Gebiet einer Person (platziert oder alle Kandidaten in einem Gebiet). */
    private fun guaranteedArea(state: DeductionState, p: Int): Int? {
        val cell = state.values.indexOf(p)
        if (cell >= 0) return state.regions[cell]
        if (state.candidates[p].isEmpty()) return null
        val areas = state.candidates[p].map { state.regions[it] }.distinct()
        return if (areas.size == 1) areas.first() else null
    }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val unplaced = (1..state.size).filter { !state.isPlaced(it) }

        fun eliminate(
            person: Int,
            cells: Set<Int>,
            refClues: List<Int>,
            explanation: String
        ): DeductionStep = DeductionStep(
            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = person,
            eliminatedCells = cells.toSortedSet(),
            remainingCells = (state.effectiveCandidatesOf(person) - cells).toSet(),
            referencedClues = refClues,
            explanation = explanation,
            difficultyWeight = difficultyWeight, stepIndex = stepIndex
        )

        fun clueIndicesOf(p: Int): List<Int> = state.clueIndicesOf(p)

        for (p in 1..state.size) {
            if (state.isPlaced(p)) continue
            val alone = state.clues.any { it.suspect == p && it.type == MurdokuClueType.ALONE_IN_AREA }
            val aloneWith = state.clues.filter { it.suspect == p && it.type == MurdokuClueType.ALONE_IN_AREA_WITH }

            // 2. Fremd-Gebiet: q sicher in A, p kann dort nicht (allein) sein.
            if (alone || aloneWith.isNotEmpty()) {
                for (q in 1..state.size) {
                    if (q == p) continue
                    val area = guaranteedArea(state, q) ?: continue
                    val forbidden = if (alone) {
                        true
                    } else {
                        // „allein mit X“: q darf nur der Partner X sein
                        aloneWith.none { it.other == q }
                    }
                    if (!forbidden) continue
                    val hit = state.candidates[p].filter { state.regions[it] == area }.toSortedSet()
                    if (hit.isNotEmpty()) {
                        return eliminate(
                            p, hit, clueIndicesOf(p) + clueIndicesOf(q),
                            "Person $q steht sicher in Gebiet $area – Person $p kann dort nicht (allein) sein."
                        )
                    }
                }
            }

            val areaOfP = guaranteedArea(state, p) ?: continue

            // 1. Reservierung: p sicher in A -> andere raus (bei „allein mit X“ außer X).
            if (alone) {
                for (q in unplaced) {
                    if (q == p) continue
                    val hit = state.candidates[q].filter { state.regions[it] == areaOfP }.toSortedSet()
                    if (hit.isNotEmpty()) {
                        return eliminate(
                            q, hit, clueIndicesOf(p),
                            "Person $p ist sicher allein in Gebiet $areaOfP – Person $q scheidet dort aus."
                        )
                    }
                }
            }
            for (clue in aloneWith) {
                val partner = clue.other
                for (q in unplaced) {
                    if (q == p || q == partner) continue
                    val hit = state.candidates[q].filter { state.regions[it] == areaOfP }.toSortedSet()
                    if (hit.isNotEmpty()) {
                        return eliminate(
                            q, hit, listOf(state.clues.indexOf(clue)).filter { it >= 0 },
                            "Person $p ist sicher in Gebiet $areaOfP – dort stehen nur $p und $partner, Person $q scheidet aus."
                        )
                    }
                }
                // 3. Force: nur X kann noch in A -> X sicher dort.
                val othersWhoCanEnter = unplaced.filter { q ->
                    q != p && q != partner && state.candidates[q].any { state.regions[it] == areaOfP }
                }
                if (othersWhoCanEnter.isEmpty() && !state.isPlaced(partner) && partner != state.victimPerson) {
                    val outside = state.candidates[partner].filter { state.regions[it] != areaOfP }.toSortedSet()
                    if (outside.isNotEmpty()) {
                        return eliminate(
                            partner, outside, listOf(state.clues.indexOf(clue)).filter { it >= 0 },
                            "Nur Person $partner kann noch in das Gebiet $areaOfP von Person $p – sie steht sicher dort."
                        )
                    }
                }
            }
        }
        return null
    }
}
