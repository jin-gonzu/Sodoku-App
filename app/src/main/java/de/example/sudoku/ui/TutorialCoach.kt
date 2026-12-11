package de.example.sudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.TutorialError
import de.example.sudoku.logic.murdoku.TutorialFlow
import de.example.sudoku.logic.murdoku.TutorialStep
import de.example.sudoku.logic.murdoku.TutorialStepKind

/**
 * Coach-Karte des Tutorials (WP35, Referenz: components/Coach.tsx + useTutorialFlow.ts).
 *
 * [TutorialTargets] registriert die Rechte der Spotlight-Ziele (Board, Verdächtigen,
 * Aktionsleiste, einzelne Buttons, Karten) in Fenster-Koordinaten; die Karte dimmt den
 * Screen und stanzt ein Loch um das Ziel (Spotlight) bzw. bleibt bei hellen Schritten
 * (note/place/cross) ohne Dimming und platziert sich seitlich der hervorgehobenen Zellen.
 */
class TutorialTargets {
    private val rects = mutableMapOf<String, Rect>()
    fun set(id: String, rect: Rect) {
        rects[id] = rect
    }
    fun get(id: String): Rect? = rects[id]
    /** Modifier, der das Layout-Rechtelement unter der Marke [id] registriert. */
    fun modifier(id: String): Modifier =
        Modifier.onGloballyPositioned { coords -> set(id, coords.boundsInWindow()) }
}

/** Titel-Ressource des Tutorial-Schritts [id]. */
@androidx.annotation.StringRes
internal fun tutorialTitleRes(id: String): Int = when (id) {
    "welcome" -> R.string.tutorial_welcome_title
    "goal" -> R.string.tutorial_goal_title
    "rules" -> R.string.tutorial_rules_title
    "board" -> R.string.tutorial_board_title
    "suspects" -> R.string.tutorial_suspects_title
    "terms" -> R.string.tutorial_terms_title
    "selectA" -> R.string.tutorial_selectA_title
    "noteA" -> R.string.tutorial_noteA_title
    "selectB" -> R.string.tutorial_selectB_title
    "noteB" -> R.string.tutorial_noteB_title
    "selectC" -> R.string.tutorial_selectC_title
    "placeC" -> R.string.tutorial_placeC_title
    "locked" -> R.string.tutorial_locked_title
    "selectB2" -> R.string.tutorial_selectB2_title
    "placeB" -> R.string.tutorial_placeB_title
    "selectA2" -> R.string.tutorial_selectA2_title
    "placeA" -> R.string.tutorial_placeA_title
    "tools" -> R.string.tutorial_tools_title
    "selectV" -> R.string.tutorial_selectV_title
    "placeV" -> R.string.tutorial_placeV_title
    "solve" -> R.string.tutorial_solve_title
    "verdict" -> R.string.tutorial_verdict_title
    "w_intro" -> R.string.tutorial_w_intro_title
    "w_selectE" -> R.string.tutorial_w_selectE_title
    "w_rowE" -> R.string.tutorial_w_rowE_title
    "w_armX" -> R.string.tutorial_w_armX_title
    "w_crossE" -> R.string.tutorial_w_crossE_title
    "w_selectA" -> R.string.tutorial_w_selectA_title
    "w_noteA" -> R.string.tutorial_w_noteA_title
    "w_selectB" -> R.string.tutorial_w_selectB_title
    "w_noteB" -> R.string.tutorial_w_noteB_title
    "w_rowsAB" -> R.string.tutorial_w_rowsAB_title
    "w_crossAB" -> R.string.tutorial_w_crossAB_title
    "w_selectC" -> R.string.tutorial_w_selectC_title
    "w_placeC" -> R.string.tutorial_w_placeC_title
    "w_hintBtn" -> R.string.tutorial_w_hintBtn_title
    "w_hintShown" -> R.string.tutorial_w_hintShown_title
    "w_settingsBtn" -> R.string.tutorial_w_settingsBtn_title
    "w_settingsOpen" -> R.string.tutorial_w_settingsOpen_title
    "w_selectD" -> R.string.tutorial_w_selectD_title
    "w_placeD" -> R.string.tutorial_w_placeD_title
    "w_selectE2" -> R.string.tutorial_w_selectE2_title
    "w_placeE" -> R.string.tutorial_w_placeE_title
    "w_selectB2" -> R.string.tutorial_w_selectB2_title
    "w_placeB" -> R.string.tutorial_w_placeB_title
    "w_selectA2" -> R.string.tutorial_w_selectA2_title
    "w_placeA" -> R.string.tutorial_w_placeA_title
    "w_selectV" -> R.string.tutorial_w_selectV_title
    "w_placeV" -> R.string.tutorial_w_placeV_title
    "w_solve" -> R.string.tutorial_w_solve_title
    else -> R.string.tutorial_welcome_title
}

/** Body-Ressource des Tutorial-Schritts [id]. */
@androidx.annotation.StringRes
internal fun tutorialBodyRes(id: String): Int = when (id) {
    "welcome" -> R.string.tutorial_welcome_body
    "goal" -> R.string.tutorial_goal_body
    "rules" -> R.string.tutorial_rules_body
    "board" -> R.string.tutorial_board_body
    "suspects" -> R.string.tutorial_suspects_body
    "terms" -> R.string.tutorial_terms_body
    "selectA" -> R.string.tutorial_selectA_body
    "noteA" -> R.string.tutorial_noteA_body
    "selectB" -> R.string.tutorial_selectB_body
    "noteB" -> R.string.tutorial_noteB_body
    "selectC" -> R.string.tutorial_selectC_body
    "placeC" -> R.string.tutorial_placeC_body
    "locked" -> R.string.tutorial_locked_body
    "selectB2" -> R.string.tutorial_selectB2_body
    "placeB" -> R.string.tutorial_placeB_body
    "selectA2" -> R.string.tutorial_selectA2_body
    "placeA" -> R.string.tutorial_placeA_body
    "tools" -> R.string.tutorial_tools_body
    "selectV" -> R.string.tutorial_selectV_body
    "placeV" -> R.string.tutorial_placeV_body
    "solve" -> R.string.tutorial_solve_body
    "verdict" -> R.string.tutorial_verdict_body
    "w_intro" -> R.string.tutorial_w_intro_body
    "w_selectE" -> R.string.tutorial_w_selectE_body
    "w_rowE" -> R.string.tutorial_w_rowE_body
    "w_armX" -> R.string.tutorial_w_armX_body
    "w_crossE" -> R.string.tutorial_w_crossE_body
    "w_selectA" -> R.string.tutorial_w_selectA_body
    "w_noteA" -> R.string.tutorial_w_noteA_body
    "w_selectB" -> R.string.tutorial_w_selectB_body
    "w_noteB" -> R.string.tutorial_w_noteB_body
    "w_rowsAB" -> R.string.tutorial_w_rowsAB_body
    "w_crossAB" -> R.string.tutorial_w_crossAB_body
    "w_selectC" -> R.string.tutorial_w_selectC_body
    "w_placeC" -> R.string.tutorial_w_placeC_body
    "w_hintBtn" -> R.string.tutorial_w_hintBtn_body
    "w_hintShown" -> R.string.tutorial_w_hintShown_body
    "w_settingsBtn" -> R.string.tutorial_w_settingsBtn_body
    "w_settingsOpen" -> R.string.tutorial_w_settingsOpen_body
    "w_selectD" -> R.string.tutorial_w_selectD_body
    "w_placeD" -> R.string.tutorial_w_placeD_body
    "w_selectE2" -> R.string.tutorial_w_selectE2_body
    "w_placeE" -> R.string.tutorial_w_placeE_body
    "w_selectB2" -> R.string.tutorial_w_selectB2_body
    "w_placeB" -> R.string.tutorial_w_placeB_body
    "w_selectA2" -> R.string.tutorial_w_selectA2_body
    "w_placeA" -> R.string.tutorial_w_placeA_body
    "w_selectV" -> R.string.tutorial_w_selectV_body
    "w_placeV" -> R.string.tutorial_w_placeV_body
    "w_solve" -> R.string.tutorial_w_solve_body
    else -> R.string.tutorial_welcome_body
}

/** Fehlertext der Coach-Karte (Referenz tutorial.err.*). */
@Composable
internal fun tutorialErrorText(error: TutorialError, nameOf: (Int) -> String, who: Int): String {
    val name = nameOf(who)
    return when (error) {
        TutorialError.WRONG_SELECT -> stringResource(R.string.tutorial_err_wrong_select, name)
        TutorialError.SELECT_FIRST -> stringResource(R.string.tutorial_err_select_first, name)
        TutorialError.STAY_WITH -> stringResource(R.string.tutorial_err_stay_with, name)
        TutorialError.NOT_CANDIDATE -> stringResource(R.string.tutorial_err_not_candidate, name)
        TutorialError.HOLD_TO_PLACE -> stringResource(R.string.tutorial_err_hold_to_place)
        TutorialError.TAP_FOR_NOTE -> stringResource(R.string.tutorial_err_tap_for_note)
        TutorialError.WRONG_CELL -> stringResource(R.string.tutorial_err_wrong_cell)
        TutorialError.ARM_CROSS -> stringResource(R.string.tutorial_err_arm_cross)
        TutorialError.CROSS_WRONG -> stringResource(R.string.tutorial_err_cross_wrong)
        TutorialError.MARK_ONLY -> stringResource(R.string.tutorial_err_mark_only)
    }
}

/**
 * Coach-Overlay: dimmt bei dim-Schritten (Spotlight-Loch um das Ziel) und zeichnet die
 * Coach-Karte (Schritt-Zähler, Titel, Text, Fehlermeldung, Weiter/Überspringen).
 * Muss als LETZTES Element der Composition stehen (liegt oben). Bei hellen Schritten
 * (note/place/cross) bleibt das Brett bedienbar – das Overlay verbraucht dann keine Taps.
 */
@Composable
fun TutorialCoachOverlay(
    flow: TutorialFlow,
    targets: TutorialTargets,
    nameOf: (Int) -> String,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    if (!flow.active) return
    val step = flow.step
    val dimColor = Color.Black.copy(alpha = 0.55f)
    // Fenster-Koordinaten des Overlay-Rahmens – Ziel-Rechte liegen ebenfalls in
    // Fenster-Koordinaten (boundsInWindow); fürs Zeichnen hierher umrechnen.
    var origin by remember { mutableStateOf(Rect.Zero) }

    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.boundsInWindow() }) {
        // Dimming + Spotlight (nur bei dim-Schritten; blockiert dann alle Taps)
        if (flow.dim) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    // dimmend = keine Bedienung dahinter: alle Pointer-Events konsumieren
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            ) {
                val target = targets.get(flow.target)?.let { t ->
                    // Fenster- → Overlay-Koordinaten
                    Rect(t.left - origin.left, t.top - origin.top, t.right - origin.left, t.bottom - origin.top)
                }
                if (target != null) {
                    val pad = 6.dp.toPx()
                    val holeRect = Rect(
                        left = target.left - pad, top = target.top - pad,
                        right = target.right + pad, bottom = target.bottom + pad
                    ).let { r ->
                        Rect(
                            left = r.left.coerceAtLeast(0f), top = r.top.coerceAtLeast(0f),
                            right = r.right.coerceAtMost(size.width), bottom = r.bottom.coerceAtMost(size.height)
                        )
                    }
                    val path = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(Rect(0f, 0f, size.width, size.height))
                        addRect(holeRect)
                    }
                    drawPath(path, dimColor)
                } else {
                    drawRect(dimColor, topLeft = Offset.Zero, size = size)
                }
            }
        }
        // Karte
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = when {
                flow.dialogStep -> Alignment.TopCenter
                !flow.dim -> if (flow.cardSide == "top") Alignment.TopCenter else Alignment.BottomCenter
                else -> Alignment.Center
            }
        ) {
            Card(
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFBFAF4)),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Detektiv-Badge (Referenz: 🕵️ – als farbiger Punkt ohne Emoji)
                        Canvas(Modifier.size(18.dp)) {
                            drawCircle(Color(0xFF3A63D9))
                            drawCircle(Color.White, radius = size.minDimension / 5f)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.tutorial_step, flow.index + 1, flow.stepCount),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF6B6B66)
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onSkip) {
                            Text(stringResource(R.string.tutorial_skip), fontSize = 12.sp)
                        }
                    }
                    Text(
                        stringResource(tutorialTitleRes(step.id)),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1F1F1F)
                    )
                    Text(
                        stringResource(tutorialBodyRes(step.id)),
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        color = Color(0xFF444442)
                    )
                    flow.error?.let { err ->
                        Text(
                            tutorialErrorText(err, nameOf, step.who),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFB3261E)
                        )
                    }
                    if (flow.showNext) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Button(onClick = onNext) {
                                Text(stringResource(R.string.tutorial_next))
                            }
                        }
                    }
                }
            }
        }
    }
}
