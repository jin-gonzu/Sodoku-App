package de.example.sudoku.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuHint
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.personLabel

/**
 * Boden-Texturen – eines pro Raum, theme-unabhängig immer gleich gezeichnet.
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

/**
 * Feste Raum-Tönung – unabhängig vom App-Theme. Per Multiply-Blend auf die
 * Textur gelegt: Flächen nehmen exakt diese Farbe an, Fugen/Linien werden dunkler.
 */
private val regionTints = listOf(
    Color(0xFFDDBB8A), // helles Eichenholz
    Color(0xFFC89B62), // mittleres Holz
    Color(0xFF9A6B42), // dunkles Walnussholz
    Color(0xFFC97B5A), // Terrakotta / Ziegel
    Color(0xFFA8C4D4), // kühles Blau
    Color(0xFFD4A8B8), // Altrosa
    Color(0xFFA8C8A0), // Salbeigrün
    Color(0xFFE0D0A8), // Sand
    Color(0xFFA0C0B8), // Petrol
    Color(0xFFC8B8D8)  // Lavendel
)

/**
 * Murdoku-Brett: n×n Felder, Räume mit Boden-Textur, Tönung und Namen, Möbel-Objekte
 * auf blockierten Feldern, begehbare Objekte, das Opfer-Feld ist markiert,
 * Personen werden als Buchstaben animiert platziert, ✕-Markierungen der ausgewählten
 * Person werden angezeigt. [activeHint] hebt Ziel- und ausgeschlossene Zellen hervor.
 */
@Composable
fun MurdokuBoard(
    state: MurdokuState,
    showErrors: Boolean,
    onSelect: (Int) -> Unit,
    activeHint: MurdokuHint? = null,
    regionLabels: List<String> = emptyList(),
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
    val hintTarget = activeHint?.cell ?: -1
    val hintEliminated = activeHint?.takeIf { it.kind == MurdokuHint.Kind.ELIMINATE }?.eliminatedCells?.toSet() ?: emptySet()
    val regionAnchors = remember(state.regions) { regionAnchorOf(state.regions) }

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
                // Multiply: helle Flächen nehmen die Raumfarbe an, Fugen bleiben dunkler
                drawRect(regionTints[region % regionTints.size], Offset(x, y), Size(cell, cell), blendMode = BlendMode.Multiply)
            }
        }

        // Ebene 2: Zellen mit Objekten, Personen und Markierungen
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
                            isHintTarget = i == hintTarget,
                            isHintEliminated = i in hintEliminated,
                            selectedPerson = state.selectedPerson,
                            markedForSelected = state.isMarked(i, state.selectedPerson),
                            hasAnyMark = state.marks.getOrElse(i) { 0 } != 0,
                            regionLabel = regionAnchors.entries.firstOrNull { it.value == i }?.key
                                ?.takeIf { it in regionLabels.indices }?.let { regionLabels[it] },
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                    }
                }
            }
        }

        // Ebene 3: Gitterlinien – dünn pro Feld, dick an Gebietsgrenzen und am Rand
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

/** Anker-Zelle (kleinster Index) jedes Gebiets – dort wird der Gebietsname angezeigt. */
private fun regionAnchorOf(regions: List<Int>): Map<Int, Int> {
    val anchors = HashMap<Int, Int>()
    for (i in regions.indices) {
        val r = regions[i]
        if (r !in anchors || i < anchors[r]!!) anchors[r] = i
    }
    return anchors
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
    isHintTarget: Boolean,
    isHintEliminated: Boolean,
    selectedPerson: Int,
    markedForSelected: Boolean,
    hasAnyMark: Boolean,
    regionLabel: String?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val bg = when {
        isHintTarget -> colors.cellHintTarget.copy(alpha = 0.55f)
        isHintEliminated -> colors.cellHintRelated.copy(alpha = 0.55f)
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
        markedForSelected -> stringResource(R.string.murdoku_cd_cell_marked, row, col, personLabel(selectedPerson, victimPerson))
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
        // dezentes Gebiets-Label in der Anker-Zelle des Gebiets
        if (regionLabel != null) {
            Text(
                regionLabel,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 3.dp, top = 1.dp),
                fontSize = (16 - size).coerceIn(7, 12).sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xAA1E1E1E)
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
                AnimatedContent(
                    targetState = label,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "personLabel"
                ) { text ->
                    Text(
                        text,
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
        // ✕-Markierung der ausgewählten Person (groß), Markierungen anderer Personen (kleiner Punkt)
        if (markedForSelected) {
            Text(
                "✕",
                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp),
                fontSize = (22 - size).coerceIn(9, 16).sp,
                fontWeight = FontWeight.Bold,
                color = colors.error
            )
        } else if (hasAnyMark) {
            Text(
                "·",
                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp),
                fontSize = (24 - size).coerceIn(10, 18).sp,
                fontWeight = FontWeight.Bold,
                color = colors.note
            )
        }
    }
}
