package de.example.sudoku.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.editor.EditorMode
import de.example.sudoku.logic.murdoku.editor.emptyEditorState
import de.example.sudoku.model.GameState
import de.example.sudoku.model.MurdokuMessage
import de.example.sudoku.model.personLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AccessibilityUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun string(@StringRes res: Int, vararg args: Any): String =
        context.getString(res, *args)

    @Test
    fun murdokuStatusMessage_isDisplayedAndAnnouncedPolitely() {
        val expected = string(R.string.murdoku_msg_generation_failed)
        composeRule.setContent {
            SudokuTheme {
                MurdokuStatusMessage(
                    message = MurdokuMessage.GenerationFailed,
                    victimPerson = 4,
                    personName = { personLabel(it, 4) }
                )
            }
        }

        val node = composeRule.onNodeWithText(expected)
        node.assertIsDisplayed()
        assertEquals(
            LiveRegionMode.Polite,
            node.fetchSemanticsNode().config[SemanticsProperties.LiveRegion]
        )
    }

    @Test
    fun murdokuCell_exposesPlacementActions() {
        var placedCell = -1
        composeRule.setContent {
            SudokuTheme {
                MurdokuCell(
                    index = 0,
                    size = 4,
                    person = 0,
                    isGiven = false,
                    isVictim = false,
                    victimPerson = 4,
                    objectType = 0,
                    isWrong = false,
                    selectedPerson = 1,
                    markedForSelected = false,
                    hasAnyMark = false,
                    noteMask = 0,
                    suppressObjectSprite = false,
                    objectBmp = null,
                    onSelect = {},
                    onLongSelect = { placedCell = it },
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        val node = composeRule.onNodeWithContentDescription(
            string(R.string.murdoku_cd_cell_empty, 1, 1)
        )
        node.performSemanticsAction(SemanticsActions.OnLongClick)
        assertEquals(0, placedCell)

        placedCell = -1
        node.performCustomAccessibilityActionWithLabel(string(R.string.murdoku_action_place_person))
        assertEquals(0, placedCell)
    }

    @Test
    fun resetButton_accessibilityClickRequiresConfirmation() {
        var resetCount = 0
        val resetLabel = string(R.string.btn_reset)
        composeRule.setContent {
            SudokuTheme {
                HoldToResetButton(
                    enabled = true,
                    onReset = { resetCount++ },
                    contentDescription = resetLabel
                )
            }
        }

        composeRule.onNodeWithContentDescription(resetLabel)
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText(string(R.string.murdoku_reset_confirm_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(resetLabel).performClick()

        assertEquals(1, resetCount)
    }

    @Test
    fun resetButton_disabledStateIsExposed() {
        val resetLabel = string(R.string.btn_reset)
        composeRule.setContent {
            SudokuTheme {
                HoldToResetButton(
                    enabled = false,
                    onReset = {},
                    contentDescription = resetLabel
                )
            }
        }

        val node = composeRule.onNodeWithContentDescription(resetLabel).fetchSemanticsNode()
        assertTrue(node.config.contains(SemanticsProperties.Disabled))
    }

    @Test
    fun numberPad_digitHasSingleAccessibleDescription() {
        var enteredNumber = -1
        composeRule.setContent {
            SudokuTheme {
                NumberPad(
                    digitCounts = IntArray(10),
                    noteMode = false,
                    enabled = true,
                    onNumber = { enteredNumber = it },
                    onErase = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription(string(R.string.cd_number_pad_digit, 1, 9))
            .performClick()

        assertEquals(1, enteredNumber)
    }

    @Test
    fun sudokuBoard_descriptionsIncludeNotesGivenAndWrongState() {
        val values = MutableList(81) { 0 }
        val puzzle = MutableList(81) { 0 }
        val solution = MutableList(81) { 0 }
        val notes = MutableList<Set<Int>>(81) { emptySet() }
        notes[0] = setOf(5, 2)
        values[1] = 3
        puzzle[1] = 3
        solution[1] = 3
        values[2] = 4
        solution[2] = 5
        val state = GameState(
            puzzle = puzzle,
            solution = solution,
            values = values,
            notes = notes,
            isLoading = false
        )
        composeRule.setContent {
            SudokuTheme {
                SudokuBoard(
                    state = state,
                    showErrors = true,
                    showAutoNotes = false,
                    onSelect = {}
                )
            }
        }

        val notesDescription = "${string(R.string.cd_cell_empty, 1, 1)}, " +
            string(R.string.cd_cell_notes, "2, 5")
        val givenDescription = "${string(R.string.cd_cell_value, 1, 2, 3)}, " +
            string(R.string.cd_cell_given)
        val wrongDescription = "${string(R.string.cd_cell_value, 1, 3, 4)}, " +
            string(R.string.cd_cell_wrong)
        composeRule.onNodeWithContentDescription(notesDescription).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(givenDescription).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(wrongDescription).assertIsDisplayed()
    }

    @Test
    fun editorBoard_cellClickPaintsWithoutPointerInput() {
        var paintedCell = -1
        val state = emptyEditorState(4, List(15) { "Testraum" })
        composeRule.setContent {
            SudokuTheme {
                EditorBoard(
                    state = state,
                    mode = EditorMode.ROOMS,
                    onPaintCell = { paintedCell = it },
                    onToggleEdge = { _, _, _ -> },
                    modifier = Modifier.size(200.dp)
                )
            }
        }

        composeRule.onNodeWithContentDescription(string(R.string.editor_cd_cell, 1, 1, "Testraum"))
            .performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(0, paintedCell)
    }

    @Test
    fun editorBoard_edgeActionsUseUnambiguousCoordinates() {
        var edgeCell = -1
        var edgeX = -1f
        var edgeY = -1f
        val state = emptyEditorState(4, List(15) { "Testraum" })
        composeRule.setContent {
            SudokuTheme {
                EditorBoard(
                    state = state,
                    mode = EditorMode.WINDOW,
                    onPaintCell = {},
                    onToggleEdge = { cell, fx, fy ->
                        edgeCell = cell
                        edgeX = fx
                        edgeY = fy
                    },
                    modifier = Modifier.size(200.dp)
                )
            }
        }

        val node = composeRule.onNodeWithContentDescription(
            string(R.string.editor_cd_cell, 1, 1, "Testraum")
        )
        node.performCustomAccessibilityActionWithLabel(string(R.string.editor_action_edge_n))

        assertEquals(0, edgeCell)
        assertEquals(0.5f, edgeX, 0f)
        assertEquals(0f, edgeY, 0f)
        val actions = node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(4, actions.size)
    }
}
