package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test für die Kandidaten-Deckelung: ab 400 Kandidaten wird zufällig gekürzt, darunter bleibt
 * die Menge unverändert. (Stratifizierte Varianten wurden gemessen und wegen Akzeptanz-Einbruch
 * verworfen – siehe Kommentar in MurdokuGenerator.capCandidates.)
 */
class CapCandidatesTest {

    @Test
    fun `Deckelung auf maximal 400 Kandidaten`() {
        val all = List(1000) { MurdokuClue(1 + it % 6, MurdokuClueType.IN_ROW, value = it % 9) }
        val capped = MurdokuGenerator.capCandidates(all, MurdokuRng(1L))
        assertTrue(capped.size <= 400)
        assertTrue(capped.all { it in all })
    }

    @Test
    fun `unter dem Deckel bleibt die Menge unverändert`() {
        val all = List(100) { MurdokuClue(1 + it % 6, MurdokuClueType.IN_AREA, other = it % 4) }
        assertEquals(all, MurdokuGenerator.capCandidates(all, MurdokuRng(1L)))
    }
}
