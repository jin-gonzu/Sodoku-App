package de.example.sudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.personLabel

/**
 * Hintergrund-Stile pro Gebiet (Raum): dezente Vollton-Farbe + feines Muster.
 * Alpha niedrig, damit es auf hellen und dunklen Themes gleichermaßen funktioniert.
 */
private val regionFills = listOf(
    Color(0x14B5793C), // Holzboden
    Color(0x14426B8C), // Fliesen
    Color(0x14A04A7A), // Teppich
    Color(0x14539E4F), // Wand
    Color(0x14B08A3C), // Senf
    Color(0x14777788), // Stein
    Color(0x127A5AA0), // Petrol
    Color(0x12A0564A)  // Terrakotta
)

private enum class RegionPattern { PLAIN, STRIPES_H, STRIPES_V, DOTS, CROSS }

private val regionPatterns = listOf(
    RegionPattern.STRIPES_H, RegionPattern.CROSS, RegionPattern.DOTS, RegionPattern.PLAIN,
    RegionPattern.STRIPES_V, RegionPattern.CROSS, RegionPattern.DOTS, RegionPattern.STRIPES_H
)

/**
 * Murdoku-Brett: n×n Felder, Gebiete (Räume) mit eigenem Hintergrundmuster und
 * dicken Grenzen, Möbel-Objekte auf blockierten Feldern, das Opfer-Feld ist
 * markiert, Personen werden als Buchstaben angezeigt.
 */
@Composable
fun MurdokuBoard(
    state: MurdokuState,
    showErrors: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val n = state.size
    if (n == 0) return

    val selectedPerson = state.values.getOrElse(state.selectedCell) { 0 }
    val selRow = state.selectedCell / n
    val selCol = state.selectedCell % n

    Box(
        modifier.fillMaxWidth().aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.boardBackground)
    ) {
        // Ebene 1 (unten): Raum-Hintergründe, Muster und Möbel-Objekte
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / n
            for (i in 0 until n * n) {
                val r = i / n
                val c = i % n
                val x = c * cell
                val y = r * cell
                val region = state.regions[i]
                val fill = regionFills[region % regionFills.size]
                drawRect(fill, Offset(x, y), Size(cell, cell))
                drawRegionPattern(regionPatterns[region % regionPatterns.size], fill.copy(alpha = 0.5f), x, y, cell)
                val obj = state.objectAt(i)
                if (obj != 0) drawObjectIcon(MurdokuObject.entries[obj - 1], colors.given.copy(alpha = 0.8f), x, y, cell)
            }
        }

        // Ebene 2: Zellen mit Personen (Hintergrund nur bei Auswahl/Bezug, sonst transparent)
        Column(Modifier.fillMaxSize()) {
            for (r in 0 until n) {
                Row(Modifier.weight(1f)) {
                    for (c in 0 until n) {
                        val i = r * n + c
                        val person = state.values[i]
                        val given = state.givens[i] != 0
                        val isVictim = i == state.victimCell
                        val wrong = !given && person != 0 &&
                            (i in state.conflicts || (showErrors && person != state.solution[i]))

                        MurdokuCell(
                            index = i,
                            size = n,
                            person = person,
                            isGiven = given,
                            isVictim = isVictim,
                            victimPerson = state.victimPerson,
                            objectType = state.objectAt(i),
                            isSelected = i == state.selectedCell,
                            isRelated = r == selRow || c == selCol,
                            isSamePerson = person != 0 && person == selectedPerson,
                            isWrong = wrong,
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                    }
                }
            }
        }

        // Ebene 3 (oben): Gitterlinien – dünn pro Feld, dick an Regionsgrenzen und am Rand
        Canvas(Modifier.fillMaxSize()) {
            val thin = 1.dp.toPx()
            val thick = 2.5.dp.toPx()
            val cell = size.width / n

            for (k in 1 until n) {
                val pos = k * cell
                drawLine(colors.gridThin, Offset(pos, 0f), Offset(pos, size.height), strokeWidth = thin)
                drawLine(colors.gridThin, Offset(0f, pos), Offset(size.width, pos), strokeWidth = thin)
            }

            for (i in 0 until n * n) {
                val r = i / n
                val c = i % n
                fun differentRegion(rr: Int, cc: Int) =
                    rr in 0 until n && cc in 0 until n && state.regions[rr * n + cc] != state.regions[i]
                if (differentRegion(r, c + 1)) {
                    val x = (c + 1) * cell
                    drawLine(colors.gridThick, Offset(x, r * cell), Offset(x, (r + 1) * cell), strokeWidth = thick)
                }
                if (differentRegion(r + 1, c)) {
                    val y = (r + 1) * cell
                    drawLine(colors.gridThick, Offset(c * cell, y), Offset((c + 1) * cell, y), strokeWidth = thick)
                }
            }
            drawLine(colors.gridThick, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = thick)
            drawLine(colors.gridThick, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = thick)
            drawLine(colors.gridThick, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = thick)
            drawLine(colors.gridThick, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = thick)
        }
    }
}

/** Dezentes Muster innerhalb einer Zelle, abhängig vom Raum-Stil. */
private fun DrawScope.drawRegionPattern(pattern: RegionPattern, color: Color, x: Float, y: Float, cell: Float) {
    when (pattern) {
        RegionPattern.PLAIN -> {}
        RegionPattern.STRIPES_H -> {
            val gap = cell / 4f
            var yy = y + gap
            while (yy < y + cell) {
                drawLine(color, Offset(x, yy), Offset(x + cell, yy), strokeWidth = 1.dp.toPx())
                yy += gap
            }
        }
        RegionPattern.STRIPES_V -> {
            val gap = cell / 4f
            var xx = x + gap
            while (xx < x + cell) {
                drawLine(color, Offset(xx, y), Offset(xx, y + cell), strokeWidth = 1.dp.toPx())
                xx += gap
            }
        }
        RegionPattern.DOTS -> {
            drawCircle(color, radius = cell / 14f, center = Offset(x + cell / 2f, y + cell / 2f))
        }
        RegionPattern.CROSS -> {
            drawLine(color, Offset(x, y), Offset(x + cell, y + cell), strokeWidth = 1.dp.toPx())
            drawLine(color, Offset(x + cell, y), Offset(x, y + cell), strokeWidth = 1.dp.toPx())
        }
    }
}

/** Einfache Silhouetten-Icons für Möbel, zentriert in der Zelle. */
private fun DrawScope.drawObjectIcon(obj: MurdokuObject, color: Color, x: Float, y: Float, cell: Float) {
    val m = cell * 0.2f
    val w = cell - 2 * m
    val stroke = Stroke(width = cell * 0.05f)
    when (obj) {
        MurdokuObject.TABLE -> {
            drawRoundRect(color, Offset(x + m, y + cell * 0.32f), Size(w, cell * 0.14f), CornerRadius(cell * 0.04f))
            drawLine(color, Offset(x + m + w * 0.15f, y + cell * 0.46f), Offset(x + m + w * 0.15f, y + cell * 0.8f), strokeWidth = cell * 0.06f)
            drawLine(color, Offset(x + m + w * 0.85f, y + cell * 0.46f), Offset(x + m + w * 0.85f, y + cell * 0.8f), strokeWidth = cell * 0.06f)
        }
        MurdokuObject.CHAIR -> {
            drawRect(color, Offset(x + m, y + cell * 0.45f), Size(w * 0.55f, cell * 0.35f)) // Sitzfläche
            drawRect(color, Offset(x + m, y + m * 0.5f), Size(w * 0.12f, cell * 0.45f))      // Rückenlehne
        }
        MurdokuObject.BED -> {
            drawRoundRect(color, Offset(x + m * 0.6f, y + cell * 0.3f), Size(w * 1.05f, cell * 0.45f), CornerRadius(cell * 0.06f))
            drawRect(Color.White.copy(alpha = 0.85f), Offset(x + m, y + cell * 0.36f), Size(w * 0.3f, cell * 0.18f)) // Kissen
        }
        MurdokuObject.PLANT -> {
            drawCircle(color, radius = cell * 0.16f, center = Offset(x + cell * 0.5f, y + cell * 0.3f))
            drawCircle(color, radius = cell * 0.12f, center = Offset(x + cell * 0.32f, y + cell * 0.42f))
            drawCircle(color, radius = cell * 0.12f, center = Offset(x + cell * 0.68f, y + cell * 0.42f))
            drawRect(color, Offset(x + cell * 0.36f, y + cell * 0.55f), Size(cell * 0.28f, cell * 0.25f)) // Topf
        }
        MurdokuObject.LAMP -> {
            drawLine(color, Offset(x + cell * 0.5f, y + cell * 0.45f), Offset(x + cell * 0.5f, y + cell * 0.82f), strokeWidth = cell * 0.06f)
            drawLine(color, Offset(x + cell * 0.3f, y + cell * 0.82f), Offset(x + cell * 0.7f, y + cell * 0.82f), strokeWidth = cell * 0.06f)
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(x + cell * 0.32f, y + cell * 0.45f)
                    lineTo(x + cell * 0.68f, y + cell * 0.45f)
                    lineTo(x + cell * 0.58f, y + cell * 0.2f)
                    lineTo(x + cell * 0.42f, y + cell * 0.2f)
                    close()
                },
                color
            )
        }
        MurdokuObject.TV -> {
            drawRoundRect(color, Offset(x + m * 0.6f, y + cell * 0.25f), Size(w * 1.05f, cell * 0.4f), CornerRadius(cell * 0.04f))
            drawLine(color, Offset(x + cell * 0.5f, y + cell * 0.65f), Offset(x + cell * 0.5f, y + cell * 0.78f), strokeWidth = cell * 0.05f)
            drawLine(color, Offset(x + cell * 0.35f, y + cell * 0.78f), Offset(x + cell * 0.65f, y + cell * 0.78f), strokeWidth = cell * 0.05f)
        }
        MurdokuObject.WARDROBE -> {
            drawRoundRect(color, Offset(x + m * 0.7f, y + cell * 0.18f), Size(w * 0.95f, cell * 0.64f), CornerRadius(cell * 0.04f))
            drawLine(color, Offset(x + cell * 0.5f, y + cell * 0.18f), Offset(x + cell * 0.5f, y + cell * 0.82f), strokeWidth = cell * 0.045f)
        }
        MurdokuObject.ARMCHAIR -> {
            drawRoundRect(color, Offset(x + m * 0.6f, y + cell * 0.4f), Size(w * 1.05f, cell * 0.4f), CornerRadius(cell * 0.12f))
            drawRoundRect(color, Offset(x + m * 0.4f, y + cell * 0.28f), Size(w * 0.28f, cell * 0.4f), CornerRadius(cell * 0.08f))
            drawRoundRect(color, Offset(x + cell * 0.72f, y + cell * 0.28f), Size(w * 0.28f, cell * 0.4f), CornerRadius(cell * 0.08f))
        }
    }
}

@Composable
private fun MurdokuCell(
    index: Int,
    size: Int,
    person: Int,
    isGiven: Boolean,
    isVictim: Boolean,
    victimPerson: Int,
    objectType: Int,
    isSelected: Boolean,
    isRelated: Boolean,
    isSamePerson: Boolean,
    isWrong: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val bg = when {
        isVictim -> colors.victimCell
        isSelected -> colors.cellSelected
        isSamePerson -> colors.cellSameNumber
        isRelated -> colors.cellRelated
        else -> Color.Transparent
    }
    val row = index / size + 1
    val col = index % size + 1
    val description = when {
        isVictim -> stringResource(R.string.murdoku_cd_cell_victim, row, col)
        person != 0 -> stringResource(R.string.murdoku_cd_cell_person, row, col, personLabel(person, victimPerson))
        objectType != 0 -> stringResource(
            R.string.murdoku_cd_cell_object,
            row, col, stringResource(MurdokuObject.entries[objectType - 1].labelRes)
        )
        else -> stringResource(R.string.murdoku_cd_cell_empty, row, col)
    }

    Box(
        modifier
            .background(bg)
            .clickable { onSelect(index) }
            .clearAndSetSemantics {
                contentDescription = description
                selected = isSelected
            },
        contentAlignment = Alignment.Center
    ) {
        if (person != 0 || isVictim) {
            val label = personLabel(person, victimPerson)
            Text(
                label,
                fontSize = (30 - size).coerceIn(11, 24).sp,
                fontWeight = if (isGiven || isVictim) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isVictim -> colors.victimText
                    isWrong -> colors.error
                    isGiven -> colors.given
                    else -> colors.entered
                }
            )
        }
    }
}
