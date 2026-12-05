package com.filipfrlic.alias.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.R
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.WordLanguage
import com.filipfrlic.alias.ui.components.GlowButton
import com.filipfrlic.alias.ui.components.Stepper
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import kotlinx.coroutines.launch

private val SheetPadding = 20.dp
private val SectionSpacing = 20.dp
private val RowShape = RoundedCornerShape(12.dp)

/** Alpha for the resting outline of the sheet's controls. */
private const val OutlineAlpha = 0.4f

private val PointsRange = 10..200
private const val PointsStep = 5
private val SecondsRange = 30..180
private const val SecondsStep = 10

/**
 * Game settings as a modal bottom sheet.
 *
 * Every control writes through [onUpdateSettings] the moment it changes — the sheet holds no draft
 * of its own, so `Spremi` only closes it. Dismissing by swipe or scrim keeps the changes too, which
 * is what "write through immediately" is for: there is nothing to cancel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: GameSettings,
    languages: List<WordLanguage>,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Partially expanded would hide half the controls behind a drag; the sheet is short enough to
    // always show whole.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        containerColor = AliasColors.Surface,
        contentColor = AliasColors.OnBackground,
    ) {
        SettingsSheetContent(
            settings = settings,
            languages = languages,
            onUpdateSettings = onUpdateSettings,
            onSave = {
                // hide() animates; the sheet is only really gone once the animation finished, so
                // the state change that removes it from composition waits for that.
                scope.launch { sheetState.hide() }.invokeOnCompletion {
                    if (!sheetState.isVisible) onDismiss()
                }
            },
        )
    }
}

/** The sheet body, split out so it can be previewed without a dialog window. */
@Composable
private fun SettingsSheetContent(
    settings: GameSettings,
    languages: List<WordLanguage>,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Stepper's format is a plain lambda called with an arbitrary value, so the string has to be
    // looked up imperatively rather than with stringResource. LocalResources, not
    // LocalContext.current.resources: only the former re-reads on a Configuration change, so a
    // locale switch actually reformats the duration. Remembered so Stepper stays skippable across
    // recompositions.
    var customWordsOpen by rememberSaveable { mutableStateOf(false) }
    val resources = LocalResources.current
    val secondsFormat: (Int) -> String = remember(resources) {
        { seconds -> resources.getString(R.string.seconds_format, seconds) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // Guards the tall-font / short-screen case: the sheet never grows past the screen.
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SheetPadding)
            .padding(bottom = SheetPadding),
        verticalArrangement = Arrangement.spacedBy(SectionSpacing),
    ) {
        Text(
            text = stringResource(R.string.settings),
            style = MaterialTheme.typography.headlineMedium,
            color = AliasColors.OnBackground,
        )

        // One language means nothing to choose; the section only appears once there is a choice.
        if (languages.size > 1) {
            LanguagePicker(
                languages = languages,
                selected = settings.wordLanguage,
                onSelect = { language -> onUpdateSettings { it.copy(wordLanguage = language) } },
            )
        }

        Stepper(
            value = settings.pointsToWin,
            onValueChange = { points -> onUpdateSettings { it.copy(pointsToWin = points) } },
            range = PointsRange,
            step = PointsStep,
            label = stringResource(R.string.points_to_win),
            decreaseContentDescription = stringResource(R.string.cd_decrease_points),
            increaseContentDescription = stringResource(R.string.cd_increase_points),
        )

        Stepper(
            value = settings.roundSeconds,
            onValueChange = { seconds -> onUpdateSettings { it.copy(roundSeconds = seconds) } },
            range = SecondsRange,
            step = SecondsStep,
            label = stringResource(R.string.round_duration),
            format = secondsFormat,
            decreaseContentDescription = stringResource(R.string.cd_decrease_seconds),
            increaseContentDescription = stringResource(R.string.cd_increase_seconds),
        )

        SwitchRow(
            label = stringResource(R.string.skip_penalty),
            checked = settings.skipPenalty,
            onCheckedChange = { penalty -> onUpdateSettings { it.copy(skipPenalty = penalty) } },
        )

        SwitchRow(
            label = stringResource(R.string.sound),
            checked = settings.soundOn,
            onCheckedChange = { on -> onUpdateSettings { it.copy(soundOn = on) } },
        )

        CustomWordsRow(count = settings.customWords.size, onClick = { customWordsOpen = true })

        GlowButton(text = stringResource(R.string.save), onClick = onSave)
    }

    if (customWordsOpen) {
        CustomWordsDialog(
            words = settings.customWords,
            customOnly = settings.customWordsOnly,
            onSave = { words, only ->
                onUpdateSettings { it.copy(customWords = words, customWordsOnly = only) }
                customWordsOpen = false
            },
            onDismiss = { customWordsOpen = false },
        )
    }
}

/** "Vlastite riječi · 12 ›" — opens the editor. */
@Composable
private fun CustomWordsRow(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.custom_words),
            style = MaterialTheme.typography.bodyLarge,
            color = AliasColors.OnBackground,
            modifier = Modifier.weight(1f),
        )
        if (count > 0) {
            Text(text = "$count", style = MaterialTheme.typography.bodyLarge, color = AliasColors.Muted)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = AliasColors.Muted,
        )
    }
}

/** "Jezik riječi": one chip per language, each labelled in its own language. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguagePicker(
    languages: List<WordLanguage>,
    selected: WordLanguage,
    onSelect: (WordLanguage) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.word_language),
            style = MaterialTheme.typography.bodyLarge,
            color = AliasColors.OnBackground,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            languages.forEach { language ->
                FilterChip(
                    selected = language == selected,
                    onClick = { onSelect(language) },
                    label = { Text(language.autonym, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = AliasColors.SurfaceHigh,
                        labelColor = AliasColors.Muted,
                        selectedContainerColor = AliasColors.Primary,
                        selectedLabelColor = AliasColors.OnBackground,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = language == selected,
                        borderColor = AliasColors.Muted.copy(alpha = OutlineAlpha),
                        selectedBorderColor = AliasColors.Primary,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        // The whole row is the switch: the label is part of the target, not just the thumb.
        modifier = modifier
            .fillMaxWidth()
            .clip(RowShape)
            .toggleable(value = checked, onValueChange = onCheckedChange, enabled = enabled, role = Role.Switch)
            // The switch itself is only 32dp tall; the padding brings the row to 48dp.
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = AliasColors.OnBackground,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            enabled = enabled,
            // The toggleable row owns the click and the semantics; the switch is the indicator.
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AliasColors.OnBackground,
                checkedTrackColor = AliasColors.Primary,
                checkedBorderColor = AliasColors.Primary,
                uncheckedThumbColor = AliasColors.Muted,
                uncheckedTrackColor = AliasColors.SurfaceHigh,
                uncheckedBorderColor = AliasColors.Muted.copy(alpha = OutlineAlpha),
            ),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E, widthDp = 360)
@Composable
private fun SettingsSheetContentPreview() {
    AliasTheme {
        var settings by remember { mutableStateOf(GameSettings()) }
        Column(modifier = Modifier.background(AliasColors.Surface)) {
            SettingsSheetContent(
                settings = settings,
                languages = WordLanguage.entries,
                onUpdateSettings = { transform -> settings = transform(settings) },
                onSave = {},
            )
        }
    }
}
