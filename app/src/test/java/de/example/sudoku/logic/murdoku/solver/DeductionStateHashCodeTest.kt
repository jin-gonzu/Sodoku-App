package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Issue #49: hashCode muss konsistent mit equals sein – alle an equals
 * beteiligten Felder fließen in den Hash ein.
 */
class DeductionStateHashCodeTest {

    private fun state(
        objects: IntArray = IntArray(25),
        walkable: Set<Int> = emptySet(),
        marks: List<Int> = emptyList(),
        culpritIdentified: Int = 0,
        clues: List<MurdokuClue> = listOf(MurdokuClue(1, MurdokuClueType.NOT_IN_AREA, other = 2))
    ): DeductionState = DeductionState(
        size = 5,
        regions = IntArray(25),
        victimCell = 23,
        victimPerson = 5,
        givens = IntArray(25),
        clues = clues,
        objects = objects,
        walkable = walkable,
        values = IntArray(25),
        candidates = Array(6) { mutableSetOf<Int>() },
        marks = marks,
        culpritIdentified = culpritIdentified
    )

    @Test
    fun `gleiche Zustände haben gleichen Hash`() {
        assertEquals(state().hashCode(), state().hashCode())
        assertEquals(state(), state())
    }

    @Test
    fun `alle equals-Felder beeinflussen den Hash`() {
        val base = state()
        // objects (Issue #49: fehlte bisher im Hash)
        val withObject = state(objects = IntArray(25).also { it[3] = 1 })
        assertNotEquals("objects muss im Hash landen", base.hashCode(), withObject.hashCode())
        // walkable
        val withWalkable = state(walkable = setOf(3))
        assertNotEquals("walkable muss im Hash landen", base.hashCode(), withWalkable.hashCode())
        // marks
        val withMark = state(marks = List(25) { if (it == 3) 1 else 0 })
        assertNotEquals("marks muss im Hash landen", base.hashCode(), withMark.hashCode())
        // culpritIdentified
        val withCulprit = state(culpritIdentified = 2)
        assertNotEquals("culpritIdentified muss im Hash landen", base.hashCode(), withCulprit.hashCode())
    }
}
