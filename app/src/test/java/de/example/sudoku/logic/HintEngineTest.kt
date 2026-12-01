package de.example.sudoku.logic

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HintEngineTest {

    @Test
    fun testHintEngineFindsHintOnVeryHardPuzzle() = runBlocking {
        val game = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.VERY_HARD)
        val state = GameState(
            mode = GameMode.NORMAL,
            difficulty = Difficulty.VERY_HARD,
            puzzle = game.puzzle,
            solution = game.solution,
            values = game.puzzle,
            isLoading = false
        )

        val hint = HintEngine.find(state)
        assertNotNull("HintEngine should find a hint on Very Hard puzzle", hint)
    }

    @Test
    fun testHintDoesNotRepeatAfterApplication() = runBlocking {
        val game = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.VERY_HARD)
        var state = GameState(
            mode = GameMode.NORMAL,
            difficulty = Difficulty.VERY_HARD,
            puzzle = game.puzzle,
            solution = game.solution,
            values = game.puzzle,
            isLoading = false
        )

        val firstHint = HintEngine.find(state)
        assertNotNull("Should find initial hint", firstHint)

        if (firstHint is Hint.Actionable) {
            val startingNotes = if (state.notes.all { it.isEmpty() }) {
                val cand = RuleChecker.candidates(state.values, state.cages)
                state.notes.mapIndexed { i, _ ->
                    if (state.values[i] == 0) {
                        val mask = cand[i]
                        (1..9).filterTo(HashSet()) { d -> (mask and (1 shl (d - 1))) != 0 }
                    } else {
                        emptySet()
                    }
                }
            } else {
                state.notes
            }

            val (newValues, newNotes) = firstHint.applyTo(state.values, startingNotes)
            state = state.copy(values = newValues, notes = newNotes)

            val secondHint = HintEngine.find(state)
            if (firstHint is Hint.HiddenPair && secondHint is Hint.HiddenPair) {
                assertNotEquals("Should not repeat the same HiddenPair hint", firstHint.pairCells, secondHint.pairCells)
            }
        }
    }

    @Test
    fun wrongNoteDoesNotProduceIllegalHint() {
        // Reihe 0 komplett als Vorgaben. Nutzer-Notiz {5} auf Zelle 36 (Reihe 4, Spalte 0),
        // obwohl die 5 in Spalte 0 schon steht (Zelle 0). Notizen dürfen die berechneten
        // Kandidaten nur einschränken, niemals ersetzen.
        val solution = listOf(
            5, 3, 4, 6, 7, 8, 9, 1, 2,
            6, 7, 2, 1, 9, 5, 3, 4, 8,
            1, 9, 8, 3, 4, 2, 5, 6, 7,
            8, 5, 9, 7, 6, 1, 4, 2, 3,
            4, 2, 6, 8, 5, 3, 7, 9, 1,
            7, 1, 3, 9, 2, 4, 8, 5, 6,
            9, 6, 1, 5, 3, 7, 2, 8, 4,
            2, 8, 7, 4, 1, 9, 6, 3, 5,
            3, 4, 5, 2, 8, 6, 1, 7, 9
        )
        val puzzle = List(81) { if (it <= 8) solution[it] else 0 }
        val notes = List(81) { if (it == 36) setOf(5) else emptySet() }
        val state = GameState(
            puzzle = puzzle,
            solution = solution,
            values = puzzle,
            notes = notes,
            selected = 36,
            isLoading = false
        )

        val hint = HintEngine.find(state)
        val hintMessage = "Unerwarteter Hinweis: $hint"
        assertTrue(hintMessage, hint is Hint.Actionable || hint is Hint.Mistake)
        if (hint is Hint.Actionable) {
            val (newValues, _) = hint.applyTo(state.values, state.notes)
            assertTrue(
                "Anwendung des Hinweises darf keinen Regelverstoß erzeugen",
                RuleChecker.conflicts(newValues, emptyList()).isEmpty()
            )
        }
    }
    @Test
    fun notesNeverInfluenceHintSearch() {
        // Vollstaendiges Gitter mit zwei leeren Zellen (0 und 1). Zelle 0 hat
        // den echten Kandidaten {1}. Eine falsche Nutzer-Notiz {9} darf die
        // Hinweissuche nicht beeinflussen: Naked Single bleibt die 1 in Zelle 0.
        val solution = listOf(
            1, 2, 3, 4, 5, 6, 7, 8, 9,
            4, 5, 6, 7, 8, 9, 1, 2, 3,
            7, 8, 9, 1, 2, 3, 4, 5, 6,
            2, 3, 4, 5, 6, 7, 8, 9, 1,
            5, 6, 7, 8, 9, 1, 2, 3, 4,
            8, 9, 1, 2, 3, 4, 5, 6, 7,
            3, 4, 5, 6, 7, 8, 9, 1, 2,
            6, 7, 8, 9, 1, 2, 3, 4, 5,
            9, 1, 2, 3, 4, 5, 6, 7, 8
        )
        val puzzle = List(81) { if (it <= 1) 0 else solution[it] }
        val baseState = GameState(
            puzzle = puzzle,
            solution = solution,
            values = puzzle,
            selected = 0,
            isLoading = false
        )

        val hintWithoutNotes = HintEngine.find(baseState)

        val stateWithStaleNote = baseState.copy(
            notes = List(81) { if (it == 0) setOf(9) else emptySet() }
        )
        val hintWithStaleNote = HintEngine.find(stateWithStaleNote)

        assertTrue(
            "Notizen duerfen die Hinweissuche nicht veraendern",
            hintWithoutNotes == hintWithStaleNote
        )
        assertTrue(
            "Zelle 0 muss Naked Single mit der 1 sein, unabhaengig von Notizen",
            hintWithStaleNote is Hint.NakedSingle &&
                hintWithStaleNote.targetCell == 0 &&
                hintWithStaleNote.number == 1
        )
    }

    // ------------------------------------------------------- Elimination-Overlay

    private fun signature(h: Hint): String = when (h) {
        is Hint.NakedSingle -> "NS:" + h.targetCell + ":" + h.number
        is Hint.HiddenSingle -> "HS:" + h.targetCell + ":" + h.number
        is Hint.NakedPair -> "NP:" + h.pairCells
        is Hint.HiddenPair -> "HP:" + h.pairCells
        is Hint.NakedTriple -> "NT:" + h.tripleCells
        is Hint.PointingPair -> "PP:" + h.pairCells.sorted() + ":" + h.number
        is Hint.XWing -> "XW:" + h.number + ":" + h.lines
        is Hint.Mistake -> "M:" + h.targetCell
        is Hint.Reveal -> "R:" + h.targetCell
    }

    @Test
    fun eliminationsForNakedPairStripsOnlyPairDigitsFromAffectedCells() {
        val hint = Hint.NakedPair(
            pairCells = Pair(0, 1),
            pairNumbers = setOf(2, 5),
            unitType = UnitType.ROW,
            unitIndex = 1,
            highlightCells = emptySet(),
            affectedCells = setOf(9)
        )
        val cand = IntArray(81)
        cand[9] = (1 shl 1) or (1 shl 4) or (1 shl 6) // Kandidaten {2, 5, 7}

        val elim = HintEngine.eliminationsFor(hint, cand)

        assertEquals(
            "Aus dem betroffenen Feld duerfen nur 2 und 5 gestrichen werden",
            (1 shl 1) or (1 shl 4), elim[9]
        )
        assertEquals("Pair-Zellen selbst duerfen keine Ausschluesse erhalten", 0, elim[0])
        assertEquals("Unbeteiligte Zellen bleiben unangetastet", 0, elim[40])
    }

    @Test
    fun eliminationsForHiddenPairKeepsPairDigitsAndStripsTheOthers() {
        val hint = Hint.HiddenPair(
            pairCells = Pair(0, 1),
            pairNumbers = setOf(2, 5),
            unitType = UnitType.ROW,
            unitIndex = 1,
            highlightCells = emptySet()
        )
        val cand = IntArray(81)
        cand[0] = (1 shl 1) or (1 shl 4) or (1 shl 8) // {2, 5, 9}
        cand[1] = (1 shl 1) or (1 shl 4)              // {2, 5}

        val elim = HintEngine.eliminationsFor(hint, cand)

        assertEquals("In Zelle 0 darf nur die 9 gestrichen werden", 1 shl 8, elim[0])
        assertEquals("Zelle 1 hat keine weiteren Kandidaten", 0, elim[1])
    }

    @Test
    fun eliminationsForValueHintsProduceNoOverlay() {
        val single = Hint.NakedSingle(targetCell = 0, number = 3, highlightCells = emptySet())
        val elim = HintEngine.eliminationsFor(single, IntArray(81) { 0x1FF })
        assertTrue("Ziffern-Hinweise duerfen das Overlay nicht aendern", elim.all { it == 0 })
    }

    @Test
    fun effectiveCandidatesRespectEliminationsOverlay() {
        val solution = listOf(
            1, 2, 3, 4, 5, 6, 7, 8, 9,
            4, 5, 6, 7, 8, 9, 1, 2, 3,
            7, 8, 9, 1, 2, 3, 4, 5, 6,
            2, 3, 4, 5, 6, 7, 8, 9, 1,
            5, 6, 7, 8, 9, 1, 2, 3, 4,
            8, 9, 1, 2, 3, 4, 5, 6, 7,
            3, 4, 5, 6, 7, 8, 9, 1, 2,
            6, 7, 8, 9, 1, 2, 3, 4, 5,
            9, 1, 2, 3, 4, 5, 6, 7, 8
        )
        val puzzle = List(81) { if (it <= 1) 0 else solution[it] }
        val noOverlay = List(81) { 0 }

        val effective = HintEngine.effectiveCandidates(puzzle, emptyList(), noOverlay)
        assertEquals("Zelle 0 hat den einzigen Kandidaten 1", setOf(1), effective[0])
        assertEquals("Zelle 1 hat den einzigen Kandidaten 2", setOf(2), effective[1])
        assertEquals("Gefuellte Zellen haben keine Kandidaten", emptySet<Int>(), effective[2])

        val overlay = List(81) { if (it == 0) 1 shl 0 else 0 } // Ziffer 1 ausgeschlossen
        val blocked = HintEngine.effectiveCandidates(puzzle, emptyList(), overlay)
        assertTrue("Overlay schliesst die 1 aus", blocked[0].isEmpty())
        assertFalse("Overlay aendert andere Zellen nicht", blocked[1] != effective[1])
    }

    @Test
    fun incompleteNoteCellsDetectMissingStaleAndExtraNotes() {
        val solution = listOf(
            1, 2, 3, 4, 5, 6, 7, 8, 9,
            4, 5, 6, 7, 8, 9, 1, 2, 3,
            7, 8, 9, 1, 2, 3, 4, 5, 6,
            2, 3, 4, 5, 6, 7, 8, 9, 1,
            5, 6, 7, 8, 9, 1, 2, 3, 4,
            8, 9, 1, 2, 3, 4, 5, 6, 7,
            3, 4, 5, 6, 7, 8, 9, 1, 2,
            6, 7, 8, 9, 1, 2, 3, 4, 5,
            9, 1, 2, 3, 4, 5, 6, 7, 8
        )
        val puzzle = List(81) { if (it <= 1) 0 else solution[it] }
        val effective = HintEngine.effectiveCandidates(puzzle, emptyList(), List(81) { 0 })

        // Gar keine Notizen -> unvollstaendig (Stufe 0 greift)
        val emptyNotes = List(81) { emptySet<Int>() }
        assertFalse(
            "Leere Notizen muessen als unvollstaendig erkannt werden",
            HintEngine.incompleteNoteCells(emptyNotes, effective).isEmpty()
        )

        // Perfekte Notizen -> synchron
        val perfect = effective.map { it.toSet() }
        assertTrue(
            "Korrekte Notizen duerfen nicht als unvollstaendig gelten",
            HintEngine.incompleteNoteCells(perfect, effective).isEmpty()
        )

        // Zusatz-Notiz in Zelle 0 -> unvollstaendig
        val extra = perfect.toMutableList().also { it[0] = it[0] + 9 }
        assertEquals(
            "Genau die abweichende Zelle wird gemeldet",
            listOf(0),
            HintEngine.incompleteNoteCells(extra, effective)
        )
    }

    @Test
    fun overlayMakesHintSearchProgressInsteadOfRepeatingNoteHints() = runBlocking {
        val game = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.VERY_HARD)
        var state = GameState(
            mode = GameMode.NORMAL,
            difficulty = Difficulty.VERY_HARD,
            puzzle = game.puzzle,
            solution = game.solution,
            values = game.puzzle,
            isLoading = false
        )
        val seen = mutableSetOf<String>()
        repeat(40) {
            val hint = HintEngine.find(state) ?: return@repeat
            if (hint is Hint.Reveal) return@repeat
            assertTrue(
                "Hinweis wiederholt sich trotz Overlay: " + hint,
                seen.add(signature(hint))
            )
            if (hint !is Hint.Actionable) return@repeat
            val raw = RuleChecker.candidates(state.values, state.cages)
            val cand = IntArray(81) { raw[it] and state.eliminations[it].inv() }
            val hintElim = HintEngine.eliminationsFor(hint, cand)
            val eliminations = List(81) { state.eliminations[it] or hintElim[it] }
            val (newValues, newNotes) = hint.applyTo(state.values, state.notes)
            state = state.copy(values = newValues, notes = newNotes, eliminations = eliminations)
        }
    }
}
