package com.filipfrlic.alias.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.R
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.TeamDraft
import com.filipfrlic.alias.ui.components.GlowButton
import com.filipfrlic.alias.ui.components.GlowVariant
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.TeamColors

/** Mirrors `SetupViewModel`'s floor: below this the delete buttons disappear. */
private const val MinTeams = 2

private val ScreenPadding = 20.dp
private val CardShape = RoundedCornerShape(20.dp)
private val CardSpacing = 12.dp
private val FieldSpacing = 10.dp
private val ColorDotSize = 36.dp
private val TopBarHeight = 56.dp

/** Names are proper nouns, and every field leads to the next one. */
private val TeamFieldKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.Words,
    imeAction = ImeAction.Next,
)

/** Resting outline of a text field, matching the sheet's controls. */
private const val FieldOutlineAlpha = 0.4f

private const val GlowAlpha = 0.28f

/** Radius of the header glow as a fraction of the screen width. */
private const val GlowRadiusFactor = 0.9f

/**
 * Team roster editor: the only screen that takes typed input.
 *
 * State lives in `SetupViewModel`; this composable is deliberately ViewModel-free so it previews.
 * The one piece of state it does own is whether the settings sheet is open, which is pure UI.
 */
@Composable
fun TeamSetupScreen(
    teams: List<TeamDraft>,
    canStart: Boolean,
    settings: GameSettings,
    onAddTeam: () -> Unit,
    onRemoveTeam: (String) -> Unit,
    onUpdateTeam: (id: String, name: String?, player1: String?, player2: String?) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onBack: () -> Unit,
    onStart: (List<TeamDraft>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val newTeamFocus = remember { FocusRequester() }
    var knownTeamCount by rememberSaveable { mutableIntStateOf(teams.size) }

    LaunchedEffect(teams.size) {
        if (teams.size > knownTeamCount) {
            val lastIndex = teams.lastIndex
            listState.animateScrollToItem(lastIndex)
            // Scrolling the card into view is what composes it, and with it the focus requester
            // attached to its name field. The check keeps requestFocus from throwing in the corner
            // case where the scroll ended somewhere else (a removal racing the add).
            if (listState.layoutInfo.visibleItemsInfo.any { it.index == lastIndex }) {
                newTeamFocus.requestFocus()
            }
        }
        knownTeamCount = teams.size
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Full-bleed so the glow is not cut off at the status bar; the content below is what
            // keeps clear of the system bars.
            .drawBehind { drawHeaderGlow() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // safeDrawing is systemBars ∪ ime ∪ displayCutout, so this lifts the whole column
                // above the keyboard on its own; a separate imePadding() would be dead weight.
                .safeDrawingPadding()
                .padding(horizontal = ScreenPadding),
        ) {
            SetupTopBar(onBack = onBack, onOpenSettings = { settingsOpen = true })

            LazyColumn(
                modifier = Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(CardSpacing),
            ) {
                itemsIndexed(teams, key = { _, team -> team.id }) { index, team ->
                    TeamCard(
                        index = index,
                        team = team,
                        canRemove = teams.size > MinTeams,
                        // Only the last card can be the freshly added one.
                        nameFocusRequester = if (index == teams.lastIndex) newTeamFocus else null,
                        onUpdateTeam = onUpdateTeam,
                        onRemove = { onRemoveTeam(team.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(CardSpacing),
            ) {
                GlowButton(
                    text = stringResource(R.string.add_team),
                    onClick = onAddTeam,
                    variant = GlowVariant.Ghost,
                )
                GlowButton(
                    text = stringResource(R.string.start_game),
                    onClick = { onStart(teams) },
                    enabled = canStart,
                )
            }
        }
    }

    if (settingsOpen) {
        SettingsSheet(
            settings = settings,
            onUpdateSettings = onUpdateSettings,
            onDismiss = { settingsOpen = false },
        )
    }
}

@Composable
private fun SetupTopBar(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(TopBarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = AliasColors.OnBackground,
            )
        }
        // Equal-width icon buttons on both sides keep the title optically centred.
        Text(
            text = stringResource(R.string.teams),
            style = MaterialTheme.typography.headlineMedium,
            color = AliasColors.OnBackground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            // Lets TalkBack jump straight to the screen title with heading navigation.
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                tint = AliasColors.OnBackground,
            )
        }
    }
}

/**
 * One team: colour dot, name, and the two player names. [nameFocusRequester] is non-null only for
 * the card that a tap on "Dodaj tim" would have created.
 */
@Composable
private fun TeamCard(
    index: Int,
    team: TeamDraft,
    canRemove: Boolean,
    nameFocusRequester: FocusRequester?,
    onUpdateTeam: (id: String, name: String?, player1: String?, player2: String?) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = TeamColors[index % TeamColors.size]
    val fieldColors = teamFieldColors()

    Surface(modifier = modifier.fillMaxWidth(), color = AliasColors.Surface, shape = CardShape) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(FieldSpacing),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FieldSpacing),
            ) {
                Box(
                    modifier = Modifier
                        .size(ColorDotSize)
                        .background(accent, CircleShape)
                        // Decorative: the field's placeholder already says "Tim N".
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.titleLarge,
                        color = AliasColors.Background,
                        maxLines = 1,
                    )
                }

                TeamTextField(
                    resetKey = team.id,
                    draft = team.name,
                    onDraftChange = { onUpdateTeam(team.id, it, null, null) },
                    placeholder = stringResource(R.string.default_team_name, index + 1),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (nameFocusRequester != null) {
                                Modifier.focusRequester(nameFocusRequester)
                            } else {
                                Modifier
                            },
                        ),
                )

                if (canRemove) {
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_remove_team),
                            tint = AliasColors.Muted,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(FieldSpacing)) {
                TeamTextField(
                    resetKey = team.id,
                    draft = team.player1,
                    onDraftChange = { onUpdateTeam(team.id, null, it, null) },
                    placeholder = stringResource(R.string.player_1),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
                TeamTextField(
                    resetKey = team.id,
                    draft = team.player2,
                    onDraftChange = { onUpdateTeam(team.id, null, null, it) },
                    placeholder = stringResource(R.string.player_2),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * One field of a team card, buffered against the round trip through the view model.
 *
 * Rendering [draft] directly would send every keystroke out to the view model and wait a
 * recomposition for it to come back, which can cut an in-progress IME composition in half — which
 * is how the Croatian diacritics are typed. So the field renders its own [text] and only follows
 * the draft when the draft moved for some *other* reason than this field pushing it.
 *
 * Telling those two apart is the whole job, and it is why [lastPushed] exists: it records what this
 * field last sent outwards, so "draft != what I sent" means the change came from elsewhere.
 *
 * The draft is deliberately read through [rememberUpdatedState] rather than straight off the
 * parameter. `LaunchedEffect` captures its block when the key changes and then *dispatches* it, so
 * the body runs a frame later — by which time a burst of keystrokes (a swipe keyboard, a fast
 * typist, `adb shell input text`) has already moved both the draft and [text] on. Comparing the
 * captured parameter there would compare a stale value against a live one and write the stale text
 * back, dropping and reordering characters.
 */
@Composable
private fun TeamTextField(
    resetKey: String,
    draft: String,
    onDraftChange: (String) -> Unit,
    placeholder: String,
    colors: TextFieldColors,
    modifier: Modifier = Modifier,
) {
    var text by remember(resetKey) { mutableStateOf(draft) }
    var lastPushed by remember(resetKey) { mutableStateOf(draft) }
    val currentDraft by rememberUpdatedState(draft)

    LaunchedEffect(draft) {
        if (currentDraft != lastPushed) {
            text = currentDraft
            lastPushed = currentDraft
        }
    }

    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            lastPushed = it
            onDraftChange(it)
        },
        modifier = modifier,
        placeholder = { Text(placeholder) },
        singleLine = true,
        keyboardOptions = TeamFieldKeyboard,
        shape = MaterialTheme.shapes.small,
        colors = colors,
    )
}

/** Dark-surface text field: no fill, a muted resting outline, the brand purple on focus. */
@Composable
private fun teamFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AliasColors.OnBackground,
    unfocusedTextColor = AliasColors.OnBackground,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    cursorColor = AliasColors.PrimaryGlow,
    focusedBorderColor = AliasColors.Primary,
    unfocusedBorderColor = AliasColors.Muted.copy(alpha = FieldOutlineAlpha),
    focusedPlaceholderColor = AliasColors.Muted,
    unfocusedPlaceholderColor = AliasColors.Muted,
)

/** Soft purple halo behind the header, the design language's signature. */
private fun DrawScope.drawHeaderGlow() {
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(AliasColors.Primary.copy(alpha = GlowAlpha), Color.Transparent),
            center = Offset(size.width / 2f, 0f),
            radius = size.width * GlowRadiusFactor,
        ),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E, widthDp = 360, heightDp = 780)
@Composable
private fun TeamSetupScreenPreview() {
    AliasTheme {
        TeamSetupScreen(
            teams = listOf(
                TeamDraft(id = "a", name = "Lisice", player1 = "Ana", player2 = "Marko"),
                TeamDraft(id = "b", name = "", player1 = "Iva", player2 = ""),
                TeamDraft(id = "c", name = "Hobotnice", player1 = "Sara", player2 = "Petar"),
            ),
            canStart = true,
            settings = GameSettings(),
            onAddTeam = {},
            onRemoveTeam = {},
            onUpdateTeam = { _, _, _, _ -> },
            onUpdateSettings = {},
            onBack = {},
            onStart = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E, widthDp = 360, heightDp = 780)
@Composable
private fun TeamSetupScreenMinimumPreview() {
    AliasTheme {
        TeamSetupScreen(
            teams = listOf(TeamDraft(id = "a"), TeamDraft(id = "b")),
            canStart = true,
            settings = GameSettings(),
            onAddTeam = {},
            onRemoveTeam = {},
            onUpdateTeam = { _, _, _, _ -> },
            onUpdateSettings = {},
            onBack = {},
            onStart = {},
        )
    }
}
