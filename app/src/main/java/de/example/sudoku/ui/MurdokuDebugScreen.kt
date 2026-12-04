package de.example.sudoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.model.MurdokuMessage
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState

/**
 * Debug-Ansicht fürs Murdoku-Rendering: zeichnet das Board Schritt für Schritt.
 * Schritt 0 = nur Grid, „Next" = + Hintergrund, dann pro „Next" ein weiteres Objekt
 * in Zeichenreihenfolge. Zoom/Pan frei per 2-Finger-Geste (Pinch) und Drag.
 */
@Composable
fun MurdokuDebugScreen(
    levels: List<BundledMurdokuLevel>,
    onBack: () -> Unit
) {
    // Level-Auswahl: bevorzugt Level mit Bett, sonst Level mit Objekten, sonst alle.
    val candidates = remember(levels) {
        val withObjects = levels.filter { l -> l.objects.any { it != 0 } }
        val withBed = withObjects.filter { l -> l.objects.contains(MurdokuObject.BED.ordinal + 1) }
        withBed.ifEmpty { withObjects }.ifEmpty { levels }
    }
    var levelIndex by rememberSaveable { mutableStateOf(0) }
    val level = candidates[levelIndex.coerceIn(0, candidates.lastIndex.coerceAtLeast(0))]

    val state = remember(level) { murdokuDebugState(level) }
    val layers = remember(state) { murdokuObjectLayers(state) }
    var step by rememberSaveable { mutableStateOf(0) }
    val maxStep = 1 + layers.size
    if (step > maxStep) step = 0

    val visibleObjects = (step - 1).coerceIn(0, layers.size)
    var boardPx by remember { mutableStateOf(0f) }
    var scale by rememberSaveable { mutableStateOf(1f) }
    var panX by remember { mutableStateOf(0f) }
    var panY by remember { mutableStateOf(0f) }
    fun resetView() {
        scale = 1f
        panX = 0f
        panY = 0f
    }
    val stepText = when {
        step == 0 -> "Schritt 0: nur Grid"
        step == 1 -> "Schritt 1: + Hintergrund (Räume/Texturen)"
        else -> {
            val l = layers[step - 2]
            val name = when (l) {
                is ObjectLayer.Multi -> stringResource(MurdokuObject.entries[l.group.type - 1].labelRes)
                is ObjectLayer.BedBackground -> stringResource(MurdokuObject.entries[l.group.type - 1].labelRes) + " (bed_background-Hintergrund)"
                is ObjectLayer.Background -> stringResource(MurdokuObject.entries[state.objectAt(l.cell) - 1].labelRes) + " (Hintergrund)"
                is ObjectLayer.Single -> stringResource(MurdokuObject.entries[state.objectAt(l.cell) - 1].labelRes)
            }
            "Schritt $step: + Objekt $visibleObjects/${layers.size} – $name"
        }
    }

    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Murdoku Debug", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onBack) { Text("Zurück") }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(onClick = {
                levelIndex = (levelIndex - 1 + candidates.size) % candidates.size
                step = 0
                resetView()
            }) { Text("◀") }
            Text("${level.title} (${levelIndex + 1}/${candidates.size})", fontSize = 13.sp, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = {
                levelIndex = (levelIndex + 1) % candidates.size
                step = 0
                resetView()
            }) { Text("▶") }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clipToBounds()
                .background(Color.White)
                .pointerInput(Unit) {
                    // Pinch-Zoom (2 Finger) + Pan (Drag); bei scale = 1 springt die Ansicht zurück.
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 10f)
                        if (newScale == 1f) {
                            resetView()
                        } else {
                            scale = newScale
                            panX += pan.x
                            panY += pan.y
                        }
                    }
                }
        ) {
            MurdokuBoard(
                state = state,
                showErrors = false,
                onSelect = {},
                debugStep = step,
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { boardPx = it.size.width.toFloat() }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        if (boardPx > 0f && scale > 1f) {
                            translationX = panX.coerceIn(boardPx - scale * boardPx, 0f)
                            translationY = panY.coerceIn(boardPx - scale * boardPx, 0f)
                        }
                    }
            )
        }

        Text(stepText, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                step = (step + 1) % (maxStep + 1)
                if (step < 2) resetView() else { panX = 0f; panY = 0f }
            }) { Text("Next") }
        }
    }
}

/** Baut den anzuzeigenden Zustand aus einem Level – rein visuell, ohne Spiellogik. */
internal fun murdokuDebugState(level: BundledMurdokuLevel): MurdokuState = MurdokuState(
    size = level.size,
    regions = level.regions,
    regionNames = level.regionNames,
    objects = level.objects,
    carpetFrames = level.carpetFrames,
    values = List(level.size * level.size) { 0 },
    marks = List(level.size * level.size) { 0 },
    names = level.names,
    isLoading = false,
    message = MurdokuMessage.LevelLoaded(level.title),
    levelTitle = level.title,
    customClueTexts = level.clueTexts,
    solutionHints = level.solutionHints,
    regionFloorTypes = level.regionFloorTypes,
    regionFillColors = level.regionFillColors,
    regionEdgeColors = level.regionEdgeColors,
    objectColors = level.objectColors,
    personNames = level.personNames,
    roomNames = level.roomNames,
    roomLabelPositions = level.roomLabelPositions
)
