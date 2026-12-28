package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests für den Ctrl/Cmd+B-Deduktions-Dump (Referenz game/debugSolve.ts logSolution):
 * Header, Verdächtige mit Clues, Deduktionsweg, Eindeutigkeitsprüfung mit Mörder
 * und Lösungsraster – auf dem Tutorial-Demo-Level (4×4, strukturierte Clues).
 */
class MurdokuDeductionDumpTest {

    private fun state(): MurdokuState = TutorialLevels.level(1).toState()

    @Test
    fun headerNenntLevelIdUndBrettgroesse() {
        val s = state()
        val h = MurdokuDeductionDump.header(s)
        assertTrue(h, h.startsWith("[Murdoku] "))
        assertTrue(h, h.contains(s.levelId))
        assertTrue(h, h.contains("${s.width}×${s.height}"))
    }

    @Test
    fun dumpEnthaeltVerdaechtigeDeduktionUndLoesung() {
        val dump = MurdokuDeductionDump.dump(state())
        // Abschnitte wie die Referenz-Konsolengruppen
        assertTrue(dump, dump.contains("Verdächtige"))
        assertTrue(dump, dump.contains("Deduktion (Weg)"))
        assertTrue(dump, dump.contains("Lösung"))
        // Opfer-Zeile mit Anzeige "V"
        assertTrue(dump, dump.contains("Opfer ="))
        // Eindeutigkeitsprüfung + Mörder-Zeile (Tutorial-Level sind eindeutig)
        assertTrue(dump, dump.contains("Eindeutig: ja"))
        assertTrue(dump, dump.contains("Mörder:"))
        // Lösungsraster mit Opfer-Marker
        assertTrue(dump, dump.contains(" V "))
    }

    @Test
    fun dumpIstDeterministisch() {
        val a = MurdokuDeductionDump.dump(state())
        val b = MurdokuDeductionDump.dump(state())
        assertEquals(a, b)
    }

    @Test
    fun uebergebeneClueTexteUndNamenWerdenVerwendet() {
        val s = state()
        val person = s.suspects.first()
        val dump = MurdokuDeductionDump.dump(
            s,
            clueTexts = mapOf(person to listOf("Test-ClueText")),
            names = List(s.size) { "Person ${it + 1}" }
        )
        assertTrue(dump, dump.contains("Test-ClueText"))
        assertTrue(dump, dump.contains("= Person $person:"))
        // Opfer-Name über names-Parameter (Index victimPerson-1)
        assertTrue(dump, dump.contains("Opfer = Person ${s.victimPerson}"))
    }

    @Test
    fun gridTextMarkiertBegehbarUndBlockiert() {
        val s = state()
        // Leere Lösung: nur begehbar (·) und blockiert (#)
        val empty = MurdokuDeductionDump.gridText(s, emptyList())
        assertFalse(empty, empty.contains(" V "))
        assertTrue(empty, empty.contains("·"))
        // Zeilenzahl = Brett-Höhe
        assertEquals(s.height, empty.lines().size)
    }
}
