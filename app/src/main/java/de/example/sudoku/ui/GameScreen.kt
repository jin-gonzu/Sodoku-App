package de.example.sudoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.example.sudoku.R
import de.example.sudoku.SudokuViewModel
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun GameContent(
    vm: SudokuViewModel,
    s: GameState,
    showErrors: Boolean,
    autoCandidates: Boolean,
    noteMode: Boolean,
    onNoteModeChange: (Boolean) -> Unit,
    onAutoCandidatesChange: (Boolean) -> Unit,
    onNewGameClick: () -> Unit
) {
    val colors = LocalSudokuColors.current

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            if (s.mode == GameMode.KILLER) stringResource(R.string.label_mode_killer)
            else stringResource(R.string.label_difficulty, stringResource(s.difficulty.labelRes)),
            fontSize = 14.sp,
            color = colors.info
        )
        FilterChip(
            selected = noteMode,
            onClick = { onNoteModeChange(!noteMode) },
            label = { Text(stringResource(if (noteMode) R.string.btn_notes_on else R.string.btn_notes)) }
        )
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TimerStat(vm.elapsed)
        SmallStat(stringResource(R.string.stat_mistakes), s.mistakes.toString())
        SmallStat(stringResource(R.string.stat_hints), s.hints.toString())
    }
    Spacer(Modifier.height(10.dp))

    val loadingDescription = stringResource(R.string.msg_generating)
    Box {
        SudokuBoard(state = s, showErrors = showErrors, showAutoNotes = autoCandidates, onSelect = vm::selectCell)
        if (s.isLoading) {
            Box(
                Modifier.matchParentSize().background(colors.boardBackground.copy(alpha = 0.7f))
                    .semantics { contentDescription = loadingDescription },
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    NumberPad(
        digitCounts = s.digitCounts,
        noteMode = noteMode,
        enabled = !s.isLoading && !s.finished,
        onNumber = { n -> if (noteMode) vm.toggleNote(n) else vm.enterNumber(n) },
        onErase = { if (noteMode) vm.clearNotes() else vm.clearCell() }
    )
    Spacer(Modifier.height(10.dp))

    val hintBtnText = when (val ah = s.activeHint) {
        null -> stringResource(R.string.btn_hint)
        else -> when (ah.level) {
            1 -> stringResource(R.string.btn_hint_more, ah.level + 1)
            2 -> stringResource(R.string.btn_hint_next, ah.level + 1)
            3 -> stringResource(R.string.btn_hint_solution, ah.level + 1)
            else -> stringResource(R.string.btn_hint_apply)
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
            onClick = vm::undo,
            enabled = s.undoDepth > 0 && !s.isLoading && !s.finished,
            modifier = Modifier.weight(1f)
        ) { Text(stringResource(R.string.btn_undo)) }
        OutlinedButton(
            onClick = vm::hint,
            enabled = !s.isLoading,
            modifier = Modifier.weight(1.1f)
        ) { Text(hintBtnText) }
        Button(onClick = onNewGameClick, modifier = Modifier.weight(1.2f)) {
            Text(stringResource(R.string.btn_new_game))
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        s.message.asString(),
        color = if (s.message.isError) colors.error else colors.info,
        fontSize = 13.sp,
        // Spielmeldungen sollen Screenreader höflich (ohne aktuelle Ansage zu
        // unterbrechen) vorlesen – TalkBack kündigt Änderungen dann an.
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
    Spacer(Modifier.height(10.dp))

    // Auto-Candidate-Modus: Checkbox bewusst unten platziert (siehe Issue #1)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = !s.isLoading && !s.finished) { onAutoCandidatesChange(!autoCandidates) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = autoCandidates,
            onCheckedChange = { onAutoCandidatesChange(it) },
            enabled = !s.isLoading && !s.finished
        )
        Text(stringResource(R.string.btn_auto_candidates), fontSize = 13.sp, color = colors.info)
    }
}

/** Eigene Composable, die den Flow selbst sammelt – nur dieses Textfeld wird jede Sekunde neu gezeichnet. */
@Composable
internal fun TimerStat(elapsed: StateFlow<Int>) {
    val seconds by elapsed.collectAsStateWithLifecycle()
    SmallStat(stringResource(R.string.stat_time), formatTime(seconds))
}

@Composable
internal fun SmallStat(label: String, value: String) {
    val colors = LocalSudokuColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.sp, color = colors.statLabel, fontWeight = FontWeight.SemiBold)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.statValue)
    }
}
