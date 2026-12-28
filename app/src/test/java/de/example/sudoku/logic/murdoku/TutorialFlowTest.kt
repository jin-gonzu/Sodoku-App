package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.personLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WP35 Tutorial: zweiphasiger Flow (Demo 4×4 + „Tutorial Wohnung“ 6×6) –
 * Referenz useTutorialFlow.ts. Testet die Level samt Lösungsschlüssel (Parität zur
 * Referenz), die Schritt-Logik, Fehlermeldungen, Highlights und Skip/Phase-Wechsel.
 */
class TutorialFlowTest {

    /** Mutierbares Fake-Env: hält den Brettzustand für den Flow. */
    private class FakeEnv(level: BundledMurdokuLevel, private val solution: IntArray?) : TutorialFlow.Env {
        val st = level.toState()
        val valuesMut = st.values.toMutableList()
        val marksMut = MutableList(st.cellCount) { 0 }
        val notesMut = MutableList(st.cellCount) { 0 }
        var finishedMut = false
        override val size: Int get() = st.size
        override val clues: List<MurdokuClue> get() = st.clues
        override val values: List<Int> get() = valuesMut
        override val marks: List<Int> get() = marksMut
        override val notes: List<Int> get() = notesMut
        override val walkable: Set<Int> get() = st.walkableSet
        override val victimPerson: Int get() = st.victimPerson
        override val regions: List<Int> get() = st.regions
        override val objects: List<Int> get() = st.objects
        override val ground: List<Int> get() = st.ground
        override val features: MurdokuBoardFeatures get() = st.boardFeatures
        override val finished: Boolean get() = finishedMut
        override fun solutionCellOf(person: Int): Int = solution?.indexOf(person) ?: -1
        override fun nameOf(person: Int): String =
            st.personNames.getOrNull(person - 1) ?: personLabel(person, st.victimPerson)
    }

    private fun solve(level: BundledMurdokuLevel): IntArray {
        val st = level.toState()
        val sol = MurdokuSolver(
            size = st.size,
            regions = st.regions.toIntArray(),
            victimCell = -1,
            givens = st.givens.toIntArray(),
            clues = st.clues,
            objects = st.objects.toIntArray(),
            walkable = st.walkable.toSet(),
            victimPerson = st.victimPerson,
            features = st.boardFeatures
        ).firstSolution()
        assertTrue("Tutorial-Level braucht eine Lösung", sol != null)
        return sol!!
    }

    private fun demoEnv(): Pair<FakeEnv, IntArray> {
        val level = TutorialLevels.demo()
        val sol = solve(level)
        return FakeEnv(level, sol) to sol
    }

    private fun wohnungEnv(): Pair<FakeEnv, IntArray> {
        val level = TutorialLevels.wohnung()
        val sol = solve(level)
        return FakeEnv(level, sol) to sol
    }

    // ---------------------------------------------------------------- Level-Parität

    @Test
    fun `Demo 4x4 - Loesung wie Referenz`() {
        val (_, sol) = demoEnv()
        // Zellen 0-basiert: A=(1,2)=6, B=(3,1)=13, C=(2,3)=11, V=(0,0)=0
        assertEquals(6, sol.indexOf(1))
        assertEquals(13, sol.indexOf(2))
        assertEquals(11, sol.indexOf(3))
        assertEquals(0, sol.indexOf(4))
    }

    @Test
    fun `Wohnung 6x6 - Loesung wie Referenz`() {
        val (_, sol) = wohnungEnv()
        // 0-basiert: A=(0,4)=4, B=(1,5)=11, V=(2,1)=13, C=(3,2)=20, D=(4,0)=24, E=(5,3)=33
        assertEquals(4, sol.indexOf(1))
        assertEquals(11, sol.indexOf(2))
        assertEquals(13, sol.indexOf(6))
        assertEquals(20, sol.indexOf(3))
        assertEquals(24, sol.indexOf(4))
        assertEquals(33, sol.indexOf(5))
    }

    @Test
    fun `Level-IDs und Save-Slot-Praefix`() {
        assertEquals("tutorial:demo-4x4", TutorialLevels.demo().levelId())
        assertEquals("tutorial:wohnung-6x6", TutorialLevels.wohnung().levelId())
        assertEquals(22, TutorialFlow.demoSteps().size)
        assertEquals(28, TutorialFlow.wohnungSteps().size)
        assertEquals(22, TutorialFlow.steps(1).size)
        assertEquals(28, TutorialFlow.steps(2).size)
    }

    // ---------------------------------------------------------------- liveCandidates

    @Test
    fun `liveCandidates Demo - Alex neben dem Tisch ok`() {
        val (env, _) = demoEnv()
        val flow = TutorialFlow(1, TutorialFlow.demoSteps(), env = env)
        // Tisch auf Z1/S3 (Index 2): Nachbarn im selben Raum (Wohnzimmer, Zeilen 0-1)
        assertTrue(flow.liveCandidates(1) == setOf(1, 3, 6))
    }

    @Test
    fun `liveCandidates Demo - nach Carmen oben rechts fällt das obere Bett weg`() {
        val (env, _) = demoEnv()
        env.valuesMut[11] = 3 // Carmen auf Z3/S4 (neben Fenster)
        val flow = TutorialFlow(1, TutorialFlow.demoSteps(), env = env)
        // Bernd auf einem Bett: (2,1)=9 und (3,1)=13; Zeile 3 von Carmen gesperrt -> nur 13
        assertTrue(flow.liveCandidates(2) == setOf(13))
    }

    @Test
    fun `liveCandidates Demo - Carmen nur am Fenster`() {
        val (env, _) = demoEnv()
        val flow = TutorialFlow(1, TutorialFlow.demoSteps(), env = env)
        assertTrue(flow.liveCandidates(3) == setOf(11))
    }

    @Test
    fun `liveCandidates Wohnung - Emil 3 Felder in Zeile 6`() {
        val (env, _) = wohnungEnv()
        val flow = TutorialFlow(2, TutorialFlow.wohnungSteps(), env = env)
        // Zeile 6 (0-basiert 5) neben einem Tisch: (5,0)=30, (5,2)=32, (5,3)=33
        assertTrue(flow.liveCandidates(5) == setOf(30, 32, 33))
    }

    // ---------------------------------------------------------------- Schritt-Logik

    private fun flowAt(env: FakeEnv, phase: Int, index: Int): TutorialFlow {
        val f = TutorialFlow(phase, TutorialFlow.steps(phase), startIndex = index, env = env)
        f.onSelectPerson = { p -> }
        f.doPlaceMark = { cell, p ->
            val bit = 1 shl (p - 1)
            env.notesMut[cell] = env.notesMut[cell] xor bit
        }
        f.doCommit = { cell, p -> env.valuesMut[cell] = p }
        f.doSetCross = { cell, v ->
            env.marksMut[cell] = if (v) MurdokuRules.crossMask(env.size) else 0
        }
        f.doSetMark = { cell, p, on ->
            val bit = 1 shl (p - 1)
            env.notesMut[cell] = if (on) env.notesMut[cell] or bit else env.notesMut[cell] and bit.inv()
        }
        return f
    }

    @Test
    fun `SELECT-Schritt - falsche Person gibt Fehler, richtige rückt vor`() {
        val (env, _) = demoEnv()
        val f = flowAt(env, 1, 6) // selectA (who=1)
        assertEquals("selectA", f.step.id)
        f.onSelect(2)
        assertEquals(TutorialError.WRONG_SELECT, f.error)
        assertEquals(6, f.index)
        f.onSelect(1)
        assertNull(f.error)
        assertEquals(7, f.index) // noteA
    }

    @Test
    fun `NOTE-Schritt - erst vorruecken wenn alle Kandidaten die Notiz tragen`() {
        val (env, _) = demoEnv()
        val f = flowAt(env, 1, 7) // noteA
        assertEquals(TutorialStepKind.NOTE, f.step.kind)
        // Notiz auf falscher Zelle -> NOT_CANDIDATE, kein Vorrücken
        f.onPlaceMark(0, 1)
        assertEquals(TutorialError.NOT_CANDIDATE, f.error)
        assertEquals(7, f.index)
        // alle Kandidaten (1,3,6) mit Notiz -> onStateChanged rückt vor
        for (c in setOf(1, 3, 6)) {
            f.onPlaceMark(c, 1)
            assertNull(f.error)
        }
        f.onStateChanged()
        assertEquals(8, f.index) // selectB
    }

    @Test
    fun `PLACE-Schritt - falsche Zelle Fehler, richtige Zelle commit`() {
        val (env, sol) = demoEnv()
        // placeC (who=3) an Index 11; Lösung C = 11
        val f = flowAt(env, 1, 11)
        assertEquals("placeC", f.step.id)
        f.onCommit(0, 3)
        assertEquals(TutorialError.WRONG_CELL, f.error)
        assertEquals(11, f.index)
        f.onCommit(11, 3)
        assertNull(f.error)
        assertEquals(3, env.valuesMut[11])
        assertEquals(12, f.index) // locked
    }

    @Test
    fun `Tap im PLACE-Schritt meldet HOLD_TO_PLACE`() {
        val (env, _) = demoEnv()
        val fPlace = flowAt(env, 1, 11) // placeC
        fPlace.onPlaceMark(11, 3)
        assertEquals(TutorialError.HOLD_TO_PLACE, fPlace.error)
        val fNote = flowAt(env, 1, 7) // noteA
        fNote.onCommit(1, 1)
        assertEquals(TutorialError.TAP_FOR_NOTE, fNote.error)
    }

    @Test
    fun `CROSS-Schritt - falsche Zelle Fehler, alle Zielzellen`() {
        val (env, _) = wohnungEnv()
        // w_crossE an Index 4: Zellen (5,4)=34, (5,5)=35
        val f = flowAt(env, 2, 4)
        assertEquals("w_crossE", f.step.id)
        assertTrue(f.xToolArmed)
        f.onSetCross(0, true)
        assertEquals(TutorialError.CROSS_WRONG, f.error)
        assertEquals(4, f.index)
        f.onSetCross(34, true)
        assertEquals(4, f.index) // erst eine von zwei
        f.onSetCross(35, true)
        assertNull(f.error)
        assertEquals(5, f.index) // w_selectA
    }

    @Test
    fun `TOOL-Schritte - X Tipp Zahnrad ruecken nur im passenden Schritt vor`() {
        val (env, _) = wohnungEnv()
        val f = flowAt(env, 2, 3) // w_armX
        assertEquals("w_armX", f.step.id)
        f.onHint() // falscher Knopf -> nichts
        assertEquals(3, f.index)
        f.onToggleX()
        assertEquals(4, f.index) // w_crossE
        val f2 = flowAt(env, 2, 13) // w_hintBtn
        assertTrue(f2.hintPhase)
        f2.onHint()
        assertEquals(14, f2.index) // w_hintShown
        val f3 = flowAt(env, 2, 15) // w_settingsBtn
        assertEquals("button", f3.settingsPhase)
        f3.onSettingsOpen()
        assertEquals(16, f3.index) // w_settingsOpen
        assertEquals("open", flowAt(env, 2, 16).settingsPhase)
    }

    @Test
    fun `Sieg in Phase 1 auf solve schaltet auf verdict DIALOG`() {
        val (env, _) = demoEnv()
        val f = flowAt(env, 1, 20) // solve
        assertEquals("solve", f.step.id)
        assertFalse(f.showNext) // „Lösen“ wartet auf den echten Sieg
        env.finishedMut = true
        f.onStateChanged()
        assertEquals(21, f.index) // 20 (solve) -> 21 (verdict)
        assertEquals("verdict", f.step.id)
        assertEquals(TutorialStepKind.DIALOG, f.step.kind)
        assertTrue(f.showNext)
        assertTrue(f.overDialog)
        assertTrue(f.dim)
    }

    @Test
    fun `Skip deaktiviert den Flow, restore stellt Fortschritt wieder her`() {
        val (env, _) = demoEnv()
        val f = flowAt(env, 1, 0)
        assertTrue(f.active)
        f.skip()
        assertFalse(f.active)
        val f2 = TutorialFlow(1, TutorialFlow.demoSteps(), env = env)
        f2.restore(9, true)
        assertEquals(9, f2.index)
        assertTrue(f2.active)
        assertEquals("10/22", f2.stepLabel)
    }

    @Test
    fun `Highlights - CROSS schwarz plus Kandidaten blau`() {
        val (env, _) = wohnungEnv()
        val fCross = flowAt(env, 2, 4) // w_crossE, who=5, cells 34,35
        assertTrue(fCross.highlightIsCross)
        assertTrue(fCross.highlight == setOf(34, 35))
        assertTrue(fCross.highlight2 == fCross.liveCandidates(5))
        assertFalse(fCross.dim) // helle Schritte dimmen nicht

        val (demoEnv2, _) = demoEnv()
        val fNote = flowAt(demoEnv2, 1, 7) // noteA
        assertFalse(fNote.highlightIsCross)
        assertTrue(fNote.highlight == setOf(1, 3, 6))
        assertTrue(fNote.highlight2.isEmpty())

        val fInfo = flowAt(demoEnv2, 1, 0) // welcome
        assertTrue(fInfo.highlight.isEmpty())
        assertTrue(fInfo.dim)
        assertEquals("none", fInfo.target)

        val fSelect = flowAt(demoEnv2, 1, 6) // selectA
        assertTrue(fSelect.dim)
        assertEquals("suspect:1", fSelect.target)
    }

    @Test
    fun `cardSide - Zellen unten ergibt Karte oben`() {
        val (env, _) = wohnungEnv()
        val f = flowAt(env, 2, 2) // w_rowE: Zellen (5,4),(5,5) unten -> Karte oben
        assertEquals("top", f.cardSide)
        val f2 = flowAt(env, 1, 0)
        assertEquals("bottom", f2.cardSide) // keine Zellen -> unten
    }
}
