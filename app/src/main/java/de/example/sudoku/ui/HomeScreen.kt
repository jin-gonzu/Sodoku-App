package de.example.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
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
 * Level-Auswahl im Murdoku-Modus: feste Level (per JSON-Import, Layout/Optik) plus
 * „Eigenes Level generieren“ und Debug-Ansichten.
 * [generateEnabled] = false graut den Generieren-Button aus (bis selbst generierte
 * Level das Opfer ebenfalls vom User setzen lassen).
 */
@Composable
fun MurdokuLevelSelect(
    levels: List<BundledMurdokuLevel>,
    onLevelClick: (BundledMurdokuLevel) -> Unit,
    onGenerateClick: () -> Unit,
    onDebugClick: () -> Unit,
    onObjectDebugClick: () -> Unit = onDebugClick,
    generateEnabled: Boolean = false
) {
    val colors = LocalSudokuColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.murdoku_levels_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.title
        )
        levels.forEach { level ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, colors.padBorder),
                onClick = { onLevelClick(level) }
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(level.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.title)
                    Text("${level.size}×${level.size}", fontSize = 13.sp, color = colors.info)
                }
            }
        }
        Button(onClick = onGenerateClick, enabled = generateEnabled, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.murdoku_level_generate))
        }
        OutlinedButton(onClick = onDebugClick, modifier = Modifier.fillMaxWidth()) {
            Text("Debug-Ansicht")
        }
        OutlinedButton(onClick = onObjectDebugClick, modifier = Modifier.fillMaxWidth()) {
            Text("Objekt-Debug")
        }
    }
}
