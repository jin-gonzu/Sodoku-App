package de.example.sudoku.ui

import android.graphics.BitmapFactory
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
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
import androidx.compose.ui.graphics.ColorFilter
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
 * murdoku-Bodentextur-IDs (floor_type in der Level-JSON) → Index in [regionTextures].
 * Die IDs stammen aus dem Original-Katalog und stimmen nicht mit der List-Reihenfolge
 * überein (z. B. ist floor_type 10 das Gras). Unbekannte IDs fallen auf die ID selbst zurück.
 */
private val floorTypeToTextureIndex = mapOf(
    0 to regionTextures.indexOf(R.drawable.murdoku_tex_woodentile),
    1 to regionTextures.indexOf(R.drawable.murdoku_tex_squaretile),
    10 to regionTextures.indexOf(R.drawable.murdoku_tex_grass)
)

private fun textureIndexForFloorType(floorType: Int): Int =
    floorTypeToTextureIndex[floorType] ?: floorType

/**
 * Mehrzellen-Objekt: zusammenhängender Lauf gleichartiger Objekt-Zellen.
 * Bounding-Box umspannt alle überdeckten Zellen; das Sprite wird über
 * die Zellgrenzen hinweg gezeichnet.
 */
private data class ObjectGroup(
    val type: Int,
    val cells: List<Int>
) {
    fun rows(size: Int): IntRange {
        val rs = cells.map { it / size }
        return rs.min()..rs.max()
    }

    fun cols(size: Int): IntRange {
        val cs = cells.map { it % size }
        return cs.min()..cs.max()
    }
}

/**
 * Gruppiert die Objekt-Zellen zu zusammenhängenden Objekten:
 * Orthogonal verbundene Zellen mit demselben Typ gehören zu einem Objekt.
 * Einzellige Objekte ergeben eine Ein-Zellen-Gruppe und werden unverändert
 * in der Zelle selbst gezeichnet; Gruppen mit mehr als einer Zelle zeichnet
 * das Board als ein Sprite über alle Zellen hinweg.
 */
private fun objectGroups(objects: List<Int>, size: Int): List<ObjectGroup> {
    if (objects.isEmpty() || size <= 0) return emptyList()
    val visited = BooleanArray(objects.size)
    val groups = mutableListOf<ObjectGroup>()

    fun collect(start: Int): List<Int> {
        val type = objects[start]
        val cells = mutableListOf<Int>()
        val stack = ArrayDeque<Int>()
        stack.addLast(start)
        visited[start] = true
        while (stack.isNotEmpty()) {
            val i = stack.removeLast()
            cells.add(i)
            val r = i / size
            val c = i % size
            val neighbours = listOfNotNull(
                if (r > 0) i - size else null,
                if (r < size - 1) i + size else null,
                if (c > 0) i - 1 else null,
                if (c < size - 1) i + 1 else null
            )
            for (nb in neighbours) {
                if (!visited[nb] && objects[nb] == type) {
                    visited[nb] = true
                    stack.addLast(nb)
                }
            }
        }
        return cells
    }

    for (i in objects.indices) {
        if (objects[i] != 0 && !visited[i]) groups.add(ObjectGroup(objects[i], collect(i)))
    }
    return groups
}

/**
 * Feste Raum-Tönung – unabhängig vom App-Theme. Per Multiply-Blend auf die
 * Textur gelegt: Flächen nehmen exakt diese Farbe an, Fugen/Linien werden dunkler.
 */
private val regionTints = listOf(
    Color(0xFFE8DCC8), // Sand
    Color(0xFFDFD2BA), // helles Beige
    Color(0xFFD6C9B2), // warmes Grau-Beige
    Color(0xFFE4D6C0), // Creme
    Color(0xFFCFD9DD), // kühles Grau-Blau
    Color(0xFFDFD3D6), // Grau-Rosa
    Color(0xFFD3DCCF), // Salbei-Grau
    Color(0xFFE6DEC8), // helles Grau-Gold
    Color(0xFFCFD8D4), // Grau-Grün
    Color(0xFFDCD6E0)  // Grau-Lavendel
)

/**
 * Feste Murdoku-Palette im hellen Original-Stil (murdoku.com).
 * Absichtlich NICHT aus dem App-Theme bezogen: Der Farbmodus ( hell/dunkel/...)
 * darf das Murdoku-Brett nicht verändern.
 */
private object MurdokuPalette {
    val boardBackground = Color.White
    val cellSelected = Color(0xFFBBD8F0)   // weiches Blau
    val cellSameNumber = Color(0xFFD2E4F5) // helleres Blau
    val cellRelated = Color(0xFFF0F2F5)    // sehr helles Grau
    val cellHintTarget = Color(0xFFFFD54F) // Gelb
    val cellHintRelated = Color(0xFFFFF3CD) // helles Gelb
    val victimCell = Color(0xFFF6D5D2)     // Rosé
    val victimText = Color(0xFF8A2E24)    // dunkles Rot
    val given = Color(0xFF1F1F1F)          // near-black
    val entered = Color(0xFF1E5AA8)       // Blau
    val error = Color(0xFFB5473C)         // Rot
    val note = Color(0xFF55756A)          // Grau
}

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
    val colors = MurdokuPalette
    val n = state.size
    if (n == 0) return

    val context = LocalContext.current
    val textureBitmaps = remember(context) {
        regionTextures.map { BitmapFactory.decodeResource(context.resources, it).asImageBitmap() }
    }

    // Mehrzellen-Objekte: Gruppen bilden, Ein-Zellen-Objekte wie bisher in der Zelle lassen.
    // Typen mit maxCells == 1 (Sessel, Pflanzen, Boxen …) werden nie verbunden –
    // zwei nebeneinanderstehende Sessel bleiben zwei einzelne Sessel.
    // Teppiche sind besonders: Sie werden immer prozedural als zusammenhängender
    // Teppich gezeichnet (auch einzeln), siehe Draw-Schleife.
    val groups = remember(state.objects, n) { objectGroups(state.objects, n) }
    val multiGroups = groups.filter { g ->
        g.type == MurdokuObject.CARPET.ordinal + 1 ||
            (g.cells.size > 1 && MurdokuObject.entries[g.type - 1].maxCells > 1)
    }
    val multiCells = remember(multiGroups) { multiGroups.flatMap { it.cells }.toSet() }
    val multiBitmaps = remember(context, multiGroups) {
        multiGroups.filter { it.type != MurdokuObject.CARPET.ordinal + 1 }
            .map { it.type }.distinct().associateWith { type ->
            // Nur das Bett ist besonders: Es hat zwei Richtungs-Modelle.
            // „Nach unten" = das Original-Vektor-Asset (murdoku_obj_bed_down),
            // „nach rechts" = dasselbe Modell um 90° gedreht. So stimmen beide
            // Richtungen im Stil (graue Palette) überein.
            if (type == MurdokuObject.BED.ordinal + 1) {
                val verticalBmp = ContextCompat.getDrawable(
                    context, R.drawable.murdoku_obj_bed_down
                )!!.let { drawable ->
                    drawable.toBitmap(
                        drawable.intrinsicWidth, drawable.intrinsicHeight
                    )
                }
                val matrix = android.graphics.Matrix().apply { postRotate(90f) }
                val horizontalBmp = android.graphics.Bitmap.createBitmap(
                    verticalBmp, 0, 0, verticalBmp.width, verticalBmp.height, matrix, true
                )
                horizontalBmp.asImageBitmap() to verticalBmp.asImageBitmap()
            } else {
                val src = BitmapFactory.decodeResource(
                    context.resources, MurdokuObject.entries[type - 1].drawableRes
                )
                src.asImageBitmap() to src.asImageBitmap()
            }
        }
    }

    val selectedPerson = state.values.getOrElse(state.selectedCell) { 0 }
    val selRow = state.selectedCell / n
    val selCol = state.selectedCell % n
    val hintTarget = activeHint?.cell ?: -1
    val hintEliminated = activeHint?.takeIf { it.kind == MurdokuHint.Kind.ELIMINATE }?.eliminatedCells?.toSet() ?: emptySet()
    val regionAnchors = remember(state.regions) { regionAnchorOf(state.regions) }

    Box(
        modifier.fillMaxWidth().aspectRatio(1f)
            .background(colors.boardBackground)
    ) {
        // Ebene 1 (unten): Raum-Texturen + Tönung.
        // Bei JSON-Importen stammen Textur und Farbe pro Raum aus dem Level
        // (regionFloorTypes / regionFillColors), sonst gilt das Standard-Mapping.
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / n
            for (i in 0 until n * n) {
                val r = i / n
                val c = i % n
                val x = c * cell
                val y = r * cell
                val region = state.regions[i]
                val rawFloorType = state.regionFloorTypes.getOrNull(region)
                    ?.takeIf { it >= 0 }
                    ?: (region % textureBitmaps.size)
                val texIndex = textureIndexForFloorType(rawFloorType).mod(textureBitmaps.size)
                // Zweifarbige Maske: deckende (helle) Maskenanteile nehmen die
                // Flächenfarbe (room_color_0) an, transparente/dunkle Anteile
                // zeigen die Randfarbe (room_color_1) als Basis – immer genau 2 Farben.
                // room_color_1 faerbt die deckenden Maskenanteile, room_color_0 die Basis
                val customFill = state.regionEdgeColors.getOrNull(region)?.takeIf { it >= 0 }
                val fill = customFill?.let { Color(it.toInt() or 0xFF000000.toInt()) }
                    ?: regionTints[region % regionTints.size]
                val customEdge = state.regionFillColors.getOrNull(region)?.takeIf { it >= 0 }
                val edge = customEdge?.let { Color(it.toInt() or 0xFF000000.toInt()) }
                    ?: fill.copy(
                        red = fill.red * 0.55f,
                        green = fill.green * 0.55f,
                        blue = fill.blue * 0.55f
                    )
                drawRect(edge, Offset(x, y), Size(cell, cell))
                drawImage(
                    textureBitmaps[texIndex],
                    dstOffset = IntOffset(x.toInt(), y.toInt()),
                    dstSize = IntSize(cell.toInt(), cell.toInt()),
                    colorFilter = ColorFilter.tint(fill, BlendMode.SrcIn)
                )
            }

            // Teppiche: prozedural wie das Original zusammengesetzt. Pro Zelle
            // wird je Nachbarschaft entschieden, wo Ränder liegen (nur auf Seiten
            // ohne Anschluss), die Fläche läuft sonst nahtlos weiter. Entsprechend
            // den Teppich-SVGs des Originals: Doppelrand #555050 (außen) und
            // #a9a9a9 (innen), Fläche #fefefe, Einheiten im 150er-Raster.
            // Teppich: außen fester dunkelgrauer Rahmen (#555050), dann Ebene 0 aus der
            // Level-JSON (obj_color_0_5) als Band, heller Innenrahmen (#a9a9a9), innen
            // Ebene 1 (obj_color_1_5) als Fläche. Fallback ohne JSON: weißer Original-Teppich.
            val carpetPair = state.objectColors[MurdokuObject.CARPET.ordinal + 1]
            val carpetMid = carpetPair?.let { Color(it.first.toInt() or 0xFF000000.toInt()) } ?: Color(0xFFFEFEFE)
            val carpetFill = carpetPair?.let { Color(it.second.toInt() or 0xFF000000.toInt()) } ?: Color(0xFFFEFEFE)
            val carpetDark = Color(0xFF555050)
            val carpetGrey = Color(0xFFA9A9A9)
            for (g in multiGroups) {
                if (g.type != MurdokuObject.CARPET.ordinal + 1) continue
                val u = cell / 150f
                for (i in g.cells) {
                    val r = i / n
                    val c = i % n
                    val cx = c * cell
                    val cy = r * cell
                    val connN = r > 0 && (i - n) in g.cells
                    val connS = r < n - 1 && (i + n) in g.cells
                    val connW = c > 0 && (i - 1) in g.cells
                    val connE = c < n - 1 && (i + 1) in g.cells
                    // Fläche: an geschlossenen Seiten 35 Einheiten Rand lassen
                    val fl = if (connW) 0f else 35f
                    val fr = if (connE) 150f else 115f
                    val ft = if (connN) 0f else 35f
                    val fb = if (connS) 150f else 115f
                    drawRect(carpetFill, Offset(cx + fl * u, cy + ft * u), Size((fr - fl) * u, (fb - ft) * u))
                    // Bänder pro geschlossener Seite; Längsausdehnung endet an
                    // geschlossenen Nachbarseiten (21/33 bzw. 129/117), sonst am Zellrand
                    fun band(from: Float, to: Float, aStart: Float, aEnd: Float, color: Color, vertical: Boolean) {
                        if (vertical) {
                            drawRect(color, Offset(cx + from * u, cy + aStart * u), Size((to - from) * u, (aEnd - aStart) * u))
                        } else {
                            drawRect(color, Offset(cx + aStart * u, cy + from * u), Size((aEnd - aStart) * u, (to - from) * u))
                        }
                    }
                    val dark = 21f to 25f
                    val mid = 25f to 33f
                    val grey = 33f to 37f
                    if (!connW) {
                        band(dark.first, dark.second, if (connN) 0f else 21f, if (connS) 150f else 129f, carpetDark, true)
                        band(mid.first, mid.second, if (connN) 0f else 25f, if (connS) 150f else 125f, carpetMid, true)
                        band(grey.first, grey.second, if (connN) 0f else 33f, if (connS) 150f else 117f, carpetGrey, true)
                    }
                    if (!connE) {
                        band(125f, 129f, if (connN) 0f else 21f, if (connS) 150f else 129f, carpetDark, true)
                        band(117f, 125f, if (connN) 0f else 25f, if (connS) 150f else 125f, carpetMid, true)
                        band(113f, 117f, if (connN) 0f else 33f, if (connS) 150f else 117f, carpetGrey, true)
                    }
                    if (!connN) {
                        band(dark.first, dark.second, if (connW) 0f else 21f, if (connE) 150f else 129f, carpetDark, false)
                        band(mid.first, mid.second, if (connW) 0f else 25f, if (connE) 150f else 125f, carpetMid, false)
                        band(grey.first, grey.second, if (connW) 0f else 33f, if (connE) 150f else 117f, carpetGrey, false)
                    }
                    if (!connS) {
                        band(125f, 129f, if (connW) 0f else 21f, if (connE) 150f else 129f, carpetDark, false)
                        band(117f, 125f, if (connW) 0f else 25f, if (connE) 150f else 125f, carpetMid, false)
                        band(113f, 117f, if (connW) 0f else 33f, if (connE) 150f else 117f, carpetGrey, false)
                    }
                }
            }

            // Mehrzellen-Objekte: ein Modell über alle zusammenhängenden Zellen.
            // Bett: horizontale Gruppe = Sprite „nach rechts", vertikale = gedrehtes
            // Modell „nach unten". Alle anderen Typen (Tisch …) haben ein
            // Modell, das bei angrenzenden Zellen verbunden wird.
            for (g in multiGroups) {
                if (g.type == MurdokuObject.CARPET.ordinal + 1) continue
                val bmps = multiBitmaps[g.type] ?: continue
                val rowRange = g.rows(n)
                val colRange = g.cols(n)
                val x0 = colRange.first * cell
                val y0 = rowRange.first * cell
                val w = (colRange.last - colRange.first + 1) * cell
                val h = (rowRange.last - rowRange.first + 1) * cell
                val vertical = (rowRange.count()) > (colRange.count())
                val bmp = if (vertical) bmps.second else bmps.first
                val inset = 0.05f
                drawImage(
                    bmp,
                    dstOffset = IntOffset((x0 + w * inset).toInt(), (y0 + h * inset).toInt()),
                    dstSize = IntSize((w * (1 - 2 * inset)).toInt(), (h * (1 - 2 * inset)).toInt()),
                    colorFilter = state.objectColors[g.type]?.first
                        ?.let { ColorFilter.tint(Color(it.toInt() or 0xFF000000.toInt()), BlendMode.SrcIn) }
                )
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
                            suppressObjectSprite = i in multiCells,
                            objectTint = state.objectColors[state.objectAt(i)]?.first,
                            regionLabel = regionAnchors.entries.firstOrNull { it.value == i }?.key
                                ?.takeIf { it in regionLabels.indices }?.let { regionLabels[it] },
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                    }
                }
            }
        }

        // Ebene 3: Gitterlinien – wie das Original: dünne dunkle Tinte pro Feld,
        // schwarze Linien an Gebietsgrenzen und am Rand (theme-unabhängig)
        Canvas(Modifier.fillMaxSize()) {
            val thin = 1.dp.toPx()
            val thick = 4.dp.toPx()      // Gebietsgrenzen
            val frameW = 5.dp.toPx()     // Außenrahmen am dicksten
            val cell = size.width / n
            val ink = Color(0xFF3A3A3A)
            val frame = Color(0xFF111111)

            for (k in 1 until n) {
                val pos = k * cell
                drawLine(ink, Offset(pos, 0f), Offset(pos, size.height), strokeWidth = thin)
                drawLine(ink, Offset(0f, pos), Offset(size.width, pos), strokeWidth = thin)
            }

            for (i in 0 until n * n) {
                val r = i / n
                val c = i % n
                fun differentRegion(rr: Int, cc: Int) =
                    rr in 0 until n && cc in 0 until n && state.regions[rr * n + cc] != state.regions[i]
                if (differentRegion(r, c + 1)) {
                    val x = (c + 1) * cell
                    drawLine(frame, Offset(x, r * cell), Offset(x, (r + 1) * cell), strokeWidth = thick)
                }
                if (differentRegion(r + 1, c)) {
                    val y = (r + 1) * cell
                    drawLine(frame, Offset(c * cell, y), Offset((c + 1) * cell, y), strokeWidth = thick)
                }
            }
            // Außenrahmen als voll ausgefüllte Balken an allen vier Kanten –
            // so fehlen im Gegensatz zu Linien keine Pixel an den Ecken/Kanten.
            drawRect(frame, Offset(0f, 0f), Size(size.width, frameW))
            drawRect(frame, Offset(0f, size.height - frameW), Size(size.width, frameW))
            drawRect(frame, Offset(0f, 0f), Size(frameW, size.height))
            drawRect(frame, Offset(size.width - frameW, 0f), Size(frameW, size.height))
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
    suppressObjectSprite: Boolean,
    objectTint: Long?,
    regionLabel: String?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MurdokuPalette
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
        // Bei Mehrzellen-Objekten zeichnet das Board ein Sprite über alle Zellen –
        // die Zelle selbst zeichnet dann kein Ein-Zellen-Sprite mehr.
        if (objectType != 0 && !suppressObjectSprite) {
            Image(
                painter = painterResource(MurdokuObject.entries[objectType - 1].drawableRes),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.88f),
                contentScale = ContentScale.Fit,
                colorFilter = objectTint
                    ?.let { ColorFilter.tint(Color(it.toInt() or 0xFF000000.toInt()), BlendMode.SrcIn) }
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
