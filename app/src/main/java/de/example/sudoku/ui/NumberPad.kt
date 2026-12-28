package de.example.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R

/** Zahlenfeld mit Anzeige, wie oft jede Ziffer noch fehlt. Voll gesetzte Ziffern sind deaktiviert. */
@Composable
fun NumberPad(
    digitCounts: IntArray,
    noteMode: Boolean,
    enabled: Boolean,
    onNumber: (Int) -> Unit,
    onErase: () -> Unit
) {
    val colors = LocalSudokuColors.current
    val border = BorderStroke(1.dp, colors.padBorder)
    val shape = RoundedCornerShape(10.dp)
    val eraseDescription = stringResource(R.string.cd_erase)

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (row in 0..1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (col in 1..5) {
                    val n = row * 5 + col
                    if (n <= 9) {
                        val remaining = (9 - digitCounts[n]).coerceAtLeast(0)
                        // Ziffer und verbleibende Anzahl als eine Ansage bündeln
                        val digitDescription = stringResource(R.string.cd_number_pad_digit, n, remaining)
                        OutlinedButton(
                            onClick = { onNumber(n) },
                            enabled = enabled && (noteMode || remaining > 0),
                            modifier = Modifier.weight(1f).height(54.dp)
                                .semantics(mergeDescendants = true) { contentDescription = digitDescription },
                            contentPadding = PaddingValues(0.dp),
                            shape = shape,
                            border = border
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(n.toString(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Text(remaining.toString(), fontSize = 10.sp, lineHeight = 10.sp, color = colors.statLabel)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onErase,
                            enabled = enabled,
                            modifier = Modifier.weight(1f).height(54.dp)
                                .semantics(mergeDescendants = true) { contentDescription = eraseDescription },
                            contentPadding = PaddingValues(0.dp),
                            shape = shape,
                            border = border
                        ) { Text("⌫", fontSize = 20.sp) }
                    }
                }
            }
        }
    }
}
