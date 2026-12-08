package de.example.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.BundledMurdokuLevel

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
    onOwnLevels: () -> Unit,
    onBundledLevels: () -> Unit,
    onDebugClick: () -> Unit,
    onObjectDebugClick: () -> Unit
) {
    val colors = LocalSudokuColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.murdoku_levels_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.title
        )
        Button(onClick = onOwnLevels, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.murdoku_own_levels_title))
        }
        Button(onClick = onBundledLevels, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.murdoku_bundled_levels_title))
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
 * Seite „Eigene Level“: selbst generierte Level (als JSON persistiert, löschbar)
 * plus Button zum Generieren eines neuen Levels.
 */
@Composable
fun MurdokuOwnLevelsPage(
    levels: List<BundledMurdokuLevel>,
    onLevelClick: (BundledMurdokuLevel) -> Unit,
    onGenerateClick: () -> Unit,
    onDeleteLevel: (BundledMurdokuLevel) -> Unit,
    onExportLevel: (BundledMurdokuLevel) -> Unit = {},
    onBack: () -> Unit
) {
    val colors = LocalSudokuColors.current
    var pendingDelete by remember { mutableStateOf<BundledMurdokuLevel?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.murdoku_own_levels_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.title
        )
        if (levels.isEmpty()) {
            Text(
                stringResource(R.string.murdoku_no_own_levels),
                fontSize = 13.sp,
                color = colors.info
            )
        }
        levels.forEach { level ->
            MurdokuLevelCard(
                level = level,
                onClick = onLevelClick,
                onDelete = { pendingDelete = level },
                onExport = { onExportLevel(level) }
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
            text = { Text(stringResource(R.string.murdoku_delete_level_msg, level.title)) },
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

/**
 * Seite „Bereits vorhandene Level“: feste Level aus den Assets (per JSON-Import),
 * mit Schwierigkeits-Filter.
 */
@Composable
fun MurdokuBundledLevelsPage(
    levels: List<BundledMurdokuLevel>,
    onLevelClick: (BundledMurdokuLevel) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalSudokuColors.current
    // Schwierigkeits-Filter: null = alle Level. Vorhandene Stufen in fester Reihenfolge.
    var selectedDifficulty by remember { mutableStateOf<String?>(null) }
    val difficulties = remember(levels) {
        BundledMurdokuLevel.DIFFICULTY_ORDER.filter { d -> levels.any { it.difficulty == d } }
    }
    val visibleLevels = remember(levels, selectedDifficulty) {
        levels.filter { selectedDifficulty == null || it.difficulty == selectedDifficulty }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.murdoku_bundled_levels_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.title
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            DifficultyChip(label = stringResource(R.string.murdoku_diff_all), selected = selectedDifficulty == null) {
                selectedDifficulty = null
            }
            difficulties.forEach { d ->
                DifficultyChip(
                    label = stringResource(difficultyLabelRes(d)),
                    selected = selectedDifficulty == d
                ) { selectedDifficulty = if (selectedDifficulty == d) null else d }
            }
        }
        visibleLevels.forEach { level -> MurdokuLevelCard(level, onLevelClick) }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.murdoku_back))
        }
    }
}

@Composable
private fun MurdokuLevelCard(
    level: BundledMurdokuLevel,
    onClick: (BundledMurdokuLevel) -> Unit,
    onDelete: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null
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
            Column(Modifier.weight(1f)) {
                Text(level.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.title)
                Text(
                    "${level.size}×${level.size} · ${stringResource(difficultyLabelRes(level.difficulty))}",
                    fontSize = 13.sp,
                    color = colors.info
                )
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
    else -> R.string.murdoku_diff_uncategorized
}

@Composable
private fun DifficultyChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, fontSize = 13.sp) })
}
