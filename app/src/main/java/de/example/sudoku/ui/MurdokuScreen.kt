package de.example.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.example.sudoku.MurdokuViewModel
import de.example.sudoku.R
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.personLabel

@Composable
fun MurdokuContent(
    vm: MurdokuViewModel,
    showErrors: Boolean,
    onNewGameClick: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val colors = LocalSudokuColors.current

    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.label_mode_murdoku_diff, stringResource(s.difficulty.labelRes), s.size),
                fontSize = 14.sp,
                color = colors.info
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TimerStat(vm.elapsed)
            SmallStat(stringResource(R.string.stat_mistakes), s.mistakes.toString())
        }
        Spacer(Modifier.height(10.dp))

        Box {
            MurdokuBoard(state = s, showErrors = showErrors, onSelect = vm::onCellTap)
            if (s.isLoading) {
                Box(
                    Modifier.matchParentSize().background(colors.boardBackground.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        MurdokuPad(
            state = s,
            enabled = !s.isLoading && !s.finished,
            onPerson = vm::selectPerson,
            onErase = vm::clearSelectedCell
        )
        Spacer(Modifier.height(10.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = vm::undo,
                enabled = s.undoDepth > 0 && !s.isLoading && !s.finished,
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.btn_undo)) }
            Button(onClick = onNewGameClick, modifier = Modifier.weight(1.2f)) {
                Text(stringResource(R.string.btn_new_game))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            s.message.asString(s.victimPerson),
            color = if (s.message.isError) colors.error else colors.info,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(12.dp))

        if (s.size > 0) {
            Text(
                stringResource(R.string.murdoku_clues_title),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.title
            )
            Text(
                stringResource(R.string.murdoku_victim_label, personLabel(s.victimPerson, s.victimPerson)),
                fontSize = 13.sp,
                color = colors.info
            )
            Spacer(Modifier.height(4.dp))
            s.clues.forEach { clue ->
                ClueCard(clue, s.victimPerson, s.objects)
            }
        }
    }
}

@Composable
private fun ClueCard(clue: MurdokuClue, victimPerson: Int, objects: List<Int>) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Text(
            clue.asText(victimPerson, objects),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            fontSize = 13.sp,
            color = LocalSudokuColors.current.info
        )
    }
}

/** Löst einen Clue in seinen Anzeigetext auf (Buchstaben statt Personen-IDs). */
@Composable
private fun MurdokuClue.asText(victimPerson: Int, objects: List<Int>): String {
    val s = personLabel(suspect, victimPerson)
    return when (type) {
        MurdokuClueType.IN_ROW -> stringResource(R.string.murdoku_clue_in_row, s, value + 1)
        MurdokuClueType.IN_COL -> stringResource(R.string.murdoku_clue_in_col, s, value + 1)
        MurdokuClueType.SAME_AREA_AS -> stringResource(R.string.murdoku_clue_same_area, s, personLabel(other, victimPerson))
        MurdokuClueType.DIFF_AREA_FROM -> stringResource(R.string.murdoku_clue_diff_area, s, personLabel(other, victimPerson))
        MurdokuClueType.NOT_AREA_OF_VICTIM -> stringResource(R.string.murdoku_clue_not_area_victim, s)
        MurdokuClueType.NEXT_TO_VICTIM -> stringResource(R.string.murdoku_clue_next_to_victim, s)
        MurdokuClueType.NOT_NEXT_TO_VICTIM -> stringResource(R.string.murdoku_clue_not_next_to_victim, s)
        MurdokuClueType.NEXT_TO -> stringResource(R.string.murdoku_clue_next_to, s, personLabel(other, victimPerson))
        MurdokuClueType.NEXT_TO_OBJECT -> {
            val objType = objects.getOrElse(other) { 0 }
            val objName = if (objType in 1..MurdokuObject.entries.size) {
                stringResource(MurdokuObject.entries[objType - 1].labelRes)
            } else "?"
            stringResource(R.string.murdoku_clue_next_to_object, s, objName)
        }
        MurdokuClueType.NOT_IN_ROW_OF_VICTIM -> stringResource(R.string.murdoku_clue_not_in_row_victim, s)
        MurdokuClueType.NOT_IN_COL_OF_VICTIM -> stringResource(R.string.murdoku_clue_not_in_col_victim, s)
        MurdokuClueType.CORNER -> stringResource(R.string.murdoku_clue_corner, s)
        MurdokuClueType.EDGE -> stringResource(R.string.murdoku_clue_edge, s)
    }
}

/** Personen-Pad: ein Button pro Verdächtigem (Buchstabe), dazu Löschen. */
@Composable
private fun MurdokuPad(
    state: MurdokuState,
    enabled: Boolean,
    onPerson: (Int) -> Unit,
    onErase: () -> Unit
) {
    val colors = LocalSudokuColors.current
    val border = BorderStroke(1.dp, colors.padBorder)
    val shape = RoundedCornerShape(10.dp)
    val eraseDescription = stringResource(R.string.cd_erase)

    val placed = state.values.filter { it != 0 }.toSet()
    val rows = state.suspects.chunked(8)
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        rows.forEachIndexed { rowIdx, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (p in row) {
                    val isPlaced = p in placed
                    val isSelected = p == state.selectedPerson
                    val buttonModifier = Modifier.weight(1f).height(54.dp)
                    if (isSelected) {
                        Button(
                            onClick = { onPerson(p) },
                            enabled = enabled,
                            modifier = buttonModifier,
                            contentPadding = PaddingValues(0.dp),
                            shape = shape
                        ) { Text(personLabel(p, state.victimPerson), fontSize = 20.sp, fontWeight = FontWeight.SemiBold) }
                    } else {
                        OutlinedButton(
                            onClick = { onPerson(p) },
                            enabled = enabled && !isPlaced,
                            modifier = buttonModifier,
                            contentPadding = PaddingValues(0.dp),
                            shape = shape,
                            border = border
                        ) { Text(personLabel(p, state.victimPerson), fontSize = 20.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                // Lösch-Button in der letzten Reihe auffüllen
                if (rowIdx == rows.lastIndex) {
                    OutlinedButton(
                        onClick = onErase,
                        enabled = enabled,
                        modifier = Modifier.weight(1f).height(54.dp)
                            .semantics { contentDescription = eraseDescription },
                        contentPadding = PaddingValues(0.dp),
                        shape = shape,
                        border = border
                    ) { Text("⌫", fontSize = 20.sp) }
                }
            }
        }
    }
}
