package de.example.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.logic.murdoku.MurdokuLevelCatalog

/** Geheim-Toggle (Referenz LevelSelect): TAP_COUNT Tips innerhalb TAP_WINDOW_MS schalten um. */
private const val TAP_COUNT = 5
private const val TAP_WINDOW_MS = 2000L

/** Startseite der App: Auswahl des Spiels (Sudoku, Killer-Sudoku oder Murdoku). */
@Composable
fun HomeScreen(
    onSudoku: () -> Unit,
    onKiller: () -> Unit,
    onMurdoku: () -> Unit
) {
    val colors = LocalSudokuColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.home_choose),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.title
        )
        HomeChoiceButton(
            title = stringResource(R.string.mode_normal),
            description = stringResource(R.string.home_sudoku_desc),
            onClick = onSudoku
        )
        HomeChoiceButton(
            title = stringResource(R.string.mode_killer),
            description = stringResource(R.string.home_killer_desc),
            onClick = onKiller
        )
        HomeChoiceButton(
            title = stringResource(R.string.mode_murdoku),
            description = stringResource(R.string.home_murdoku_desc),
            onClick = onMurdoku
        )
    }
}

@Composable
private fun HomeChoiceButton(title: String, description: String, onClick: () -> Unit) {
    val colors = LocalSudokuColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.padBorder),
        onClick = onClick
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.title)
            Text(description, fontSize = 13.sp, color = colors.info)
        }
    }
}

/**
 * Menü im Murdoku-Modus: eigene (generierte) Level vs. bereits vorhandene Level
 * (Assets) sind getrennte Seiten; dazu Debug-Ansichten.
 */
@Composable
fun MurdokuModeMenu(
    onLevels: () -> Unit,
    onDebugClick: () -> Unit,
    onObjectDebugClick: () -> Unit,
    onTutorial: () -> Unit = {},
    onEditor: () -> Unit = {}
) {
    val colors = LocalSudokuColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.murdoku_levels_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.title
        )
        // Tutorial (WP35): zweiphasige Einführung (Demo 4×4 + „Tutorial Wohnung“ 6×6)
        Button(onClick = onTutorial, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.murdoku_tutorial_start))
        }
        Button(onClick = onLevels, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.murdoku_levels_list_title))
        }
        // Level-Editor (WP36): eigene Fälle malen
        OutlinedButton(onClick = onEditor, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.murdoku_editor_menu))
        }
        OutlinedButton(onClick = onDebugClick, modifier = Modifier.fillMaxWidth()) {
            Text("Debug-Ansicht")
        }
        OutlinedButton(onClick = onObjectDebugClick, modifier = Modifier.fillMaxWidth()) {
            Text("Objekt-Debug")
        }
    }
}

/**
 * Einheitliche Level-Liste (Referenz: eine Liste aus gebündelten + eigenen Leveln,
 * sortiert Schwierigkeit → Fläche → Titel, Filter Schwierigkeit/Größe/Status,
 * Gelöst-Stempel + beste Tippzahl/Solo). Eigene Level mit Löschen/Export.
 */
@Composable
fun MurdokuLevelsPage(
    levels: List<BundledMurdokuLevel>,
    solved: Set<String>,
    bestHints: Map<String, Int>,
    onLevelClick: (BundledMurdokuLevel) -> Unit,
    onGenerateClick: () -> Unit,
    onDeleteLevel: (BundledMurdokuLevel) -> Unit,
    onExportLevel: (BundledMurdokuLevel) -> Unit = {},
    onEditLevel: ((BundledMurdokuLevel) -> Unit)? = null,
    onBack: () -> Unit,
    onFilterChange: (MurdokuLevelCatalog.Filter) -> Unit = {},
    initialFilter: MurdokuLevelCatalog.Filter = MurdokuLevelCatalog.Filter(),
    /** Geheim-Autor-Toggle (E4): Level des versteckten Autors sichtbar (persistiert). */
    showHiddenAuthor: Boolean = false,
    /** Fünf schnelle Tips auf den Titel schalten den Geheim-Autor um (Referenz onSecretTap). */
    onToggleShowHiddenAuthor: () -> Unit = {}
) {
    val colors = LocalSudokuColors.current
    var pendingDelete by remember { mutableStateOf<BundledMurdokuLevel?>(null) }
    var filter by remember { mutableStateOf(initialFilter) }
    // Synchronisiere Filter-Änderungen mit dem Eltern-Component
    LaunchedEffect(filter) {
        onFilterChange(filter)
    }
    // Universum abzüglich des Geheim-Autors, wenn der Toggle aus ist
    // (Referenz authorVisibleLevels) – Feed für Liste UND Filteroptionen.
    val authorVisible = remember(levels, showHiddenAuthor) {
        MurdokuLevelCatalog.authorVisibleLevels(levels, showHiddenAuthor)
    }
    val entries = remember(authorVisible, solved, bestHints) {
        MurdokuLevelCatalog.buildEntries(authorVisible, solved, bestHints)
    }
    val visible = remember(entries, filter) { MurdokuLevelCatalog.filterEntries(entries, filter) }
    val difficulties = remember(entries) { MurdokuLevelCatalog.availableDifficulties(entries) }
    val sizes = remember(entries) { MurdokuLevelCatalog.availableSizes(entries) }
    // Geheim-Toggle: eine Serie von TAP_COUNT Tips innerhalb TAP_WINDOW_MS schaltet um.
    val tapTimes = remember { mutableListOf<Long>() }
    var secretToast by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(secretToast) {
        if (secretToast != null) {
            kotlinx.coroutines.delay(1800)
            secretToast = null
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.murdoku_levels_list_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.title,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                val now = System.currentTimeMillis()
                tapTimes.removeAll { now - it > TAP_WINDOW_MS }
                tapTimes.add(now)
                if (tapTimes.size >= TAP_COUNT) {
                    tapTimes.clear()
                    secretToast =
                        if (showHiddenAuthor) R.string.murdoku_garand_off else R.string.murdoku_garand_on
                    onToggleShowHiddenAuthor()
                }
            }
        )
        secretToast?.let { res ->
            Text(stringResource(res), fontSize = 13.sp, color = colors.info)
        }
        // Filter: Schwierigkeit
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            DifficultyChip(label = stringResource(R.string.murdoku_diff_all), selected = filter.difficulty == null) {
                filter = filter.copy(difficulty = null)
            }
            difficulties.forEach { d ->
                DifficultyChip(
                    label = stringResource(difficultyLabelRes(d)),
                    selected = filter.difficulty == d
                ) { filter = filter.copy(difficulty = if (filter.difficulty == d) null else d) }
            }
        }
        // Filter: Größe
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            DifficultyChip(label = stringResource(R.string.murdoku_diff_all), selected = filter.size == null) {
                filter = filter.copy(size = null)
            }
            sizes.forEach { area ->
                val n = kotlin.math.sqrt(area.toDouble()).toInt()
                DifficultyChip(label = "${n}×${n}", selected = filter.size == area) {
                    filter = filter.copy(size = if (filter.size == area) null else area)
                }
            }
        }
        // Filter: Status (gelöst/ungelöst)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            val statuses = listOf(
                MurdokuLevelCatalog.Status.ALL to R.string.murdoku_status_all,
                MurdokuLevelCatalog.Status.SOLVED to R.string.murdoku_status_solved,
                MurdokuLevelCatalog.Status.UNSOLVED to R.string.murdoku_status_unsolved
            )
            statuses.forEach { (st, res) ->
                DifficultyChip(label = stringResource(res), selected = filter.status == st) {
                    filter = filter.copy(status = st)
                }
            }
        }
        if (visible.isEmpty()) {
            Text(stringResource(R.string.murdoku_no_own_levels), fontSize = 13.sp, color = colors.info)
        }
        visible.forEach { entry ->
            MurdokuLevelCard(
                level = entry.level,
                onClick = onLevelClick,
                solved = entry.solved,
                bestHints = entry.bestHints,
                isOwn = entry.level.generated,
                onDelete = if (entry.level.generated) ({ pendingDelete = entry.level }) else null,
                onExport = if (entry.level.generated) ({ onExportLevel(entry.level) }) else null,
                onEdit = if (onEditLevel != null && entry.level.customLevelId.startsWith("custom:")) ({ onEditLevel(entry.level) }) else null
            )
        }
        Button(onClick = onGenerateClick, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.murdoku_level_generate))
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.murdoku_back))
        }
    }
    pendingDelete?.let { level ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.murdoku_delete_level_title)) },
            text = { Text(stringResource(R.string.murdoku_delete_level_msg, localizedLevelTitle(level.title))) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDeleteLevel(level)
                }) { Text(stringResource(R.string.murdoku_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.dialog_cancel)) }
            }
        )
    }
}

@Composable
private fun MurdokuLevelCard(
    level: BundledMurdokuLevel,
    onClick: (BundledMurdokuLevel) -> Unit,
    solved: Boolean = false,
    bestHints: Int? = null,
    isOwn: Boolean = false,
    onDelete: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null
) {
    val colors = LocalSudokuColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.padBorder),
        onClick = { onClick(level) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // BoardPreview (WP34)
            BoardPreview(level, Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            
            Column(Modifier.weight(1f)) {
                Text(localizedLevelTitle(level.title), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.title)
                Text(
                    "${level.size}×${level.size} · ${stringResource(difficultyLabelRes(level.difficulty))}",
                    fontSize = 13.sp,
                    color = colors.info
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (solved) {
                        Text(
                            stringResource(R.string.murdoku_solved_stamp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF2E7D32)
                        )
                    }
                    if (bestHints != null) {
                        Text(
                            if (bestHints == 0) stringResource(R.string.murdoku_solo_medal)
                            else stringResource(R.string.murdoku_best_hints, bestHints),
                            fontSize = 12.sp,
                            color = colors.info
                        )
                    }
                    if (isOwn) {
                        Text(
                            stringResource(R.string.murdoku_own_badge),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.info
                        )
                    }
                }
            }
            if (onEdit != null) {
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.murdoku_editor_open_in_editor), fontSize = 11.sp, color = colors.info)
                }
            }
            if (onExport != null) {
                IconButton(onClick = onExport) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = stringResource(R.string.murdoku_export_level),
                        tint = colors.info
                    )
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.murdoku_delete_level_title),
                        tint = colors.info
                    )
                }
            }
        }
    }
}

/** Schwierigkeits-Label pro Asset-Unterordner. */
@androidx.annotation.StringRes
private fun difficultyLabelRes(difficulty: String): Int = when (difficulty) {
    "very-easy" -> R.string.murdoku_diff_very_easy
    "easy" -> R.string.diff_easy
    "medium" -> R.string.diff_medium
    "hard" -> R.string.diff_hard
    "expert" -> R.string.murdoku_diff_expert
    "tutorial" -> R.string.murdoku_diff_tutorial
    else -> R.string.murdoku_diff_uncategorized
}

@Composable
private fun DifficultyChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, fontSize = 13.sp) })
}

/**
 * Miniatur-Brettvorschau für Level-Karten (WP34: BoardPreview).
 * Zeigt die Regions (Gebiete) als farbige Zellen an.
 */
@Composable
private fun BoardPreview(level: BundledMurdokuLevel, modifier: Modifier = Modifier) {
    val boardSize = level.size
    if (boardSize <= 0) return
    
    // Generiere Farben für Regionen (max 20 verschiedene Farben)
    val regionColors = remember {
        listOf(
            Color(0xFFFFCDD2), Color(0xFFE1BEE7), Color(0xFFCE93D8), Color(0xFFBA68C8),
            Color(0xFF9575CD), Color(0xFF7E57C2), Color(0xFF673AB7), Color(0xFF5E35B1),
            Color(0xFF4527A0), Color(0xFF311B92), Color(0xFF7986CB), Color(0xFF5C6BC0),
            Color(0xFF3F51B5), Color(0xFF3949AB), Color(0xFF303F9F), Color(0xFF283593),
            Color(0xFF1A237E), Color(0xFF9FA8DA), Color(0xFF7986CB), Color(0xFF5C6BC0)
        )
    }
    
    // Skalierungsfaktor für die Miniatur
    val cellSize = 12.dp
    val previewSize = cellSize * boardSize
    
    Canvas(modifier = modifier
        .size(previewSize)
        .background(Color.LightGray)) {
        val cellPx = size.width / boardSize.toFloat()
        
        // Zeichne Regions
        for (row in 0 until boardSize) {
            for (col in 0 until boardSize) {
                val index = row * boardSize + col
                val region = level.regions.getOrElse(index) { 0 }
                val color = regionColors.getOrElse(region % regionColors.size) { Color.Gray }
                
                drawRect(
                    color = color,
                    topLeft = Offset(col * cellPx, row * cellPx),
                    size = Size(cellPx, cellPx)
                )
            }
        }
        
        // Zeichne Grid-Linien
        drawLine(
            color = Color.Black,
            start = Offset(0f, 0f),
            end = Offset(boardSize * cellPx, 0f),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color.Black,
            start = Offset(0f, 0f),
            end = Offset(0f, boardSize * cellPx),
            strokeWidth = 1.dp.toPx()
        )
    }
}
