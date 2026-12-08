package de.example.sudoku.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.example.sudoku.R
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.personLabel

/** Löst einen Objekttyp (ordinal+1) in seinen Anzeigetext auf. */
@Composable
internal fun objName(type: Int): String =
    if (type in 1..MurdokuObject.entries.size) stringResource(MurdokuObject.entries[type - 1].labelRes) else "?"

/** Löst einen Clue in seinen Anzeigetext auf (Buchstaben statt Personen-IDs). */
@Composable
internal fun MurdokuClue.asText(
    size: Int,
    victimPerson: Int,
    objects: List<Int>,
    regionLabels: List<String>
): String {
    val s = personLabel(suspect, victimPerson)
    fun areaName(region: Int): String = regionLabels.getOrElse(region) { "?" }
    return when (type) {
        MurdokuClueType.IN_ROW -> stringResource(R.string.murdoku_clue_in_row, s, value + 1)
        MurdokuClueType.IN_COL -> stringResource(R.string.murdoku_clue_in_col, s, value + 1)
        MurdokuClueType.TOP_ROW -> stringResource(R.string.murdoku_clue_top_row, s)
        MurdokuClueType.BOTTOM_ROW -> stringResource(R.string.murdoku_clue_bottom_row, s)
        MurdokuClueType.FIRST_COL -> stringResource(R.string.murdoku_clue_first_col, s)
        MurdokuClueType.LAST_COL -> stringResource(R.string.murdoku_clue_last_col, s)
        MurdokuClueType.IN_AREA -> stringResource(R.string.murdoku_clue_in_area, s, areaName(other))
        MurdokuClueType.NOT_IN_AREA -> stringResource(R.string.murdoku_clue_not_in_area, s, areaName(other))
        MurdokuClueType.SAME_AREA_AS -> stringResource(R.string.murdoku_clue_same_area, s, personLabel(other, victimPerson))
        MurdokuClueType.DIFF_AREA_FROM -> stringResource(R.string.murdoku_clue_diff_area, s, personLabel(other, victimPerson))
        MurdokuClueType.NOT_AREA_OF_VICTIM -> stringResource(R.string.murdoku_clue_not_area_victim, s)
        MurdokuClueType.ALONE_IN_AREA -> stringResource(R.string.murdoku_clue_alone_in_area, s)
        MurdokuClueType.ALONE_IN_AREA_WITH -> stringResource(
            R.string.murdoku_clue_alone_in_area_with, s, personLabel(other, victimPerson)
        )
        MurdokuClueType.NEXT_TO_VICTIM -> stringResource(R.string.murdoku_clue_next_to_victim, s)
        MurdokuClueType.NOT_NEXT_TO_VICTIM -> stringResource(R.string.murdoku_clue_not_next_to_victim, s)
        MurdokuClueType.NEXT_TO -> stringResource(R.string.murdoku_clue_next_to, s, personLabel(other, victimPerson))
        MurdokuClueType.NEXT_TO_OBJECT -> stringResource(R.string.murdoku_clue_next_to_object, s, objName(objects.getOrElse(other) { 0 }))
        MurdokuClueType.NEXT_TO_OBJECT_TYPE -> if (value != 0) {
            stringResource(R.string.murdoku_clue_next_to_object_type, s, objName(other), objName(value))
        } else {
            stringResource(R.string.murdoku_clue_next_to_object_type_one, s, objName(other))
        }
        MurdokuClueType.ON_OBJECT -> stringResource(R.string.murdoku_clue_on_object, s, objName(other))
        MurdokuClueType.NOT_ON_OBJECT -> stringResource(R.string.murdoku_clue_not_on_object, s, objName(other))
        MurdokuClueType.ALONE_ON_OBJECT -> stringResource(R.string.murdoku_clue_alone_on_object, s, objName(other))
        MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE -> if (value != 0) {
            stringResource(R.string.murdoku_clue_alone_next_to_object_type, s, objName(other), objName(value))
        } else {
            stringResource(R.string.murdoku_clue_alone_next_to_object_type_one, s, objName(other))
        }
        MurdokuClueType.NORTH_OF -> stringResource(R.string.murdoku_clue_north_of, s, personLabel(other, victimPerson))
        MurdokuClueType.SOUTH_OF -> stringResource(R.string.murdoku_clue_south_of, s, personLabel(other, victimPerson))
        MurdokuClueType.EAST_OF -> stringResource(R.string.murdoku_clue_east_of, s, personLabel(other, victimPerson))
        MurdokuClueType.WEST_OF -> stringResource(R.string.murdoku_clue_west_of, s, personLabel(other, victimPerson))
        MurdokuClueType.EXACT_ROW_OFFSET -> if (value >= 0) {
            stringResource(R.string.murdoku_clue_exact_rows_south, s, value, personLabel(other, victimPerson))
        } else {
            stringResource(R.string.murdoku_clue_exact_rows_north, s, -value, personLabel(other, victimPerson))
        }
        MurdokuClueType.EXACT_COL_OFFSET -> if (value >= 0) {
            stringResource(R.string.murdoku_clue_exact_cols_east, s, value, personLabel(other, victimPerson))
        } else {
            stringResource(R.string.murdoku_clue_exact_cols_west, s, -value, personLabel(other, victimPerson))
        }
        MurdokuClueType.SAME_DIAGONAL -> stringResource(R.string.murdoku_clue_same_diagonal, s, personLabel(other, victimPerson))
        MurdokuClueType.COUNT_IN_AREA -> if (value2 >= 0 && value2 == value) {
            stringResource(R.string.murdoku_clue_count_in_area_exact, s, areaName(other), value)
        } else {
            stringResource(R.string.murdoku_clue_count_in_area_at_least, s, areaName(other), value)
        }
        MurdokuClueType.COUNT_OBJECT_IN_AREA -> stringResource(R.string.murdoku_clue_count_object_in_area, s, areaName(other), objName(value))
        MurdokuClueType.NOT_IN_ROW_OF_VICTIM -> stringResource(R.string.murdoku_clue_not_in_row_victim, s)
        MurdokuClueType.NOT_IN_COL_OF_VICTIM -> stringResource(R.string.murdoku_clue_not_in_col_victim, s)
        MurdokuClueType.CORNER -> stringResource(R.string.murdoku_clue_corner, s)
        MurdokuClueType.NOT_CORNER -> stringResource(R.string.murdoku_clue_not_corner, s)
        MurdokuClueType.EDGE -> stringResource(R.string.murdoku_clue_edge, s)
        MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE -> if (value != 0) {
            stringResource(R.string.murdoku_clue_not_next_to_object_type, s, objName(other), objName(value))
        } else {
            stringResource(R.string.murdoku_clue_not_next_to_object_type_one, s, objName(other))
        }
        // Anker-Clue: Koordinate nur anzeigen, wenn der Objekttyp mehrfach im Level vorkommt.
        MurdokuClueType.NEXT_TO_OBJECT_AT -> {
            val t = objects.getOrElse(other) { 0 }
            if (objects.count { it == t } > 1) {
                stringResource(
                    R.string.murdoku_clue_next_to_object_at, s, objName(t),
                    other / size + 1, other % size + 1
                )
            } else {
                stringResource(R.string.murdoku_clue_next_to_object, s, objName(t))
            }
        }
        MurdokuClueType.NEXT_TO_EVERY_OBJECT ->
            stringResource(R.string.murdoku_clue_next_to_every_object, s, objName(other))
        MurdokuClueType.NEXT_TO_SAME_OBJECT_AS ->
            stringResource(
                R.string.murdoku_clue_next_to_same_object, s, objName(value), personLabel(other, victimPerson)
            )
        MurdokuClueType.ANY_OF -> {
            val parts = ArrayList<String>(alternatives.size)
            for (alt in alternatives) parts.add(alt.asText(size, victimPerson, objects, regionLabels))
            parts.joinToString(" oder ")
        }
    }
}
