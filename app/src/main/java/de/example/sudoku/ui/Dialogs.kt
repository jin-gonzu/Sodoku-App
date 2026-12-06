package de.example.sudoku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.example.sudoku.R
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode

@Composable
fun NewGameDialog(
    initialMode: GameMode,
    initialDifficulty: Difficulty,
    onConfirm: (GameMode, Difficulty) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var difficulty by rememberSaveable { mutableStateOf(initialDifficulty) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_new_game_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.dialog_mode))
                GameMode.entries.forEach { m ->
                    RadioRow(selected = mode == m, label = stringResource(m.labelRes)) { mode = m }
                }
                if (mode != GameMode.KILLER) {
                    // Killer-Sudoku hat keine Schwierigkeitsstufen; Murdoku schon (wählt die Rastergröße).
                    Text(stringResource(R.string.dialog_difficulty), modifier = Modifier.padding(top = 8.dp))
                    Difficulty.entries.forEach { d ->
                        RadioRow(selected = difficulty == d, label = stringResource(d.labelRes)) { difficulty = d }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(mode, difficulty) }) { Text(stringResource(R.string.dialog_start)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}

@Composable
internal fun RadioRow(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
fun WinDialog(
    elapsedSeconds: Int,
    mistakes: Int,
    hints: Int,
    onNewGame: () -> Unit,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.win_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.win_text))
                Text(stringResource(R.string.win_time, formatTime(elapsedSeconds)))
                Text(stringResource(R.string.win_mistakes, mistakes))
                Text(stringResource(R.string.win_hints, hints))
            }
        },
        confirmButton = { TextButton(onClick = onNewGame) { Text(stringResource(R.string.win_new)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.win_close)) } }
    )
}

/** Murdoku-Siegdialog: enthüllt den Täter (die einzige Person im Gebiet des Opfers). */
@Composable
fun MurdokuWinDialog(
    elapsedSeconds: Int,
    mistakes: Int,
    hints: Int,
    culpritLabel: String,
    culpritName: String,
    culpritArea: String,
    onNewGame: () -> Unit,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.murdoku_win_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.murdoku_win_text))
                Text(
                    stringResource(R.string.murdoku_win_culprit, culpritLabel, culpritName, culpritArea),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(stringResource(R.string.win_time, formatTime(elapsedSeconds)))
                Text(stringResource(R.string.win_mistakes, mistakes))
                Text(stringResource(R.string.win_hints, hints))
            }
        },
        confirmButton = { TextButton(onClick = onNewGame) { Text(stringResource(R.string.win_new)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.win_close)) } }
    )
}
