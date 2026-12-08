package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuClueType

/**
 * Gebiets-Zählung (Gewichtung 3) – Port der Zähl-Techniken aus dem Referenzprojekt
 * (boardCount / emptyRooms / roomAssignment / roomCapacity): COUNT_IN_AREA-Clues
 * geben die EXAKTE Personenzahl eines Gebiets an. Daraus folgen zwei sounde
 * Schlüsse (Schubfachprinzip):
 *
 *  1. Kapazität erschöpft (rem == 0): Stehen bereits genau N Personen im Gebiet,
 *     kann keine unplatzierte Person mehr dort stehen.
 *  2. Gebiet gefüllt (k == rem): Können genau so viele unplatzierte Personen
 *     NUR noch in dieses Gebiet, wie Plätze frei sind, füllen sie es komplett –
 *     jede andere unplatzierte Person scheidet dort aus.
 *
 * Beides ist reine Vorwärts-Deduktion ohne Fallunterscheidung.
 */
internal object RoomCountRule : DeductionRule {
    override val id = "room_count"
    override val description = "Die Personenzahl eines Gebiets ist bekannt – Kapazität und Belegung folgen daraus."
    override val difficultyWeight = 3

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        // Exakte Personenzahl pro Gebiet aus den COUNT_IN_AREA-Clues (alle sind wahr,
        // mehrere Clues zum selben Gebiet vereinbaren sich).
        val countByRegion = mutableMapOf<Int, Int>()
        for (clue in state.clues) {
            if (clue.type != MurdokuClueType.COUNT_IN_AREA) continue
            if (clue.value == clue.value2 || clue.value2 == 0) {
                countByRegion[clue.other] = clue.value
            }
        }
        if (countByRegion.isEmpty()) return null

        val unplaced = (1..state.size).filter { !state.isPlaced(it) }
        for ((region, n) in countByRegion) {
            val placedInRegion = (1..state.size).count { p ->
                val cell = state.values.indexOf(p)
                cell >= 0 && state.regions[cell] == region
            }
            val capacity = n - placedInRegion
            val inRegion = { c: Int -> state.regions[c] == region }

            // 1. Kapazität erschöpft: keine unplatzierte Person darf ins Gebiet.
            if (capacity <= 0) {
                for (q in unplaced) {
                    val hit = state.candidates[q].filter(inRegion).toSortedSet()
                    if (hit.isNotEmpty()) {
                        return DeductionStep(
                            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = q,
                            eliminatedCells = hit,
                            remainingCells = (state.effectiveCandidatesOf(q) - hit).toSet(),
                            referencedClues = state.clues
                                .withIndex()
                                .filter { it.value.type == MurdokuClueType.COUNT_IN_AREA && it.value.other == region }
                                .map { it.index },
                            explanation = "Gebiet $region ist mit $n Personen voll – Person $q scheidet dort aus.",
                            difficultyWeight = difficultyWeight, stepIndex = stepIndex
                        )
                    }
                }
                continue
            }

            // 2. Gebiet gefüllt: confined Personen belegen die Restkapazität komplett.
            val confined = unplaced.filter { p -> state.candidates[p].isNotEmpty() && state.candidates[p].all(inRegion) }
            if (confined.size == capacity) {
                for (q in unplaced) {
                    if (q in confined) continue
                    val hit = state.candidates[q].filter(inRegion).toSortedSet()
                    if (hit.isNotEmpty()) {
                        return DeductionStep(
                            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = q,
                            eliminatedCells = hit,
                            remainingCells = (state.effectiveCandidatesOf(q) - hit).toSet(),
                            referencedClues = state.clues
                                .withIndex()
                                .filter { it.value.type == MurdokuClueType.COUNT_IN_AREA && it.value.other == region }
                                .map { it.index },
                            explanation = "Nur die Personen ${confined.joinToString(", ")} können noch in Gebiet $region stehen und füllen es komplett – Person $q scheidet dort aus.",
                            difficultyWeight = difficultyWeight, stepIndex = stepIndex
                        )
                    }
                }
            }
        }
        return null
    }
}
