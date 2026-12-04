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
    // flexibel groß (1 oder mehr Zellen)
    TABLE(R.string.murdoku_obj_table, R.drawable.murdoku_obj_table_single, false, 1, 6),
    CHAIR(R.string.murdoku_obj_chair, R.drawable.murdoku_obj_chair, true, 1, 1),
    // immer 2 Zellen, horizontal oder vertikal je nach Platz
    BED(R.string.murdoku_obj_bed, R.drawable.murdoku_obj_bed, true, 2, 2),
    PLANT(R.string.murdoku_obj_plant, R.drawable.murdoku_obj_plant, false, 1, 1),
    LAMPOST(R.string.murdoku_obj_lamppost, R.drawable.murdoku_obj_lamppost, false, 1, 1),
    TV(R.string.murdoku_obj_tv, R.drawable.murdoku_obj_tv, false, 1, 1),
    LOCKER(R.string.murdoku_obj_locker, R.drawable.murdoku_obj_locker, false, 1, 1),
    SHELF(R.string.murdoku_obj_shelf, R.drawable.murdoku_obj_shelf, false, 1, 2),
    PIANO(R.string.murdoku_obj_piano, R.drawable.murdoku_obj_piano, false, 1, 2),
    SAFE(R.string.murdoku_obj_safe, R.drawable.murdoku_obj_safe, false, 1, 1),
    PAINTING(R.string.murdoku_obj_painting, R.drawable.murdoku_obj_painting, false, 1, 1),
    CLOCK(R.string.murdoku_obj_clock, R.drawable.murdoku_obj_grandfatherclock, false, 1, 1),
    FLOWERS(R.string.murdoku_obj_flowers, R.drawable.murdoku_obj_flowers, false, 1, 1),
    SHRUB(R.string.murdoku_obj_shrub, R.drawable.murdoku_obj_shrub, false, 1, 1),
    BARREL(R.string.murdoku_obj_barrel, R.drawable.murdoku_obj_barrel, false, 1, 1),
    CRATE(R.string.murdoku_obj_crate, R.drawable.murdoku_obj_crate, false, 1, 1),
    // hinten angefügt, damit die Ordinal-Werte (ordinal+1) bestehender Spielstände stabil bleiben
    BOX(R.string.murdoku_obj_box, R.drawable.murdoku_obj_crate, false, 1, 1),
    // flexibel groß (1 oder mehr Zellen, z. B. als zusammenhängender Teppich);
    // Sprite immer eine Teppich-Kachel (murdoku_obj_carpet_x), nie ein Fallback
    CARPET(R.string.murdoku_obj_carpet, R.drawable.murdoku_obj_carpet_0, true, 1, 9)
}
