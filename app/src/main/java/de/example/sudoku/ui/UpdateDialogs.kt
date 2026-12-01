package de.example.sudoku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.update.ReleaseInfo
import de.example.sudoku.update.UpdateManager
import java.io.File

/** Dialog-Kette für den Self-Update-Flow, abhängig vom [UpdateManager.UiState]. */
@Composable
fun UpdateDialogs(
    state: UpdateManager.UiState,
    onDownload: (ReleaseInfo) -> Unit,
    onInstall: (File) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    when (val s = state) {
        is UpdateManager.UiState.Available -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.update_available_title)) },
            text = {
                Text(stringResource(R.string.update_available_text, s.info.versionName, s.info.versionCode))
            },
            confirmButton = {
                TextButton(onClick = { onDownload(s.info) }) {
                    Text(stringResource(R.string.update_download))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) }
            }
        )

        is UpdateManager.UiState.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.update_downloading_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.update_downloading_text, s.info.versionName))
                    LinearProgressIndicator(
                        progress = { s.progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("${s.progress} %", fontSize = 12.sp)
                }
            },
            confirmButton = {}
        )

        is UpdateManager.UiState.ReadyToInstall -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.update_ready_title)) },
            text = {
                Text(stringResource(R.string.update_ready_text, s.info.versionName))
            },
            confirmButton = {
                TextButton(onClick = { onInstall(s.file) }) {
                    Text(stringResource(R.string.update_install))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) }
            }
        )

        is UpdateManager.UiState.Error -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.update_error_title)) },
            text = { Text(s.message) },
            confirmButton = {
                TextButton(onClick = onRetry) { Text(stringResource(R.string.update_retry)) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_close)) }
            }
        )

        is UpdateManager.UiState.Idle,
        is UpdateManager.UiState.Checking -> {}
    }
}

/** Statustext für die Update-Card im Settings-Screen. */
@Composable
fun updateStatusText(state: UpdateManager.UiState): String = when (state) {
    is UpdateManager.UiState.Idle -> stringResource(R.string.update_status_idle)
    is UpdateManager.UiState.Checking -> stringResource(R.string.update_status_checking)
    is UpdateManager.UiState.Available ->
        stringResource(R.string.update_status_available, state.info.versionName)
    is UpdateManager.UiState.Downloading ->
        stringResource(R.string.update_status_downloading, state.progress)
    is UpdateManager.UiState.ReadyToInstall -> stringResource(R.string.update_status_ready)
    is UpdateManager.UiState.Error -> stringResource(R.string.update_status_error, state.message)
}
