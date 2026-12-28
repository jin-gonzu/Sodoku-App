package de.example.sudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.editor.ROOM_COLORS
import de.example.sudoku.logic.murdoku.editor.EditorMode
import de.example.sudoku.logic.murdoku.editor.EditorState
import de.example.sudoku.logic.murdoku.editor.EdgeSide
import de.example.sudoku.logic.murdoku.editor.WallEdge
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.VOID_REGION
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Editor-Brett (Referenz: EditorBoard.tsx): Live-Vorschau des Editor-Zustands mit
 * Klick/Drag zum Bemalen. Im Fenster/Tür-Modus toggelt ein Klick die KANTE, der
 * (fx, fy) am nächsten liegt; sonst wird die Zelle bemalt (Drag malt weiter).
 */
@Composable
internal fun EditorBoard(
    state: EditorState,
    mode: EditorMode,
    onPaintCell: (cell: Int) -> Unit,
    onToggleEdge: (cell: Int, fx: Float, fy: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val n = state.size
    if (n <= 0) return
    val context = LocalContext.current

    // Objekt-Sprites der Top-Ebene laden (nur verwendete Typen)
    var objectBmps by remember { mutableStateOf<Map<Int, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(context, state.top) {
        val types = state.top.filter { it != 0 }.toSet()
        objectBmps = withContext(Dispatchers.Default) {
            types.associateWith { t ->
                SpriteCache.load(context, MurdokuObject.entries[t - 1].drawableRes, null)
            }
        }
    }

    val ink = Color(0xFF3A3A3A)
    val frame = Color(0xFF111111)
    val windowColor = Color(0xFF7FC4E8)
    val doorColor = Color(0xFFC98A3D)

    Box(
        modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFF191722))
            .pointerInput(mode) {
                val cellPx = size.width.toFloat() / n
                var lastCell = -1
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        val pos = change.position
                        val col = (pos.x / cellPx).toInt()
                        val row = (pos.y / cellPx).toInt()
                        if (col !in 0 until n || row !in 0 until n) continue
                        val cell = row * n + col
                        val fx = pos.x / cellPx - col
                        val fy = pos.y / cellPx - row
                        val edgeMode = mode == EditorMode.WINDOW || mode == EditorMode.DOOR
                        if (change.changedToDown()) {
                            lastCell = cell
                            if (edgeMode) onToggleEdge(cell, fx.coerceIn(0f, 1f), fy.coerceIn(0f, 1f))
                            else onPaintCell(cell)
                        } else if (!edgeMode && change.pressed && cell != lastCell) {
                            lastCell = cell
                            onPaintCell(cell)
                        } else if (!change.pressed) {
                            lastCell = -1
                        }
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / n
            fun isVoid(i: Int) = state.regions.getOrElse(i) { -1 } == VOID_REGION
            // Räume mit Slot-Farbe; Void-Zellen (leeres Außen) bleiben ohne Fill
            for (i in 0 until n * n) {
                val r = i / n; val c = i % n
                if (!isVoid(i)) {
                    val color = ROOM_COLORS[state.regions[i].mod(ROOM_COLORS.size)]
                    drawRect(
                        Color(color).copy(alpha = 0.85f),
                        Offset(c * cell, r * cell), Size(cell, cell)
                    )
                    // Boden-Ebene (Teppich) als dunkle Tönung
                    if (state.ground.getOrElse(i) { 0 } != 0) {
                        drawRect(
                            Color(0x33000000),
                            Offset(c * cell + cell * 0.08f, r * cell + cell * 0.08f),
                            Size(cell * 0.84f, cell * 0.84f)
                        )
                    }
                }
            }
            // feine Gitterlinien (Referenz: nur zwischen Zellen desselben Raums, nie ins Void)
            val thin = 2.dp.toPx()
            for (i in 0 until n * n) {
                if (isVoid(i)) continue
                val r = i / n; val c = i % n
                if (c + 1 < n && !isVoid(i + 1) && state.regions[i + 1] == state.regions[i]) {
                    drawLine(ink, Offset((c + 1) * cell, r * cell), Offset((c + 1) * cell, (r + 1) * cell), strokeWidth = thin)
                }
                if (r + 1 < n && !isVoid(i + n) && state.regions[i + n] == state.regions[i]) {
                    drawLine(ink, Offset(c * cell, (r + 1) * cell), Offset((c + 1) * cell, (r + 1) * cell), strokeWidth = thin)
                }
            }
            // dicke Wände an Gebietsgrenzen + Außenrahmen
            val thick = 5.dp.toPx()
            for (i in 0 until n * n) {
                val r = i / n; val c = i % n
                fun diff(rr: Int, cc: Int) =
                    rr in 0 until n && cc in 0 until n && state.regions[rr * n + cc] != state.regions[i]
                if (diff(r, c + 1)) drawLine(frame, Offset((c + 1) * cell, r * cell), Offset((c + 1) * cell, (r + 1) * cell), strokeWidth = thick)
                if (diff(r + 1, c)) drawLine(frame, Offset(c * cell, (r + 1) * cell), Offset((c + 1) * cell, (r + 1) * cell), strokeWidth = thick)
            }
            val fw = 6.dp.toPx()
            for (c in 0 until n) {
                if (!isVoid(c)) drawRect(frame, Offset(c * cell, 0f), Size(cell, fw))
                if (!isVoid((n - 1) * n + c)) drawRect(frame, Offset(c * cell, size.height - fw), Size(cell, fw))
            }
            for (r in 0 until n) {
                if (!isVoid(r * n)) drawRect(frame, Offset(0f, r * cell), Size(fw, cell))
                if (!isVoid(r * n + n - 1)) drawRect(frame, Offset(size.width - fw, r * cell), Size(fw, cell))
            }

            // Objekte der Top-Ebene
            for (i in 0 until n * n) {
                val t = state.top.getOrElse(i) { 0 }
                if (t == 0) continue
                val bmp = objectBmps[t] ?: continue
                drawImage(
                    bmp,
                    dstOffset = IntOffset((i % n) * cell.toInt(), (i / n) * cell.toInt()),
                    dstSize = IntSize(cell.toInt(), cell.toInt())
                )
            }

            // Fenster/Tür als Kanten-Markierung (kurzer Balken mittig auf der Kante)
            fun drawEdge(e: WallEdge, color: Color) {
                val c = e.c * cell; val r = e.r * cell
                val w = cell * 0.7f
                when (e.side) {
                    EdgeSide.N -> drawRect(color, Offset(c + (cell - w) / 2, r - thick / 2), Size(w, thick))
                    EdgeSide.S -> drawRect(color, Offset(c + (cell - w) / 2, r + cell - thick / 2), Size(w, thick))
                    EdgeSide.W -> drawRect(color, Offset(c - thick / 2, r + (cell - w) / 2), Size(thick, w))
                    EdgeSide.E -> drawRect(color, Offset(c + cell - thick / 2, r + (cell - w) / 2), Size(thick, w))
                }
            }
            for (e in state.windows) drawEdge(e, windowColor)
            for (e in state.doors) drawEdge(e, doorColor)
        }

        // Screenreader-Ebene: rein semantisches Zell-Raster (Column/Row/Box) über
        // dem Canvas, ohne Hintergrund und ohne eigenes Pointer-Input – Touch-
        // Gesten erreichen weiterhin das pointerInput des Parents. Zellen sind
        // rein über weight 1:1 verteilt und ändern die sichtbare Größe nicht.
        val voidRoomLabel = stringResource(R.string.murdoku_editor_room_void)
        val roomLabels = localizedEditorRoomNames(state.roomNames)
        val edgeMode = mode == EditorMode.WINDOW || mode == EditorMode.DOOR
        val edgeActionN = stringResource(R.string.editor_action_edge_n)
        val edgeActionS = stringResource(R.string.editor_action_edge_s)
        val edgeActionW = stringResource(R.string.editor_action_edge_w)
        val edgeActionE = stringResource(R.string.editor_action_edge_e)
        Column(Modifier.fillMaxSize()) {
            for (r in 0 until n) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    for (c in 0 until n) {
                        val cell = r * n + c
                        val region = state.regions.getOrElse(cell) { VOID_REGION }
                        val roomName = if (region == VOID_REGION) voidRoomLabel
                            else roomLabels.getOrElse(region) {
                                stringResource(R.string.murdoku_editor_room_fallback, region + 1)
                            }
                        val cellDesc = stringResource(R.string.editor_cd_cell, r + 1, c + 1, roomName)
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .semantics {
                                    contentDescription = cellDesc
                                    if (edgeMode) {
                                        // Fenster/Tür-Modus: je eine Aktion pro Kante
                                        // (eindeutige fx/fy-Koordinaten N/S/W/E)
                                        customActions = listOf(
                                            CustomAccessibilityAction(edgeActionN) {
                                                onToggleEdge(cell, 0.5f, 0f); true
                                            },
                                            CustomAccessibilityAction(edgeActionS) {
                                                onToggleEdge(cell, 0.5f, 1f); true
                                            },
                                            CustomAccessibilityAction(edgeActionW) {
                                                onToggleEdge(cell, 0f, 0.5f); true
                                            },
                                            CustomAccessibilityAction(edgeActionE) {
                                                onToggleEdge(cell, 1f, 0.5f); true
                                            },
                                        )
                                    } else {
                                        onClick { onPaintCell(cell); true }
                                    }
                                }
                        )
                    }
                }
            }
        }

    }
}
