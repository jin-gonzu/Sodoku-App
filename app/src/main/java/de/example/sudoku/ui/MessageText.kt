package de.example.sudoku.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.example.sudoku.R
import de.example.sudoku.logic.UnitType
import de.example.sudoku.model.GameMessage
import java.util.Locale

@Composable
fun GameMessage.asString(): String = when (this) {
    GameMessage.Select -> stringResource(R.string.msg_select)
    GameMessage.Generating -> stringResource(R.string.msg_generating)
    is GameMessage.NewGame -> stringResource(R.string.msg_new_game, stringResource(difficulty.labelRes))
    GameMessage.NewKiller -> stringResource(R.string.msg_new_killer)
    GameMessage.Resumed -> stringResource(R.string.msg_resumed)
    GameMessage.NoteAdded -> stringResource(R.string.msg_note_added)
    GameMessage.NoteRemoved -> stringResource(R.string.msg_note_removed)
    GameMessage.NotesCleared -> stringResource(R.string.msg_notes_cleared)
    GameMessage.AutoNotesFilled -> stringResource(R.string.msg_auto_notes_filled)
    GameMessage.UndoDone -> stringResource(R.string.msg_undo_done)
    GameMessage.NothingToUndo -> stringResource(R.string.msg_nothing_to_undo)
    GameMessage.Good -> stringResource(R.string.msg_good)
    GameMessage.Solved -> stringResource(R.string.msg_solved)
    GameMessage.AlreadySolved -> stringResource(R.string.msg_already_solved)
    GameMessage.NoEmptyCell -> stringResource(R.string.msg_no_empty)
    GameMessage.Conflict -> stringResource(R.string.msg_conflict)
    GameMessage.WrongNumber -> stringResource(R.string.msg_wrong)

    is GameMessage.HintMistakeStage1 -> stringResource(R.string.msg_hint_mistake_s1, row, col)
    is GameMessage.HintMistakeStage2 -> stringResource(R.string.msg_hint_mistake_s2, row, col, wrongValue, correctValue)

    is GameMessage.HintNakedSingleStage1 -> stringResource(R.string.msg_hint_naked_s1, row, col)
    is GameMessage.HintNakedSingleStage2 -> stringResource(R.string.msg_hint_naked_s2, row, col, number)

    is GameMessage.HintHiddenSingleStage1 -> stringResource(R.string.msg_hint_hidden_s1, unitType.asString(unitIndex), unitIndex)
    is GameMessage.HintHiddenSingleStage2 -> stringResource(R.string.msg_hint_hidden_s2, unitType.asString(unitIndex), unitIndex, row, col, number)

    is GameMessage.HintNakedPairStage1 -> stringResource(R.string.msg_hint_naked_pair_s1, unitType.asString(unitIndex), unitIndex)
    is GameMessage.HintNakedPairStage2 -> stringResource(R.string.msg_hint_naked_pair_s2, unitType.asString(unitIndex), unitIndex, numbers)

    is GameMessage.HintPointingPairStage1 -> stringResource(R.string.msg_hint_pointing_pair_s1, boxIndex, lineType.asString(lineIndex))
    is GameMessage.HintPointingPairStage2 -> stringResource(R.string.msg_hint_pointing_pair_s2, number, boxIndex, lineType.asString(lineIndex), lineIndex)

    is GameMessage.HintHiddenPairStage1 -> stringResource(R.string.msg_hint_hidden_pair_s1, unitType.asString(unitIndex), unitIndex)
    is GameMessage.HintHiddenPairStage2 -> stringResource(R.string.msg_hint_hidden_pair_s2, unitType.asString(unitIndex), unitIndex, numbers)

    is GameMessage.HintNakedTripleStage1 -> stringResource(R.string.msg_hint_naked_triple_s1, unitType.asString(unitIndex), unitIndex)
    is GameMessage.HintNakedTripleStage2 -> stringResource(R.string.msg_hint_naked_triple_s2, unitType.asString(unitIndex), unitIndex, numbers)

    is GameMessage.HintXWingStage1 -> stringResource(R.string.msg_hint_x_wing_s1, number)
    is GameMessage.HintXWingStage2 -> stringResource(R.string.msg_hint_x_wing_s2, number, lineType.asString(line1), line1, line2)

    is GameMessage.HintRevealStage1 -> stringResource(R.string.msg_hint_reveal_s1, row, col)
    is GameMessage.HintRevealStage2 -> stringResource(R.string.msg_hint_reveal_s2, row, col, number)

    is GameMessage.HintExecuted -> stringResource(R.string.msg_hint_executed, number, row, col)
    GameMessage.HintNotesCleaned -> stringResource(R.string.msg_hint_notes_cleaned)

    is GameMessage.HintNotesIncomplete -> stringResource(R.string.msg_hint_notes_incomplete, cellCount)
    GameMessage.HintNotesSynced -> stringResource(R.string.msg_hint_notes_synced)
}

@Composable
fun UnitType.asString(unitIndex: Int): String = when (this) {
    UnitType.ROW -> stringResource(R.string.unit_row)
    UnitType.COLUMN -> stringResource(R.string.unit_column)
    UnitType.BOX -> stringResource(R.string.unit_box)
    UnitType.CAGE -> stringResource(R.string.unit_cage, unitIndex)
    UnitType.CELL -> ""
}

internal fun formatTime(seconds: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
