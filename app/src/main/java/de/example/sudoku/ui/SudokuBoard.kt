package de.example.sudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.logic.hint.HintHighlight
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState

@Composable
fun SudokuBoard(
    state: GameState,
    showErrors: Boolean,
    showAutoNotes: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val killer = state.mode == GameMode.KILLER
    val selectedValue = state.values.getOrElse(state.selected) { 0 }
    val selRow = state.selected / 9
    val selCol = state.selected % 9
    val selBox = state.selected / 27 * 3 + state.selected % 9 / 3

    val activeHint = state.activeHint
    // Hervorhebungen der aktuellen Hinweisstufe (rein datengetrieben aus der Hint Engine)
    val hintHighlight = activeHint?.let { it.presentation.level(it.level).highlight } ?: HintHighlight.EMPTY

    Box(
        modifier.fillMaxWidth().aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.boardBackground)
    ) {
        // Ebene 1: Felder, Zahlen, Notizen
        Column(Modifier.fillMaxSize()) {
            for (r in 0..8) {
                Row(Modifier.weight(1f)) {
                    for (c in 0..8) {
                        val i = r * 9 + c
                        val value = state.values[i]
                        val given = state.puzzle[i] != 0
                        val cageIdx = state.cageOf[i]
                        val cage = if (killer && cageIdx >= 0) state.cages[cageIdx] else null
                        val cageSum = if (cage != null && cage.cells.min() == i) cage.sum else null
                        val wrong = !given && value != 0 &&
                            (i in state.conflicts || (showErrors && value != state.solution[i]))

                        val isHintTarget = activeHint != null && i in hintHighlight.targetCells
                        val isHintAffected = activeHint != null && !isHintTarget && i in hintHighlight.affectedCells
                        val isHintEvidence = activeHint != null && !isHintTarget && !isHintAffected &&
                            i in hintHighlight.evidenceCells
                        val isHintRegion = activeHint != null && !isHintTarget && !isHintAffected &&
                            !isHintEvidence && i in hintHighlight.regionCells

                        // Anzeige: entweder nur Auto-Kandidaten oder nur manuelle Notizen
                        val shownNotes = if (showAutoNotes) state.autoNotes[i] else state.notes[i]
                        // Eliminierungen der Stufe 4 visualisieren (auch wenn die
                        // Notiz bereits entfernt wurde, bleibt die Streichung sichtbar):
                        val eliminatedHere = if (activeHint?.level == 4) hintHighlight.eliminations[i] else null

                        BoardCell(
                            index = i,
                            value = value,
                            isGiven = given,
                            notes = shownNotes,
                            isSelected = i == state.selected,
                            isRelated = r == selRow || c == selCol || (r / 3 * 3 + c / 3) == selBox,
                            isSameNumber = value != 0 && value == selectedValue,
                            highlightNumber = selectedValue,
                            isWrong = wrong,
                            isHintTarget = isHintTarget,
                            isHintAffected = isHintAffected,
                            isHintEvidence = isHintEvidence,
                            isHintRegion = isHintRegion,
                            hintDigits = hintHighlight.highlightedDigits,
                            eliminatedDigits = eliminatedHere ?: emptySet(),
                            cageSum = cageSum,
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }

        // Ebene 2: Gitterlinien (fängt keine Berührungen ab)
        Canvas(Modifier.fillMaxSize()) {
            val thin = 1.dp.toPx()
            val thick = 2.5.dp.toPx()
            val cell = size.width / 9f

            for (k in 1..8) {
                if (k % 3 == 0) continue
                val pos = k * cell
                drawLine(colors.gridThin, Offset(pos, 0f), Offset(pos, size.height), strokeWidth = thin)
                drawLine(colors.gridThin, Offset(0f, pos), Offset(size.width, pos), strokeWidth = thin)
            }

            if (killer) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()))
                val inset = 2.5.dp.toPx()
                val stroke = 1.dp.toPx()
                for (i in 0..80) {
                    val cage = state.cageOf[i]
                    if (cage < 0) continue
                    val r = i / 9
                    val c = i % 9
                    fun same(rr: Int, cc: Int) = rr in 0..8 && cc in 0..8 && state.cageOf[rr * 9 + cc] == cage
                    val left = same(r, c - 1)
                    val right = same(r, c + 1)
                    val up = same(r - 1, c)
                    val down = same(r + 1, c)
                    val x = c * cell
                    val y = r * cell
                    // Linien liegen leicht innerhalb des Feldes; zu Käfig-Nachbarn hin laufen sie bis zum Rand.
                    val x0 = x + if (left) 0f else inset
                    val x1 = x + cell - if (right) 0f else inset
                    val y0 = y + if (up) 0f else inset
                    val y1 = y + cell - if (down) 0f else inset
                    if (!up) drawLine(colors.cageLine, Offset(x0, y + inset), Offset(x1, y + inset), strokeWidth = stroke, pathEffect = dash)
                    if (!down) drawLine(colors.cageLine, Offset(x0, y + cell - inset), Offset(x1, y + cell - inset), strokeWidth = stroke, pathEffect = dash)
                    if (!left) drawLine(colors.cageLine, Offset(x + inset, y0), Offset(x + inset, y1), strokeWidth = stroke, pathEffect = dash)
                    if (!right) drawLine(colors.cageLine, Offset(x + cell - inset, y0), Offset(x + cell - inset, y1), strokeWidth = stroke, pathEffect = dash)
                }
            }

            for (k in 0..3) {
                val pos = (k * 3 * cell).coerceIn(thick / 2, size.width - thick / 2)
                drawLine(colors.gridThick, Offset(pos, 0f), Offset(pos, size.height), strokeWidth = thick)
                drawLine(colors.gridThick, Offset(0f, pos), Offset(size.width, pos), strokeWidth = thick)
            }
        }
    }
}

@Composable
private fun BoardCell(
    index: Int,
    value: Int,
    isGiven: Boolean,
    notes: Set<Int>,
    isSelected: Boolean,
    isRelated: Boolean,
    isSameNumber: Boolean,
    highlightNumber: Int,
    isWrong: Boolean,
    isHintTarget: Boolean,
    isHintAffected: Boolean,
    isHintEvidence: Boolean,
    isHintRegion: Boolean,
    hintDigits: Set<Int>,
    eliminatedDigits: Set<Int>,
    cageSum: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val bg = when {
        isHintTarget -> colors.cellHintTarget
        isHintAffected -> colors.cellHintRelated
        isHintEvidence -> colors.cellSameNumber
        isHintRegion -> colors.cellRelated
        isSelected -> colors.cellSelected
        isSameNumber -> colors.cellSameNumber
        isRelated -> colors.cellRelated
        else -> colors.boardBackground
    }
    val row = index / 9 + 1
    val col = index % 9 + 1
    val base = if (value == 0) {
        stringResource(R.string.cd_cell_empty, row, col)
    } else {
        stringResource(R.string.cd_cell_value, row, col, value)
    }
    // Zusatzbausteine für den Screenreader; Notizen und Eliminierungen
    // aufsteigend sortiert, damit die Ansage stabil bleibt.
    val cdGiven = stringResource(R.string.cd_cell_given)
    val cdWrong = stringResource(R.string.cd_cell_wrong)
    val cdNotes = stringResource(R.string.cd_cell_notes, notes.sorted().joinToString())
    val cdEliminated = stringResource(
        R.string.cd_cell_eliminated, eliminatedDigits.sorted().joinToString()
    )
    val cdCageSum = stringResource(R.string.cd_cell_cage_sum, cageSum ?: 0)
    val cdHintTarget = stringResource(R.string.cd_cell_hint_target)
    val description = buildString {
        append(base)
        if (isGiven) append(", ").append(cdGiven)
        if (isWrong) append(", ").append(cdWrong)
        if (cageSum != null) append(", ").append(cdCageSum)
        if (value == 0 && notes.isNotEmpty()) append(", ").append(cdNotes)
        if (value == 0 && eliminatedDigits.isNotEmpty()) append(", ").append(cdEliminated)
        if (isHintTarget) append(", ").append(cdHintTarget)
    }

    Box(
        modifier
            .background(bg)
            .clickable { onSelect(index) }
            // ergänzende statt ersetzende Semantics: clearAndSetSemantics hätte
            // die onClick-Aktion von clickable gelöscht (Issue #54, TalkBack)
            .semantics {
                contentDescription = description
                selected = isSelected
            },
        contentAlignment = Alignment.Center
    ) {
        if (cageSum != null) {
            Text(
                cageSum.toString(),
                modifier = Modifier.align(Alignment.TopStart).padding(start = 3.dp, top = 2.dp),
                fontSize = 9.sp,
                lineHeight = 9.sp,
                color = colors.cageLabel
            )
        }
        if (value == 0 && (notes.isNotEmpty() || eliminatedDigits.isNotEmpty())) {
            NotesGrid(
                notes = notes + eliminatedDigits,
                highlightNumber = highlightNumber,
                hintDigits = hintDigits,
                eliminatedDigits = eliminatedDigits,
                topPadding = if (cageSum != null) 9.dp else 1.dp
            )
        }
        if (value != 0) {
            Text(
                value.toString(),
                fontSize = 20.sp,
                fontWeight = if (isGiven) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isWrong -> colors.error
                    isGiven -> colors.given
                    else -> colors.entered
                }
            )
        }
    }
}

@Composable
private fun NotesGrid(
    notes: Set<Int>,
    highlightNumber: Int,
    hintDigits: Set<Int>,
    eliminatedDigits: Set<Int>,
    topPadding: Dp
) {
    val colors = LocalSudokuColors.current
    Column(Modifier.fillMaxSize().padding(start = 1.dp, end = 1.dp, bottom = 1.dp, top = topPadding)) {
        for (nr in 0..2) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (nc in 1..3) {
                    val candidate = nr * 3 + nc
                    val isHighlighted = candidate == highlightNumber && candidate in notes
                    val isHintCandidate = candidate in hintDigits && candidate in notes
                    val isEliminated = candidate in eliminatedDigits
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(
                                if (isHintCandidate || isHighlighted) {
                                    Modifier
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.cellSameNumber)
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (candidate in notes) {
                            Text(
                                if (isEliminated) "$candidate\u0336" else candidate.toString(),
                                fontSize = 9.sp,
                                lineHeight = 9.sp,
                                fontWeight = if (isHintCandidate) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isEliminated -> colors.error
                                    isHighlighted || isHintCandidate -> colors.given
                                    else -> colors.note
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
