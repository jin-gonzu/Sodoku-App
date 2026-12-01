package de.example.sudoku.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import de.example.sudoku.model.AppTheme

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
    val padBorder: Color,
    val victimCell: Color,
    val victimText: Color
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
    padBorder = Color(0xFFD8E4DE),
    victimCell = Color(0xFFF6D5D2),
    victimText = Color(0xFFB5473C)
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
    padBorder = Color(0xFF3A4A44),
    victimCell = Color(0xFF4A1F1B),
    victimText = Color(0xFFFF8A7A)
)

private val OrangeBlackSudokuColors = SudokuColors(
    title = Color(0xFFFF9800),
    subtitle = Color(0xFFCC7A00),
    info = Color(0xFFFFB74D),
    statLabel = Color(0xFFB36B00),
    statValue = Color(0xFFFFA726),
    error = Color(0xFFFF5252),
    boardBackground = Color(0xFF0D0D0D),
    gridThin = Color(0xFF3D250A),
    gridThick = Color(0xFFFF8C00),
    cellSelected = Color(0xFF6B3000),
    cellSameNumber = Color(0xFF472000),
    cellRelated = Color(0xFF211000),
    cellHintTarget = Color(0xFF9C4100),
    cellHintRelated = Color(0xFF421C00),
    given = Color(0xFFFFB74D),
    entered = Color(0xFFFF7700),
    note = Color(0xFFE68A00),
    cageLine = Color(0xFFFF8C00),
    cageLabel = Color(0xFFFFB74D),
    padBorder = Color(0xFF4A2500),
    victimCell = Color(0xFF4A1200),
    victimText = Color(0xFFFF5252)
)

private val ForestSudokuColors = SudokuColors(
    title = Color(0xFF1B3B2B),
    subtitle = Color(0xFF557A68),
    info = Color(0xFF3B604E),
    statLabel = Color(0xFF6B8E7C),
    statValue = Color(0xFF142E21),
    error = Color(0xFFC62828),
    boardBackground = Color(0xFFF2F5F3),
    gridThin = Color(0xFFA3C2B3),
    gridThick = Color(0xFF2C5E43),
    cellSelected = Color(0xFFBBE0CD),
    cellSameNumber = Color(0xFFCEEBDC),
    cellRelated = Color(0xFFE6F2EC),
    cellHintTarget = Color(0xFFFFD54F),
    cellHintRelated = Color(0xFFFFF3CD),
    given = Color(0xFF1B3B2B),
    entered = Color(0xFF2E7D32),
    note = Color(0xFF43A047),
    cageLine = Color(0xFF388E3C),
    cageLabel = Color(0xFF2E7D32),
    padBorder = Color(0xFFC2DFC3),
    victimCell = Color(0xFFF3D2CE),
    victimText = Color(0xFFC62828)
)

private val OceanSudokuColors = SudokuColors(
    title = Color(0xFFE2F1F8),
    subtitle = Color(0xFF81D4FA),
    info = Color(0xFFB3E5FC),
    statLabel = Color(0xFF4FC3F7),
    statValue = Color(0xFFE0F7FA),
    error = Color(0xFFFF5252),
    boardBackground = Color(0xFF0F172A),
    gridThin = Color(0xFF1E293B),
    gridThick = Color(0xFF0284C7),
    cellSelected = Color(0xFF0369A1),
    cellSameNumber = Color(0xFF075985),
    cellRelated = Color(0xFF1E293B),
    cellHintTarget = Color(0xFFD97706),
    cellHintRelated = Color(0xFF78350F),
    given = Color(0xFFE0F2FE),
    entered = Color(0xFF38BDF8),
    note = Color(0xFF7DD3FC),
    cageLine = Color(0xFF0284C7),
    cageLabel = Color(0xFF38BDF8),
    padBorder = Color(0xFF334155),
    victimCell = Color(0xFF4A1520),
    victimText = Color(0xFFFF5252)
)

private val PaperSudokuColors = SudokuColors(
    title = Color(0xFF3D2B1F),
    subtitle = Color(0xFF7C6455),
    info = Color(0xFF5A4537),
    statLabel = Color(0xFF8C7363),
    statValue = Color(0xFF2C1E15),
    error = Color(0xFFB71C1C),
    boardBackground = Color(0xFFFFFDF7),
    gridThin = Color(0xFFD9CBB7),
    gridThick = Color(0xFF5A4231),
    cellSelected = Color(0xFFE8D4B8),
    cellSameNumber = Color(0xFFF2E6D5),
    cellRelated = Color(0xFFFAF3E8),
    cellHintTarget = Color(0xFFF5B041),
    cellHintRelated = Color(0xFFFADBD8),
    given = Color(0xFF3D2B1F),
    entered = Color(0xFF8B4513),
    note = Color(0xFFA0522D),
    cageLine = Color(0xFF795548),
    cageLabel = Color(0xFF5D4037),
    padBorder = Color(0xFFE0D3C1),
    victimCell = Color(0xFFF2D8D0),
    victimText = Color(0xFFB71C1C)
)

private val MidnightSudokuColors = SudokuColors(
    title = Color(0xFFF3E8FF),
    subtitle = Color(0xFFC084FC),
    info = Color(0xFFE9D5FF),
    statLabel = Color(0xFFA855F7),
    statValue = Color(0xFFFAF5FF),
    error = Color(0xFFFF4D6D),
    boardBackground = Color(0xFF130F26),
    gridThin = Color(0xFF2A2247),
    gridThick = Color(0xFF8B5CF6),
    cellSelected = Color(0xFF5B21B6),
    cellSameNumber = Color(0xFF4C1D95),
    cellRelated = Color(0xFF1E1838),
    cellHintTarget = Color(0xFFF59E0B),
    cellHintRelated = Color(0xFF78350F),
    given = Color(0xFFF3E8FF),
    entered = Color(0xFF2DD4BF),
    note = Color(0xFFA7F3D0),
    cageLine = Color(0xFFA855F7),
    cageLabel = Color(0xFFC084FC),
    padBorder = Color(0xFF3B2D59),
    victimCell = Color(0xFF4A1030),
    victimText = Color(0xFFFF4D6D)
)

val LocalSudokuColors = staticCompositionLocalOf { LightSudokuColors }

fun getSudokuColors(theme: AppTheme): SudokuColors = when (theme) {
    AppTheme.LIGHT -> LightSudokuColors
    AppTheme.DARK -> DarkSudokuColors
    AppTheme.ORANGE_BLACK -> OrangeBlackSudokuColors
    AppTheme.FOREST -> ForestSudokuColors
    AppTheme.OCEAN -> OceanSudokuColors
    AppTheme.PAPER -> PaperSudokuColors
    AppTheme.MIDNIGHT -> MidnightSudokuColors
}

@Composable
fun SudokuTheme(theme: AppTheme = AppTheme.LIGHT, content: @Composable () -> Unit) {
    val colors = getSudokuColors(theme)
    val scheme = when (theme) {
        AppTheme.LIGHT -> lightColorScheme(
            primary = Color(0xFF236B5B),
            secondary = Color(0xFF6C8F84),
            background = Color(0xFFF6F8F7),
            surface = Color.White
        )
        AppTheme.DARK -> darkColorScheme(
            primary = Color(0xFF7FD1B9),
            onPrimary = Color(0xFF003A2F),
            secondary = Color(0xFF9DB9AE),
            background = Color(0xFF111816),
            surface = Color(0xFF1B2421)
        )
        AppTheme.ORANGE_BLACK -> darkColorScheme(
            primary = Color(0xFFFF8C00),
            onPrimary = Color.Black,
            secondary = Color(0xFFFFB74D),
            background = Color(0xFF000000),
            surface = Color(0xFF121212)
        )
        AppTheme.FOREST -> lightColorScheme(
            primary = Color(0xFF2E7D32),
            onPrimary = Color.White,
            secondary = Color(0xFF66BB6A),
            background = Color(0xFFEBF2EE),
            surface = Color(0xFFF7FAFA)
        )
        AppTheme.OCEAN -> darkColorScheme(
            primary = Color(0xFF38BDF8),
            onPrimary = Color(0xFF030712),
            secondary = Color(0xFF7DD3FC),
            background = Color(0xFF0B1120),
            surface = Color(0xFF0F172A)
        )
        AppTheme.PAPER -> lightColorScheme(
            primary = Color(0xFF8B4513),
            onPrimary = Color.White,
            secondary = Color(0xFFA0522D),
            background = Color(0xFFF8F1E5),
            surface = Color(0xFFFFFDF7)
        )
        AppTheme.MIDNIGHT -> darkColorScheme(
            primary = Color(0xFFA855F7),
            onPrimary = Color.White,
            secondary = Color(0xFF2DD4BF),
            background = Color(0xFF0B0818),
            surface = Color(0xFF130F26)
        )
    }
    CompositionLocalProvider(LocalSudokuColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
