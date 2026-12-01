package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.personLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class PersonLabelTest {

    @Test
    fun `Opfer ist immer O`() {
        for (victim in 1..16) {
            assertEquals("O", personLabel(victim, victim))
        }
    }

    @Test
    fun `Verdächtige bekommen fortlaufende Buchstaben ohne O`() {
        // size 5, Opfer = Person 3: Verdächtige sind 1,2,4,5 -> A,B,C,D
        assertEquals("A", personLabel(1, 3))
        assertEquals("B", personLabel(2, 3))
        assertEquals("O", personLabel(3, 3))
        assertEquals("C", personLabel(4, 3))
        assertEquals("D", personLabel(5, 3))
    }

    @Test
    fun `bei großem Brett wird O ausgelassen`() {
        // size 16, Opfer = Person 15
        assertEquals("N", personLabel(14, 15))
        assertEquals("O", personLabel(15, 15))
        assertEquals("P", personLabel(16, 15))
    }

    @Test
    fun `Labels sind eindeutig`() {
        for (victim in 1..16) {
            val labels = (1..16).map { personLabel(it, victim) }
            assertEquals("Labels müssen eindeutig sein (victim=$victim)", 16, labels.distinct().size)
            assertEquals("O", labels[victim - 1])
            assertEquals("genau ein O (das Opfer)", 1, labels.count { it == "O" })
        }
    }
}
