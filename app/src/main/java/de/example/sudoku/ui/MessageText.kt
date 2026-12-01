package de.example.sudoku.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.example.sudoku.R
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

    // Hinweisstufen: Der vollständige Text (inkl. Beweisführung) wird vom
    // Presenter in der Logik-Schicht erzeugt und hier nur noch angezeigt.
    is GameMessage.HintLevel -> text

    GameMessage.HintNoStepFound -> stringResource(R.string.msg_hint_no_step)
    GameMessage.HintNoNotes -> stringResource(R.string.msg_hint_no_notes)
    GameMessage.HintContradictory -> stringResource(R.string.msg_hint_contradictory)

    is GameMessage.HintExecuted -> stringResource(R.string.msg_hint_executed, number, row, col)
    GameMessage.HintNotesCleaned -> stringResource(R.string.msg_hint_notes_cleaned)
}

internal fun formatTime(seconds: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
