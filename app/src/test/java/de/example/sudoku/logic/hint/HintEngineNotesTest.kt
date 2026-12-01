package de.example.sudoku.logic.hint

import de.example.sudoku.logic.RuleChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests für notizenbasierte Hinweise: Die Analyse läuft auf den sichtbaren
 * Notizen des Spielers (Auto-Notizebene im Auto-Modus, sonst manuelle
 * Notizen). Falsche Notizen werden als WRONG_NOTE gemeldet, und ohne
 * jegliche sichtbare Notiz wird zuerst nach Notizen gefragt (NoNotes).
 */
class HintEngineNotesTest {

    /** Sichtbare Notizen = regelbasierte Kandidaten aller leeren Felder. */
    private fun legalNotes(values: List<Int>): List<Set<Int>> {
        val masks = RuleChecker.candidates(values, emptyList())
        return List(81) { i ->
            (1..9).filterTo(HashSet()) { d -> (masks[i] and (1 shl (d - 1))) != 0 }
        }
    }

    @Test
    fun `ohne sichtbare Notizen wird zuerst nach Notizen gefragt`() {
        val values = T.puzzle(40, 41)
        // Ohne visibleNotes gäbe es sofort einen Schritt (Nackter Einer).
        assertTrue(HintEngine.nextStep(values) is HintResult.Step)
        val result = HintEngine.nextStep(values, visibleNotes = List(81) { emptySet() })
        assertTrue(
            "Ohne Notizen darf kein kandidatenbasierter Hinweis kommen",
            result is HintResult.NoNotes
        )
    }

    @Test
    fun `vollstaendige korrekte Notizen liefern dasselbe Ergebnis wie regelbasierte Analyse`() {
        val values = T.puzzle(0, 5, 40, 41, 80)
        val withoutNotes = HintEngine.nextStep(values)
        val withNotes = HintEngine.nextStep(values, visibleNotes = legalNotes(values))
        assertEquals(withoutNotes, withNotes)
    }

    @Test
    fun `Hinweise richten sich nach den sichtbaren Notizen`() {
        // Zwei leere Felder: 40 -> 5, 41 -> 3. Nur Feld 41 trägt eine Notiz.
        val values = T.puzzle(40, 41)
        val notes = List(81) { i -> if (i == 41) setOf(3) else emptySet() }
        val result = HintEngine.nextStep(values, visibleNotes = notes)
        assertTrue(result is HintResult.Step)
        val hint = (result as HintResult.Step).presentation.hint
        assertEquals(Technique.NAKED_SINGLE, hint.technique)
        assertEquals(listOf(Placement(Cell.of(41), 3)), hint.placements)
    }

    @Test
    fun `analyze nutzt die sichtbaren Notizen als Kandidaten`() {
        val values = T.puzzle(40, 41)
        val notes = List(81) { i -> if (i == 41) setOf(3) else emptySet() }
        val hints = HintEngine.analyze(values, visibleNotes = notes)
        assertTrue(
            hints.any {
                it.technique == Technique.NAKED_SINGLE &&
                    it.placements == listOf(Placement(Cell.of(41), 3))
            }
        )
    }

    @Test
    fun `falsche Notiz wird als WRONG_NOTE mit Feld und Ziffer gemeldet`() {
        val values = T.puzzle(40, 41)
        val notes = legalNotes(values).toMutableList()
        // Die 9 steht bereits in Zeile 5 (Feld R5C7) und ist in R5C5 nicht möglich.
        notes[40] = notes[40] + 9
        val result = HintEngine.nextStep(values, visibleNotes = notes)
        assertTrue(result is HintResult.Step)
        val presentation = (result as HintResult.Step).presentation
        val hint = presentation.hint
        assertEquals(Technique.WRONG_NOTE, hint.technique)
        assertEquals(listOf(Cell.of(40)), hint.affectedCells)
        assertEquals(listOf(9), hint.numbers)
        assertTrue("Beweiszellen müssen die widersprechende gesetzte Ziffer zeigen", hint.evidenceCells.isNotEmpty())
        // Beim Anwenden (Stufe 4) wird die falsche Notiz entfernt.
        assertEquals(listOf(Elimination(Cell.of(40), 9)), hint.eliminations)
        assertTrue(presentation.level(1).text.contains("Falsche Notiz im Feld"))
    }

    @Test
    fun `falsche Notiz hat Vorrang vor einem normalen logischen Schritt`() {
        val values = T.puzzle(40) // Naked Single vorhanden
        assertTrue(HintEngine.nextStep(values) is HintResult.Step)
        val notes = legalNotes(values).toMutableList()
        notes[40] = notes[40] + 1 // 1 widerspricht gesetzten Peer-Ziffern von R5C5
        val result = HintEngine.nextStep(values, visibleNotes = notes)
        assertTrue(result is HintResult.Step)
        assertEquals(Technique.WRONG_NOTE, (result as HintResult.Step).presentation.hint.technique)
    }

    @Test
    fun `falsch gewordene Alt-Notiz nach gesetzter Ziffer wird erkannt`() {
        // Ausgang: nur Feld 40 leer, Notiz {5, 7} – die 7 ist dort rule-illegal.
        val values = T.puzzle(40)
        val notes = List(81) { i -> if (i == 40) setOf(5, 7) else emptySet() }
        val result = HintEngine.nextStep(values, visibleNotes = notes)
        assertTrue(result is HintResult.Step)
        val hint = (result as HintResult.Step).presentation.hint
        assertEquals(Technique.WRONG_NOTE, hint.technique)
        assertEquals(listOf(Cell.of(40)), hint.affectedCells)
        assertEquals(listOf(7), hint.numbers)
    }
}
