package de.example.sudoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.os.Build
import de.example.sudoku.R
import de.example.sudoku.model.AppLanguage
import de.example.sudoku.model.AppTheme
import de.example.sudoku.model.HelpMode
import de.example.sudoku.update.UpdateManager
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    showErrors: Boolean,
    currentTheme: AppTheme,
    onShowErrorsChange: (Boolean) -> Unit,
    onThemeChange: (AppTheme) -> Unit,
    helpMode: HelpMode = HelpMode.FULL,
    onHelpModeChange: (HelpMode) -> Unit = {},
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onOpenStats: () -> Unit = {},
    updateManager: UpdateManager
) {
    val colors = LocalSudokuColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateState by updateManager.state.collectAsStateWithLifecycle()

    val packageInfo = remember(context.packageName) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
    }
    val versionName = packageInfo?.versionName ?: "?"
    val versionCode = packageInfo?.let {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) it.longVersionCode
        else it.versionCode.toLong()
    } ?: 0L

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.btn_settings),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = colors.title
        )

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.settings_theme),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.title
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AppTheme.entries.forEach { theme ->
                        ThemeOptionRow(
                            theme = theme,
                            isSelected = currentTheme == theme,
                            onSelect = { onThemeChange(theme) }
                        )
                    }
                }
            }
        }

        // Sprache (WP37, D3): Auswahl wendet die Locale über recreate() an
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.settings_language),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.title
                )
                AppLanguage.entries.forEach { lang ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onLanguageChange(lang) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = language == lang,
                            onClick = { onLanguageChange(lang) }
                        )
                        Text(
                            stringResource(lang.labelRes),
                            fontSize = 14.sp,
                            color = colors.title
                        )
                    }
                }
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.settings_show_errors),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.title
                    )
                    Text(
                        stringResource(R.string.settings_show_errors_desc),
                        fontSize = 12.sp,
                        color = colors.subtitle
                    )
                }
                Switch(checked = showErrors, onCheckedChange = onShowErrorsChange)
            }
        }

        // Ermittlungshilfe Murdoku (Referenz settings.helpMode: Assistent/Kommissar/Meisterdetektiv)
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.murdoku_help_mode_title),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.title
                )
                HelpMode.entries.forEach { mode ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onHelpModeChange(mode) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = helpMode == mode,
                            onClick = { onHelpModeChange(mode) }
                        )
                        Text(
                            stringResource(mode.labelRes),
                            fontSize = 14.sp,
                            color = colors.title
                        )
                    }
                }
            }
        }

        // Menuepunkt: Statistik (siehe Issue #1)
        Card(
            Modifier.fillMaxWidth().clickable(onClick = onOpenStats),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.btn_stats),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.title,
                    modifier = Modifier.weight(1f)
                )
                Text("›", fontSize = 20.sp, color = colors.subtitle)
            }
        }

        // Info-Card: Version und Paketname des installierten Builds
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.settings_info_title),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.title
                )
                Text(
                    stringResource(R.string.settings_version, versionName, versionCode),
                    fontSize = 14.sp,
                    color = colors.subtitle
                )
                Text(
                    stringResource(R.string.settings_package, context.packageName),
                    fontSize = 12.sp,
                    color = colors.subtitle
                )
            }
        }

        // Update-Card: aktueller Self-Update-Status + manueller Check
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.settings_updates_title),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.title
                )
                Text(
                    updateStatusText(updateState),
                    fontSize = 13.sp,
                    color = colors.subtitle
                )
                Button(
                    onClick = { scope.launch { updateManager.checkForUpdate() } },
                    enabled = updateState !is UpdateManager.UiState.Checking &&
                        updateState !is UpdateManager.UiState.Downloading
                ) {
                    Text(stringResource(R.string.settings_check_updates))
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionRow(
    theme: AppTheme,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    val themeColors = getSudokuColors(theme)
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            RadioButton(selected = isSelected, onClick = null)
            Text(
                stringResource(theme.labelRes),
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }

        Row(
            modifier = Modifier
                .background(themeColors.boardBackground, shape = RoundedCornerShape(12.dp))
                .border(1.dp, themeColors.gridThin, shape = RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ColorDot(themeColors.boardBackground)
            ColorDot(themeColors.given)
            ColorDot(themeColors.entered)
        }
    }
}

@Composable
private fun ColorDot(color: Color) {
    Box(
        Modifier
            .size(12.dp)
            .background(color, CircleShape)
            .border(0.5.dp, Color.Gray.copy(alpha = 0.5f), CircleShape)
    )
}
