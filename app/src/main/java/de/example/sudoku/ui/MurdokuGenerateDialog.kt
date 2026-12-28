package de.example.sudoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.generator.MurdokuColorSchemes
import de.example.sudoku.logic.murdoku.generator.MurdokuThemes
import de.example.sudoku.model.Difficulty

/**
 * Dialog zum Generieren eines eigenen Murdoku-Levels: Schwierigkeit, Brettgröße,
 * Setting (Theme) und Farbkonzept (aus den Asset-Levels extrahiert, siehe
 * [MurdokuColorSchemes]). Modus ist immer Murdoku.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MurdokuGenerateDialog(
    initialDifficulty: Difficulty,
    initialSchemeIndex: Int,
    initialSize: Int = MurdokuGenerateDefaults.SIZE,
    initialThemeId: String? = null,
    onConfirm: (Difficulty, Int, Int, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var difficulty by rememberSaveable { mutableStateOf(initialDifficulty) }
    var schemeIndex by rememberSaveable { mutableStateOf(initialSchemeIndex.coerceIn(MurdokuColorSchemes.ALL.indices)) }
    var size by rememberSaveable { mutableStateOf(initialSize.coerceIn(MurdokuGenerateDefaults.SIZE_RANGE)) }
    var themeId by rememberSaveable { mutableStateOf(initialThemeId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.murdoku_generate_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(stringResource(R.string.dialog_difficulty))
                Difficulty.entries.forEach { d ->
                    RadioRow(selected = difficulty == d, label = stringResource(d.labelRes)) { difficulty = d }
                }

                Text(stringResource(R.string.murdoku_generate_size), modifier = Modifier.padding(top = 8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MurdokuGenerateDefaults.SIZE_RANGE.forEach { s ->
                        SizeChip(selected = size == s, label = "${s}×${s}") { size = s }
                    }
                }

                Text(stringResource(R.string.murdoku_generate_theme), modifier = Modifier.padding(top = 8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SizeChip(
                        selected = themeId == null,
                        label = stringResource(R.string.murdoku_generate_theme_random)
                    ) { themeId = null }
                    MurdokuThemes.ALL.forEach { theme ->
                        SizeChip(
                            selected = themeId == theme.id,
                            label = themeTitle(theme.id, theme.displayName)
                        ) { themeId = theme.id }
                    }
                }

                Text(stringResource(R.string.murdoku_generate_scheme), modifier = Modifier.padding(top = 8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MurdokuColorSchemes.ALL.forEachIndexed { index, scheme ->
                        val selected = index == schemeIndex
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .selectable(selected = selected, onClick = { schemeIndex = index }, role = Role.RadioButton)
                                .padding(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                scheme.fillColors.take(4).forEach { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(c))
                                    )
                                }
                            }
                            Text(scheme.name, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(difficulty, schemeIndex, size, themeId) }) {
                Text(stringResource(R.string.dialog_start))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}

/** Konstanten für den Generate-Dialog ( Größenbereich ). */
object MurdokuGenerateDefaults {
    val SIZE_RANGE: IntRange = 4..16
    const val SIZE = 7
}

/** Kleiner selectable Chip für Size- und Theme-Picker. */
@Composable
private fun SizeChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    Text(
        text = label,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(8.dp)
            )
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
