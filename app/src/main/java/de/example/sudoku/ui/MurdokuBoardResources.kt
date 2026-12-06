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
    MurdokuObject.BOX.ordinal + 1 to R.drawable.obj_box_02,
    MurdokuObject.OIL.ordinal + 1 to R.drawable.obj_puddle_02,
    MurdokuObject.TREE.ordinal + 1 to R.drawable.obj_tree_02,
    MurdokuObject.BASKET.ordinal + 1 to R.drawable.obj_basket_02,
    MurdokuObject.BEAR.ordinal + 1 to R.drawable.obj_bear_02,
    MurdokuObject.BICYCLE.ordinal + 1 to R.drawable.obj_bicycle_02,
    MurdokuObject.BLACKCAT.ordinal + 1 to R.drawable.obj_blackcat_02,
    MurdokuObject.BOAR.ordinal + 1 to R.drawable.obj_boar_02,
    MurdokuObject.BOAT.ordinal + 1 to R.drawable.obj_boat_02,
    MurdokuObject.BONSAI.ordinal + 1 to R.drawable.obj_bonsai_02,
    MurdokuObject.BOULDER.ordinal + 1 to R.drawable.obj_boulder_02,
    MurdokuObject.BUS.ordinal + 1 to R.drawable.obj_bus_02,
    MurdokuObject.CACTUS.ordinal + 1 to R.drawable.obj_cactus_02,
    MurdokuObject.CARRIAGE.ordinal + 1 to R.drawable.obj_carriage_02,
    MurdokuObject.CASKET.ordinal + 1 to R.drawable.obj_casket_02,
    MurdokuObject.CAT.ordinal + 1 to R.drawable.obj_cat_02,
    MurdokuObject.CATAPULT.ordinal + 1 to R.drawable.obj_catapult_02,
    MurdokuObject.CONE.ordinal + 1 to R.drawable.obj_cone_02,
    MurdokuObject.CROCODILE.ordinal + 1 to R.drawable.obj_crocodile_02,
    MurdokuObject.DEER.ordinal + 1 to R.drawable.obj_deer_02,
    MurdokuObject.EASEL.ordinal + 1 to R.drawable.obj_easel_02,
    MurdokuObject.ELEPHANT.ordinal + 1 to R.drawable.obj_elephant_02,
    MurdokuObject.FIRE.ordinal + 1 to R.drawable.obj_fire_02,
    MurdokuObject.FRIGATE.ordinal + 1 to R.drawable.obj_frigate_02,
    MurdokuObject.GALLEON.ordinal + 1 to R.drawable.obj_galleon_02,
    MurdokuObject.GOLF_CART.ordinal + 1 to R.drawable.obj_golf_cart_02,
    MurdokuObject.HAMMOCK.ordinal + 1 to R.drawable.obj_hammock_02,
    MurdokuObject.HOLE.ordinal + 1 to R.drawable.obj_hole_02,
    MurdokuObject.HORSE.ordinal + 1 to R.drawable.obj_horse_02,
    MurdokuObject.HORSE_REVERSE.ordinal + 1 to R.drawable.obj_horse_reverse_02,
    MurdokuObject.HOUSE.ordinal + 1 to R.drawable.obj_house_02,
    MurdokuObject.LILY_PAD.ordinal + 1 to R.drawable.obj_lily_pad_02,
    MurdokuObject.LION.ordinal + 1 to R.drawable.obj_lion_02,
    MurdokuObject.OLD_REGISTER.ordinal + 1 to R.drawable.obj_old_register_02,
    MurdokuObject.OX.ordinal + 1 to R.drawable.obj_ox_02,
    MurdokuObject.PALMTREE.ordinal + 1 to R.drawable.obj_palmtree_02,
    MurdokuObject.PENGUIN.ordinal + 1 to R.drawable.obj_penguin_02,
    MurdokuObject.PIG.ordinal + 1 to R.drawable.obj_pig_02,
    MurdokuObject.PRESENT.ordinal + 1 to R.drawable.obj_present_02_02,
    MurdokuObject.PUMPKIN.ordinal + 1 to R.drawable.obj_pumpkin_02,
    MurdokuObject.PUNCHING_BAG.ordinal + 1 to R.drawable.obj_punching_bag_02,
    MurdokuObject.RAFT.ordinal + 1 to R.drawable.obj_raft_02,
    MurdokuObject.REGISTER.ordinal + 1 to R.drawable.obj_register_02,
    MurdokuObject.ROCK.ordinal + 1 to R.drawable.obj_rock_02,
    MurdokuObject.ROPE.ordinal + 1 to R.drawable.obj_rope_02,
    MurdokuObject.RUBBLE.ordinal + 1 to R.drawable.obj_rubble_02,
    MurdokuObject.SACK.ordinal + 1 to R.drawable.obj_sack_02,
    MurdokuObject.SHARK.ordinal + 1 to R.drawable.obj_shark_02,
    MurdokuObject.SHELL.ordinal + 1 to R.drawable.obj_shell_02,
    MurdokuObject.SIGN.ordinal + 1 to R.drawable.obj_sign_02,
    MurdokuObject.SLOOP.ordinal + 1 to R.drawable.obj_sloop_02,
    MurdokuObject.STATUE.ordinal + 1 to R.drawable.obj_statue_02,
    MurdokuObject.TEDDY_BEAR.ordinal + 1 to R.drawable.obj_teddy_bear_02,
    MurdokuObject.TEE.ordinal + 1 to R.drawable.obj_tee_02,
    MurdokuObject.TOMBSTONE.ordinal + 1 to R.drawable.obj_tombstone_02,
    MurdokuObject.TRASHCAN.ordinal + 1 to R.drawable.obj_trashcan_02
)

/**
 * Zweite Sprite-Ebene (obj_*_02.png) der Mehrzellen-Objekte – Objekttyp (ordinal+1) →
 * (horizontal, vertikal), analog zum Basissprite. Wird NACH dem Basis-Sprite darüber gemalt und mit
 * der zweiten Objektfarbe (Ebene 1, obj_color_1/overlay) eingefärbt; das Basis-Sprite mit Ebene 0.
 * Teppich und Tisch scheiden aus: sie werden pro Zelle als Frame-Kacheln gezeichnet.
 */
internal val multiObjectBackgrounds = mapOf(
    MurdokuObject.BED.ordinal + 1 to (R.drawable.obj_bed_02 to R.drawable.obj_bed_top_02),
    MurdokuObject.BED_TOP.ordinal + 1 to (R.drawable.obj_bed_top_02 to R.drawable.obj_bed_top_02),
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
    2 to regionTextures.indexOf(R.drawable.texture_floor_rocks),        // Path / Canyon / Cliffs / Wine Cellar
    3 to regionTextures.indexOf(R.drawable.texture_floor_woodentile_scrap), // General Store / Shack / Stockroom
    4 to regionTextures.indexOf(R.drawable.texture_floor_diamond),       // Dining Room / Cafe / Restroom / Study
    5 to regionTextures.indexOf(R.drawable.texture_floor_bigdiamond),    // Lobby / Vault / Exposition
    6 to regionTextures.indexOf(R.drawable.texture_floor_limestone),     // Driveway / Street / Garage (gepflastert)
    7 to regionTextures.indexOf(R.drawable.texture_floor_grass_tall),    // Zelte (Tent A/B/C)
    8 to regionTextures.indexOf(R.drawable.texture_floor_brick_large),   // Sidewalk / Washroom / Secret Stairs
    9 to regionTextures.indexOf(R.drawable.texture_floor_minitiles),     // Bathroom (kleine Fliesen)
    10 to regionTextures.indexOf(R.drawable.texture_floor_grass),        // Woods / Yard / Park
    11 to regionTextures.indexOf(R.drawable.texture_floor_sand),         // Sand / Beach / Desert
    12 to regionTextures.indexOf(R.drawable.texture_floor_water),        // Pools (z. B. Neighbour Dispute: room_texture 12, Farbe #dcf8fe)
    14 to regionTextures.indexOf(R.drawable.texture_floor_sand),         // Horse Track / Driveway / Cafeteria
    15 to regionTextures.indexOf(R.drawable.texture_floor_rich),         // Front Desk / Kitchen (Teppichboden)
    16 to regionTextures.indexOf(R.drawable.texture_floor_smalltiles),   // Kitchen / Waiting Area / Checkout
    17 to regionTextures.indexOf(R.drawable.texture_floor_rich),         // Safe Room (Vorbereitungsraum, Teppich)
    18 to regionTextures.indexOf(R.drawable.texture_floor_bigwood),      // Car Repair: room_texture_0 = 18 -> bigwood
    20 to regionTextures.indexOf(R.drawable.texture_floor_rich),         // Romcom Set (Bühnenboden)
    19 to regionTextures.indexOf(R.drawable.texture_floor_sand),         // North/South Shore / Clearing am Wasser
    21 to regionTextures.indexOf(R.drawable.texture_floor_brick_large),  // Sidewalk / Gazebo / Fort / Porch
    22 to regionTextures.indexOf(R.drawable.texture_floor_limestone),    // Sidewalk (Bürgersteig)
    24 to regionTextures.indexOf(R.drawable.texture_floor_limestone),    // Loading Dock (Beton)
    25 to regionTextures.indexOf(R.drawable.texture_floor_smalltiles),   // Underground Lab (Fliesen)
    28 to regionTextures.indexOf(R.drawable.texture_floor_brick_large),  // Rua D/E / Bus Stop / Cubicles (Straße)
    29 to regionTextures.indexOf(R.drawable.texture_floor_smalltiles)    // Kitchen (Fliesen)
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
