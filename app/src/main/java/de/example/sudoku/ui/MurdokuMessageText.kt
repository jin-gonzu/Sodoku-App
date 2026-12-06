package de.example.sudoku.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.example.sudoku.R
import de.example.sudoku.model.MurdokuMessage
import de.example.sudoku.model.personLabel

@Composable
fun MurdokuMessage.asString(
    victimPerson: Int,
    personName: (Int) -> String = { personLabel(it, victimPerson) }
): String = when (this) {
    MurdokuMessage.Select -> stringResource(R.string.msg_select)
    MurdokuMessage.Generating -> stringResource(R.string.msg_generating)
    is MurdokuMessage.NewGame -> stringResource(R.string.murdoku_msg_new, stringResource(difficulty.labelRes))
    is MurdokuMessage.LevelLoaded -> stringResource(R.string.murdoku_msg_level_loaded, title)
    is MurdokuMessage.VictimSet -> stringResource(R.string.murdoku_msg_victim_set, personName(person))
    MurdokuMessage.Resumed -> stringResource(R.string.msg_resumed)
    is MurdokuMessage.Placed -> stringResource(R.string.murdoku_msg_placed, personName(person))
    is MurdokuMessage.Moved -> stringResource(R.string.murdoku_msg_moved, personName(person))
    MurdokuMessage.Removed -> stringResource(R.string.murdoku_msg_removed)
    is MurdokuMessage.Marked -> stringResource(R.string.murdoku_msg_marked, personName(person))
    is MurdokuMessage.Unmarked -> stringResource(R.string.murdoku_msg_unmarked, personName(person))
    is MurdokuMessage.NoteSet -> stringResource(R.string.murdoku_msg_note_set, personName(person))
    is MurdokuMessage.NoteRemoved -> stringResource(R.string.murdoku_msg_note_removed, personName(person))
    MurdokuMessage.CheckOk -> stringResource(R.string.murdoku_msg_check_ok)
    MurdokuMessage.CheckConflict -> stringResource(R.string.murdoku_msg_check_conflict)
    is MurdokuMessage.CheckClue -> stringResource(R.string.murdoku_msg_check_clue, personName(person))
    is MurdokuMessage.CheckViolations -> {
        val lines = ArrayList<String>(persons.size)
        for (person in persons) lines.add(stringResource(R.string.murdoku_msg_check_clue, personName(person)))
        lines.joinToString("\n")
    }
    MurdokuMessage.ResetDone -> stringResource(R.string.murdoku_msg_reset)
    MurdokuMessage.UndoDone -> stringResource(R.string.msg_undo_done)
    MurdokuMessage.NothingToUndo -> stringResource(R.string.msg_nothing_to_undo)
    MurdokuMessage.Solved -> stringResource(R.string.murdoku_msg_solved)
    MurdokuMessage.Conflict -> stringResource(R.string.msg_conflict)
    MurdokuMessage.WrongPerson -> stringResource(R.string.msg_wrong)
}
