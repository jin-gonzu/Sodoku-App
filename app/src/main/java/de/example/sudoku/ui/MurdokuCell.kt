package de.example.sudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.personLabel

/** X-Markierung als PNG in der Zelle, zentriert, mit Pop-Skalierung. */
@Composable
internal fun XMarkImage(
    xBmp: androidx.compose.ui.graphics.ImageBitmap,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val side = minOf(this.size.width, this.size.height) * 0.64f * scale
        val dx = (this.size.width - side) / 2f
        val dy = (this.size.height - side) / 2f
        drawImage(
            xBmp,
            dstOffset = IntOffset(dx.toInt(), dy.toInt()),
            dstSize = IntSize(side.toInt(), side.toInt())
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MurdokuCell(
    index: Int,
    size: Int,
    person: Int,
    /** Void-Zelle (kein Raum, E2): nackter Hintergrund, ohne Inhalt und ohne Interaktion. */
    isVoid: Boolean = false,
    isGiven: Boolean,
    isVictim: Boolean,
    victimPerson: Int,
    objectType: Int,
    isWrong: Boolean,
    /** Hinweis dieser Person ist verletzt -> roter Ring mit schwarzem Rand um die Figur. */
    clueViolated: Boolean = false,
    selectedPerson: Int,
    markedForSelected: Boolean,
    hasAnyMark: Boolean,
    /** Bitmaske der Notizen auf dieser Zelle (Bit p-1 = kleiner Buchstabe der Person p). */
    noteMask: Int,
    suppressObjectSprite: Boolean,
    objectBmp: androidx.compose.ui.graphics.ImageBitmap?,
    /** Zweite Ebene (obj_*_02.png, mit zweiter Objektfarbe/Ebene 1 gefärbt) über dem Objekt-Sprite, sonst null. */
    objectBackgroundBmp: androidx.compose.ui.graphics.ImageBitmap? = null,
    /** X-Markierung zeichnen (Zelle in Zeile/Spalte einer platzierten Person). */
    showX: Boolean = false,
    xBmp: androidx.compose.ui.graphics.ImageBitmap? = null,
    xScale: Float = 1f,
    onSelect: (Int) -> Unit,
    onLongSelect: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MurdokuPalette
    val haptic = LocalHapticFeedback.current
    val row = index / size + 1
    val col = index % size + 1
    if (isVoid) {
        // Leeres Außen (Referenz VOID_ROOM): kein Fill, kein Grid, keine Umrandung –
        // nur der nackte Brett-Hintergrund; nicht anwählbar.
        Box(modifier.fillMaxSize())
        return
    }
    val description = when {
        isVictim -> stringResource(R.string.murdoku_cd_cell_victim, row, col)
        person != 0 -> stringResource(R.string.murdoku_cd_cell_person, row, col, personLabel(person, victimPerson))
        markedForSelected -> stringResource(R.string.murdoku_cd_cell_marked, row, col, personLabel(selectedPerson, victimPerson))
        objectType != 0 -> stringResource(
            R.string.murdoku_cd_cell_object,
            row, col, stringResource(MurdokuObject.entries[objectType - 1].labelRes)
        )
        else -> stringResource(R.string.murdoku_cd_cell_empty, row, col)
    }
    val placeActionLabel = stringResource(R.string.murdoku_action_place_person)

    // LongPress-Fortschritt: Ring lädt sich bis zum LongPress-Timeout auf.
    var pressing by remember { mutableStateOf(false) }
    var pressProgress by remember { mutableStateOf(0f) }
    // Referenz LONGPRESS_MS = 1000 (BoardCanvas.tsx)
    var lpTimeout by remember { mutableStateOf(MurdokuRules.LONG_PRESS_MS) }
    LaunchedEffect(pressing, lpTimeout) {
        if (!pressing) { pressProgress = 0f; return@LaunchedEffect }
        val start = System.currentTimeMillis()
        while (pressing) {
            pressProgress = ((System.currentTimeMillis() - start) / lpTimeout.toFloat()).coerceIn(0f, 1f)
            if (pressProgress >= 1f) break
            delay(16)
        }
    }
    val gestureModifier = if (onLongSelect != null) {
        Modifier.pointerInput(index, onLongSelect) {
            lpTimeout = MurdokuRules.LONG_PRESS_MS
            detectTapGestures(
                onTap = { onSelect(index) },
                onLongPress = {
                    // Referenz: leichter Haptik-Tick beim Long-Press (haptics.ts)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongSelect.invoke(index)
                },
                onPress = {
                    pressing = true
                    tryAwaitRelease()
                    pressing = false
                }
            )
        }
    } else {
        Modifier.combinedClickable(onClick = { onSelect(index) })
    }
    Box(
        modifier.then(gestureModifier)
            // ergänzende statt ersetzende Semantics: clearAndSetSemantics hätte
            // die onClick-Aktion von combinedClickable gelöscht (Issue #54, TalkBack).
            // detectTapGestures setzt gar keine Semantics-Aktion – die Aktivierung
            // für Screen Reader wird deshalb explizit angeboten.
            .semantics {
                contentDescription = description
                if (onLongSelect != null) {
                    onClick { onSelect(index); true }
                    onLongClick { onLongSelect.invoke(index); true }
                    customActions = listOf(
                        CustomAccessibilityAction(placeActionLabel) {
                            onLongSelect.invoke(index)
                            true
                        }
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // X-Schicht: unter nicht begehbaren Objekten (z. B. Tisch), über begehbaren
        // (Stuhl, Bett) und leerem Boden – Bett/Tisch-Sprites liegen in Ebene 3 darunter.
        val objWalkable = objectType != 0 && MurdokuObject.entries[objectType - 1].walkable
        if (showX && xBmp != null && !objWalkable) {
            XMarkImage(xBmp, xScale, Modifier.fillMaxSize(0.88f).align(Alignment.Center))
        }
        // Bei Mehrzellen-Objekten zeichnet das Board ein Sprite über alle Zellen –
        // die Zelle selbst zeichnet dann kein Ein-Zellen-Sprite mehr.
        if (objectType != 0 && !suppressObjectSprite) {
            Image(
                painter = objectBmp?.let { BitmapPainter(it) }
                    ?: painterResource(MurdokuObject.entries[objectType - 1].drawableRes),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.88f),
                contentScale = ContentScale.Fit
            )
        }
        // Zweite Ebene (obj_*_02.png) malt die Zelle NACH dem Objekt-Sprite darüber
        // (gleiches Ziel-Rechteck, da gleiche Seitenverhältnisse), mit zweiter Objektfarbe (Ebene 1) gefärbt.
        if (objectBackgroundBmp != null) {
            Image(
                painter = BitmapPainter(objectBackgroundBmp),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.88f),
                contentScale = ContentScale.Fit
            )
        }
        if (showX && xBmp != null && objWalkable) {
            XMarkImage(xBmp, xScale, Modifier.fillMaxSize(0.88f).align(Alignment.Center))
        }
        // ✕-Markierung als X-PNG (wie die Auto-X) – unabhängig vom ausgewählten Suspect:
        // sobald das Feld IRGENDEINE Markierung trägt, steht das X auf dem Grid.
        if (hasAnyMark && xBmp != null) {
            XMarkImage(xBmp, 1f, Modifier.fillMaxSize(0.88f).align(Alignment.Center))
        }
        if (person != 0 || isVictim) {
            // Nur der Buchstabe: transparenter Hintergrund, schwarze Kontur,
            // Füllfarbe = Avatar-/Kartenfarbe des Suspects (Opfer „V“ in Rot).
            val label = personLabel(if (person != 0) person else victimPerson, victimPerson)
            val letterColor = personAvatarColor(label, isVictim)
            val fontSp = (30 - size).coerceIn(11, 24).sp
            Canvas(Modifier.fillMaxSize(0.88f).align(Alignment.Center)) {
                val textSize = with(density) { fontSp.toPx() }
                val outline = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    style = android.graphics.Paint.Style.STROKE
                    color = 0xFF000000.toInt()
                    strokeWidth = textSize * 0.14f
                    this.textSize = textSize
                }
                val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    style = android.graphics.Paint.Style.FILL
                    color = letterColor.toArgb()
                    this.textSize = textSize
                }
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f + textSize * 0.35f
                drawContext.canvas.nativeCanvas.drawText(label, cx, cy, outline)
                drawContext.canvas.nativeCanvas.drawText(label, cx, cy, fillPaint)
                // Verletzter Hinweis: roter Ring mit schwarzem Rand um die Figur
                if (clueViolated) {
                    val ringCx = this.size.width / 2f
                    val ringCy = this.size.height / 2f
                    val ringR = minOf(this.size.width, this.size.height) * 0.44f
                    drawArc(Color(0xFF000000), 0f, 360f, false,
                        style = Stroke(textSize * 0.18f),
                        topLeft = Offset(ringCx - ringR, ringCy - ringR),
                        size = Size(ringR * 2f, ringR * 2f)
                    )
                    drawArc(Color(0xFFD32F2F), 0f, 360f, false,
                        style = Stroke(textSize * 0.10f),
                        topLeft = Offset(ringCx - ringR, ringCy - ringR),
                        size = Size(ringR * 2f, ringR * 2f)
                    )
                }
            }
        }
        // Notizen: kleine Buchstaben der auf diesem Feld gemerkten Personen (oben links) –
        // jede Person in ihrer eigenen Farbe mit schwarzem Rand (wie die große Figur).
        if (noteMask != 0) {
            val letters = (1..size)
                .filter { (noteMask shr (it - 1)) and 1 == 1 }
                .map { personLabel(it, victimPerson) }
            Canvas(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(2.dp)
                    .fillMaxWidth(0.7f)
                    .fillMaxHeight(0.55f)
            ) {
                val textSize = with(density) { (22 - size).coerceIn(10, 18).sp.toPx() }
                val letterWidth = textSize * 0.62f
                val cy = this.size.height * 0.5f
                letters.forEachIndexed { idx, label ->
                    val cx = letterWidth * (idx + 0.5f)
                    val outline = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = android.graphics.Paint.Align.CENTER
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        style = android.graphics.Paint.Style.STROKE
                        color = 0xFF000000.toInt()
                        strokeWidth = textSize * 0.16f
                        this.textSize = textSize
                    }
                    val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = android.graphics.Paint.Align.CENTER
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        style = android.graphics.Paint.Style.FILL
                        color = personAvatarColor(label, false).toArgb()
                        this.textSize = textSize
                    }
                    drawContext.canvas.nativeCanvas.drawText(label, cx, cy, outline)
                    drawContext.canvas.nativeCanvas.drawText(label, cx, cy, fill)
                }
            }
        }

        // Lade-Ring während des LongPress (zeigt, wie lange es noch dauert)
        if (pressProgress > 0f) {
            Canvas(Modifier.fillMaxSize(0.72f).align(Alignment.Center)) {
                val stroke = minOf(this.size.width, this.size.height) * 0.09f
                drawArc(Color(0x40000000), -90f, 360f, false, style = Stroke(stroke))
                drawArc(
                    Color(0xFF111111), -90f, 360f * pressProgress, false,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }
    }
}
