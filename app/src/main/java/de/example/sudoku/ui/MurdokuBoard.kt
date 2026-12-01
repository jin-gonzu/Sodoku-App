package de.example.sudoku.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
 * Boden-Texturen (von murdoku.com, als PNG in res/drawable) – eines pro Raum,
 * theme-unabhängig immer gleich gezeichnet.
 */
private val regionTextures = listOf(
    R.drawable.murdoku_tex_woodentile,
    R.drawable.murdoku_tex_brick_large,
    R.drawable.murdoku_tex_squaretile,
    R.drawable.murdoku_tex_diamond,
    R.drawable.murdoku_tex_limestone,
    R.drawable.murdoku_tex_minitiles,
    R.drawable.murdoku_tex_grass,
    R.drawable.murdoku_tex_sand,
    R.drawable.murdoku_tex_rocks,
    R.drawable.murdoku_tex_water,
    R.drawable.murdoku_tex_bigwood,
    R.drawable.murdoku_tex_bigdiamond,
    R.drawable.murdoku_tex_smalltiles,
    R.drawable.murdoku_tex_rich,
    R.drawable.murdoku_tex_grass_tall,
    R.drawable.murdoku_tex_woodentile_scrap
)

/** Feste Raum-Tönung (über die graue Textur gelegt, wie auf murdoku.com) – unabhängig vom App-Theme. */
private val regionTints = listOf(
    Color(0xFFE8D9B8), // warmes Holz
    Color(0xFFD9C4B0), // Ziegel
    Color(0xFFC4D4E0), // kühles Blau
    Color(0xFFDCC8D8), // Altrosa
    Color(0xFFC8E0C4), // Salbeigrün
    Color(0xFFE0D8B8), // Sand
    Color(0xFFBFD8D0), // Petrol
    Color(0xFFE0BFB0), // Terrakotta
    Color(0xFFD0C8E0), // Lavendel
    Color(0xFFE8E0C8)  // Creme
)

/**
 * Murdoku-Brett: n×n Felder, Räume mit Boden-Textur und Tönung, Möbel-Objekte
 * (Illustrationen) auf blockierten Feldern, das Opfer-Feld ist markiert,
 * Personen werden als Buchstaben angezeigt.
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

    val context = LocalContext.current
    val textureBitmaps = remember(context) {
        regionTextures.map { BitmapFactory.decodeResource(context.resources, it).asImageBitmap() }
    }

    val selectedPerson = state.values.getOrElse(state.selectedCell) { 0 }
    val selRow = state.selectedCell / n
    val selCol = state.selectedCell % n

    Box(
        modifier.fillMaxWidth().aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.boardBackground)
    ) {
        // Ebene 1 (unten): Raum-Texturen + Tönung
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / n
            for (i in 0 until n * n) {
                val r = i / n
                val c = i % n
                val x = c * cell
                val y = r * cell
                val region = state.regions[i]
                val tex = textureBitmaps[region % textureBitmaps.size]
                drawImage(tex, dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = IntSize(cell.toInt(), cell.toInt()))
                drawRect(regionTints[region % regionTints.size].copy(alpha = 0.45f), Offset(x, y), Size(cell, cell))
            }
        }

        // Ebene 2: Zellen mit Objekten und Personen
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
    // Highlights halbtransparent, damit die Raum-Textur durchscheint
    val bg = when {
        isVictim -> colors.victimCell
        isSelected -> colors.cellSelected.copy(alpha = 0.6f)
        isSamePerson -> colors.cellSameNumber.copy(alpha = 0.55f)
        isRelated -> colors.cellRelated.copy(alpha = 0.45f)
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
        if (objectType != 0) {
            Image(
                painter = painterResource(MurdokuObject.entries[objectType - 1].drawableRes),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.88f),
                contentScale = ContentScale.Fit
            )
        }
        if (person != 0 || isVictim) {
            val label = personLabel(person, victimPerson)
            // dezentes Plättchen hinter dem Buchstaben, damit er auf der Textur lesbar bleibt
            Box(
                Modifier
                    .background(
                        if (isVictim) Color.Transparent else colors.boardBackground.copy(alpha = 0.78f),
                        RoundedCornerShape(4.dp)
                    )
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            ) {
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
}
