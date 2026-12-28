package de.example.sudoku.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import de.example.sudoku.R

/**
 * Reset-Halte-Button (Referenz Toolbar.tsx): 700 ms gedrückt halten, der Ring füllt
 * sich – erst beim vollständigen Durchlauf wird reset() ausgeführt.
 */
@Composable
internal fun HoldToResetButton(
    enabled: Boolean,
    onReset: () -> Unit,
    contentDescription: String
) {
    var pressing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var showConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(pressing) {
        if (!pressing) {
            progress = 0f
            return@LaunchedEffect
        }
        val start = System.currentTimeMillis()
        while (pressing) {
            progress = ((System.currentTimeMillis() - start) / 700f).coerceIn(0f, 1f)
            if (progress >= 1f) {
                onReset()
                pressing = false
                break
            }
            delay(16)
        }
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .pointerInput(enabled) {
                if (enabled) {
                    detectTapGestures(onPress = {
                        pressing = true
                        tryAwaitRelease()
                        pressing = false
                    })
                }
            }
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
                if (!enabled) disabled()
                onClick {
                    if (!enabled) false
                    else {
                        showConfirm = true
                        true
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.size(34.dp),
            color = Color(0xFF1F1F1F),
            trackColor = Color(0xFFE0E0E0),
            strokeWidth = 3.dp
        )
        Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = null,
            tint = if (enabled) Color(0xFF1F1F1F) else Color(0xFFBDBDBD),
            modifier = Modifier.size(20.dp)
        )
    }
    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text(stringResource(R.string.murdoku_reset_confirm_title)) },
            text = { Text(stringResource(R.string.murdoku_reset_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    onReset()
                }) { Text(stringResource(R.string.btn_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}

/** Charakterkarte: Buchstabe, Name, Hinweise, Auswahl- und Platziert-Status. */
@Composable
internal fun SuspectCard(
    label: String,
    name: String,
    isVictim: Boolean,
    isSelected: Boolean,
    isPlaced: Boolean,
    clueTexts: List<String>,
    /** Merkmals-Kurztexte (Referenz: sichtbare Looks), leer = keine Anzeige. */
    traits: List<String> = emptyList(),
    /** Verwandte Karte (clueRefs.relatedSuspects): pulsiert, sobald die gewählte Person darauf verweist. */
    isRelated: Boolean = false,
    onClick: () -> Unit
) {
    // Pulsieren der verwandten Karten (Referenz: related cards pulse)
    val pulse = rememberInfiniteTransition(label = "relatedPulse")
    val relatedAlpha by pulse.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "relatedAlpha"
    )
    // Original-Stil (murdoku.com): runder Buchstaben-Avatar links,
    // daneben Name und Clue in einer hellen Sprechblasen-Karte.
    // Farben bewusst fest (nicht aus dem App-Theme) – Farbmodus ändert nichts.
    val ink = Color(0xFF1F1F1F)
    val avatarColor = personAvatarColor(label, isVictim)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isRelated && !isSelected) relatedAlpha else 1f),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFFE9F1FA) else Color(0xFFF7F7F5)
        ),
        border = if (isSelected) BorderStroke(2.dp, ink) else BorderStroke(1.dp, Color(0xFFDDDDD8)),
        onClick = onClick
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(avatarColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink
                    )
                    if (isPlaced && !isVictim) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            stringResource(R.string.murdoku_status_placed),
                            fontSize = 11.sp,
                            color = Color(0xFF777770)
                        )
                    }
                }
                if (traits.isNotEmpty()) {
                    Text(
                        traits.joinToString(" · "),
                        fontSize = 11.sp,
                        color = Color(0xFF8A8A83)
                    )
                }
                clueTexts.forEach { text ->
                    Text(text, fontSize = 13.sp, color = Color(0xFF444442))
                }
            }
        }
    }
}

/**
 * Runder Aktions-Button im murdoku.com-Original-Stil.
 * Farben sind bewusst fest kodiert (nicht aus dem App-Theme),
 * damit der Farbmodus die Murdoku-Ansicht nicht verändert.
 */
@Composable
internal fun MurdokuActionButton(
    container: Color,
    contentColor: Color,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (enabled) container else Color(0xFFE0E0E0))
            .clickable(enabled) { onClick() }
            // ergänzende statt ersetzende Semantics (Issue #54, TalkBack):
            // erhält die onClick-Aktion und den Disabled-Zustand von clickable
            .semantics {
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
