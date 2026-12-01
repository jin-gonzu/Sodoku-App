package de.example.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.example.sudoku.MurdokuViewModel
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuHint
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.personLabel

@Composable
fun MurdokuContent(
    vm: MurdokuViewModel,
    showErrors: Boolean,
    markMode: Boolean,
    onMarkModeChange: (Boolean) -> Unit,
    onNewGameClick: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val colors = LocalSudokuColors.current
    val activeHint = s.activeHint
    val context = LocalContext.current
    val personNames = stringArrayResource(R.array.murdoku_names)
    val areaNames = stringArrayResource(R.array.murdoku_area_names)
    val regionLabels = remember(s.regionNames, areaNames) {
        if (s.regionNames.isEmpty()) emptyList()
        else List(s.regions.maxOrNull()?.plus(1) ?: 0) { idx ->
            areaNames.getOrElse(s.regionNames.getOrElse(idx) { -1 }) { "?" }
        }
    }

    fun nameOf(person: Int): String {
        val idx = s.names.getOrElse(person - 1) { -1 }
        return if (idx >= 0) personNames.getOrElse(idx) { personLabel(person, s.victimPerson) }
        else personLabel(person, s.victimPerson)
    }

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
                SmallStat(stringResource(R.string.stat_hints), s.hints.toString())
            }
            Spacer(Modifier.height(10.dp))

            Box {
                MurdokuBoard(
                    state = s,
                    showErrors = showErrors,
                    onSelect = { if (markMode) vm.onCellTapMark(it) else vm.onCellTap(it) },
                    activeHint = activeHint,
                    regionLabels = regionLabels
                )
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

            // Bedienzeile 1: Undo, Hinweis, Anwenden, Prüfen
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = vm::undo,
                    enabled = s.undoDepth > 0 && !s.isLoading && !s.finished,
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.btn_undo), fontSize = 13.sp) }
                OutlinedButton(
                    onClick = vm::hint,
                    enabled = !s.isLoading && !s.finished,
                    modifier = Modifier.weight(1.15f)
                ) { Text(stringResource(R.string.btn_hint), fontSize = 13.sp) }
                OutlinedButton(
                    onClick = vm::applyHint,
                    enabled = activeHint != null && activeHint.kind != MurdokuHint.Kind.CONTRADICTION && !s.isLoading && !s.finished,
                    modifier = Modifier.weight(1.15f)
                ) { Text(stringResource(R.string.btn_hint_apply), fontSize = 13.sp) }
                OutlinedButton(
                    onClick = vm::check,
                    enabled = !s.isLoading && !s.finished,
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.btn_check), fontSize = 13.sp) }
            }
            Spacer(Modifier.height(6.dp))
            // Bedienzeile 2: Markiermodus, Löschen, Zurücksetzen, Neues Spiel
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = markMode,
                    onClick = { onMarkModeChange(!markMode) },
                    enabled = !s.isLoading && !s.finished,
                    label = { Text(stringResource(if (markMode) R.string.btn_marks_on else R.string.btn_marks), fontSize = 13.sp) }
                )
                OutlinedButton(
                    onClick = vm::clearSelectedCell,
                    enabled = !s.isLoading && !s.finished,
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.btn_erase), fontSize = 13.sp) }
                OutlinedButton(
                    onClick = vm::reset,
                    enabled = !s.isLoading && !s.finished,
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.btn_reset), fontSize = 13.sp) }
                Button(onClick = onNewGameClick, modifier = Modifier.weight(1.15f)) {
                    Text(stringResource(R.string.btn_new_game), fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(8.dp))

            // Meldung bzw. erklärender Hinweis
            if (activeHint != null) {
                MurdokuHintText(hint = activeHint, state = s, regionLabels = regionLabels)
            } else {
                Text(
                    s.message.asString(s.victimPerson),
                    color = if (s.message.isError) colors.error else colors.info,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(12.dp))

        // Opfer-Karte
        if (s.size > 0) {
            Text(
                stringResource(R.string.murdoku_suspects_title),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.title
            )
            Spacer(Modifier.height(4.dp))
            SuspectCard(
                label = personLabel(s.victimPerson, s.victimPerson),
                name = nameOf(s.victimPerson),
                isVictim = true,
                isSelected = false,
                isPlaced = true,
                clueTexts = listOf(stringResource(R.string.murdoku_victim_card, personLabel(s.victimPerson, s.victimPerson), nameOf(s.victimPerson))),
                onClick = {}
            )
            Spacer(Modifier.height(8.dp))
            // Verdächtigen-Karten: Name, Buchstabe, Hinweise, Status; Klick wählt die Person aus
            s.suspects.forEach { person ->
                val placed = s.values.contains(person)
                SuspectCard(
                    label = personLabel(person, s.victimPerson),
                    name = nameOf(person),
                    isVictim = false,
                    isSelected = person == s.selectedPerson,
                    isPlaced = placed,
                    clueTexts = s.clues.filter { it.suspect == person }.map {
                        it.asText(s.victimPerson, s.objects, regionLabels)
                    },
                    onClick = { vm.selectPerson(person) }
                )
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

/** Erklärender Hinweis-Text mit Bezug zur zugrunde liegenden Regel. */
@Composable
private fun MurdokuHintText(hint: MurdokuHint?, state: MurdokuState, regionLabels: List<String>) {
    val colors = LocalSudokuColors.current
    if (hint == null) return
    val label = personLabel(hint.person, state.victimPerson)
    val text = when (hint.kind) {
        MurdokuHint.Kind.PLACE -> stringResource(
            R.string.murdoku_hint_place, label, hint.cell / state.size + 1, hint.cell % state.size + 1
        )
        MurdokuHint.Kind.ELIMINATE -> stringResource(
            R.string.murdoku_hint_eliminate,
            label,
            hint.cell / state.size + 1,
            hint.cell % state.size + 1,
            hint.clue?.asText(state.victimPerson, state.objects, regionLabels) ?: ""
        )
        MurdokuHint.Kind.CONTRADICTION -> stringResource(R.string.murdoku_hint_contradiction, label)
    }
    Text(text, color = colors.info, fontSize = 13.sp)
}

/** Charakterkarte: Buchstabe, Name, Hinweise, Auswahl- und Platziert-Status. */
@Composable
private fun SuspectCard(
    label: String,
    name: String,
    isVictim: Boolean,
    isSelected: Boolean,
    isPlaced: Boolean,
    clueTexts: List<String>,
    onClick: () -> Unit
) {
    val colors = LocalSudokuColors.current
    val border = if (isSelected) {
        BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, colors.padBorder)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) colors.cellSameNumber else MaterialTheme.colorScheme.surface
        ),
        border = border,
        onClick = onClick
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                label,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = if (isVictim) colors.victimText else colors.entered,
                modifier = Modifier.size(34.dp)
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.title
                    )
                    if (isPlaced && !isVictim) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            stringResource(R.string.murdoku_status_placed),
                            fontSize = 11.sp,
                            color = colors.note
                        )
                    }
                }
                clueTexts.forEach { text ->
                    Text(text, fontSize = 12.5.sp, color = colors.info)
                }
            }
        }
    }
}

/** Löst einen Clue in seinen Anzeigetext auf (Buchstaben statt Personen-IDs). */
@Composable
private fun objName(type: Int): String =
    if (type in 1..MurdokuObject.entries.size) stringResource(MurdokuObject.entries[type - 1].labelRes) else "?"

@Composable
private fun MurdokuClue.asText(victimPerson: Int, objects: List<Int>, regionLabels: List<String>): String {
    val s = personLabel(suspect, victimPerson)
    fun areaName(region: Int): String = regionLabels.getOrElse(region) { "?" }
    return when (type) {
        MurdokuClueType.IN_ROW -> stringResource(R.string.murdoku_clue_in_row, s, value + 1)
        MurdokuClueType.IN_COL -> stringResource(R.string.murdoku_clue_in_col, s, value + 1)
        MurdokuClueType.TOP_ROW -> stringResource(R.string.murdoku_clue_top_row, s)
        MurdokuClueType.BOTTOM_ROW -> stringResource(R.string.murdoku_clue_bottom_row, s)
        MurdokuClueType.FIRST_COL -> stringResource(R.string.murdoku_clue_first_col, s)
        MurdokuClueType.LAST_COL -> stringResource(R.string.murdoku_clue_last_col, s)
        MurdokuClueType.IN_AREA -> stringResource(R.string.murdoku_clue_in_area, s, areaName(other))
        MurdokuClueType.NOT_IN_AREA -> stringResource(R.string.murdoku_clue_not_in_area, s, areaName(other))
        MurdokuClueType.SAME_AREA_AS -> stringResource(R.string.murdoku_clue_same_area, s, personLabel(other, victimPerson))
        MurdokuClueType.DIFF_AREA_FROM -> stringResource(R.string.murdoku_clue_diff_area, s, personLabel(other, victimPerson))
        MurdokuClueType.NOT_AREA_OF_VICTIM -> stringResource(R.string.murdoku_clue_not_area_victim, s)
        MurdokuClueType.ALONE_IN_AREA -> stringResource(R.string.murdoku_clue_alone_in_area, s)
        MurdokuClueType.ALONE_IN_AREA_WITH -> stringResource(
            R.string.murdoku_clue_alone_in_area_with, s, personLabel(other, victimPerson)
        )
        MurdokuClueType.NEXT_TO_VICTIM -> stringResource(R.string.murdoku_clue_next_to_victim, s)
        MurdokuClueType.NOT_NEXT_TO_VICTIM -> stringResource(R.string.murdoku_clue_not_next_to_victim, s)
        MurdokuClueType.NEXT_TO -> stringResource(R.string.murdoku_clue_next_to, s, personLabel(other, victimPerson))
        MurdokuClueType.NEXT_TO_OBJECT -> stringResource(R.string.murdoku_clue_next_to_object, s, objName(objects.getOrElse(other) { 0 }))
        MurdokuClueType.ON_OBJECT -> stringResource(R.string.murdoku_clue_on_object, s, objName(other))
        MurdokuClueType.NORTH_OF -> stringResource(R.string.murdoku_clue_north_of, s, personLabel(other, victimPerson))
        MurdokuClueType.SOUTH_OF -> stringResource(R.string.murdoku_clue_south_of, s, personLabel(other, victimPerson))
        MurdokuClueType.EAST_OF -> stringResource(R.string.murdoku_clue_east_of, s, personLabel(other, victimPerson))
        MurdokuClueType.WEST_OF -> stringResource(R.string.murdoku_clue_west_of, s, personLabel(other, victimPerson))
        MurdokuClueType.EXACT_ROW_OFFSET -> if (value >= 0) {
            stringResource(R.string.murdoku_clue_exact_rows_south, s, value, personLabel(other, victimPerson))
        } else {
            stringResource(R.string.murdoku_clue_exact_rows_north, s, -value, personLabel(other, victimPerson))
        }
        MurdokuClueType.EXACT_COL_OFFSET -> if (value >= 0) {
            stringResource(R.string.murdoku_clue_exact_cols_east, s, value, personLabel(other, victimPerson))
        } else {
            stringResource(R.string.murdoku_clue_exact_cols_west, s, -value, personLabel(other, victimPerson))
        }
        MurdokuClueType.SAME_DIAGONAL -> stringResource(R.string.murdoku_clue_same_diagonal, s, personLabel(other, victimPerson))
        MurdokuClueType.COUNT_IN_AREA -> if (value2 >= 0 && value2 == value) {
            stringResource(R.string.murdoku_clue_count_in_area_exact, s, areaName(other), value)
        } else {
            stringResource(R.string.murdoku_clue_count_in_area_at_least, s, areaName(other), value)
        }
        MurdokuClueType.COUNT_OBJECT_IN_AREA -> stringResource(R.string.murdoku_clue_count_object_in_area, s, areaName(other), objName(value))
        MurdokuClueType.NOT_IN_ROW_OF_VICTIM -> stringResource(R.string.murdoku_clue_not_in_row_victim, s)
        MurdokuClueType.NOT_IN_COL_OF_VICTIM -> stringResource(R.string.murdoku_clue_not_in_col_victim, s)
        MurdokuClueType.CORNER -> stringResource(R.string.murdoku_clue_corner, s)
        MurdokuClueType.EDGE -> stringResource(R.string.murdoku_clue_edge, s)
    }
}
