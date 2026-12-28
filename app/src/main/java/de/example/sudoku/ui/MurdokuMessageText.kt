package de.example.sudoku.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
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
    MurdokuMessage.GenerationFailed -> stringResource(R.string.murdoku_msg_generation_failed)
    is MurdokuMessage.LevelLoaded -> stringResource(R.string.murdoku_msg_level_loaded, title)
    is MurdokuMessage.VictimSet -> stringResource(R.string.murdoku_msg_victim_set, personName(person))
    MurdokuMessage.Resumed -> stringResource(R.string.msg_resumed)
    is MurdokuMessage.Placed -> stringResource(R.string.murdoku_msg_placed, personName(person))
    is MurdokuMessage.Moved -> stringResource(R.string.murdoku_msg_moved, personName(person))
    MurdokuMessage.Removed -> stringResource(R.string.murdoku_msg_removed)
    is MurdokuMessage.Marked -> stringResource(R.string.murdoku_msg_marked, personName(person))
    is MurdokuMessage.Unmarked -> stringResource(R.string.murdoku_msg_unmarked, personName(person))
    MurdokuMessage.Crossed -> stringResource(R.string.murdoku_msg_crossed)
    MurdokuMessage.Uncrossed -> stringResource(R.string.murdoku_msg_uncrossed)
    is MurdokuMessage.NoteSet -> stringResource(R.string.murdoku_msg_note_set, personName(person))
    is MurdokuMessage.NoteRemoved -> stringResource(R.string.murdoku_msg_note_removed, personName(person))
    MurdokuMessage.CheckOk -> stringResource(R.string.murdoku_msg_check_ok)
    MurdokuMessage.CheckConflict -> stringResource(R.string.murdoku_msg_check_conflict)
    is MurdokuMessage.CheckClue -> stringResource(R.string.murdoku_msg_check_violations, personName(person))
    is MurdokuMessage.CheckViolations -> {
        // Ein Satz mit allen betroffenen Personen: „Aylin“, „Aylin und Ben“, „Aylin, Ben und Clara“
        val names = persons.map { personName(it) }
        val list = when (names.size) {
            1 -> names[0]
            2 -> names.joinToString(" und ")
            else -> names.dropLast(1).joinToString(", ") + " und " + names.last()
        }
        stringResource(R.string.murdoku_msg_check_violations, list)
    }
    MurdokuMessage.ResetDone -> stringResource(R.string.murdoku_msg_reset)
    MurdokuMessage.UndoDone -> stringResource(R.string.msg_undo_done)
    MurdokuMessage.NothingToUndo -> stringResource(R.string.msg_nothing_to_undo)
    MurdokuMessage.Solved -> stringResource(R.string.murdoku_msg_solved)
    MurdokuMessage.NoHint -> stringResource(R.string.murdoku_msg_no_hint)
    MurdokuMessage.Conflict -> stringResource(R.string.msg_conflict)
    MurdokuMessage.WrongPerson -> stringResource(R.string.msg_wrong)
}

@Composable
internal fun MurdokuStatusMessage(
    message: MurdokuMessage,
    victimPerson: Int,
    personName: (Int) -> String,
    modifier: Modifier = Modifier
) {
    Text(
        text = message.asString(victimPerson, personName),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (message.isError) Color(0xFFB3261E) else Color(0xFF444442),
        fontSize = 13.sp,
        lineHeight = 17.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}
