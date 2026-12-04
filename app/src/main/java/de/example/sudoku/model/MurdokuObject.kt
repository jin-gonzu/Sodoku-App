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
    BOX(R.string.murdoku_obj_box, R.drawable.obj_crate, false, 1, 1),
    // flexibel groß (1 oder mehr Zellen, z. B. als zusammenhängender Teppich);
    // pro Zelle eine Teppich-Kachel aus obj_carpet_tile01..49 (Frame aus carpetFrames), nie ein Fallback
    CARPET(R.string.murdoku_obj_carpet, R.drawable.obj_carpet, true, 1, 9),
    // Auto: immer 2 Zellen horizontal (Anker + rechte Nachbarzelle, wie das Bett), begehbar.
    CAR(R.string.murdoku_obj_car, R.drawable.obj_car, true, 2, 2),
    // Ölspur: einzellig, begehbar (Person steht „on an oil slick“); Sprite im neuen PNG-Set: obj_puddle.
    OIL(R.string.murdoku_obj_oil, R.drawable.obj_puddle, true, 1, 1),
    // Baum: einzellig, nicht begehbar; Sprite-ID 10 im offiziellen Katalog (obj_tree).
    // hinten angefügt, damit die Ordinal-Werte bestehender Spielstände stabil bleiben
    TREE(R.string.murdoku_obj_tree, R.drawable.obj_tree, false, 1, 1)
}
