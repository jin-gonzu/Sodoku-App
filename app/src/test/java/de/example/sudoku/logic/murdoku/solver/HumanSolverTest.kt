package de.example.sudoku.logic.murdoku.solver


import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumanSolverTest {

    private val size = 5
    private val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }
    private val victimCell = 23
    private val givens = IntArray(25).also { it[victimCell] = 5 }
    private val solution = IntArray(25).also { it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5 }

    private fun solve(clues: List<MurdokuClue>) = HumanSolver.solve(
        size = size,
        regions = regions,
        victimCell = victimCell,
        givens = givens,
        clues = clues
    )

    @Test
    fun `vollständig logisch lösbar mit Pinning-Clues`() {
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
            MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
            MurdokuClue(2, MurdokuClueType.IN_COL, value = 2),
            MurdokuClue(3, MurdokuClueType.IN_ROW, value = 2),
            MurdokuClue(3, MurdokuClueType.IN_COL, value = 4),
            MurdokuClue(4, MurdokuClueType.IN_ROW, value = 3),
            MurdokuClue(4, MurdokuClueType.IN_COL, value = 1)
        )
        val outcome = solve(clues)
        assertEquals(HumanSolveResult.FULLY_SOLVABLE, outcome.result)
        assertEquals(solution.toList(), outcome.finalState.values.toList())
        assertTrue("jeder Schritt braucht eine Begründung", outcome.steps.all { it.explanation.isNotBlank() })
        assertTrue("jeder Schritt referenziert mindestens einen Clue oder eine Regel", outcome.steps.all { it.referencedClues.isNotEmpty() || it.kind == DeductionKind.PLACE })
        assertTrue("Täter wurde im Lösungsweg identifiziert", outcome.metrics.culpritStepIndex >= 0)
    }

    @Test
    fun `widersprüchliche Clues ergeben CONTRADICTORY`() {
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_AREA, other = 1) // Gebiet 1 = {16, 23}, 23 ist Opfer
        )
        val outcome = solve(clues)
        assertEquals(HumanSolveResult.CONTRADICTORY, outcome.result)
    }

    @Test
    fun `ohne Clues keine anwendbare Regel - NOT_SOLVABLE`() {
        val outcome = HumanSolver.solve(size, regions, victimCell, IntArray(25), emptyList())
        assertEquals(HumanSolveResult.NOT_SOLVABLE, outcome.result)
        assertTrue(outcome.steps.isEmpty())
    }

    @Test
    fun `teilweise lösbar - ein Pinning reicht nicht für das ganze Brett`() {
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 0)
        )
        val outcome = solve(clues)
        assertEquals(HumanSolveResult.PARTIALLY_SOLVABLE, outcome.result)
        assertTrue(outcome.steps.any { it.kind == DeductionKind.PLACE && it.affectedPerson == 1 })
        assertTrue(outcome.steps.size < 25)
    }

    @Test
    fun `Human Solver nutzt keine Lösungsinformation – Ergebnis hängt nur von Clues ab`() {
        // Derselbe Lauf mit und ohne Kenntnis der Lösung (values leer) muss identisch sein
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 0)
        )
        val a = solve(clues)
        val b = HumanSolver.solve(size, regions, victimCell, givens, clues, values = IntArray(25))
        assertEquals(a.result, b.result)
        assertEquals(a.steps.size, b.steps.size)
    }

    /**
     * Absichtlich unsounde Test-Regel: erzwingt ein vollständiges Brett, in dem
     * Person 1 die Pinning-Clues verletzt (1 gehört auf Zelle 0, steht aber auf 24).
     */
    private object UnsoundPlacementRule : DeductionRule {
        override val id = "unsound_test"
        override val description = "Test-Regel: platziert Personen auf feste Zellen, Person 1 falsch."
        override val difficultyWeight = 1

        private val forced = listOf(1 to 24, 2 to 7, 3 to 14, 4 to 16)

        override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
            for ((p, cell) in forced) {
                if (state.isPlaced(p)) continue
                return DeductionStep(
                    ruleId = id, kind = DeductionKind.PLACE, affectedPerson = p,
                    eliminatedCells = emptySet(), remainingCells = setOf(cell),
                    referencedClues = emptyList(),
                    explanation = "unsound: Person $p einfach auf Zelle $cell setzen",
                    difficultyWeight = difficultyWeight, stepIndex = stepIndex
                )
            }
            return null
        }
    }

    @Test
    fun `unsounde Regel darf trotz vollem Brett nicht FULLY_SOLVABLE melden`() {
        // Issue #47: Die unsounde Regel erzwingt eine vollständige Belegung, in der
        // Person 1 die eigenen Pinning-Clues verletzt (Zeile 0/Spalte 0 gefordert,
        // steht aber auf Zelle 24). Brett voll, Täter eindeutig - der alten Prüfung
        // genügte das für FULLY_SOLVABLE. Die finale Clue-Verifikation muss das
        // Ergebnis als PARTIALLY_SOLVABLE entlarven.
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
            MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
            MurdokuClue(2, MurdokuClueType.IN_COL, value = 2),
            MurdokuClue(3, MurdokuClueType.IN_ROW, value = 2),
            MurdokuClue(3, MurdokuClueType.IN_COL, value = 4),
            MurdokuClue(4, MurdokuClueType.IN_ROW, value = 3),
            MurdokuClue(4, MurdokuClueType.IN_COL, value = 1)
        )
        val outcome = HumanSolver.solve(
            size = size, regions = regions, victimCell = victimCell, givens = givens, clues = clues,
            engine = DeductionEngine(listOf(UnsoundPlacementRule))
        )
        // das Brett ist voll, Person 1 steht unsound auf 24, der Täter ist eindeutig ...
        assertEquals(size, outcome.finalState.values.count { it != 0 })
        assertEquals(24, outcome.finalState.values.indexOf(1))
        // ... trotzdem darf das Ergebnis nicht FULLY_SOLVABLE sein
        assertEquals(HumanSolveResult.PARTIALLY_SOLVABLE, outcome.result)
    }
}
