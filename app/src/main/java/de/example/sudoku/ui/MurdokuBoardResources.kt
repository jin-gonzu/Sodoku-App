package de.example.sudoku.ui

import androidx.compose.ui.graphics.Color
import de.example.sudoku.R
import de.example.sudoku.model.MurdokuObject

/**
 * Boden-Texturen – eines pro Raum, theme-unabhängig immer gleich gezeichnet.
 */
/**
 * Teppich-Kacheln: Die Frame-IDs (carpet_objects_frame) sind 0-basiert (0..48), die Kachel-Dateien
 * 1-basiert – Frame N ist Index N in dieser Liste (Frame 0 -> obj_carpet_tile01 ... Frame 48 ->
 * obj_carpet_tile49). -1/unbekannt -> keine Kachel, kein Fallback.
 * Pro Zelle wird eine Kachel gezeichnet: Bei mehreren nebeneinanderliegenden Teppich-Zellen
 * (2, 3, 6 ...) zeichnet jede Zelle anhand ihres Frames die passende Kante/Ecke/Innenfläche,
 * sodass ein durchgehender Teppich entsteht.
 */
internal val carpetTileDrawables = listOf(
    R.drawable.obj_carpet_tile01,
    R.drawable.obj_carpet_tile02,
    R.drawable.obj_carpet_tile03,
    R.drawable.obj_carpet_tile04,
    R.drawable.obj_carpet_tile05,
    R.drawable.obj_carpet_tile06,
    R.drawable.obj_carpet_tile07,
    R.drawable.obj_carpet_tile08,
    R.drawable.obj_carpet_tile09,
    R.drawable.obj_carpet_tile10,
    R.drawable.obj_carpet_tile11,
    R.drawable.obj_carpet_tile12,
    R.drawable.obj_carpet_tile13,
    R.drawable.obj_carpet_tile14,
    R.drawable.obj_carpet_tile15,
    R.drawable.obj_carpet_tile16,
    R.drawable.obj_carpet_tile17,
    R.drawable.obj_carpet_tile18,
    R.drawable.obj_carpet_tile19,
    R.drawable.obj_carpet_tile20,
    R.drawable.obj_carpet_tile21,
    R.drawable.obj_carpet_tile22,
    R.drawable.obj_carpet_tile23,
    R.drawable.obj_carpet_tile24,
    R.drawable.obj_carpet_tile25,
    R.drawable.obj_carpet_tile26,
    R.drawable.obj_carpet_tile27,
    R.drawable.obj_carpet_tile28,
    R.drawable.obj_carpet_tile29,
    R.drawable.obj_carpet_tile30,
    R.drawable.obj_carpet_tile31,
    R.drawable.obj_carpet_tile32,
    R.drawable.obj_carpet_tile33,
    R.drawable.obj_carpet_tile34,
    R.drawable.obj_carpet_tile35,
    R.drawable.obj_carpet_tile36,
    R.drawable.obj_carpet_tile37,
    R.drawable.obj_carpet_tile38,
    R.drawable.obj_carpet_tile39,
    R.drawable.obj_carpet_tile40,
    R.drawable.obj_carpet_tile41,
    R.drawable.obj_carpet_tile42,
    R.drawable.obj_carpet_tile43,
    R.drawable.obj_carpet_tile44,
    R.drawable.obj_carpet_tile45,
    R.drawable.obj_carpet_tile46,
    R.drawable.obj_carpet_tile47,
    R.drawable.obj_carpet_tile48,
    R.drawable.obj_carpet_tile49
)

/**
 * Tisch-Kacheln: Die Frame-IDs (room_objects_frame) sind 0-basiert (0..48), die Kachel-Dateien
 * 1-basiert – Frame N ist Index N in dieser Liste (Frame 0 -> obj_table_tile01 ... Frame 48 ->
 * obj_table_tile49).
 * Pro Zelle wird eine Kachel gezeichnet – bei einer Tisch-Gruppe aus mehreren Zellen
 * (2, 3, 6 ...) zeichnet jede Zelle anhand ihres Frames die passende Kante/Ecke.
 */
internal val tableTileDrawables = listOf(
    R.drawable.obj_table_tile01,
    R.drawable.obj_table_tile02,
    R.drawable.obj_table_tile03,
    R.drawable.obj_table_tile04,
    R.drawable.obj_table_tile05,
    R.drawable.obj_table_tile06,
    R.drawable.obj_table_tile07,
    R.drawable.obj_table_tile08,
    R.drawable.obj_table_tile09,
    R.drawable.obj_table_tile10,
    R.drawable.obj_table_tile11,
    R.drawable.obj_table_tile12,
    R.drawable.obj_table_tile13,
    R.drawable.obj_table_tile14,
    R.drawable.obj_table_tile15,
    R.drawable.obj_table_tile16,
    R.drawable.obj_table_tile17,
    R.drawable.obj_table_tile18,
    R.drawable.obj_table_tile19,
    R.drawable.obj_table_tile20,
    R.drawable.obj_table_tile21,
    R.drawable.obj_table_tile22,
    R.drawable.obj_table_tile23,
    R.drawable.obj_table_tile24,
    R.drawable.obj_table_tile25,
    R.drawable.obj_table_tile26,
    R.drawable.obj_table_tile27,
    R.drawable.obj_table_tile28,
    R.drawable.obj_table_tile29,
    R.drawable.obj_table_tile30,
    R.drawable.obj_table_tile31,
    R.drawable.obj_table_tile32,
    R.drawable.obj_table_tile33,
    R.drawable.obj_table_tile34,
    R.drawable.obj_table_tile35,
    R.drawable.obj_table_tile36,
    R.drawable.obj_table_tile37,
    R.drawable.obj_table_tile38,
    R.drawable.obj_table_tile39,
    R.drawable.obj_table_tile40,
    R.drawable.obj_table_tile41,
    R.drawable.obj_table_tile42,
    R.drawable.obj_table_tile43,
    R.drawable.obj_table_tile44,
    R.drawable.obj_table_tile45,
    R.drawable.obj_table_tile46,
    R.drawable.obj_table_tile47,
    R.drawable.obj_table_tile48,
    R.drawable.obj_table_tile49
)

/** Fallback für Tisch-Zellen ohne gültigen Frame (z. B. generierte Spiele ohne JSON): einfacher Tisch. */
internal val tableFallbackDrawable = R.drawable.obj_table

/**
 * Zweite Sprite-Ebene (obj_*_02.png, früher *_background.png) der Ein-Zellen-Objekte –
 * Objekttyp (ordinal+1) → Drawable. Jedes Basissprite mit _02-Gegenstück ist vertreten.
 * Wie obj_bed_02 beim Bett werden sie im Original NACH dem Basis-Sprite (obj_*.png) darüber gemalt
 * und mit der zweiten Objektfarbe (Ebene 1, obj_color_1/overlay) eingefärbt; das Basis-Sprite mit Ebene 0.
 */
internal val singleObjectBackgrounds = mapOf(
    MurdokuObject.PLANT.ordinal + 1 to R.drawable.obj_plant_02,
    MurdokuObject.SHRUB.ordinal + 1 to R.drawable.obj_shrub_02,
    MurdokuObject.CHAIR.ordinal + 1 to R.drawable.obj_chair_02,
    MurdokuObject.TV.ordinal + 1 to R.drawable.obj_tv_02,
    MurdokuObject.LAMPOST.ordinal + 1 to R.drawable.obj_lamppost_02,
    MurdokuObject.LOCKER.ordinal + 1 to R.drawable.obj_locker_02,
    MurdokuObject.SHELF.ordinal + 1 to R.drawable.obj_shelf_02,
    MurdokuObject.PIANO.ordinal + 1 to R.drawable.obj_piano_02,
    MurdokuObject.SAFE.ordinal + 1 to R.drawable.obj_safe_02,
    MurdokuObject.PAINTING.ordinal + 1 to R.drawable.obj_painting_02,
    MurdokuObject.CLOCK.ordinal + 1 to R.drawable.obj_grandfatherclock_02,
    MurdokuObject.FLOWERS.ordinal + 1 to R.drawable.obj_flowers_02,
    MurdokuObject.BARREL.ordinal + 1 to R.drawable.obj_barrel_02,
    MurdokuObject.CRATE.ordinal + 1 to R.drawable.obj_crate_02,
    // BOX nutzt als Basis-Sprite obj_crate – daher auch dessen _02-Ebene.
    MurdokuObject.BOX.ordinal + 1 to R.drawable.obj_crate_02,
    MurdokuObject.OIL.ordinal + 1 to R.drawable.obj_puddle_02,
    MurdokuObject.TREE.ordinal + 1 to R.drawable.obj_tree_02
)

/**
 * Zweite Sprite-Ebene (obj_*_02.png) der Mehrzellen-Objekte – Objekttyp (ordinal+1) →
 * (horizontal, vertikal), analog zum Basissprite. Wird NACH dem Basis-Sprite darüber gemalt und mit
 * der zweiten Objektfarbe (Ebene 1, obj_color_1/overlay) eingefärbt; das Basis-Sprite mit Ebene 0.
 * Teppich und Tisch scheiden aus: sie werden pro Zelle als Frame-Kacheln gezeichnet.
 */
internal val multiObjectBackgrounds = mapOf(
    MurdokuObject.BED.ordinal + 1 to (R.drawable.obj_bed_02 to R.drawable.obj_bed_top_02),
    MurdokuObject.CAR.ordinal + 1 to (R.drawable.obj_car_02 to R.drawable.obj_car_reverse_02)
)

/** Alle Boden-Texturen der Räume (texture_floor_*.png). */
internal val regionTextures = listOf(
    R.drawable.texture_floor_woodentile,
    R.drawable.texture_floor_brick_large,
    R.drawable.texture_floor_squaretile,
    R.drawable.texture_floor_diamond,
    R.drawable.texture_floor_limestone,
    R.drawable.texture_floor_minitiles,
    R.drawable.texture_floor_grass,
    R.drawable.texture_floor_sand,
    R.drawable.texture_floor_rocks,
    R.drawable.texture_floor_water,
    R.drawable.texture_floor_bigwood,
    R.drawable.texture_floor_bigdiamond,
    R.drawable.texture_floor_smalltiles,
    R.drawable.texture_floor_rich,
    R.drawable.texture_floor_grass_tall,
    R.drawable.texture_floor_woodentile_scrap
)

/**
 * murdoku-Bodentextur-IDs (floor_type bzw. room_texture in der Level-JSON) → Index in
 * [regionTextures]. Die IDs stammen aus dem Original-Katalog und stimmen nicht mit der
 * List-Reihenfolge überein (z. B. ist floor_type 10 das Gras). Unbekannte IDs fallen auf
 * 0 (Holz) zurück – nie auf die ID selbst (die wäre ein beliebiger Index).
 * Die Zuordnung der übrigen IDs (6, 9, 16) ist nach Raumnamen semantisch erschlossen
 * (Driveway, Bathroom, Kitchen/Waiting Area); 18 = bigwood ist gegen Car Repair verifiziert.
 */
private val floorTypeToTextureIndex = mapOf(
    0 to regionTextures.indexOf(R.drawable.texture_floor_woodentile),
    1 to regionTextures.indexOf(R.drawable.texture_floor_squaretile),
    6 to regionTextures.indexOf(R.drawable.texture_floor_limestone),   // Driveway (gepflastert)
    9 to regionTextures.indexOf(R.drawable.texture_floor_minitiles),   // Bathroom (kleine Fliesen)
    10 to regionTextures.indexOf(R.drawable.texture_floor_grass),
    16 to regionTextures.indexOf(R.drawable.texture_floor_smalltiles), // Kitchen / Waiting Area
    18 to regionTextures.indexOf(R.drawable.texture_floor_bigwood)      // Car Repair: room_texture_0 = 18 -> bigwood
)

internal fun textureIndexForFloorType(floorType: Int): Int =
    floorTypeToTextureIndex[floorType] ?: 0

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
