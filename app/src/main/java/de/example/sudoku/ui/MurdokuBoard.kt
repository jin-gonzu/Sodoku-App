package de.example.sudoku.ui

import android.graphics.BitmapFactory
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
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
import kotlinx.coroutines.delay
import de.example.sudoku.R
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.personLabel

/**
 * Boden-Texturen – eines pro Raum, theme-unabhängig immer gleich gezeichnet.
 */
/** Frame-ID (carpet_objects_frame) zu Teppich-Kachel (nur murdoku_obj_carpet_x). Unbekannt/-1 -> keine Kachel, kein Fallback. */
private val carpetFrameTiles = mapOf(
    0 to R.drawable.murdoku_obj_carpet_0,
    1 to R.drawable.murdoku_obj_carpet_1,
    7 to R.drawable.murdoku_obj_carpet_7,
    13 to R.drawable.murdoku_obj_carpet_13,
    43 to R.drawable.murdoku_obj_carpet_43
)

/**
 * Tisch-Kacheln: einzeln, vertikal (oben/unten), horizontal (links/rechts).
 * Bei genau 2 verbundenen Tisch-Zellen wird pro Zelle die passende Kachel gewählt,
 * sonst überall murdoku_obj_table_single.
 */
private val tableTileDrawables = listOf(
    R.drawable.murdoku_obj_table_single,
    R.drawable.murdoku_obj_table_vertical_top,
    R.drawable.murdoku_obj_table_vertical_bottom,
    R.drawable.murdoku_obj_table_horizontal_left,
    R.drawable.murdoku_obj_table_horizontal_right
)

/** Tisch-Kachel für eine Zelle: bei genau 2-Tisch-Gruppe vertikal/horizontal passend, sonst einzeln. */
private fun tableTileFor(cell: Int, group: ObjectGroup, n: Int): Int {
    val cells = group.cells
    if (cells.size != 2) return R.drawable.murdoku_obj_table_single
    val other = if (cells[0] == cell) cells[1] else cells[0]
    return when {
        cell % n == other % n -> // gleiche Spalte -> vertikal; größere Zellnr. = weiter unten
            if (cell > other) R.drawable.murdoku_obj_table_vertical_bottom
            else R.drawable.murdoku_obj_table_vertical_top
        cell / n == other / n -> // gleiche Zeile -> horizontal; größere Zellnr. = weiter rechts
            if (cell > other) R.drawable.murdoku_obj_table_horizontal_right
            else R.drawable.murdoku_obj_table_horizontal_left
        else -> R.drawable.murdoku_obj_table_single
    }
}

/**
 * Hintergrund-Sprites (murdoku_obj_*_background.png) der Objekte – Objekttyp (ordinal+1) → Drawable.
 * Wie bed_background beim Bett liegen sie im Original UNTER dem Basis-Sprite und werden mit der
 * sekundären Objektfarbe (Ebene 1) eingefärbt; das Basis-Sprite darüber mit der hellen Ebene 0.
 */
private val singleObjectBackgrounds = mapOf(
    MurdokuObject.PLANT.ordinal + 1 to R.drawable.murdoku_obj_plant_background,
    MurdokuObject.SHRUB.ordinal + 1 to R.drawable.murdoku_obj_shrub_background,
    MurdokuObject.CHAIR.ordinal + 1 to R.drawable.murdoku_obj_chair_background
)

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
internal data class ObjectGroup(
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

    /** Bounding-Box als Anteil des Boards: [x0, y0, x1, y1] in 0..1. */
    fun bounds(size: Int): FloatArray {
        val rr = rows(size); val cc = cols(size)
        return floatArrayOf(
            cc.first / size.toFloat(), rr.first / size.toFloat(),
            (cc.last + 1) / size.toFloat(), (rr.last + 1) / size.toFloat()
        )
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

/** Mehrzellen-Gruppen des Boards (Teppiche und über mehrere Zellen reichende Objekte). */
internal fun murdokuMultiGroups(state: MurdokuState): List<ObjectGroup> {
    val groups = objectGroups(state.objects, state.size)
    return groups.filter { g ->
        g.type == MurdokuObject.CARPET.ordinal + 1 ||
            (g.cells.size > 1 && MurdokuObject.entries[g.type - 1].maxCells > 1)
    }
}

/** Eine Objekt-Ebene in Zeichenreihenfolge: Teppiche, Mehrzellen-Objekte, Ein-Zellen-Objekte (+ deren Hintergründe). */
internal sealed interface ObjectLayer {
    data class Multi(val group: ObjectGroup) : ObjectLayer
    /** Bett-Hintergrund (murdoku_obj_bed_background.png) – liegt im Original unter dem Bett-Sprite. */
    data class BedBackground(val group: ObjectGroup) : ObjectLayer
    /** Hintergrund eines Ein-Zellen-Objekts (murdoku_obj_*_background.png) – liegt unter dem Basis-Sprite. */
    data class Background(val cell: Int) : ObjectLayer
    data class Single(val cell: Int) : ObjectLayer

    /** Bounding-Box als Anteil des Boards: [x0, y0, x1, y1] in 0..1. */
    fun bounds(size: Int): FloatArray = when (this) {
        is Multi -> group.bounds(size)
        is BedBackground -> group.bounds(size)
        is Single -> {
            val r = cell / size; val c = cell % size
            floatArrayOf(
                c / size.toFloat(), r / size.toFloat(),
                (c + 1) / size.toFloat(), (r + 1) / size.toFloat()
            )
        }
        is Background -> {
            val r = cell / size; val c = cell % size
            floatArrayOf(
                c / size.toFloat(), r / size.toFloat(),
                (c + 1) / size.toFloat(), (r + 1) / size.toFloat()
            )
        }
    }
}

/** Alle Objekt-Ebenen in genau der Reihenfolge, in der das Board sie zeichnet. */
internal fun murdokuObjectLayers(state: MurdokuState): List<ObjectLayer> {
    val multi = murdokuMultiGroups(state)
    val multiCells = multi.flatMap { it.cells }.toSet()
    val n = state.size
    val singles = (0 until n * n).filter { state.objects.getOrElse(it) { 0 } != 0 && it !in multiCells }
    val carpets = multi.filter { it.type == MurdokuObject.CARPET.ordinal + 1 }.map { ObjectLayer.Multi(it) }
    // Das Bett hat zwei Ebenen: zuerst der Hintergrund (bed_background), dann das Basis-Sprite darüber.
    val others = multi.filter { it.type != MurdokuObject.CARPET.ordinal + 1 }.flatMap { g ->
        if (g.type == MurdokuObject.BED.ordinal + 1) listOf(ObjectLayer.BedBackground(g), ObjectLayer.Multi(g))
        else listOf(ObjectLayer.Multi(g))
    }
    // Ein-Zellen-Objekte mit Hintergrund-Sprite (plant_background/shrub_background/chair_background) haben ebenfalls
    // zwei Ebenen: zuerst der Hintergrund, dann das Basis-Sprite darüber – wie beim Bett.
    return carpets + others + singles.flatMap { cell ->
        val type = state.objects.getOrElse(cell) { 0 }
        if (type in singleObjectBackgrounds) listOf(ObjectLayer.Background(cell), ObjectLayer.Single(cell))
        else listOf(ObjectLayer.Single(cell))
    }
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

/** Avatar-/Kartenfarbe eines Suspects (Buchstabe A.. → feste Palette, Opfer = dunkles Rot). */
internal fun personAvatarColor(label: String, isVictim: Boolean): Color {
    val avatarColors = listOf(
        Color(0xFF4C7FB0), // Blau
        Color(0xFF5E9C76), // Grün
        Color(0xFFC05A5A), // Ziegelrot
        Color(0xFF8A6FB0), // Lila
        Color(0xFFB08D57), // Ocker
        Color(0xFF5A9BA8)  // Petrol
    )
    if (isVictim) return Color(0xFF8A2E24)
    return avatarColors[((label.firstOrNull()?.code ?: 0) - 'A'.code).coerceIn(0, avatarColors.size - 1)]
}

/**
 * Murdoku-Brett: n×n Felder, Räume mit Boden-Textur, Tönung und Namen, Möbel-Objekte
 * auf blockierten Feldern, begehbare Objekte, das Opfer-Feld ist markiert,
 * Personen werden als Buchstaben animiert platziert, ✕-Markierungen der ausgewählten
 *
 * Debug-Ansicht ([debugStep] >= 0): 0 = nur Grid, 1 = zusätzlich Hintergrund,
 * k >= 2 = zusätzlich die ersten (k-1) Objekt-Ebenen in Zeichenreihenfolge.
 * -1 (Default) zeichnet alles wie bisher.
 */
@Composable
fun MurdokuBoard(
    state: MurdokuState,
    showErrors: Boolean,
    onSelect: (Int) -> Unit,
    onLongSelect: ((Int) -> Unit)? = null,
    regionLabels: List<String> = emptyList(),
    debugStep: Int = -1,
    modifier: Modifier = Modifier
) {
    val colors = MurdokuPalette
    val n = state.size
    if (n == 0) return

    val context = LocalContext.current
    val carpetBmps = remember(context, state.objectColors) {
        val pair = state.objectColors[MurdokuObject.CARPET.ordinal + 1]
        carpetFrameTiles.mapValues {
            val bmp = BitmapFactory.decodeResource(context.resources, it.value)
            (pair?.let { (_, c1) -> recolorSprite(bmp, c1) } ?: bmp).asImageBitmap()
        }
    }
    val tableBmps = remember(context, state.objectColors) {
        val color = state.objectColors[MurdokuObject.TABLE.ordinal + 1]?.first
        tableTileDrawables.associateWith { res ->
            val bmp = BitmapFactory.decodeResource(context.resources, res)
            (if (color != null) recolorSprite(bmp, color) else bmp).asImageBitmap()
        }
    }
    val textureBitmaps = remember(context) {
        regionTextures.map { BitmapFactory.decodeResource(context.resources, it).asImageBitmap() }
    }

    // Mehrzellen-Objekte: Gruppen bilden, Ein-Zellen-Objekte wie bisher in der Zelle lassen.
    // Typen mit maxCells == 1 (Sessel, Pflanzen, Boxen …) werden nie verbunden –
    // zwei nebeneinanderstehende Sessel bleiben zwei einzelne Sessel.
    // Teppiche sind besonders: Sie werden immer prozedural als zusammenhängender
    // Teppich gezeichnet (auch einzeln), siehe Draw-Schleife.
    val multiGroups = remember(state.objects, n) { murdokuMultiGroups(state) }
    val multiCells = remember(multiGroups) { multiGroups.flatMap { it.cells }.toSet() }
    // Debug-Ansicht: sichtbare Objekt-Ebenen in Zeichenreihenfolge.
    val layers = remember(state.objects, n) { murdokuObjectLayers(state) }
    val visibleObjectCount = if (debugStep < 0) layers.size else (debugStep - 1).coerceIn(0, layers.size)
    val visibleMultiGroups = remember(layers, visibleObjectCount) {
        layers.take(visibleObjectCount).filterIsInstance<ObjectLayer.Multi>().map { it.group }.toSet()
    }
    val visibleSingleCells = remember(layers, visibleObjectCount) {
        layers.take(visibleObjectCount).filterIsInstance<ObjectLayer.Single>().map { it.cell }.toSet()
    }
    val visibleBedBackgrounds = remember(layers, visibleObjectCount) {
        layers.take(visibleObjectCount).filterIsInstance<ObjectLayer.BedBackground>().map { it.group }.toSet()
    }
    val visibleBackgrounds = remember(layers, visibleObjectCount) {
        layers.take(visibleObjectCount).filterIsInstance<ObjectLayer.Background>().map { it.cell }.toSet()
    }
    val multiBitmaps = remember(context, multiGroups, state.objectColors) {
        multiGroups.filter { it.type != MurdokuObject.CARPET.ordinal + 1 }
            .map { it.type }.distinct().associateWith { type ->
            // Nur das Bett ist besonders: Es hat zwei Richtungs-Modelle.
            // murdoku_obj_bed.png ist horizontal (Kopfende links); die vertikale
            // Variante (Kopfende oben) entsteht durch Drehung um 90°.
            if (type == MurdokuObject.BED.ordinal + 1) {
                val horizontalBmp = BitmapFactory.decodeResource(
                    context.resources, R.drawable.murdoku_obj_bed
                )
                val matrix = android.graphics.Matrix().apply { postRotate(90f) }
                val verticalBmp = android.graphics.Bitmap.createBitmap(
                    horizontalBmp, 0, 0, horizontalBmp.width, horizontalBmp.height, matrix, true
                )
                val pair = state.objectColors[type]
                if (pair != null) {
                    // Löcher bleiben transparent, damit der Hintergrund (bed_background) darunter durchscheint.
                    recolorSprite(horizontalBmp, pair.first).asImageBitmap() to
                        recolorSprite(verticalBmp, pair.first).asImageBitmap()
                } else {
                    horizontalBmp.asImageBitmap() to verticalBmp.asImageBitmap()
                }
            } else {
                val src = BitmapFactory.decodeResource(
                    context.resources, MurdokuObject.entries[type - 1].drawableRes
                )
                val tinted = state.objectColors[type]?.let { (c0, _) -> recolorSprite(src, c0) } ?: src
                tinted.asImageBitmap() to tinted.asImageBitmap()
            }
        }
    }

    // Bett-Hintergrund (murdoku_obj_bed_background.png): liegt im Original UNTER dem Bett-Sprite
    // und wird mit der sekundären Objektfarbe (dunkle Ebene) eingefärbt, ohne JSON-Farbe original.
    val bedBackgroundBmps = remember(context, state.objectColors) {
        val base = BitmapFactory.decodeResource(context.resources, R.drawable.murdoku_obj_bed_background)
        val color = state.objectColors[MurdokuObject.BED.ordinal + 1]?.second
        val matrix = android.graphics.Matrix().apply { postRotate(90f) }
        val vertical = android.graphics.Bitmap.createBitmap(
            base, 0, 0, base.width, base.height, matrix, true
        )
        (if (color != null) recolorSprite(base, color) else base).asImageBitmap() to
            (if (color != null) recolorSprite(vertical, color) else vertical).asImageBitmap()
    }

    // Hintergründe der Ein-Zellen-Objekte (murdoku_obj_plant_background/shrub_background/chair_background.png): liegen im
    // Original UNTER dem Basis-Sprite und werden mit der sekundären Objektfarbe eingefärbt (wie
    // bed_background beim Bett), ohne JSON-Farbe original.
    val objectBackgroundBmps = remember(context, state.objectColors) {
        singleObjectBackgrounds.mapValues { (type, res) ->
            val bmp = BitmapFactory.decodeResource(context.resources, res)
            val color = state.objectColors[type]?.second
            (if (color != null) recolorSprite(bmp, color) else bmp).asImageBitmap()
        }
    }

    // Ein-Zellen-Objekte: Bitmap mit Objekt-Farbe (nach Luminanz skaliert), sonst Original.
    val objectBmps = remember(context, state.objectColors) {
        state.objectColors.mapValues { (type, pair) ->
            val src = BitmapFactory.decodeResource(
                context.resources, MurdokuObject.entries[type - 1].drawableRes
            )
            recolorSprite(src, pair.first).asImageBitmap()
        }
    }

    val selectedPerson = state.values.getOrElse(state.selectedCell) { 0 }
    // selectedCell = -1 (nichts gewählt): keine Zeile/Spalte hervorheben
    val selRow = if (state.selectedCell >= 0) state.selectedCell / n else -1
    val selCol = if (state.selectedCell >= 0) state.selectedCell % n else -1
    val regionLabelBounds = remember(state.regions, n) { regionBoundsOf(state.regions, n) }
    // X-Markierungen: Zellen in derselben Zeile oder Spalte wie eine platzierte Person
    // (Person dort ausgeschlossen) – wie im Original groß schwarz, NICHT im selben Gebiet.
    val xMarkedCells = remember(state.values, n) {
        val marked = HashSet<Int>()
        for (i in state.values.indices) {
            if (state.values[i] == 0) continue
            val r = i / n; val c = i % n
            for (j in state.values.indices) {
                if (j != i && (j / n == r || j % n == c)) marked.add(j)
            }
        }
        marked
    }
    // X als PNG (murdoku_obj_x.png), Pop-Animation pro X: beim Erscheinen federt die Größe 0 -> 1 auf.
    val xBmp = remember(context) {
        BitmapFactory.decodeResource(context.resources, R.drawable.murdoku_obj_x).asImageBitmap()
    }
    // Pop-Animation der X-Ebene: bei jeder Änderung der X-Menge 0 -> 1 federn.
    val xPop = remember { Animatable(0f) }
    LaunchedEffect(xMarkedCells) {
        xPop.snapTo(0f)
        xPop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }

    Box(
        modifier.fillMaxWidth().aspectRatio(1f)
            .background(colors.boardBackground)
    ) {
        // Ebene 1 (unten): Raum-Texturen + Tönung.
        // Bei JSON-Importen stammen Textur und Farbe pro Raum aus dem Level
        // (regionFloorTypes / regionFillColors), sonst gilt das Standard-Mapping.
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / n
            if (debugStep != 0) for (i in 0 until n * n) {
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
                drawImage(
                    textureBitmaps[texIndex],
                    dstOffset = IntOffset(x.toInt(), y.toInt()),
                    dstSize = IntSize(cell.toInt(), cell.toInt()),
                    colorFilter = ColorFilter.tint(fill, BlendMode.SrcIn)
                )
            }

            // Teppiche: immer als PNG-Kachel (murdoku_obj_carpet_x), pro Zelle eine Kachel.
            // Unbekannter Frame -> keine Kachel (kein Fallback auf eine andere Kachel).
            for (g in multiGroups) {
                if (g.type != MurdokuObject.CARPET.ordinal + 1) continue
                if (g !in visibleMultiGroups) continue
                for (i in g.cells) {
                    val frame = state.carpetFrames.getOrNull(i) ?: -1
                    val bmp = carpetBmps[frame] ?: continue
                    val cx = (i % n) * cell
                    val cy = (i / n) * cell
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
            val cell = size.width / n
            val ink = Color(0xFF3A3A3A)
            val frame = Color(0xFF111111)

            // Zell-Hervorhebungen (Auswahl/Opfer/Hinweise) – unter den Gitterlinien und
            // unter den Vordergrund-Objekten, damit z. B. das Bett nicht blau übermalt wird.
            if (debugStep < 0) {
                for (i in 0 until n * n) {
                    val person = state.values[i]
                    val bg = when {
                        i == state.victimCell -> colors.victimCell
                        i == state.selectedCell -> colors.cellSelected.copy(alpha = 0.6f)
                        person != 0 && person == selectedPerson -> colors.cellSameNumber.copy(alpha = 0.55f)
                        i / n == selRow || i % n == selCol -> colors.cellRelated.copy(alpha = 0.45f)
                        else -> continue
                    }
                    drawRect(bg, Offset((i % n) * cell, (i / n) * cell), Size(cell, cell))
                }
            }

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

        // Ebene 3: Mehrzellen-Objekte im Vordergrund – über den feinen Trennlinien.
        // Ein Modell über alle zusammenhängenden Zellen (Tisch wird pro Zelle gekachelt, s. oben).
        // Bett: horizontale Gruppe = Sprite „nach rechts", vertikale = gedrehtes
        // Modell „nach unten".
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / n
            // X-Marken (PNG murdoku_obj_x.png) in Zeile/Spalte einer platzierten Person.
            // Hier nur die Zellen NICHT begehbarer Mehrzellen-Objekte (z. B. Tisch), damit
            // das X UNTER dem Objektsprite liegt; alle anderen X zeichnen die Zellen selbst
            // (Ebene 4) ÜBER begehbaren Objekten (Bett, Stuhl) bzw. leerem Boden.
            if (debugStep < 0) {
                val scale = xPop.value
                for (i in xMarkedCells) {
                    val t = state.objectAt(i)
                    if (i !in multiCells || t == 0 || MurdokuObject.entries[t - 1].walkable) continue
                    val side = cell * 0.64f * scale
                    val dx = (i % n) * cell + (cell - side) / 2f
                    val dy = (i / n) * cell + (cell - side) / 2f
                    drawImage(
                        xBmp,
                        dstOffset = IntOffset(dx.toInt(), dy.toInt()),
                        dstSize = IntSize(side.toInt(), side.toInt())
                    )
                }
            }
            // Tische: pro Zelle die passende Kachel (kein Stretch über die Gruppe).
            // Genau 2 verbundene Zellen -> vertikal/horizontal, sonst table_single.
            for (g in multiGroups) {
                if (g.type != MurdokuObject.TABLE.ordinal + 1) continue
                if (g !in visibleMultiGroups) continue
                for (i in g.cells) {
                    val bmp = tableBmps[tableTileFor(i, g, n)] ?: continue
                    val cx = (i % n) * cell
                    val cy = (i / n) * cell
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
                val showBedBg = g.type == MurdokuObject.BED.ordinal + 1 && g in visibleBedBackgrounds
                if (!showBase && !showBedBg) continue
                val bmps = if (showBase) multiBitmaps[g.type] else null
                val rowRange = g.rows(n)
                val colRange = g.cols(n)
                val x0 = colRange.first * cell
                val y0 = rowRange.first * cell
                val w = (colRange.last - colRange.first + 1) * cell
                val h = (rowRange.last - rowRange.first + 1) * cell
                val vertical = (rowRange.count()) > (colRange.count())
                val inset = 0.05f
                val dstOffset = IntOffset((x0 + w * inset).toInt(), (y0 + h * inset).toInt())
                val dstSize = IntSize((w * (1 - 2 * inset)).toInt(), (h * (1 - 2 * inset)).toInt())
                // Bett: zuerst der Hintergrund (bed_background) – mit dunkler Objektfarbe gefärbt.
                if (showBedBg) {
                    val bg = if (vertical) bedBackgroundBmps.second else bedBackgroundBmps.first
                    drawImage(bg, dstOffset = dstOffset, dstSize = dstSize)
                }
                // Basis-Sprite darüber (gefärbt).
                if (showBase && bmps != null) {
                    val bmp = if (vertical) bmps.second else bmps.first
                    drawImage(bmp, dstOffset = dstOffset, dstSize = dstSize)
                }
            }
        }

        // Ebene 4: Zellen mit Ein-Zellen-Objekten, Personen und Markierungen
        Column(Modifier.fillMaxSize()) {
            for (r in 0 until n) {
                Row(Modifier.weight(1f)) {
                    for (c in 0 until n) {
                        val i = r * n + c
                        val person = state.values[i]
                        val given = state.givens.getOrElse(i) { 0 } != 0
                        val isVictim = i == state.victimCell
                        val wrong = !given && person != 0 &&
                            (i in state.conflicts || (showErrors && person != state.solution.getOrElse(i) { 0 }))

                        val dbg = debugStep >= 0
                        val showSingleObject = !dbg || i in visibleSingleCells
                        val showBackground = !dbg || i in visibleBackgrounds
                        MurdokuCell(
                            index = i,
                            size = n,
                            person = if (dbg) 0 else person,
                            isGiven = given,
                            isVictim = isVictim && !dbg,
                            victimPerson = state.victimPerson,
                            objectType = if (showSingleObject) state.objectAt(i) else 0,
                            isWrong = wrong && !dbg,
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

/** Anker-Zelle (kleinster Index) jedes Gebiets – dort wird der Gebietsname angezeigt. */
/**
 * Färbt ein Objekt-Sprite um: Die Objektfarbe wird mit der Pixel-Luminanz skaliert –
 * Sprite-Weiß (242) ergibt exakt die volle Objektfarbe (deckend), dunklere Grautöne
 * ergeben dunklere Varianten derselben Farbe. Sehr dunkle Pixel (Luminanz < 60,
 * Outlines) und farbige Pixel bleiben original. Transparente Pixel (Alpha <= 40)
 * bleiben transparent – darunterliegende Ebenen (z. B. der Hintergrund
 * murdoku_obj_bed_background.png) scheinen durch.
 */
private fun recolorSprite(
    src: android.graphics.Bitmap,
    color: Long,
): android.graphics.Bitmap {
    fun ch(c: Long, shift: Int) = ((c shr shift) and 0xFF).toInt()
    val cr = ch(color, 16); val cg = ch(color, 8); val cb = ch(color, 0)

    val w = src.width
    val h = src.height
    val px = IntArray(w * h)
    src.getPixels(px, 0, w, 0, 0, w, h)

    for (i in px.indices) {
        val p = px[i]
        val a = (p ushr 24) and 0xFF
        if (a <= 40) continue // transparent bleibt transparent
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        val lum = (r + g + b) / 3
        if (maxOf(r, g, b) - minOf(r, g, b) >= 30) continue // farbig -> original
        if (lum < 60) continue // sehr dunkle Outlines bleiben original
        // Objektfarbe mit Luminanz skalieren: 242 (Sprite-Weiß) -> volle Farbe (deckend),
        // dunklere Grautöne -> dunklere Varianten derselben Farbe.
        val f = (lum / 242f).coerceAtMost(1f)
        px[i] = android.graphics.Color.argb(
            a,
            (cr * f).toInt(),
            (cg * f).toInt(),
            (cb * f).toInt()
        )
    }
    val result = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    result.setPixels(px, 0, w, 0, 0, w, h)
    return result
}

/** Bounding-Box jedes Gebiets als Anteil des Boards: [x0, y0, x1, y1] in 0..1. */
private fun regionBoundsOf(regions: List<Int>, n: Int): Map<Int, FloatArray> {
    val acc = HashMap<Int, IntArray>() // region -> minR, minC, maxR, maxC
    for (i in regions.indices) {
        val r = regions[i]
        val row = i / n; val col = i % n
        val a = acc.getOrPut(r) { intArrayOf(row, col, row, col) }
        if (row < a[0]) a[0] = row
        if (col < a[1]) a[1] = col
        if (row > a[2]) a[2] = row
        if (col > a[3]) a[3] = col
    }
    return acc.mapValues { (_, a) ->
        floatArrayOf(a[1] / n.toFloat(), a[0] / n.toFloat(), (a[3] + 1) / n.toFloat(), (a[2] + 1) / n.toFloat())
    }
}

/** X-Markierung als PNG in der Zelle, zentriert, mit Pop-Skalierung. */
@Composable
private fun XMarkImage(
    xBmp: androidx.compose.ui.graphics.ImageBitmap,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val side = minOf(this.size.width, this.size.height) * 0.64f * scale
        val dx = (this.size.width - side) / 2f
        val dy = (this.size.height - side) / 2f
        drawImage(
            xBmp,
            dstOffset = IntOffset(dx.toInt(), dy.toInt()),
            dstSize = IntSize(side.toInt(), side.toInt())
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MurdokuCell(
    index: Int,
    size: Int,
    person: Int,
    isGiven: Boolean,
    isVictim: Boolean,
    victimPerson: Int,
    objectType: Int,
    isWrong: Boolean,
    selectedPerson: Int,
    markedForSelected: Boolean,
    hasAnyMark: Boolean,
    /** Bitmaske der Notizen auf dieser Zelle (Bit p-1 = kleiner Buchstabe der Person p). */
    noteMask: Int,
    suppressObjectSprite: Boolean,
    objectBmp: androidx.compose.ui.graphics.ImageBitmap?,
    /** Hintergrund (murdoku_obj_*_background.png, mit sekundärer Objektfarbe gefärbt) unter dem Objekt-Sprite, sonst null. */
    objectBackgroundBmp: androidx.compose.ui.graphics.ImageBitmap? = null,
    /** X-Markierung zeichnen (Zelle in Zeile/Spalte einer platzierten Person). */
    showX: Boolean = false,
    xBmp: androidx.compose.ui.graphics.ImageBitmap? = null,
    xScale: Float = 1f,
    onSelect: (Int) -> Unit,
    onLongSelect: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MurdokuPalette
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

    // LongPress-Fortschritt: Ring lädt sich bis zum LongPress-Timeout auf.
    var pressing by remember { mutableStateOf(false) }
    var pressProgress by remember { mutableStateOf(0f) }
    var lpTimeout by remember { mutableStateOf(500L) }
    LaunchedEffect(pressing, lpTimeout) {
        if (!pressing) { pressProgress = 0f; return@LaunchedEffect }
        val start = System.currentTimeMillis()
        while (pressing) {
            pressProgress = ((System.currentTimeMillis() - start) / lpTimeout.toFloat()).coerceIn(0f, 1f)
            if (pressProgress >= 1f) break
            delay(16)
        }
    }
    val gestureModifier = if (onLongSelect != null) {
        Modifier.pointerInput(index, onLongSelect) {
            lpTimeout = viewConfiguration.longPressTimeoutMillis
            detectTapGestures(
                onTap = { onSelect(index) },
                onLongPress = { onLongSelect.invoke(index) },
                onPress = {
                    pressing = true
                    tryAwaitRelease()
                    pressing = false
                }
            )
        }
    } else {
        Modifier.combinedClickable(onClick = { onSelect(index) })
    }
    Box(
        modifier.then(gestureModifier)
            .clearAndSetSemantics {
                contentDescription = description
            },
        contentAlignment = Alignment.Center
    ) {
        // Hintergrund-Sprite (murdoku_obj_*_background.png) zeichnet die Zelle UNTER dem Objekt-Sprite
        // (gleiches Ziel-Rechteck, da gleiche Seitenverhältnisse), mit sekundärer Objektfarbe gefärbt.
        if (objectBackgroundBmp != null) {
            Image(
                painter = BitmapPainter(objectBackgroundBmp),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.88f),
                contentScale = ContentScale.Fit
            )
        }
        // X-Schicht: unter nicht begehbaren Objekten (z. B. Tisch), über begehbaren
        // (Stuhl, Bett) und leerem Boden – Bett/Tisch-Sprites liegen in Ebene 3 darunter.
        val objWalkable = objectType != 0 && MurdokuObject.entries[objectType - 1].walkable
        if (showX && xBmp != null && !objWalkable) {
            XMarkImage(xBmp, xScale, Modifier.fillMaxSize(0.88f).align(Alignment.Center))
        }
        // Bei Mehrzellen-Objekten zeichnet das Board ein Sprite über alle Zellen –
        // die Zelle selbst zeichnet dann kein Ein-Zellen-Sprite mehr.
        if (objectType != 0 && !suppressObjectSprite) {
            Image(
                painter = objectBmp?.let { BitmapPainter(it) }
                    ?: painterResource(MurdokuObject.entries[objectType - 1].drawableRes),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.88f),
                contentScale = ContentScale.Fit
            )
        }
        if (showX && xBmp != null && objWalkable) {
            XMarkImage(xBmp, xScale, Modifier.fillMaxSize(0.88f).align(Alignment.Center))
        }
        // ✕-Markierung als X-PNG (wie die Auto-X) – unabhängig vom ausgewählten Suspect:
        // sobald das Feld IRGENDEINE Markierung trägt, steht das X auf dem Grid.
        if (hasAnyMark && xBmp != null) {
            XMarkImage(xBmp, 1f, Modifier.fillMaxSize(0.88f).align(Alignment.Center))
        }
        if (person != 0 || isVictim) {
            // Nur der Buchstabe: transparenter Hintergrund, schwarze Kontur,
            // Füllfarbe = Avatar-/Kartenfarbe des Suspects (Opfer „O“ in Rot).
            val label = personLabel(if (person != 0) person else victimPerson, victimPerson)
            val letterColor = personAvatarColor(label, isVictim)
            val fontSp = (30 - size).coerceIn(11, 24).sp
            Canvas(Modifier.fillMaxSize(0.88f).align(Alignment.Center)) {
                val textSize = with(density) { fontSp.toPx() }
                val outline = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    style = android.graphics.Paint.Style.STROKE
                    color = 0xFF000000.toInt()
                    strokeWidth = textSize * 0.14f
                    this.textSize = textSize
                }
                val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    style = android.graphics.Paint.Style.FILL
                    color = letterColor.toArgb()
                    this.textSize = textSize
                }
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f + textSize * 0.35f
                drawContext.canvas.nativeCanvas.drawText(label, cx, cy, outline)
                drawContext.canvas.nativeCanvas.drawText(label, cx, cy, fillPaint)
            }
        }
        // Notizen: kleine Buchstaben der auf diesem Feld gemerkten Personen (unten links)
        if (noteMask != 0) {
            val letters = (1..size)
                .filter { (noteMask shr (it - 1)) and 1 == 1 }
                .joinToString("") { personLabel(it, victimPerson) }
            Text(
                letters,
                modifier = Modifier.align(Alignment.BottomStart).padding(2.dp),
                fontSize = (15 - size).coerceIn(7, 12).sp,
                fontWeight = FontWeight.Bold,
                color = colors.note
            )
        }

        // Lade-Ring während des LongPress (zeigt, wie lange es noch dauert)
        if (pressProgress > 0f) {
            Canvas(Modifier.fillMaxSize(0.72f).align(Alignment.Center)) {
                val stroke = minOf(this.size.width, this.size.height) * 0.09f
                drawArc(Color(0x40000000), -90f, 360f, false, style = Stroke(stroke))
                drawArc(
                    Color(0xFF111111), -90f, 360f * pressProgress, false,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }
    }
}
