package de.example.sudoku.ui

import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.model.MurdokuObject

/**
 * Debug-Ansicht für einzelne Objekte: komplettes Board wird gezeichnet.
 * Per ◀ ▶ wechselt man durch alle Objekte (Mehrzellen-Objekte wie Bett/Teppich
 * als eine Gruppe); die Ansicht zoomt automatisch bildfüllend auf das jeweilige
 * Objekt. Danach frei per 2-Finger-Geste zoomen/verschieben.
 */
@Composable
fun MurdokuObjectDebugScreen(
    levels: List<BundledMurdokuLevel>,
    onBack: () -> Unit
) {
    val candidates = remember(levels) {
        val withObjects = levels.filter { l -> l.objects.any { it != 0 } }
        withObjects.ifEmpty { levels }
    }
    var levelIndex by rememberSaveable { mutableStateOf(0) }
    val level = candidates[levelIndex.coerceIn(0, candidates.lastIndex.coerceAtLeast(0))]

    val state = remember(level) { murdokuDebugState(level) }
    val layers = remember(state) { murdokuObjectLayers(state) }
    val maxStep = 1 + layers.size

    // Alle sichtbaren Objekte in Zeichenreihenfolge: Multi-Gruppen + Ein-Zellen-Objekte.
    val objects = remember(layers, state) {
        layers.mapNotNull { l ->
            when (l) {
                is ObjectLayer.Multi -> ObjectEntry(l.group.type, l.group.cells)
                is ObjectLayer.Single -> ObjectEntry(state.objectAt(l.cell), listOf(l.cell))
                else -> null
            }
        }
    }
    var objIndex by rememberSaveable { mutableStateOf(0) }
    if (objects.isNotEmpty()) objIndex = objIndex.coerceIn(0, objects.lastIndex)
    val current = objects.getOrNull(objIndex)

    var boardPx by remember { mutableStateOf(0f) }
    var scale by rememberSaveable { mutableStateOf(1f) }
    var panX by remember { mutableStateOf(0f) }
    var panY by remember { mutableStateOf(0f) }
    // false = Auto-Zoom auf das aktuelle Objekt; true = User hat manuell gezoomt/verschoben.
    var manual by rememberSaveable { mutableStateOf(false) }

    /**
     * Auto-Zoom bildfüllend auf die Bounding-Box des Objekts (6 % Rand).
     * Liefert (scale, translationX, translationY) – graphicsLayer skaliert um den
     * Pivot (Board-Mitte), daher translation = s * (Mitte - Objekt-Mitte).
     */
    fun autoTransform(entry: ObjectEntry): Triple<Float, Float, Float>? {
        if (boardPx <= 0f) return null
        val n = state.width
        val m = state.height
        val rows = entry.cells.map { it / n }
        val cols = entry.cells.map { it % n }
        val x0 = cols.minOrNull()!! / n.toFloat()
        val y0 = rows.minOrNull()!! / m.toFloat()
        val x1 = (cols.maxOrNull()!! + 1) / n.toFloat()
        val y1 = (rows.maxOrNull()!! + 1) / m.toFloat()
        val rw = (x1 - x0) * boardPx
        val rh = (y1 - y0) * boardPx
        val s = ((0.94f * boardPx) / maxOf(rw, rh)).coerceIn(1f, 10f)
        // Kein Clamp: das Objekt soll exakt zentriert werden, auch wenn dadurch Board-Rand frei bleibt.
        val tx = s * (boardPx / 2f - (x0 + x1) / 2f * boardPx)
        val ty = s * (boardPx / 2f - (y0 + y1) / 2f * boardPx)
        return Triple(s, tx, ty)
    }

    val infoText = if (current == null) {
        "Keine Objekte in diesem Level"
    } else {
        val typeName = stringResource(MurdokuObject.entries[current.type - 1].labelRes)
        val cellNames = current.cells.joinToString(" ") { "R${it / state.width + 1}C${it % state.width + 1}" }
        "Objekt ${objIndex + 1}/${objects.size}: $typeName – ${current.cells.size} Zelle(n): $cellNames"
    }

    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Objekt-Debug", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onBack) { Text("Zurück") }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(onClick = {
                levelIndex = (levelIndex - 1 + candidates.size) % candidates.size
                objIndex = 0
                manual = false
            }) { Text("◀") }
            Text("${level.title} (${levelIndex + 1}/${candidates.size})", fontSize = 13.sp, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = {
                levelIndex = (levelIndex + 1) % candidates.size
                objIndex = 0
                manual = false
            }) { Text("▶") }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clipToBounds()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        manual = true
                        val newScale = (scale * zoom).coerceIn(1f, 10f)
                        if (newScale == 1f) {
                            scale = 1f
                            panX = 0f
                            panY = 0f
                        } else {
                            scale = newScale
                            panX += pan.x
                            panY += pan.y
                        }
                    }
                }
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { boardPx = it.size.width.toFloat() }
                    .graphicsLayer {
                        // Auto-Zoom auf das aktuelle Objekt, solange der User nicht manuell eingegriffen hat.
                        val auto = if (!manual) current?.let { autoTransform(it) } else null
                        if (auto != null) {
                            scaleX = auto.first
                            scaleY = auto.first
                            translationX = auto.second
                            translationY = auto.third
                        } else {
                            scaleX = scale
                            scaleY = scale
                            if (boardPx > 0f && scale > 1f) {
                                translationX = panX.coerceIn(boardPx - scale * boardPx, 0f)
                                translationY = panY.coerceIn(boardPx - scale * boardPx, 0f)
                            }
                        }
                    }
            ) {
                MurdokuBoard(
                    state = state,
                    showErrors = false,
                    onSelect = {},
                    debugStep = maxStep,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Text(infoText, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    if (objects.isNotEmpty()) objIndex = (objIndex - 1 + objects.size) % objects.size
                    manual = false
                },
                enabled = objects.size > 1
            ) { Text("◀ Objekt") }
            OutlinedButton(
                onClick = {
                    if (objects.isNotEmpty()) objIndex = (objIndex + 1) % objects.size
                    manual = false
                },
                enabled = objects.size > 1
            ) { Text("Objekt ▶") }
        }
    }
}

/** Ein anzeigbares Objekt: Typ (ordinal + 1) und belegte Zellen. */
private data class ObjectEntry(val type: Int, val cells: List<Int>)
