package de.example.sudoku.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.example.sudoku.R
import de.example.sudoku.model.MurdokuMessage
import de.example.sudoku.model.personLabel

@Composable
fun MurdokuMessage.asString(victimPerson: Int): String = when (this) {
    MurdokuMessage.Select -> stringResource(R.string.msg_select)
    MurdokuMessage.Generating -> stringResource(R.string.msg_generating)
    is MurdokuMessage.NewGame -> stringResource(R.string.murdoku_msg_new, stringResource(difficulty.labelRes))
    MurdokuMessage.Resumed -> stringResource(R.string.msg_resumed)
    is MurdokuMessage.Placed -> stringResource(R.string.murdoku_msg_placed, personLabel(person, victimPerson))
    MurdokuMessage.Removed -> stringResource(R.string.murdoku_msg_removed)
    MurdokuMessage.UndoDone -> stringResource(R.string.msg_undo_done)
    MurdokuMessage.NothingToUndo -> stringResource(R.string.msg_nothing_to_undo)
    MurdokuMessage.Solved -> stringResource(R.string.murdoku_msg_solved)
    MurdokuMessage.Conflict -> stringResource(R.string.msg_conflict)
    MurdokuMessage.WrongPerson -> stringResource(R.string.msg_wrong)
}
