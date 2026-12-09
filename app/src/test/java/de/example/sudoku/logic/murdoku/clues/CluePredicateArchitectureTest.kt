package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.generator.MurdokuGenerator
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue #58 – Prädikat-Architektur als Single Source of Truth:
 *  - Jeder Clue-Typ hat GENAU EIN Prädikat ([CluePredicates.of], erschöpfend –
 *    ein neuer Typ ohne Prädikat kompiliert nicht).
 *  - Jedes Prädikat definiert eine Anzeige ([CluePredicate.display]) – die
 *    Fehlerklasse „Anzeige ≠ Prüfung“ ist konstruktiv ausgeschlossen.
 *  - candidateCells ist konsistent mit violated (Trial-Belegung) und enthält
 *    immer die Lösungs-Zelle, da jeder Clue dort wahr ist.
 */
class CluePredicateArchitectureTest {

    /** Repräsentativer Clue je Typ (Test-Fixture für Display/Vollständigkeit). */
    private fun representative(type: MurdokuClueType): MurdokuClue = when (type) {
        MurdokuClueType.IN_ROW -> MurdokuClue(1, type, value = 0)
        MurdokuClueType.IN_COL -> MurdokuClue(1, type, value = 0)
        MurdokuClueType.TOP_ROW, MurdokuClueType.BOTTOM_ROW,
        MurdokuClueType.FIRST_COL, MurdokuClueType.LAST_COL,
        MurdokuClueType.ALONE_IN_AREA, MurdokuClueType.CORNER, MurdokuClueType.EDGE,
        MurdokuClueType.NOT_CORNER, MurdokuClueType.NOT_AREA_OF_VICTIM,
        MurdokuClueType.NOT_IN_ROW_OF_VICTIM, MurdokuClueType.NOT_IN_COL_OF_VICTIM,
        MurdokuClueType.NEXT_TO_VICTIM, MurdokuClueType.NOT_NEXT_TO_VICTIM,
        MurdokuClueType.ON_OBJECT, MurdokuClueType.NOT_ON_OBJECT,
        MurdokuClueType.ALONE_ON_OBJECT, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE,
        MurdokuClueType.NEXT_TO_OBJECT, MurdokuClueType.NEXT_TO_EVERY_OBJECT -> MurdokuClue(1, type, other = 1)
        MurdokuClueType.IN_AREA, MurdokuClueType.NOT_IN_AREA,
        MurdokuClueType.SAME_AREA_AS, MurdokuClueType.DIFF_AREA_FROM,
        MurdokuClueType.ALONE_IN_AREA_WITH, MurdokuClueType.NEXT_TO,
        MurdokuClueType.NORTH_OF, MurdokuClueType.SOUTH_OF,
        MurdokuClueType.EAST_OF, MurdokuClueType.WEST_OF,
        MurdokuClueType.SAME_DIAGONAL, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS -> MurdokuClue(1, type, other = 2)
        MurdokuClueType.EXACT_ROW_OFFSET, MurdokuClueType.EXACT_COL_OFFSET -> MurdokuClue(1, type, other = 2, value = 1)
        MurdokuClueType.COUNT_IN_AREA -> MurdokuClue(1, type, other = 0, value = 1, value2 = 1)
        MurdokuClueType.COUNT_OBJECT_IN_AREA -> MurdokuClue(1, type, other = 0, value = 1, value2 = 1)
        MurdokuClueType.NEXT_TO_OBJECT_TYPE, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE,
        MurdokuClueType.SAME_LINE_AS_OBJECT -> MurdokuClue(1, type, other = 1, value = 1)
        MurdokuClueType.DIRECTION_FROM_OBJECT -> MurdokuClue(1, type, other = 1, value = 0, value2 = 0)
        MurdokuClueType.SAME_AREA_AS_OBJECT -> MurdokuClue(1, type, other = 1)
        MurdokuClueType.NOT_SAME_AREA_AS_OBJECT -> MurdokuClue(1, type, other = 1)
        MurdokuClueType.NOT_SAME_LINE_AS_OBJECT -> MurdokuClue(1, type, other = 1, value = 1)
        MurdokuClueType.NOT_DIRECTION_FROM_OBJECT -> MurdokuClue(1, type, other = 1, value = 0)
        MurdokuClueType.NE_OF -> MurdokuClue(1, type, other = 2)
        MurdokuClueType.SE_OF -> MurdokuClue(1, type, other = 2)
        MurdokuClueType.SW_OF -> MurdokuClue(1, type, other = 2)
        MurdokuClueType.NW_OF -> MurdokuClue(1, type, other = 2)
        MurdokuClueType.DIRECTION_FROM_ATTR -> MurdokuClue(1, type, other = 1, value = 1, value2 = 0)
        MurdokuClueType.ROOM_ATTRIBUTE -> MurdokuClue(1, type, other = 1, value = 1, value2 = 1, other2 = 1)
        MurdokuClueType.ROOM_COMPANION -> MurdokuClue(1, type, other = 1, value = 1, value2 = 1)
        MurdokuClueType.ALONE_WITH -> MurdokuClue(1, type, other = 2, other2 = 1, value = 1, value2 = 1)
        MurdokuClueType.ROOM_EXISTS -> MurdokuClue(1, type, other2 = 1, value = 1, value2 = 0, value3 = 1)
        MurdokuClueType.ANY_OF -> MurdokuClue(
            1, type,
            alternatives = listOf(MurdokuClue(1, MurdokuClueType.CORNER), MurdokuClue(1, MurdokuClueType.EDGE))
        )
        MurdokuClueType.NEXT_TO_OBJECT_AT -> MurdokuClue(1, type, other = 1)
        MurdokuClueType.PERSONS_ON_OBJECT -> MurdokuClue(0, type, other = 1, value = 1, value2 = 1)
        MurdokuClueType.EMPTY_AREAS -> MurdokuClue(0, type, value = 1, value2 = 1)
        MurdokuClueType.INSIDE, MurdokuClueType.OUTSIDE,
        MurdokuClueType.UNIQUE_INSIDE, MurdokuClueType.UNIQUE_OUTSIDE,
        MurdokuClueType.NEAR_WINDOW, MurdokuClueType.NEAR_DOOR,
        MurdokuClueType.UNIQUE_NEAR_WINDOW, MurdokuClueType.UNIQUE_NEAR_DOOR -> MurdokuClue(1, type)
        MurdokuClueType.INSIDE_XOR -> MurdokuClue(1, type, other = 2)
        MurdokuClueType.NOT_ALONE -> MurdokuClue(1, type)
        MurdokuClueType.EVERY_AREA_COUNT -> MurdokuClue(0, type, value = 1)
        MurdokuClueType.NOT_OF -> MurdokuClue(
            1, type,
            alternatives = listOf(MurdokuClue(1, MurdokuClueType.CORNER))
        )
        MurdokuClueType.AND_OF -> MurdokuClue(
            1, type,
            alternatives = listOf(MurdokuClue(1, MurdokuClueType.CORNER), MurdokuClue(1, MurdokuClueType.EDGE))
        )
    }

    private val textCtx = object : ClueTextContext {
        override val size = 7
        override val victimPerson = 7
        override val objects = List(49) { 0 }
        override fun objectNameOf(type: Int) = "Objekt$type"
        override fun areaNameOf(region: Int) = "Raum$region"
    }

    @Test
    fun `jeder Clue-Typ hat ein Prädikat mit Anzeige`() {
        for (type in MurdokuClueType.entries) {
            val clue = representative(type)
            val predicate = CluePredicates.of(type)
            val display = predicate.display(clue, textCtx)
            assertTrue(
                "Clue-Typ $type ohne Anzeige (templateRes/raw/alternatives leer)",
                display.templateRes != 0 || display.raw != null || display.alternatives.isNotEmpty()
            )
        }
    }

    @Test
    fun `candidateCells enthalten die Loesungszelle und sind konsistent mit violated`() {
        // Generiertes Level: jeder Clue ist in der Lösung wahr – seine Kandidatenmenge
        // muss die Lösungs-Zelle des Verdächtigen enthalten.
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = 21L, budgetMs = 15_000)
        val size = level.size
        val regions = level.regions.toIntArray()
        val objects = level.objects.toIntArray()
        val solution = level.solution.toIntArray()
        val victimCell = solution.indexOf(level.victimPerson)
        for (clue in level.clues) {
            // Brett-Clues (PERSONS_ON_OBJECT, EMPTY_AREAS) haben keinen Subjekt-
            // Kandidatensatz – die Invariante gilt nur fuer personenbezogene Clues.
            if (clue.suspect == 0) continue
            val candidates = MurdokuClueEval.candidateCells(
                clue, solution, size, regions, victimCell, objects,
                personCell = null, victimPerson = level.victimPerson
            )
            val solutionCell = solution.indexOf(clue.suspect)
            assertTrue("Clue ${clue.type}: Lösungs-Zelle fehlt in candidateCells", solutionCell in candidates)
            // Konsistenz: jede Kandidatenzelle darf den Clue nicht definitiv verletzen
            val personCell = IntArray(size + 1) { -1 }
            for (i in solution.indices) if (solution[i] != 0) personCell[solution[i]] = i
            for (cell in candidates) {
                val trial = solution.copyOf()
                val previous = trial[cell]
                trial[cell] = clue.suspect
                trial[solutionCell] = 0
                val pc = personCell.copyOf().also {
                    it[clue.suspect] = cell
                    if (previous != 0 && previous != clue.suspect) it[previous] = -1
                }
                assertTrue(
                    "Clue ${clue.type}: Kandidatenzelle $cell verletzt definitiv",
                    !MurdokuClueEval.violated(
                        clue, trial, size, regions, victimCell, objects, pc, level.victimPerson
                    )
                )
            }
        }
    }
}
