package de.example.sudoku.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.InvestigationHelp
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.VOID_REGION
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Murdoku-Brett: width×height Felder (rechteckig, E2), Räume mit Boden-Textur, Tönung und Namen, Möbel-Objekte
 * auf blockierten Feldern, begehbare Objekte, das Opfer-Feld ist markiert,
 * Personen werden als Buchstaben animiert platziert, ✕-Markierungen der ausgewählten
 *
 * Debug-Ansicht ([debugStep] >= 0): 0 = nur Grid, 1 = zusätzlich Hintergrund,
 * k >= 2 = zusätzlich die ersten (k-1) Objekt-Ebenen in Zeichenreihenfolge.
 * -1 (Default) zeichnet alles wie bisher.
 */
@Composable
internal fun MurdokuBoard(
    state: MurdokuState,
    showErrors: Boolean,
    onSelect: (Int) -> Unit,
    onLongSelect: ((Int) -> Unit)? = null,
    regionLabels: List<String> = emptyList(),
    debugStep: Int = -1,
    /** Personen mit verletztem Hinweis laut letzter "Hinweise prüfen"-Prüfung (Ring-Markierung). */
    violatedPersons: Set<Int> = emptySet(),
    /**
     * Zellen des aktiven Hinweises (Referenz: hintHL, schwarz über der blauen Auswahl).
     * Schon erledigte Zellen (gekreuzt/besetzt) werden mit HIGHLIGHT_DIM abgeblendet.
     */
    hintCells: Set<Int> = emptySet(),
    /**
     * Kandidaten-Highlight des ausgewählten Verdächtigen (Referenz: blaue Auswahl,
     * secondary layer UNTER dem schwarzen Hint; Referenz CANDIDATE_BLUE).
     */
    selectionCells: Set<Int> = emptySet(),
    /** Reduced-Help-Marken (Referenz helpMarks.ts): gestrichelte Konturen/Ringe, negiert rot. */
    helpMarks: InvestigationHelp.HelpMarks? = null,
    modifier: Modifier = Modifier
) {
    val colors = MurdokuPalette
    // Rechteckige Bretter (E2): w Spalten, h Zeilen; size bleibt der Personen-Maßstab.
    val w = state.width
    val h = state.height
    if (w == 0 || h == 0) return

    val context = LocalContext.current
    // Bitmap-Laden: lazy + gecacht (SpriteCache) auf Dispatchers.Default. Pro Level werden nur
    // die wirklich benötigten Sprites dekodiert (Frames/Typen aus dem Level), nicht alle ~185.
    // Bis ein Block geladen ist, bleiben Listen/Maps leer – die Draw-Sites behandeln fehlende
    // Bitmaps als "noch nicht geladen" (continue / null) und zeichnen dann eben noch nichts.
    var textureBitmaps by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var carpetBmps by remember { mutableStateOf<List<ImageBitmap?>>(emptyList()) }
    var tableBmps by remember { mutableStateOf<List<ImageBitmap?>>(emptyList()) }
    var tableFallbackBmp by remember { mutableStateOf<ImageBitmap?>(null) }
    var multiBitmaps by remember { mutableStateOf<Map<Int, Pair<ImageBitmap, ImageBitmap>>>(emptyMap()) }
    var multiBackgroundBmps by remember { mutableStateOf<Map<Int, Pair<ImageBitmap, ImageBitmap>>>(emptyMap()) }
    var objectBackgroundBmps by remember { mutableStateOf<Map<Int, ImageBitmap>>(emptyMap()) }
    var objectBmps by remember { mutableStateOf<Map<Int, ImageBitmap>>(emptyMap()) }
    // X-Markierung: eine einzelne kleine PNG, synchron über den Cache (1 ms, danach gecacht).
    val xBmp = remember(context) { SpriteCache.load(context, R.drawable.obj_x, null) }

    LaunchedEffect(context, state.objects, state.ground, state.carpetFrames, state.objectFrames, state.objectColors) {
        val s = state
        val carpetFramesUsed = s.carpetFrames.filter { it in carpetTileDrawables.indices }.toSet()
        val tableFramesUsed = s.objectFrames.filter { it in tableTileDrawables.indices }.toSet()
        val carpetColor = s.objectColors[MurdokuObject.CARPET.ordinal + 1]?.second
        val tableColor = s.objectColors[MurdokuObject.TABLE.ordinal + 1]?.first
        val typesUsed = s.objects.filter { it != 0 }.toSet()
        withContext(Dispatchers.Default) {
            textureBitmaps = regionTextures.map { SpriteCache.load(context, it, null) }
            carpetBmps = carpetTileDrawables.mapIndexed { idx, res ->
                if (idx in carpetFramesUsed) SpriteCache.load(context, res, carpetColor) else null
            }
            tableBmps = tableTileDrawables.mapIndexed { idx, res ->
                if (idx in tableFramesUsed) SpriteCache.load(context, res, tableColor) else null
            }
            tableFallbackBmp = SpriteCache.load(context, tableFallbackDrawable, tableColor)
            multiBitmaps = murdokuMultiGroups(s)
                .filter { it.type != MurdokuObject.CARPET.ordinal + 1 }
                .map { it.type }.distinct().associateWith { type ->
                    if (type == MurdokuObject.BED.ordinal + 1) {
                        val c = s.objectColors[type]?.first
                        SpriteCache.load(context, R.drawable.obj_bed, c) to
                            SpriteCache.load(context, R.drawable.obj_bed_top, c)
                    } else if (type == MurdokuObject.BED_TOP.ordinal + 1) {
                        // Bett "nach unten": beide Orientierungen nutzen obj_bed_top
                        val c = s.objectColors[type]?.first
                        SpriteCache.load(context, R.drawable.obj_bed_top, c) to
                            SpriteCache.load(context, R.drawable.obj_bed_top, c)
                    } else if (type == MurdokuObject.CAR.ordinal + 1) {
                        val c = s.objectColors[type]?.first
                        SpriteCache.load(context, R.drawable.obj_car, c) to
                            SpriteCache.load(context, R.drawable.obj_car_reverse, c)
                    } else {
                        val c = s.objectColors[type]?.first
                        val bmp = SpriteCache.load(context, MurdokuObject.entries[type - 1].drawableRes, c)
                        bmp to bmp
                    }
                }
            multiBackgroundBmps = multiObjectBackgrounds.filterKeys { it in typesUsed }.mapValues { (type, resPair) ->
                val c = s.objectColors[type]?.second
                SpriteCache.load(context, resPair.first, c) to SpriteCache.load(context, resPair.second, c)
            }
            objectBackgroundBmps = singleObjectBackgrounds.filterKeys { it in typesUsed }.mapValues { (type, res) ->
                SpriteCache.load(context, res, s.objectColors[type]?.second)
            }
            objectBmps = s.objectColors.mapValues { (type, pair) ->
                SpriteCache.load(context, MurdokuObject.entries[type - 1].drawableRes, pair.first)
            }
        }
    }

    // Mehrzellen-Objekte: Gruppen bilden, Ein-Zellen-Objekte wie bisher in der Zelle lassen.
    // Typen mit maxCells == 1 (Sessel, Pflanzen, Boxen …) werden nie verbunden –
    // zwei nebeneinanderstehende Sessel bleiben zwei einzelne Sessel.
    // Teppiche sind besonders: Sie werden immer prozedural als zusammenhängender
    // Teppich gezeichnet (auch einzeln), siehe Draw-Schleife.
    val multiGroups = remember(state.objects, state.ground, w) { murdokuMultiGroups(state) }
    val multiCells = remember(multiGroups) { multiGroups.flatMap { it.cells }.toSet() }
    // Debug-Ansicht: sichtbare Objekt-Ebenen in Zeichenreihenfolge.
    val layers = remember(state.objects, state.ground, w) { murdokuObjectLayers(state) }
    val visibleObjectCount = if (debugStep < 0) layers.size else (debugStep - 1).coerceIn(0, layers.size)
    val visibleMultiGroups = remember(layers, visibleObjectCount) {
        layers.take(visibleObjectCount).filterIsInstance<ObjectLayer.Multi>().map { it.group }.toSet()
    }
    val visibleSingleCells = remember(layers, visibleObjectCount) {
        layers.take(visibleObjectCount).filterIsInstance<ObjectLayer.Single>().map { it.cell }.toSet()
    }
    val visibleMultiBackgrounds = remember(layers, visibleObjectCount) {
        layers.take(visibleObjectCount).filterIsInstance<ObjectLayer.MultiBackground>().map { it.group }.toSet()
    }
    val visibleBackgrounds = remember(layers, visibleObjectCount) {
        layers.take(visibleObjectCount).filterIsInstance<ObjectLayer.Background>().map { it.cell }.toSet()
    }

    val selectedPerson = state.values.getOrElse(state.selectedCell) { 0 }
    // selectedCell = -1 (nichts gewählt): keine Zeile/Spalte hervorheben
    val selRow = if (state.selectedCell >= 0) state.selectedCell / w else -1
    val selCol = if (state.selectedCell >= 0) state.selectedCell % w else -1
    val regionLabelBounds = remember(state.regions, w, h) { regionBoundsOf(state.regions, w, h) }
    // X-Markierungen (Referenz crosses): automatisch gezogen – Zellen in derselben
    // Zeile oder Spalte wie eine platzierte Person – plus die manuell per ✕
    // ausgeschlossenen Zellen. Wie im Original groß schwarz, NICHT im selben Gebiet.
    val xMarkedCells = remember(state.values, state.marks, w) {
        val marked = HashSet<Int>()
        for (i in state.values.indices) {
            if (state.values[i] == 0) continue
            val r = i / w; val c = i % w
            for (j in state.values.indices) {
                if (j != i && (j / w == r || j % w == c)) marked.add(j)
            }
        }
        val fullMask = MurdokuRules.crossMask(state.size)
        for (i in state.marks.indices) {
            if (state.marks[i] == fullMask) marked.add(i)
        }
        marked
    }
    // Pop-Animation der X-Ebene: bei jeder Änderung der X-Menge 0 -> 1 federn.
    val xPop = remember { Animatable(0f) }
    LaunchedEffect(xMarkedCells) {
        xPop.snapTo(0f)
        xPop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }

    Box(
        modifier.fillMaxWidth().aspectRatio(w.toFloat() / h)
            .background(colors.boardBackground)
    ) {
        // Ebene 1 (unten): Raum-Texturen + Tönung.
        // Bei JSON-Importen stammen Textur und Farbe pro Raum aus dem Level
        // (regionFloorTypes / regionFillColors), sonst gilt das Standard-Mapping.
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / w
            if (debugStep != 0) for (i in 0 until w * h) {
                val r = i / w
                val c = i % w
                val x = c * cell
                val y = r * cell
                val region = state.regions[i]
                // Texturen können asynchron noch nicht geladen sein (leere Liste) –
                // dann nur die einfarbige Fläche zeichnen, Textur folgt per Recomposition.
                val tex = textureBitmaps.takeIf { it.isNotEmpty() }?.let { texList ->
                    val rawFloorType = state.regionFloorTypes.getOrNull(region)
                        ?.takeIf { it >= 0 }
                        ?: (region % texList.size)
                    texList.getOrNull(textureIndexForFloorType(rawFloorType).mod(texList.size))
                }
                // Zweifarbige Maske: deckende (helle) Maskenanteile nehmen die Textur-Musterfarbe
                // (room_texture_color) an, transparente/dunkle Anteile zeigen die Basisfarbe
                // (room_color_0) – immer genau 2 Farben. room_color_0/room_color_1 sind oft identisch,
                // daher hat room_texture_color Vorrang; ohne diese faerbt room_color_1 die Maske.
                val customFill = state.regionTextureColors.getOrNull(region)?.takeIf { it >= 0 }
                    ?: state.regionEdgeColors.getOrNull(region)?.takeIf { it >= 0 }
                val fill = customFill?.let { // Alpha aus room_color_sat respektieren; 0 (alte Daten/reines RGB) = voll deckend
                    Color(if (it ushr 24 != 0L) it.toInt() else it.toInt() or 0xFF000000.toInt()) }
                    ?: regionTints[region % regionTints.size]
                val customEdge = state.regionFillColors.getOrNull(region)?.takeIf { it >= 0 }
                val edge = customEdge?.let { // Alpha aus room_color_sat respektieren; 0 (alte Daten/reines RGB) = voll deckend
                    Color(if (it ushr 24 != 0L) it.toInt() else it.toInt() or 0xFF000000.toInt()) }
                    ?: fill.copy(
                        red = fill.red * 0.55f,
                        green = fill.green * 0.55f,
                        blue = fill.blue * 0.55f
                    )
                drawRect(edge, Offset(x, y), Size(cell, cell))
                if (tex != null) drawImage(
                    tex,
                    dstOffset = IntOffset(x.toInt(), y.toInt()),
                    dstSize = IntSize(cell.toInt(), cell.toInt()),
                    colorFilter = ColorFilter.tint(fill, BlendMode.SrcIn)
                )
            }

            // Teppiche: pro Zelle eine Kachel (obj_carpet_tile01..49), Frame = Index.
            // Bei mehreren Teppich-Zellen zeichnet jede Zelle ihre Kante/Ecke -> durchgehender Teppich.
            // Unbekannter Frame (-1) -> keine Kachel (kein Fallback auf eine andere Kachel).
            for (g in multiGroups) {
                if (g.type != MurdokuObject.CARPET.ordinal + 1) continue
                if (g !in visibleMultiGroups) continue
                for (i in g.cells) {
                    if (state.isVoid(i)) continue
                    val frame = state.carpetFrames.getOrNull(i) ?: -1
                    val bmp = carpetBmps.getOrNull(frame) ?: continue
                    val cx = (i % w) * cell
                    val cy = (i / w) * cell
                    drawImage(
                        bmp,
                        dstOffset = IntOffset(cx.toInt(), cy.toInt()),
                        dstSize = IntSize(cell.toInt(), cell.toInt())
                    )
                }
            }

        }

        // Ebene 2: Gitterlinien – wie das Original: dünne dunkle Tinte pro Feld,
        // schwarze Linien an Gebietsgrenzen und am Rand (theme-unabhängig).
        // Liegen UNTER den Objekten: Objekte sind Vordergrund und überdecken die feinen Linien.
        Canvas(Modifier.fillMaxSize()) {
            val thin = 3.dp.toPx()
            val thick = 5.dp.toPx()      // Gebietsgrenzen
            val frameW = 6.dp.toPx()     // Außenrahmen am dicksten
            val cell = size.width / w
            val ink = Color(0xFF3A3A3A)
            val frame = Color(0xFF111111)

            // Zell-Hervorhebungen (Auswahl/Opfer) – unter den Gitterlinien und
            // unter den Vordergrund-Objekten, damit z. B. das Bett nicht blau übermalt wird.
            if (debugStep < 0) {
                for (i in 0 until w * h) {
                    if (state.isVoid(i)) continue
                    val person = state.values[i]
                    val bg = when {
                        i == state.victimCell -> colors.victimCell
                        i == state.selectedCell -> colors.cellSelected.copy(alpha = 0.6f)
                        person != 0 && person == selectedPerson -> colors.cellSameNumber.copy(alpha = 0.55f)
                        i / w == selRow || i % w == selCol -> colors.cellRelated.copy(alpha = 0.45f)
                        else -> continue
                    }
                    drawRect(bg, Offset((i % w) * cell, (i / w) * cell), Size(cell, cell))
                }
                // Kandidaten-Highlight des Ausgewählten (Referenz: secondary layer,
                // CANDIDATE_BLUE wash rgba(58,99,217,0.26) + blauer Ring mit weißer
                // Innenlinie; HIGHLIGHT_DIM wenn die Person schon platziert ist).
                if (selectionCells.isNotEmpty()) {
                    val selWash = Color(58f / 255f, 99f / 255f, 217f / 255f, 0.26f)
                    val selRing = Color(0xFF3A63D9)
                    val selPlaced = state.values.contains(state.selectedPerson)
                    val selAlpha = if (selPlaced) 0.7f else 1f
                    val ringW = cell * 0.07f
                    val whiteW = (cell * 0.018f).coerceAtLeast(1f)
                    for (i in selectionCells) {
                        val x = (i % w) * cell
                        val y = (i / w) * cell
                        val ruledOut = i in xMarkedCells || state.values[i] != 0
                        val a = selAlpha * if (ruledOut) 0.7f else 1f
                        drawRect(selWash.copy(alpha = selWash.alpha * a), Offset(x, y), Size(cell, cell))
                        drawRect(
                            selRing.copy(alpha = a), Offset(x + ringW / 2, y + ringW / 2),
                            Size(cell - ringW, cell - ringW),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = ringW)
                        )
                        drawRect(
                            Color.White.copy(alpha = a), Offset(x + ringW, y + ringW),
                            Size(cell - 2 * ringW, cell - 2 * ringW),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = whiteW)
                        )
                    }
                }
                // Reduced-Help (Kommissar): Referenzen der Clues als gestrichelte
                // Konturen/Ringe (Referenz helpMarks.ts, blau; negiert REF_RED).
                helpMarks?.let { hm ->
                    if (!hm.isEmpty()) {
                        val blue = Color(0xFF3A63D9)
                        val red = Color(0xFFCF463C)
                        val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(cell * 0.08f, cell * 0.06f))
                        val markW = (cell * 0.045f).coerceAtLeast(2f)
                        fun traceBoundary(cells: Set<Int>, color: Color) {
                            for (i in cells) {
                                val r = i / w; val c = i % w
                                val x = c * cell; val y = r * cell
                                fun side(nb: Int, draw: () -> Unit) {
                                    if (nb !in cells) draw()
                                }
                                side(if (c > 0) i - 1 else -1) { drawLine(color, Offset(x, y), Offset(x, y + cell), strokeWidth = markW, pathEffect = dash) }
                                side(if (c < w - 1) i + 1 else -1) { drawLine(color, Offset(x + cell, y), Offset(x + cell, y + cell), strokeWidth = markW, pathEffect = dash) }
                                side(if (r > 0) i - w else -1) { drawLine(color, Offset(x, y), Offset(x + cell, y), strokeWidth = markW, pathEffect = dash) }
                                side(if (r < h - 1) i + w else -1) { drawLine(color, Offset(x, y + cell), Offset(x + cell, y + cell), strokeWidth = markW, pathEffect = dash) }
                            }
                        }
                        fun ringCells(cells: Set<Int>, color: Color) {
                            val pad = cell * 0.1f
                            for (i in cells) {
                                drawRect(
                                    color, Offset((i % w) * cell + pad, (i / w) * cell + pad),
                                    Size(cell - 2 * pad, cell - 2 * pad),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = markW, pathEffect = dash)
                                )
                            }
                        }
                        for (a in hm.areas) traceBoundary(a.cells, if (a.neg) red else blue)
                        for (room in hm.rooms) traceBoundary((0 until w * h).filter { state.regions[it] == room }.toSet(), blue)
                        for (room in hm.redRooms) traceBoundary((0 until w * h).filter { state.regions[it] == room }.toSet(), red)
                        ringCells(hm.ring, blue)
                        ringCells(hm.redRing, red)
                        // Fenster/Türen leuchten auf (Referenz: windows/doors symbols)
                        if (hm.windows) ringCells((0 until w * h).filter { state.windows.getOrElse(it) { false } }.toSet(), blue)
                        if (hm.doors) ringCells((0 until w * h).filter { state.doors.getOrElse(it) { false } }.toSet(), blue)
                        if (hm.redWindows) ringCells((0 until w * h).filter { state.windows.getOrElse(it) { false } }.toSet(), red)
                        if (hm.redDoors) ringCells((0 until w * h).filter { state.doors.getOrElse(it) { false } }.toSet(), red)
                    }
                }
                // Aktiver Hinweis (Referenz: primary highlight, HINT_BLACK) – über der
                // Auswahl-Ebene, wash rgba(0,0,0,0.16) + schwarzer Ring; bereits
                // ausgeschlossene/besetzte Zellen werden mit HIGHLIGHT_DIM 0.7 gezeichnet.
                if (hintCells.isNotEmpty()) {
                    val wash = Color(0f, 0f, 0f, 0.16f)
                    val ring = Color(0xFF000000)
                    val ringW = cell * 0.05f
                    for (i in hintCells) {
                        val ruledOut = i in xMarkedCells || state.values[i] != 0
                        val alpha = if (ruledOut) 0.7f else 1f
                        val x = (i % w) * cell
                        val y = (i / w) * cell
                        drawRect(wash.copy(alpha = wash.alpha * alpha), Offset(x, y), Size(cell, cell))
                        drawRect(
                            ring.copy(alpha = alpha), Offset(x, y), Size(cell, cell),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = ringW)
                        )
                    }
                }
            }

            // Dünnes Innen-Grid (Referenz boardRender): nur zwischen Zellen
            // desselben Raums – Void-Zellen (leeres Außen) bekommen kein Grid.
            for (i in 0 until w * h) {
                if (state.isVoid(i)) continue
                val r = i / w
                val c = i % w
                if (c + 1 < w && !state.isVoid(i + 1) && state.regions[i + 1] == state.regions[i]) {
                    val x = (c + 1) * cell
                    drawLine(ink, Offset(x, r * cell), Offset(x, (r + 1) * cell), strokeWidth = thin)
                }
                if (r + 1 < h && !state.isVoid(i + w) && state.regions[i + w] == state.regions[i]) {
                    val y = (r + 1) * cell
                    drawLine(ink, Offset(c * cell, y), Offset((c + 1) * cell, y), strokeWidth = thin)
                }
            }

            // Dicke Wände an Gebietsgrenzen (Referenz: andere Raum-ID, inkl. Void).
            for (i in 0 until w * h) {
                val r = i / w
                val c = i % w
                fun differentRegion(rr: Int, cc: Int) =
                    rr in 0 until h && cc in 0 until w && state.regions[rr * w + cc] != state.regions[i]
                if (differentRegion(r, c + 1)) {
                    val x = (c + 1) * cell
                    drawLine(frame, Offset(x, r * cell), Offset(x, (r + 1) * cell), strokeWidth = thick)
                }
                if (differentRegion(r + 1, c)) {
                    val y = (r + 1) * cell
                    drawLine(frame, Offset(c * cell, y), Offset((c + 1) * cell, y), strokeWidth = thick)
                }
            }
            // Außenrahmen (Referenz): nur entlang der Kanten, deren Randzelle ein
            // Raum ist – Void-Zellen werden nicht umrandet („das Haus schwebt“).
            for (c in 0 until w) {
                if (!state.isVoid(c)) drawRect(frame, Offset(c * cell, 0f), Size(cell, frameW))
                if (!state.isVoid((h - 1) * w + c)) drawRect(frame, Offset(c * cell, size.height - frameW), Size(cell, frameW))
            }
            for (r in 0 until h) {
                if (!state.isVoid(r * w)) drawRect(frame, Offset(0f, r * cell), Size(frameW, cell))
                if (!state.isVoid(r * w + w - 1)) drawRect(frame, Offset(size.width - frameW, r * cell), Size(frameW, cell))
            }
        }

        // Ebene 3: Mehrzellen-Objekte im Vordergrund – über den feinen Trennlinien.
        // Ein Modell über alle zusammenhängenden Zellen (Tisch wird pro Zelle gekachelt, s. oben).
        // Bett: horizontale Gruppe = Sprite „nach rechts", vertikale = gedrehtes
        // Modell „nach unten".
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / w
            // X-Marken (PNG obj_x.png) in Zeile/Spalte einer platzierten Person.
            // Hier nur die Zellen NICHT begehbarer Mehrzellen-Objekte (z. B. Tisch), damit
            // das X UNTER dem Objektsprite liegt; alle anderen X zeichnen die Zellen selbst
            // (Ebene 4) ÜBER begehbaren Objekten (Bett, Stuhl) bzw. leerem Boden.
            if (debugStep < 0) {
                val scale = xPop.value
                for (i in xMarkedCells) {
                    val t = state.objectAt(i)
                    if (i !in multiCells || t == 0 || MurdokuObject.entries[t - 1].walkable) continue
                    val side = cell * 0.64f * scale
                    val dx = (i % w) * cell + (cell - side) / 2f
                    val dy = (i / w) * cell + (cell - side) / 2f
                    drawImage(
                        xBmp,
                        dstOffset = IntOffset(dx.toInt(), dy.toInt()),
                        dstSize = IntSize(side.toInt(), side.toInt())
                    )
                }
            }
            // Tische: pro Zelle die Kachel zu ihrem room_objects_frame (obj_table_tile01..49),
            // kein Stretch über die Gruppe. Zellen ohne gültigen Frame -> einfacher Tisch (Fallback).
            for (g in multiGroups) {
                if (g.type != MurdokuObject.TABLE.ordinal + 1) continue
                if (g !in visibleMultiGroups) continue
                for (i in g.cells) {
                    if (state.isVoid(i)) continue
                    val frame = state.objectFrames.getOrNull(i) ?: -1
                    val bmp = tableBmps.getOrNull(frame) ?: tableFallbackBmp ?: continue
                    val cx = (i % w) * cell
                    val cy = (i / w) * cell
                    drawImage(
                        bmp,
                        dstOffset = IntOffset(cx.toInt(), cy.toInt()),
                        dstSize = IntSize(cell.toInt(), cell.toInt())
                    )
                }
            }
            for (g in multiGroups) {
                if (g.type == MurdokuObject.CARPET.ordinal + 1) continue
                if (g.type == MurdokuObject.TABLE.ordinal + 1) continue
                val showBase = g in visibleMultiGroups
                val showBg = g.type in multiObjectBackgrounds && g in visibleMultiBackgrounds
                if (!showBase && !showBg) continue
                val bmps = if (showBase) multiBitmaps[g.type] else null
                val rowRange = g.rows(w)
                val colRange = g.cols(w)
                val x0 = colRange.first * cell
                val y0 = rowRange.first * cell
                val w = (colRange.last - colRange.first + 1) * cell
                val h = (rowRange.last - rowRange.first + 1) * cell
                val vertical = (rowRange.count()) > (colRange.count()) || g.type == MurdokuObject.BED_TOP.ordinal + 1
                val inset = 0.05f
                val dstOffset = IntOffset((x0 + w * inset).toInt(), (y0 + h * inset).toInt())
                val dstSize = IntSize((w * (1 - 2 * inset)).toInt(), (h * (1 - 2 * inset)).toInt())
                // Zuerst das Basis-Sprite (gefärbt).
                if (showBase && bmps != null) {
                    val bmp = if (vertical) bmps.second else bmps.first
                    drawImage(bmp, dstOffset = dstOffset, dstSize = dstSize)
                }
                // Danach die _02-Ebene darüber – mit dunkler Objektfarbe gefärbt.
                if (showBg) {
                    val bgPair = multiBackgroundBmps[g.type]
                    if (bgPair != null) {
                        val bg = if (vertical) bgPair.second else bgPair.first
                        drawImage(bg, dstOffset = dstOffset, dstSize = dstSize)
                    }
                }
            }
        }

        // Ebene 4: Zellen mit Ein-Zellen-Objekten, Personen und Markierungen
        Column(Modifier.fillMaxSize()) {
            for (r in 0 until h) {
                Row(Modifier.weight(1f)) {
                    for (c in 0 until w) {
                        val i = r * w + c
                        val person = state.values[i]
                        val given = state.givens.getOrElse(i) { 0 } != 0
                        val isVictim = i == state.victimCell
                        val wrong = !given && person != 0 &&
                            (i in state.conflicts ||
                                (showErrors && state.hasSolution && state.isSolutionMismatch(i, person)))

                        val dbg = debugStep >= 0
                        val showSingleObject = !dbg || i in visibleSingleCells
                        val showBackground = !dbg || i in visibleBackgrounds
                        MurdokuCell(
                            index = i,
                            size = w,
                            isVoid = state.isVoid(i),
                            person = if (dbg) 0 else person,
                            isGiven = given,
                            isVictim = isVictim && !dbg,
                            victimPerson = state.victimPerson,
                            objectType = if (showSingleObject) state.objectAt(i) else 0,
                            isWrong = wrong && !dbg,
                            clueViolated = !dbg && person != 0 && person in violatedPersons,
                            selectedPerson = state.selectedPerson,
                            markedForSelected = !dbg && state.isMarked(i, state.selectedPerson),
                            hasAnyMark = !dbg && state.marks.getOrElse(i) { 0 } != 0,
                            noteMask = if (dbg) 0 else state.notes.getOrElse(i) { 0 },
                            suppressObjectSprite = i in multiCells,
                            objectBmp = if (showSingleObject) objectBmps[state.objectAt(i)] else null,
                            objectBackgroundBmp = if (showBackground) objectBackgroundBmps[state.objectAt(i)] else null,
                            showX = !dbg && i in xMarkedCells && run {
                                val t = state.objectAt(i)
                                !(i in multiCells && t != 0 && !MurdokuObject.entries[t - 1].walkable)
                            },
                            xBmp = xBmp,
                            xScale = xPop.value,
                            onSelect = onSelect,
                            onLongSelect = onLongSelect,
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                    }
                }
            }
        }

        // Ebene 5 (Vordergrund): Gebiets-Namen wie im Original – fett, weiß mit dunkler Kontur,
        // kleiner, über allen Objekten. Position aus JSON (room_name_xpos/ypos, normiert), sonst
        // zentriert am UNTEREN Rand des Gebiets.
        if (debugStep < 0) Canvas(Modifier.fillMaxSize()) {
            val outline = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                style = android.graphics.Paint.Style.STROKE
                color = 0xCC000000.toInt()
            }
            val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                style = android.graphics.Paint.Style.FILL
                color = 0xFFFFFFFF.toInt()
            }
            for (region in regionLabels.indices) {
                val label = regionLabels[region].takeIf { it.isNotBlank() } ?: continue
                val pos = state.roomLabelPositions[region]
                val b = regionLabelBounds[region]
                val (cx, cy, textSize) = when {
                    pos != null -> Triple(
                        pos.first * size.width,
                        pos.second * size.height + minOf(size.width / (0.62f * label.length), size.height / 14f).coerceIn(8f, 48f) * 0.35f,
                        minOf(size.width / (0.62f * label.length), size.height / 14f).coerceIn(8f, 48f)
                    )
                    b != null -> {
                        val boxW = (b[2] - b[0]) * size.width
                        val boxH = (b[3] - b[1]) * size.height
                        val ts = minOf(boxH / 5f, boxW / (0.62f * label.length)).coerceIn(8f, 48f)
                        Triple((b[0] + b[2]) / 2f * size.width, b[3] * size.height - ts * 0.2f, ts)
                    }
                    else -> continue
                }
                outline.textSize = textSize
                outline.strokeWidth = textSize * 0.12f
                fillPaint.textSize = textSize
                drawContext.canvas.nativeCanvas.drawText(label, cx, cy, outline)
                drawContext.canvas.nativeCanvas.drawText(label, cx, cy, fillPaint)
            }
        }

    }
}

/** Bounding-Box jedes Gebiets als Anteil des Boards: [x0, y0, x1, y1] in 0..1. */
private fun regionBoundsOf(regions: List<Int>, w: Int, h: Int): Map<Int, FloatArray> {
    val acc = HashMap<Int, IntArray>() // region -> minR, minC, maxR, maxC
    for (i in regions.indices) {
        val r = regions[i]
        if (r == VOID_REGION) continue
        val row = i / w; val col = i % w
        val a = acc.getOrPut(r) { intArrayOf(row, col, row, col) }
        if (row < a[0]) a[0] = row
        if (col < a[1]) a[1] = col
        if (row > a[2]) a[2] = row
        if (col > a[3]) a[3] = col
    }
    return acc.mapValues { (_, a) ->
        floatArrayOf(a[1] / w.toFloat(), a[0] / h.toFloat(), (a[3] + 1) / w.toFloat(), (a[2] + 1) / h.toFloat())
    }
}
