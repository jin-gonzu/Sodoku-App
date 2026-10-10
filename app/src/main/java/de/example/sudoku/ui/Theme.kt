package de.example.sudoku.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class SudokuColors(
    val title: Color,
    val subtitle: Color,
    val info: Color,
    val statLabel: Color,
    val statValue: Color,
    val error: Color,
    val boardBackground: Color,
    val gridThin: Color,
    val gridThick: Color,
    val cellSelected: Color,
    val cellSameNumber: Color,
    val cellRelated: Color,
    val cellHintTarget: Color,
    val cellHintRelated: Color,
    val given: Color,
    val entered: Color,
    val note: Color,
    val cageLine: Color,
    val cageLabel: Color,
    val padBorder: Color
)

private val LightSudokuColors = SudokuColors(
    title = Color(0xFF183D35),
    subtitle = Color(0xFF66756F),
    info = Color(0xFF47665C),
    statLabel = Color(0xFF718079),
    statValue = Color(0xFF203B33),
    error = Color(0xFFB5473C),
    boardBackground = Color.White,
    gridThin = Color(0xFF9DB3AA),
    gridThick = Color(0xFF263A34),
    cellSelected = Color(0xFFBBDCD1),
    cellSameNumber = Color(0xFFCDE8DE),
    cellRelated = Color(0xFFF0F6F3),
    cellHintTarget = Color(0xFFFFD54F),
    cellHintRelated = Color(0xFFFFF3CD),
    given = Color(0xFF263A34),
    entered = Color(0xFF236B5B),
    note = Color(0xFF55756A),
    cageLine = Color(0xFF54796B),
    cageLabel = Color(0xFF3C5A50),
    padBorder = Color(0xFFD8E4DE)
)

private val DarkSudokuColors = SudokuColors(
    title = Color(0xFFDDEEE8),
    subtitle = Color(0xFF9DB0A8),
    info = Color(0xFFA9C4BA),
    statLabel = Color(0xFF8FA39B),
    statValue = Color(0xFFD3E5DE),
    error = Color(0xFFFF8A7A),
    boardBackground = Color(0xFF1B2421),
    gridThin = Color(0xFF3E4E48),
    gridThick = Color(0xFFB7C9C1),
    cellSelected = Color(0xFF2F5A4D),
    cellSameNumber = Color(0xFF264A40),
    cellRelated = Color(0xFF232E2A),
    cellHintTarget = Color(0xFFC67C00),
    cellHintRelated = Color(0xFF4A3810),
    given = Color(0xFFE3EEE9),
    entered = Color(0xFF7FD1B9),
    note = Color(0xFF8FB0A4),
    cageLine = Color(0xFF7FA597),
    cageLabel = Color(0xFFA9C4BA),
    padBorder = Color(0xFF3A4A44)
)

val LocalSudokuColors = staticCompositionLocalOf { LightSudokuColors }

@Composable
fun SudokuTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkSudokuColors else LightSudokuColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = Color(0xFF7FD1B9),
            onPrimary = Color(0xFF003A2F),
            secondary = Color(0xFF9DB9AE),
            background = Color(0xFF111816),
            surface = Color(0xFF1B2421)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF236B5B),
            secondary = Color(0xFF6C8F84),
            background = Color(0xFFF6F8F7),
            surface = Color.White
        )
    }
    CompositionLocalProvider(LocalSudokuColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
