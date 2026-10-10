package de.example.sudoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.model.AppTheme
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import de.example.sudoku.model.StatEntry
import de.example.sudoku.model.Stats
import de.example.sudoku.model.statKey

@Composable
fun StatsScreen(
    state: GameState,
    stats: Stats,
    showErrors: Boolean,
    currentTheme: AppTheme,
    onShowErrorsChange: (Boolean) -> Unit,
    onThemeChange: (AppTheme) -> Unit
) {
    val colors = LocalSudokuColors.current
    val normalLabel = stringResource(R.string.mode_normal)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.stats_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.title)

        Difficulty.entries.forEach { d ->
            CategoryCard("$normalLabel · ${stringResource(d.labelRes)}", stats[statKey(GameMode.NORMAL, d)])
        }
        CategoryCard(stringResource(R.string.mode_killer), stats[statKey(GameMode.KILLER, Difficulty.EASY)])

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.stats_current), fontWeight = FontWeight.SemiBold, color = colors.title)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStat(stringResource(R.string.stat_mistakes), state.mistakes.toString())
                    MiniStat(stringResource(R.string.stat_hints), state.hints.toString())
                }
            }
        }

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_theme), fontWeight = FontWeight.SemiBold, color = colors.title)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AppTheme.entries.forEach { theme ->
                        ThemeOptionRow(
                            theme = theme,
                            isSelected = currentTheme == theme,
                            onSelect = { onThemeChange(theme) }
                        )
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_show_errors), fontWeight = FontWeight.SemiBold, color = colors.title)
                    Text(stringResource(R.string.settings_show_errors_desc), fontSize = 12.sp, color = colors.subtitle)
                }
                Switch(checked = showErrors, onCheckedChange = onShowErrorsChange)
            }
        }

        Text(stringResource(R.string.stats_local), color = colors.subtitle, fontSize = 13.sp)
    }
}

@Composable
private fun ThemeOptionRow(
    theme: AppTheme,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    val themeColors = getSudokuColors(theme)
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            RadioButton(selected = isSelected, onClick = null)
            Text(
                stringResource(theme.labelRes),
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }

        Row(
            modifier = Modifier
                .background(themeColors.boardBackground, shape = RoundedCornerShape(12.dp))
                .border(1.dp, themeColors.gridThin, shape = RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ColorDot(themeColors.boardBackground)
            ColorDot(themeColors.given)
            ColorDot(themeColors.entered)
        }
    }
}

@Composable
private fun ColorDot(color: Color) {
    Box(
        Modifier
            .size(12.dp)
            .background(color, CircleShape)
            .border(0.5.dp, Color.Gray.copy(alpha = 0.5f), CircleShape)
    )
}

@Composable
private fun CategoryCard(title: String, entry: StatEntry) {
    val colors = LocalSudokuColors.current
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = colors.title)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat(stringResource(R.string.stats_played), entry.played.toString())
                MiniStat(stringResource(R.string.stats_solved), entry.solved.toString())
                MiniStat(stringResource(R.string.stats_best), if (entry.bestSeconds == 0) "–" else formatTime(entry.bestSeconds))
                MiniStat(stringResource(R.string.stats_streak), "${entry.streak}/${entry.bestStreak}")
            }
        }
    }
}

@Composable
private fun RowScope.MiniStat(label: String, value: String) {
    val colors = LocalSudokuColors.current
    Column(Modifier.weight(1f)) {
        Text(label, fontSize = 11.sp, color = colors.statLabel)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.entered)
    }
}
