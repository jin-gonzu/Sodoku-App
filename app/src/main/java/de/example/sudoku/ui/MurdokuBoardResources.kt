package de.example.sudoku.ui

import androidx.compose.ui.graphics.Color
import de.example.sudoku.R
import de.example.sudoku.model.MurdokuObject

/**
 * Boden-Texturen – eines pro Raum, theme-unabhängig immer gleich gezeichnet.
 */
/** Frame-ID (carpet_objects_frame) zu Teppich-Kachel (nur murdoku_obj_carpet_x). Unbekannt/-1 -> keine Kachel, kein Fallback. */
internal val carpetFrameTiles = mapOf(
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
internal val tableTileDrawables = listOf(
    R.drawable.murdoku_obj_table_single,
    R.drawable.murdoku_obj_table_vertical_top,
    R.drawable.murdoku_obj_table_vertical_bottom,
    R.drawable.murdoku_obj_table_horizontal_left,
    R.drawable.murdoku_obj_table_horizontal_right
)

/** Tisch-Kachel für eine Zelle: bei genau 2-Tisch-Gruppe vertikal/horizontal passend, sonst einzeln. */
internal fun tableTileFor(cell: Int, group: ObjectGroup, n: Int): Int {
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
internal val singleObjectBackgrounds = mapOf(
    MurdokuObject.PLANT.ordinal + 1 to R.drawable.murdoku_obj_plant_background,
    MurdokuObject.SHRUB.ordinal + 1 to R.drawable.murdoku_obj_shrub_background,
    MurdokuObject.CHAIR.ordinal + 1 to R.drawable.murdoku_obj_chair_background
)

/** Alle Boden-Texturen der Räume. */
internal val regionTextures = listOf(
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

internal fun textureIndexForFloorType(floorType: Int): Int =
    floorTypeToTextureIndex[floorType] ?: floorType

/**
 * Feste Raum-Tönung – unabhängig vom App-Theme. Per Multiply-Blend auf die
 * Textur gelegt: Flächen nehmen exakt diese Farbe an, Fugen/Linien werden dunkler.
 */
internal val regionTints = listOf(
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
internal object MurdokuPalette {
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
