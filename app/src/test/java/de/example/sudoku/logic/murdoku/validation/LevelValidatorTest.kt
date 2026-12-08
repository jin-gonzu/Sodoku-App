package de.example.sudoku.logic.murdoku.validation

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelValidatorTest {

    private val size = 5
    private val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }
    private val victimCell = 23

    private val pinningClues = listOf(
        MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
        MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
        MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
        MurdokuClue(2, MurdokuClueType.IN_COL, value = 2),
        MurdokuClue(3, MurdokuClueType.IN_ROW, value = 2),
        MurdokuClue(3, MurdokuClueType.IN_COL, value = 4),
        MurdokuClue(4, MurdokuClueType.IN_ROW, value = 3),
        MurdokuClue(4, MurdokuClueType.IN_COL, value = 1),
        MurdokuClue(5, MurdokuClueType.IN_ROW, value = 4),
        MurdokuClue(5, MurdokuClueType.IN_COL, value = 3)
    )

    @Test
    fun `eindeutiges Clue-Set ergibt UNIQUE`() {
        val result = LevelValidator.validate(size, regions, victimCell, IntArray(25), pinningClues)
        assertEquals(ValidationResult.UNIQUE, result)
        assertTrue(LevelValidator.isUnique(size, regions, victimCell, IntArray(25), pinningClues))
    }

    @Test
    fun `keine Clues ergibt MULTIPLE`() {
        val result = LevelValidator.validate(size, regions, victimCell, IntArray(25), emptyList())
        assertEquals(ValidationResult.MULTIPLE, result)
        assertFalse(LevelValidator.isUnique(size, regions, victimCell, IntArray(25), emptyList()))
    }

    @Test
    fun `widersprüchliche Clues ergeben CONTRADICTORY`() {
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 1)
        )
        val result = LevelValidator.validate(size, regions, victimCell, IntArray(25), clues)
        assertEquals(ValidationResult.CONTRADICTORY, result)
    }

    @Test
    fun `abgebrochener Solver ergibt ABORTED und niemals UNIQUE`() {
        // Node-Limit 1 erzwingt Abbruch; UNIQUE darf daraus nicht folgen (§11.2)
        val result = LevelValidator.validate(size, regions, victimCell, IntArray(25), emptyList(), nodeLimit = 1L)
        assertEquals(ValidationResult.ABORTED, result)
        assertFalse(result == ValidationResult.UNIQUE)
    }

    @Test
    fun `eindeutige Lösung mit zwei Verdächtigen im Opfer-Gebiet ergibt NO_CULPRIT`() {
        // Issue #29: Alle Personen per Achsen-Clues gepinnt ⇒ genau eine Lösung.
        // Das Opfer-Gebiet (Region 1 = Zellen 9/16/23) enthält aber ZWEI
        // Verdächtige (p2@9, p4@16) neben dem Opfer (p5@23) – kein eindeutiger
        // Täter, aber auch keine Mehrdeutigkeit: eigener Grund statt MULTIPLE.
        val regions = IntArray(25).also { it[9] = 1; it[16] = 1; it[23] = 1 }
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
            MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
            MurdokuClue(2, MurdokuClueType.IN_COL, value = 4),
            MurdokuClue(3, MurdokuClueType.IN_ROW, value = 2),
            MurdokuClue(3, MurdokuClueType.IN_COL, value = 2),
            MurdokuClue(4, MurdokuClueType.IN_ROW, value = 3),
            MurdokuClue(4, MurdokuClueType.IN_COL, value = 1),
            MurdokuClue(5, MurdokuClueType.IN_ROW, value = 4),
            MurdokuClue(5, MurdokuClueType.IN_COL, value = 3)
        )
        val result = LevelValidator.validate(size, regions, victimCell, IntArray(25), clues)
        assertEquals(ValidationResult.NO_CULPRIT, result)
        assertFalse(LevelValidator.isUnique(size, regions, victimCell, IntArray(25), clues))
    }

    @Test
    fun `Bewegliches Opfer macht Opfer-Tausch-Mehrdeutigkeit sichtbar`() {
        // p1..p3 per Achsen-Clues gepinnt, p4 aufs Opfer-Gebiet (Zellen 16/23)
        // beschränkt, Opfer (p5) ohne Clue. Issue #57: Das Opfer ist frei platzierbar
        // – der Tausch p4@16/p5@23 gegen p4@23/p5@16 ist unter Spieler-Semantik eine
        // ECHTE Mehrdeutigkeit (beide Belegungen erfüllen die Opfer-Regel), keine
        // scheinbare wie noch unter der Fixierung von Issue #28. Beide Varianten
        // gelten es abzuweisen: MULTIPLE, mit und ohne bekannte Opfer-Person.
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
            MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
            MurdokuClue(2, MurdokuClueType.IN_COL, value = 2),
            MurdokuClue(3, MurdokuClueType.IN_ROW, value = 2),
            MurdokuClue(3, MurdokuClueType.IN_COL, value = 4),
            MurdokuClue(4, MurdokuClueType.NOT_IN_AREA, other = 0)
        )
        assertEquals(
            "ohne bekannte Opfer-Person zwei Lösungen",
            ValidationResult.MULTIPLE,
            LevelValidator.validate(size, regions, victimCell, IntArray(25), clues)
        )
        assertEquals(
            "mit beweglichem Opfer bleibt die Mehrdeutigkeit sichtbar",
            ValidationResult.MULTIPLE,
            LevelValidator.validate(size, regions, victimCell, IntArray(25), clues, victimPerson = 5)
        )
    }
}
