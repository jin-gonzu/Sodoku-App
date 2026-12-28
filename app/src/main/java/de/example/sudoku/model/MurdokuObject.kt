package de.example.sudoku.model

import androidx.annotation.StringRes
import de.example.sudoku.R
import kotlinx.serialization.Serializable

/**
 * Objekte auf dem Tatort. [walkable] = das Feld kann trotzdem von einer Person
 * betreten werden (z. B. Bett, Stuhl) – solche Objekte blockieren nicht.
 *
 * Mehrzellen-Objekte: Ein Objekt kann über mehrere Zellen reichen. In den Daten
 * ([MurdokuState.objects]) belegt es dafür einfach alle überdeckten Zellen mit
 * seinem Typ (zusammenhängend orthogonal). [minCells]/[maxCells] beschreiben,
 * wie viele Zellen der Typ mindestens/maximal belegt – für die Darstellung und
 * später für den Generator. 1 = nur einzelzellig (Pflanze, Sessel, Strauch ...).
 */
@Serializable
enum class MurdokuObject(
    @StringRes val labelRes: Int,
    val drawableRes: Int,
    val walkable: Boolean,
    val minCells: Int = 1,
    val maxCells: Int = 1
) {
    // flexibel groß (1 oder mehr Zellen); pro Zelle eine Kachel aus obj_table_tile01..49 (siehe Board)
    TABLE(R.string.murdoku_obj_table, R.drawable.obj_table, false, 1, 6),
    CHAIR(R.string.murdoku_obj_chair, R.drawable.obj_chair, true, 1, 1),
    // immer 2 Zellen, horizontal oder vertikal je nach Platz
    BED(R.string.murdoku_obj_bed, R.drawable.obj_bed, true, 2, 2),
    PLANT(R.string.murdoku_obj_plant, R.drawable.obj_plant, false, 1, 1),
    LAMPOST(R.string.murdoku_obj_lamppost, R.drawable.obj_lamppost, false, 1, 1),
    TV(R.string.murdoku_obj_tv, R.drawable.obj_tv, false, 1, 1),
    LOCKER(R.string.murdoku_obj_locker, R.drawable.obj_locker, false, 1, 1),
    // Regal: immer einzellig – zwei nebeneinanderliegende Regal-Zellen sind zwei eigene
    // Regale, kein gestretchtes 2-Zellen-Sprite (siehe Car Repair, Zeile 4).
    SHELF(R.string.murdoku_obj_shelf, R.drawable.obj_shelf, false, 1, 1),
    PIANO(R.string.murdoku_obj_piano, R.drawable.obj_piano, false, 1, 2),
    SAFE(R.string.murdoku_obj_safe, R.drawable.obj_safe, false, 1, 1),
    PAINTING(R.string.murdoku_obj_painting, R.drawable.obj_painting, false, 1, 1),
    CLOCK(R.string.murdoku_obj_clock, R.drawable.obj_grandfatherclock, false, 1, 1),
    FLOWERS(R.string.murdoku_obj_flowers, R.drawable.obj_flowers, false, 1, 1),
    SHRUB(R.string.murdoku_obj_shrub, R.drawable.obj_shrub, false, 1, 1),
    BARREL(R.string.murdoku_obj_barrel, R.drawable.obj_barrel, false, 1, 1),
    CRATE(R.string.murdoku_obj_crate, R.drawable.obj_crate, false, 1, 1),
    // hinten angefügt, damit die Ordinal-Werte (ordinal+1) bestehender Spielstände stabil bleiben
    BOX(R.string.murdoku_obj_box, R.drawable.obj_box, false, 1, 1),
    // flexibel groß (1 oder mehr Zellen, z. B. als zusammenhängender Teppich);
    // pro Zelle eine Teppich-Kachel aus obj_carpet_tile01..49 (Frame aus carpetFrames), nie ein Fallback
    CARPET(R.string.murdoku_obj_carpet, R.drawable.obj_carpet, true, 1, 9),
    // Auto: immer 2 Zellen horizontal (Anker + rechte Nachbarzelle, wie das Bett), begehbar.
    CAR(R.string.murdoku_obj_car, R.drawable.obj_car, true, 2, 2),
    // Ölspur: einzellig, begehbar (Person steht „on an oil slick“); Sprite im neuen PNG-Set: obj_puddle.
    OIL(R.string.murdoku_obj_oil, R.drawable.obj_puddle, true, 1, 1),
    // Baum: einzellig, nicht begehbar; Sprite-ID 10 im offiziellen Katalog (obj_tree).
    // hinten angefügt, damit die Ordinal-Werte bestehender Spielstände stabil bleiben
    TREE(R.string.murdoku_obj_tree, R.drawable.obj_tree, false, 1, 1),

    // Weitere Objekte aus dem Original-Sprite-Set (ab hier neu; begehbar = Person kann
    // "on/in" dem Objekt stehen, z. B. Pferd, Bus, Boot, Golfwagen).
    BASKET(R.string.murdoku_obj_basket, R.drawable.obj_basket, false, 1, 1),
    BEAR(R.string.murdoku_obj_bear, R.drawable.obj_bear, false, 1, 1),
    BICYCLE(R.string.murdoku_obj_bicycle, R.drawable.obj_bicycle, false, 1, 1),
    BLACKCAT(R.string.murdoku_obj_blackcat, R.drawable.obj_blackcat, false, 1, 1),
    BOAR(R.string.murdoku_obj_boar, R.drawable.obj_boar, false, 1, 1),
    BOAT(R.string.murdoku_obj_boat, R.drawable.obj_boat, true, 1, 1),
    BONSAI(R.string.murdoku_obj_bonsai, R.drawable.obj_bonsai, false, 1, 1),
    BOULDER(R.string.murdoku_obj_boulder, R.drawable.obj_boulder, false, 1, 1),
    BUS(R.string.murdoku_obj_bus, R.drawable.obj_bus, true, 1, 1),
    CACTUS(R.string.murdoku_obj_cactus, R.drawable.obj_cactus, false, 1, 1),
    CAMERA(R.string.murdoku_obj_camera, R.drawable.obj_camera, false, 1, 1),
    CARRIAGE(R.string.murdoku_obj_carriage, R.drawable.obj_carriage, true, 1, 1),
    CASKET(R.string.murdoku_obj_casket, R.drawable.obj_casket, false, 1, 1),
    CAT(R.string.murdoku_obj_cat, R.drawable.obj_cat, false, 1, 1),
    CATAPULT(R.string.murdoku_obj_catapult, R.drawable.obj_catapult, false, 1, 1),
    CONE(R.string.murdoku_obj_cone, R.drawable.obj_cone, false, 1, 1),
    CROCODILE(R.string.murdoku_obj_crocodile, R.drawable.obj_crocodile, false, 1, 1),
    DEER(R.string.murdoku_obj_deer, R.drawable.obj_deer, false, 1, 1),
    DRUMSET(R.string.murdoku_obj_drumset, R.drawable.obj_drumset, false, 1, 1),
    DUMBBELL(R.string.murdoku_obj_dumbbell, R.drawable.obj_dumbbell, false, 1, 1),
    EASEL(R.string.murdoku_obj_easel, R.drawable.obj_easel, false, 1, 1),
    ELEPHANT(R.string.murdoku_obj_elephant, R.drawable.obj_elephant, false, 1, 1),
    FIRE(R.string.murdoku_obj_fire, R.drawable.obj_fire, false, 1, 1),
    FRIGATE(R.string.murdoku_obj_frigate, R.drawable.obj_frigate, true, 1, 1),
    GALLEON(R.string.murdoku_obj_galleon, R.drawable.obj_galleon, true, 1, 1),
    GOLF_CART(R.string.murdoku_obj_golf_cart, R.drawable.obj_golf_cart, true, 1, 1),
    HAMMOCK(R.string.murdoku_obj_hammock, R.drawable.obj_hammock, true, 1, 1),
    HOLE(R.string.murdoku_obj_hole, R.drawable.obj_hole, false, 1, 1),
    HORSE(R.string.murdoku_obj_horse, R.drawable.obj_horse, true, 1, 1),
    HORSE_REVERSE(R.string.murdoku_obj_horse_reverse, R.drawable.obj_horse_reverse, true, 1, 1),
    HOUSE(R.string.murdoku_obj_house, R.drawable.obj_house, false, 1, 1),
    LILY_PAD(R.string.murdoku_obj_lily_pad, R.drawable.obj_lily_pad, false, 1, 1),
    LION(R.string.murdoku_obj_lion, R.drawable.obj_lion, false, 1, 1),
    OLD_REGISTER(R.string.murdoku_obj_old_register, R.drawable.obj_old_register, false, 1, 1),
    OX(R.string.murdoku_obj_ox, R.drawable.obj_ox, false, 1, 1),
    PALMTREE(R.string.murdoku_obj_palmtree, R.drawable.obj_palmtree, false, 1, 1),
    PENGUIN(R.string.murdoku_obj_penguin, R.drawable.obj_penguin, false, 1, 1),
    PIG(R.string.murdoku_obj_pig, R.drawable.obj_pig, false, 1, 1),
    PORTABLE_TOILET(R.string.murdoku_obj_portable_toilet, R.drawable.obj_portable_toilet, false, 1, 1),
    PRESENT(R.string.murdoku_obj_present, R.drawable.obj_present_02, false, 1, 1),
    PUMPKIN(R.string.murdoku_obj_pumpkin, R.drawable.obj_pumpkin, false, 1, 1),
    PUNCHING_BAG(R.string.murdoku_obj_punching_bag, R.drawable.obj_punching_bag, false, 1, 1),
    PYROFIRE(R.string.murdoku_obj_pyrofire, R.drawable.obj_pyrofire, false, 1, 1),
    RAFT(R.string.murdoku_obj_raft, R.drawable.obj_raft, true, 1, 1),
    REGISTER(R.string.murdoku_obj_register, R.drawable.obj_register, false, 1, 1),
    ROCK(R.string.murdoku_obj_rock, R.drawable.obj_rock, false, 1, 1),
    ROPE(R.string.murdoku_obj_rope, R.drawable.obj_rope, false, 1, 1),
    ROWBOAT(R.string.murdoku_obj_rowboat, R.drawable.obj_rowboat, true, 1, 1),
    RUBBLE(R.string.murdoku_obj_rubble, R.drawable.obj_rubble, false, 1, 1),
    SACK(R.string.murdoku_obj_sack, R.drawable.obj_sack, false, 1, 1),
    SHARK(R.string.murdoku_obj_shark, R.drawable.obj_shark, false, 1, 1),
    SHELL(R.string.murdoku_obj_shell, R.drawable.obj_shell, false, 1, 1),
    SIGN(R.string.murdoku_obj_sign, R.drawable.obj_sign, false, 1, 1),
    SLOOP(R.string.murdoku_obj_sloop, R.drawable.obj_sloop, true, 1, 1),
    SPEAKER(R.string.murdoku_obj_speaker, R.drawable.obj_speaker, false, 1, 1),
    STATUE(R.string.murdoku_obj_statue, R.drawable.obj_statue, false, 1, 1),
    TEDDY_BEAR(R.string.murdoku_obj_teddy_bear, R.drawable.obj_teddy_bear, false, 1, 1),
    TEE(R.string.murdoku_obj_tee, R.drawable.obj_tee, true, 1, 1),
    TOMBSTONE(R.string.murdoku_obj_tombstone, R.drawable.obj_tombstone, false, 1, 1),
    TRASHCAN(R.string.murdoku_obj_trashcan, R.drawable.obj_trashcan, false, 1, 1),
    WINDOW(R.string.murdoku_obj_window, R.drawable.obj_window, false, 1, 1),
    // Bett in der anderen Ausrichtung (Sprite-ID 7 im Original-Katalog): immer obj_bed_top
    // ("nach unten" gemalt). Hinten angefügt, damit bestehende Ordinal-Werte stabil bleiben.
    BED_TOP(R.string.murdoku_obj_bed, R.drawable.obj_bed_top, true, 2, 2),
    // Toilette (Referenz objects.ts: 'toilet', occupiable) – begehbar wie Stuhl/Bett.
    // Sprite des Toilettenhäuschens; hinten angefügt (Ordinal-Stabilität).
    TOILET(R.string.murdoku_obj_toilet, R.drawable.obj_portable_toilet, true, 1, 1)
}
