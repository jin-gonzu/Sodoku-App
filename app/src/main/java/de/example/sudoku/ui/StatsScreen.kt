package de.example.sudoku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import de.example.sudoku.model.StatEntry
import de.example.sudoku.model.Stats
import de.example.sudoku.model.statKey

@Composable
fun StatsScreen(
    state: GameState,
    stats: Stats
) {
    val colors = LocalSudokuColors.current
    val normalLabel = stringResource(R.string.mode_normal)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.stats_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.title)

        Difficulty.entries.forEach { d ->
            CategoryCard("$normalLabel · ${stringResource(d.labelRes)}", stats[statKey(GameMode.NORMAL, d)])
        }
        CategoryCard(stringResource(R.string.mode_killer), stats[statKey(GameMode.KILLER, Difficulty.EASY)])
        val murdokuLabel = stringResource(R.string.mode_murdoku)
        Difficulty.entries.forEach { d ->
            CategoryCard("$murdokuLabel · ${stringResource(d.labelRes)}", stats[statKey(GameMode.MURDOKU, d)])
        }

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.stats_current), fontWeight = FontWeight.SemiBold, color = colors.title)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStat(stringResource(R.string.stat_mistakes), state.mistakes.toString())
                    MiniStat(stringResource(R.string.stat_hints), state.hints.toString())
                }
            }
        }

        Text(stringResource(R.string.stats_local), color = colors.subtitle, fontSize = 13.sp)
    }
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
