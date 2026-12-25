package app.sonora.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sonora.music.account.AccountUiState
import app.sonora.music.playback.GlassMode
import app.sonora.music.playback.ThemeMode
import coil.compose.AsyncImage

private val THEME_OPTIONS = listOf(
    ThemeMode.DARK to "Dark",
    ThemeMode.LIGHT to "Light",
    ThemeMode.FOLLOW_SYSTEM to "Follow System",
)

private val GLASS_OPTIONS = listOf(
    GlassMode.OFF to "Off",
    GlassMode.FROSTED to "Frosted glass",
    GlassMode.LIQUID to "Liquid glass",
)

/**
 * Account popup opened from the profile button. Shows the local account and a
 * Settings entry; Settings swaps the sheet content to the appearance options.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountSheet(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    glassMode: GlassMode,
    onGlassModeChange: (GlassMode) -> Unit,
    showStatsForNerds: Boolean,
    onShowStatsForNerdsChange: (Boolean) -> Unit,
    accountState: AccountUiState = AccountUiState(),
    onAddAccount: () -> Unit = {},
    onReconnectAccount: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            )
        },
    ) {
        if (showSettings) {
            SettingsContent(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                glassMode = glassMode,
                onGlassModeChange = onGlassModeChange,
                showStatsForNerds = showStatsForNerds,
                onShowStatsForNerdsChange = onShowStatsForNerdsChange,
                onBack = { showSettings = false },
            )
        } else {
            AccountContent(
                accountState = accountState,
                onAddAccount = onAddAccount,
                onReconnectAccount = onReconnectAccount,
                onSignOut = onSignOut,
                onOpenSettings = { showSettings = true },
            )
        }
    }
}

@Composable
private fun AccountContent(
    accountState: AccountUiState,
    onAddAccount: () -> Unit,
    onReconnectAccount: () -> Unit,
    onSignOut: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val session = accountState.session
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        SheetTitle(text = "Account")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                PersonGlyph(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
            ) {
                Text(
                    text = "This device",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Local library and streaming",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CheckGlyph(color = MaterialTheme.colorScheme.primary)
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 24.dp),
        )
        when {
            session != null -> {
                AccountRow(
                    title = session.profile?.name?.takeIf { it.isNotBlank() } ?: "Google account",
                    subtitle = listOfNotNull(
                        session.profile?.email?.takeIf { it.isNotBlank() },
                        session.profile?.channelHandle?.takeIf { it.isNotBlank() },
                    ).firstOrNull() ?: "YouTube Music",
                    thumbnailUrl = session.profile?.thumbnailUrl,
                    connected = true,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onReconnectAccount) { Text("Reconnect") }
                    TextButton(onClick = onSignOut) { Text("Sign out") }
                }
            }
            accountState.needsReconnect -> {
                AccountRow(
                    title = "Google account",
                    subtitle = if (accountState.isConnecting) {
                        "Connecting…"
                    } else {
                        "Session expired · reconnect to see your library"
                    },
                    thumbnailUrl = null,
                    connected = false,
                    trailingChevron = !accountState.isConnecting,
                    onClick = if (accountState.isConnecting) null else onReconnectAccount,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onReconnectAccount, enabled = !accountState.isConnecting) {
                        Text("Reconnect")
                    }
                    TextButton(onClick = onSignOut, enabled = !accountState.isConnecting) {
                        Text("Sign out")
                    }
                }
            }
            else -> {
                AccountRow(
                    title = "Add an account",
                    subtitle = if (accountState.isConnecting) {
                        "Connecting…"
                    } else {
                        "Google · YouTube Music playlists, artists, albums"
                    },
                    thumbnailUrl = null,
                    connected = false,
                    trailingChevron = !accountState.isConnecting,
                    onClick = if (accountState.isConnecting) null else onAddAccount,
                )
            }
        }
        if (session == null) {
            Text(
                text = "Sonora connects directly to YouTube Music with an unofficial API. " +
                    "Your Google session is stored encrypted on this device, and Sonora never " +
                    "sees your Google password.",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 4.dp),
            )
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 24.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clickable(role = Role.Button, onClick = onOpenSettings)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GearGlyph(color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = "Settings",
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp),
            )
            ChevronRightGlyph(color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AccountRow(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    connected: Boolean,
    onClick: (() -> Unit)? = null,
    trailingChevron: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PersonGlyph(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp),
        ) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            connected -> CheckGlyph(color = MaterialTheme.colorScheme.primary)
            trailingChevron -> ChevronRightGlyph(color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Unit
        }
    }
}

@Composable
private fun SettingsContent(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    glassMode: GlassMode,
    onGlassModeChange: (GlassMode) -> Unit,
    showStatsForNerds: Boolean,
    onShowStatsForNerdsChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 24.dp, top = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics { contentDescription = "Back to account" },
                contentAlignment = Alignment.Center,
            ) {
                ChevronRightGlyph(
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.graphicsLayer { rotationZ = 180f },
                )
            }
            Text(
                text = "Settings",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        Text(
            text = "Appearance",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 6.dp),
        )
        THEME_OPTIONS.forEachIndexed { index, (mode, label) ->
            if (index > 0) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 24.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clickable(role = Role.Button) { onThemeModeChange(mode) }
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (themeMode == mode) {
                    CheckGlyph(color = MaterialTheme.colorScheme.primary)
                } else {
                    Spacer(Modifier.width(20.dp))
                }
            }
        }
        Text(
            text = "Materials",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 6.dp),
        )
        GLASS_OPTIONS.forEachIndexed { index, (mode, label) ->
            if (index > 0) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 24.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clickable(role = Role.Button) { onGlassModeChange(mode) }
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (glassMode == mode) {
                    CheckGlyph(color = MaterialTheme.colorScheme.primary)
                } else {
                    Spacer(Modifier.width(20.dp))
                }
            }
        }
        Text(
            text = "Dark is the default. Follow System matches your device setting.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp),
        )
        Text(
            text = "Playback",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 6.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Stats for nerds",
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Switch(
                checked = showStatsForNerds,
                onCheckedChange = onShowStatsForNerdsChange,
                modifier = Modifier.semantics { contentDescription = "Stats for nerds" },
            )
        }
        Text(
            text = "Shows the real stream quality (codec, sample rate, bitrate) in the player.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp),
        )
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 12.dp),
    )
}
