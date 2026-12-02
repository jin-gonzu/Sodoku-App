package de.example.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription

@Composable
fun MurdokuContent(
    vm: MurdokuViewModel,
    showErrors: Boolean,
    markMode: Boolean,
    onMarkModeChange: (Boolean) -> Unit,
    onNewGameClick: () -> Unit,
    onBack: () -> Unit = {}
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val activeHint = s.activeHint
    val context = LocalContext.current
    val personNames = stringArrayResource(R.array.murdoku_names)
    val areaNames = stringArrayResource(R.array.murdoku_area_names)
    val regionLabels = remember(s.regionNames, s.roomNames, areaNames) {
        val maxRegion = s.regions.maxOrNull()?.plus(1) ?: 0
        when {
            // JSON-Level bringen eigene Raum-Namen mit (Index = Raum-ID)
            s.roomNames.isNotEmpty() -> List(maxRegion) { s.roomNames.getOrElse(it) { "" } }
            s.regionNames.isEmpty() -> emptyList()
            else -> List(maxRegion) { idx ->
                areaNames.getOrElse(s.regionNames.getOrElse(idx) { -1 }) { "?" }
            }
        }
    }

    fun nameOf(person: Int): String {
        // JSON-Level bringen eigene Personen-Namen mit (Index person-1)
        s.personNames.getOrNull(person - 1)?.takeIf { it.isNotBlank() }?.let { return it }
        val idx = s.names.getOrElse(person - 1) { -1 }
        return if (idx >= 0) personNames.getOrElse(idx) { personLabel(person, s.victimPerson) }
        else personLabel(person, s.victimPerson)
    }

    // Bei festen Levels (z. B. 1:1 von murdoku.com) die Original-Notiz anzeigen, sonst die strukturierten Clues.
    @Composable
    fun clueTextsOf(person: Int): List<String> {
        val custom = s.customClueTexts.getOrElse(person - 1) { "" }
        return if (custom.isNotBlank()) listOf(custom)
        else s.clues.filter { it.suspect == person }.map { it.asText(s.victimPerson, s.objects, regionLabels) }
    }

    var showSolutionHints by rememberSaveable { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        // Top-Bar im Original-Stil (murdoku.com): Zurück-Pfeil, Falltitel fett, Timer, Hilfe
        // Farben bewusst fest (nicht aus dem App-Theme), damit der Farbmodus nichts ändert.
        val inkTopBar = Color(0xFF1F1F1F)
        val backDesc = stringResource(R.string.murdoku_cd_back)
        val helpDesc = stringResource(R.string.murdoku_cd_help)
        // Kompakte Top-Bar wie das Original: schmale Zeile (~1/4 Grid-Höhe),
        // kleine Touch-Flächen statt großer 48dp-IconButtons.
        Row(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(Color(0xFFECECE6))
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable { onBack() }
                    .clearAndSetSemantics { contentDescription = backDesc },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = null,
                    tint = inkTopBar,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                if (s.levelTitle.isNotEmpty()) s.levelTitle
                else stringResource(R.string.label_mode_murdoku_diff, stringResource(s.difficulty.labelRes), s.size),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = inkTopBar
            )
            // Timer direkt hinter dem Titel wie im Original (kein rechter Rand)
            Spacer(Modifier.width(2.dp))
            val elapsedSeconds by vm.elapsed.collectAsStateWithLifecycle()
            Text(
                formatTime(elapsedSeconds),
                fontSize = 11.sp,
                color = inkTopBar
            )
            // Nur das "?" liegt ganz rechts
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable { showHelp = true }
                    .clearAndSetSemantics { contentDescription = helpDesc },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "?",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = inkTopBar
                )
            }
        }
        // Wie das Original: kein Trennstrich – der hellgraue Balken grenzt
        // die Top-Bar vom weißen Grid-Bereich ab.
        Spacer(Modifier.height(6.dp))

        if (showHelp) {
            AlertDialog(
                onDismissRequest = { showHelp = false },
                title = { Text(stringResource(R.string.murdoku_help_title)) },
                text = { Text(stringResource(R.string.murdoku_help_text)) },
                confirmButton = {
                    Button(onClick = { showHelp = false }) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            )
        }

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
                        Modifier.matchParentSize().background(Color.White.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Scrollbarer Mittelteil im Original-Stil: Top-Bar, Grid und Aktionsleiste
            // bleiben fixiert, Meldung + Verdächtigen-Liste scrollen dazwischen.
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
            // Meldung bzw. erklärender Hinweis
            if (activeHint != null) {
                MurdokuHintText(hint = activeHint, state = s, regionLabels = regionLabels)
            } else {
                Text(
                    s.message.asString(s.victimPerson),
                    color = if (s.message.isError) Color(0xFFB5473C) else Color(0xFF444442),
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(12.dp))

            // Originale Lösungsschritte (z. B. player hints von murdoku.com), aufklappbar
            if (s.solutionHints.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showSolutionHints = !showSolutionHints },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        stringResource(if (showSolutionHints) R.string.murdoku_solution_hints_hide else R.string.murdoku_solution_hints_show),
                        fontSize = 13.sp
                    )
                }
                if (showSolutionHints) {
                    Spacer(Modifier.height(6.dp))
                    Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0xFFDDDDD8))) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                stringResource(R.string.murdoku_solution_hints_title),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1F1F1F)
                            )
                            s.solutionHints.forEachIndexed { idx, hint ->
                                Text("${idx + 1}. $hint", fontSize = 12.5.sp, color = Color(0xFF444442))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

        // Opfer-Karte
        if (s.size > 0) {
            Text(
                stringResource(R.string.murdoku_suspects_title),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F1F1F)
            )
            Spacer(Modifier.height(4.dp))
            SuspectCard(
                label = personLabel(s.victimPerson, s.victimPerson),
                name = nameOf(s.victimPerson),
                isVictim = true,
                isSelected = false,
                isPlaced = true,
                clueTexts = clueTextsOf(s.victimPerson).ifEmpty {
                    listOf(stringResource(R.string.murdoku_victim_card, personLabel(s.victimPerson, s.victimPerson), nameOf(s.victimPerson)))
                },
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
                    clueTexts = clueTextsOf(person),
                    onClick = { vm.selectPerson(person) }
                )
                Spacer(Modifier.height(6.dp))
            }
        }
            } // Ende scrollbarer Mittelteil

            // Aktionsleiste im Original-Stil (murdoku.com): ganz unten fixiert.
            // ✕ gelb (Markiermodus), Stift blau (Löschen), ↺ grau (Undo),
            // ? grau (Hinweis), PRÜFEN; seltene Aktionen im ⋮-Menü.
            val actionEnabled = !s.isLoading && !s.finished
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MurdokuActionButton(
                    container = if (markMode) Color(0xFFFFC107) else Color(0xFFFFE082),
                    contentColor = Color(0xFF1F1F1F),
                    enabled = actionEnabled,
                    contentDescription = stringResource(if (markMode) R.string.btn_marks_on else R.string.btn_marks),
                    onClick = { onMarkModeChange(!markMode) }
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color(0xFF1F1F1F))
                }
                MurdokuActionButton(
                    container = Color(0xFF2196F3),
                    contentColor = Color.White,
                    enabled = actionEnabled,
                    contentDescription = stringResource(R.string.btn_erase),
                    onClick = vm::clearSelectedCell
                ) {
                    Icon(Icons.Default.Create, contentDescription = null, tint = Color.White)
                }
                MurdokuActionButton(
                    container = Color(0xFFBDBDBD),
                    contentColor = Color(0xFF1F1F1F),
                    enabled = s.undoDepth > 0 && actionEnabled,
                    contentDescription = stringResource(R.string.btn_undo),
                    onClick = vm::undo
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFF1F1F1F))
                }
                MurdokuActionButton(
                    container = Color(0xFFBDBDBD),
                    contentColor = Color(0xFF1F1F1F),
                    enabled = actionEnabled,
                    contentDescription = stringResource(R.string.btn_hint),
                    onClick = vm::hint
                ) {
                    Text("?", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1F1F1F))
                }
                if (activeHint != null && activeHint.kind != MurdokuHint.Kind.CONTRADICTION && actionEnabled) {
                    OutlinedButton(
                        onClick = vm::applyHint,
                        border = BorderStroke(1.dp, Color(0xFF1F1F1F)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFF1F1F1F)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(stringResource(R.string.btn_hint_apply), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = vm::check,
                    enabled = actionEnabled,
                    border = BorderStroke(1.dp, Color(0xFF1F1F1F)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFF1F1F1F)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(stringResource(R.string.btn_check), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Box {
                    IconButton(
                        onClick = { showOverflow = !showOverflow },
                        enabled = actionEnabled || s.finished
                    ) {
                        Text("⋮", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1F1F1F))
                    }
                    DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.btn_reset)) },
                            onClick = { showOverflow = false; vm.reset() },
                            enabled = actionEnabled
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.btn_new_game)) },
                            onClick = { showOverflow = false; onNewGameClick() }
                        )
                    }
                }
            }
    }
}

/** Erklärender Hinweis-Text mit Bezug zur zugrunde liegenden Regel. */
@Composable
private fun MurdokuHintText(hint: MurdokuHint?, state: MurdokuState, regionLabels: List<String>) {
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
    Text(text, color = Color(0xFF444442), fontSize = 13.sp)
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
    // Original-Stil (murdoku.com): runder Buchstaben-Avatar links,
    // daneben Name und Clue in einer hellen Sprechblasen-Karte.
    // Farben bewusst fest (nicht aus dem App-Theme) – Farbmodus ändert nichts.
    val ink = Color(0xFF1F1F1F)
    val avatarColors = listOf(
        Color(0xFF4C7FB0), // Blau
        Color(0xFF5E9C76), // Grün
        Color(0xFFC05A5A), // Ziegelrot
        Color(0xFF8A6FB0), // Lila
        Color(0xFFB08D57), // Ocker
        Color(0xFF5A9BA8)  // Petrol
    )
    val avatarColor = if (isVictim) Color(0xFF8A2E24)
    else avatarColors[((label.firstOrNull()?.code ?: 0) - 'A'.code).coerceIn(0, avatarColors.size - 1)]

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFFE9F1FA) else Color(0xFFF7F7F5)
        ),
        border = if (isSelected) BorderStroke(2.dp, ink) else BorderStroke(1.dp, Color(0xFFDDDDD8)),
        onClick = onClick
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(avatarColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink
                    )
                    if (isPlaced && !isVictim) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            stringResource(R.string.murdoku_status_placed),
                            fontSize = 11.sp,
                            color = Color(0xFF777770)
                        )
                    }
                }
                clueTexts.forEach { text ->
                    Text(text, fontSize = 13.sp, color = Color(0xFF444442))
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
        MurdokuClueType.NEXT_TO_OBJECT_TYPE -> if (value != 0) {
            stringResource(R.string.murdoku_clue_next_to_object_type, s, objName(other), objName(value))
        } else {
            stringResource(R.string.murdoku_clue_next_to_object_type_one, s, objName(other))
        }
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

/**
 * Runder Aktions-Button im murdoku.com-Original-Stil.
 * Farben sind bewusst fest kodiert (nicht aus dem App-Theme),
 * damit der Farbmodus die Murdoku-Ansicht nicht verändert.
 */
@Composable
private fun MurdokuActionButton(
    container: Color,
    contentColor: Color,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (enabled) container else Color(0xFFE0E0E0))
            .clickable(enabled) { onClick() }
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
