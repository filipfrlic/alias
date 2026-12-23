package com.filipfrlic.alias.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.filipfrlic.alias.R
import com.filipfrlic.alias.domain.engine.MIN_CUSTOM_WORDS_ONLY
import com.filipfrlic.alias.domain.engine.parseCustomWords
import com.filipfrlic.alias.ui.components.GlowButton
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme

/**
 * Full-screen editor for the players' own words: one per line in a plain text field, so a teacher
 * can paste a vocabulary list and a party can type in its inside jokes. Nothing is written until
 * "Spremi"; back discards the edit.
 */
@Composable
fun CustomWordsDialog(
    words: List<String>,
    customOnly: Boolean,
    onSave: (words: List<String>, customOnly: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CustomWordsEditor(words, customOnly, onSave, onDismiss)
    }
}

@Composable
private fun CustomWordsEditor(
    words: List<String>,
    customOnly: Boolean,
    onSave: (words: List<String>, customOnly: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(words.joinToString("\n")) }
    var only by rememberSaveable { mutableStateOf(customOnly) }
    val parsed = remember(text) { parseCustomWords(text) }
    val canPlayAlone = parsed.size >= MIN_CUSTOM_WORDS_ONLY

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AliasColors.Background)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = AliasColors.OnBackground,
                )
            }
            Text(
                text = stringResource(R.string.custom_words),
                style = MaterialTheme.typography.headlineMedium,
                color = AliasColors.OnBackground,
                modifier = Modifier.semantics { heading() },
            )
        }
        Text(
            text = stringResource(R.string.custom_words_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = AliasColors.Muted,
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().weight(1f),
            placeholder = { Text(stringResource(R.string.custom_words_placeholder)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = AliasColors.OnBackground,
                unfocusedTextColor = AliasColors.OnBackground,
                focusedBorderColor = AliasColors.Primary,
                unfocusedBorderColor = AliasColors.Muted.copy(alpha = 0.4f),
                cursorColor = AliasColors.PrimaryGlow,
                focusedPlaceholderColor = AliasColors.Muted,
                unfocusedPlaceholderColor = AliasColors.Muted,
            ),
        )
        Text(
            text = pluralStringResource(R.plurals.custom_words_count, parsed.size, parsed.size),
            style = MaterialTheme.typography.bodyMedium,
            color = AliasColors.Muted,
        )
        SwitchRow(
            label = if (canPlayAlone) {
                stringResource(R.string.custom_words_only)
            } else {
                stringResource(R.string.custom_words_only_needs, MIN_CUSTOM_WORDS_ONLY)
            },
            checked = only && canPlayAlone,
            onCheckedChange = { only = it },
            enabled = canPlayAlone,
        )
        GlowButton(
            text = stringResource(R.string.save),
            onClick = { onSave(parsed, only && canPlayAlone) },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E, widthDp = 360, heightDp = 720)
@Composable
private fun CustomWordsEditorPreview() {
    AliasTheme {
        CustomWordsEditor(
            words = listOf("teta Marija", "Jarun", "ljetovanje na Visu"),
            customOnly = false,
            onSave = { _, _ -> },
            onDismiss = {},
        )
    }
}
