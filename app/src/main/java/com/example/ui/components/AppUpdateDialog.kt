package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.R
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.ListeningEmerald
import com.example.ui.theme.LocalAmmaColors
import com.example.update.AppUpdateInfo
import com.example.update.AppUpdateState
import com.example.update.GitHubAppUpdateChecker

/**
 * Dialog displayed automatically when a newer release is detected on
 * https://github.com/arsmoviedrive-cloud/ammai2. Directs the user safely to the verified
 * GitHub Release page in their browser without requesting restricted install permissions.
 */
@Composable
fun AppUpdateDialog(
    currentVersion: String,
    updateInfo: AppUpdateInfo,
    onOpenGitHubUpdate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAmmaColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("app_update_dialog"),
        containerColor = colors.surface,
        titleContentColor = colors.accentGlow,
        textContentColor = colors.secondaryText,
        icon = {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.update_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.accentGlow
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = stringResource(
                            R.string.update_version_transition,
                            currentVersion,
                            updateInfo.versionTag
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentGlow,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                            .testTag("update_version_badge")
                    )
                }

                Text(
                    text = updateInfo.releaseTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primaryText
                )

                if (updateInfo.releaseNotes.isNotBlank()) {
                    Text(
                        text = updateInfo.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }

                val apkLabel = updateInfo.apkAsset?.let { asset ->
                    if (asset.formattedSize.isNotBlank()) "${asset.name} (${asset.formattedSize})" else asset.name
                } ?: updateInfo.apkAssetName
                if (!apkLabel.isNullOrBlank()) {
                    Text(
                        text = stringResource(
                            R.string.update_apk_asset_available,
                            apkLabel
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = ListeningEmerald
                    )
                }

                val apkSha256Hex = updateInfo.apkAsset?.expectedSha256Hex
                if (apkSha256Hex != null) {
                    val clipboardManager = LocalClipboardManager.current
                    var digestCopied by remember(apkSha256Hex) { mutableStateOf(false) }
                    Surface(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(apkSha256Hex))
                            digestCopied = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = ListeningEmerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ListeningEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_sha256_copy_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = ListeningEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (digestCopied) {
                                    "SHA-256 copied"
                                } else {
                                    "SHA-256: ${apkSha256Hex.take(18)}…"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = ListeningEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy SHA-256 digest",
                                tint = ListeningEmerald,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                } else if (updateInfo.apkAsset != null) {
                    Text(
                        text = "SHA-256 digest not published on this release asset.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }

                val zipAsset = updateInfo.sourceZipAsset
                if (zipAsset != null) {
                    val zipText = if (zipAsset.formattedSize.isNotBlank()) {
                        "Source archive: ${zipAsset.name} (${zipAsset.formattedSize})"
                    } else {
                        "Source archive: ${zipAsset.name}"
                    }
                    Text(
                        text = zipText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = stringResource(
                        R.string.update_source_repo_note,
                        GitHubAppUpdateChecker.REPO_GIT_URL
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenGitHubUpdate(updateInfo.releasePageUrl) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("update_open_github_button"),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.update_action_open_github),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("update_later_button")
            ) {
                Text(
                    text = stringResource(R.string.update_action_later),
                    color = colors.mutedText
                )
            }
        }
    )
}

/**
 * Settings card displaying automatic GitHub update check status, auto-check preference,
 * current app version, manual "Check Now" action, and direct link to the repository releases.
 */
@Composable
fun AppUpdatesSettingsCard(
    currentVersion: String,
    autoCheckUpdates: Boolean,
    updateState: AppUpdateState,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdatesNow: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    lastCheckedEpochMs: Long = 0L,
    onOpenReleaseHistory: () -> Unit = { onOpenGitHubUrl(GitHubAppUpdateChecker.REPO_RELEASES_URL) },
    modifier: Modifier = Modifier
) {
    val colors = LocalAmmaColors.current
    val strings = LocalAppStrings.current

    val latestVersionDisplay = when (updateState) {
        is AppUpdateState.UpdateAvailable -> updateState.info.versionTag
        is AppUpdateState.UpToDate -> updateState.latestInfo?.versionTag ?: "v$currentVersion"
        is AppUpdateState.Checking -> "Checking…"
        is AppUpdateState.NoReleasesPublished -> "None yet"
        else -> "—"
    }
    val lastCheckedDisplay = remember(lastCheckedEpochMs) {
        if (lastCheckedEpochMs <= 0L) {
            "Not checked yet"
        } else {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(lastCheckedEpochMs))
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_app_updates_card"),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.2.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "${strings.updatesSection} • GitHub Manual Update",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.accentGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "v$currentVersion",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedText
                )
            }

            // Structured Metadata Summary (Current Version, Latest Version, Repository, Last Checked)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    UpdateMetaRow("Current version", "v$currentVersion")
                    UpdateMetaRow("Latest available", latestVersionDisplay)
                    UpdateMetaRow("Repository", "${GitHubAppUpdateChecker.REPO_OWNER}/${GitHubAppUpdateChecker.REPO_NAME}")
                    UpdateMetaRow(
                        label = "Last checked",
                        value = lastCheckedDisplay,
                        valueTestTag = "last_checked_text"
                    )
                }
            }

            val statusText = when (updateState) {
                is AppUpdateState.Idle ->
                    stringResource(R.string.update_status_idle)
                is AppUpdateState.Checking ->
                    stringResource(R.string.update_status_checking)
                is AppUpdateState.UpToDate ->
                    stringResource(R.string.update_status_up_to_date, updateState.currentVersion)
                is AppUpdateState.UpdateAvailable ->
                    stringResource(R.string.update_status_available, updateState.info.versionTag)
                is AppUpdateState.NoReleasesPublished ->
                    stringResource(R.string.update_status_no_releases)
                is AppUpdateState.Error ->
                    updateState.message
            }
            val statusTint = when (updateState) {
                is AppUpdateState.UpdateAvailable -> colors.accent
                is AppUpdateState.UpToDate -> ListeningEmerald
                else -> colors.secondaryText
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (updateState is AppUpdateState.Checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colors.accent
                    )
                } else if (updateState is AppUpdateState.UpToDate) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = ListeningEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusTint,
                    modifier = Modifier.testTag("settings_update_status_text")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.autoCheckUpdatesLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.primaryText,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = autoCheckUpdates,
                    onCheckedChange = onToggleAutoCheckUpdates,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent
                    ),
                    modifier = Modifier.testTag("auto_check_updates_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val targetUrl = when (updateState) {
                    is AppUpdateState.UpdateAvailable -> updateState.info.releasePageUrl
                    else -> GitHubAppUpdateChecker.REPO_RELEASES_URL
                }

                Button(
                    onClick = onCheckForUpdatesNow,
                    enabled = updateState !is AppUpdateState.Checking,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("check_updates_now_button"),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (updateState is AppUpdateState.Checking) {
                            stringResource(R.string.update_status_checking)
                        } else {
                            strings.checkNowLabel
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { onOpenGitHubUrl(targetUrl) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_github_releases_button"),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = colors.accentGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (updateState is AppUpdateState.UpdateAvailable) {
                            stringResource(R.string.update_action_get_update)
                        } else {
                            strings.openReleasesLabel
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Inline Manual Update release details panel (version, notes, SHA-256, APK & Source ZIP actions)
            val releaseInfo = when (updateState) {
                is AppUpdateState.UpdateAvailable -> updateState.info
                is AppUpdateState.UpToDate -> updateState.latestInfo
                else -> null
            }
            if (releaseInfo != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_update_release_panel"),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Version ${releaseInfo.version}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.accentGlow
                        )
                        if (releaseInfo.releaseNotes.isNotBlank()) {
                            Text(
                                text = releaseInfo.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val sha256Hex = releaseInfo.apkAsset?.expectedSha256Hex
                        if (sha256Hex != null) {
                            val clipboardManager = LocalClipboardManager.current
                            var copied by remember(sha256Hex) { mutableStateOf(false) }
                            Surface(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(sha256Hex))
                                    copied = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = ListeningEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, ListeningEmerald.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manual_update_sha256_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = ListeningEmerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (copied) "SHA-256 copied" else "SHA-256: ${sha256Hex.take(18)}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ListeningEmerald,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy SHA-256",
                                        tint = ListeningEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        if (releaseInfo.apkAsset != null) {
                            val apkSizeSuffix = releaseInfo.apkAsset.formattedSize
                                .takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            Button(
                                onClick = { onOpenGitHubUrl(releaseInfo.releasePageUrl) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("manual_update_apk_button"),
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Download Android APK$apkSizeSuffix",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (releaseInfo.sourceZipAsset != null) {
                            val zipSizeSuffix = releaseInfo.sourceZipAsset.formattedSize
                                .takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            OutlinedButton(
                                onClick = { onOpenGitHubUrl(releaseInfo.releasePageUrl) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("manual_update_zip_button"),
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = colors.accentGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Download Source ZIP$zipSizeSuffix",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenReleaseHistory,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("view_release_history_button"),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, colors.border)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = colors.accentGlow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "View Release History",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primaryText
                )
            }
        }
    }
}

@Composable
private fun UpdateMetaRow(
    label: String,
    value: String,
    valueTestTag: String? = null
) {
    val colors = LocalAmmaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
        )
    }
}

/**
 * Displays published GitHub Releases from https://github.com/arsmoviedrive-cloud/ammai2/releases.
 */
@Composable
fun ReleaseHistoryDialog(
    isLoading: Boolean,
    releases: List<AppUpdateInfo>,
    errorMessage: String?,
    onOpenGitHubUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAmmaColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("release_history_dialog"),
        containerColor = colors.surface,
        titleContentColor = colors.accentGlow,
        textContentColor = colors.secondaryText,
        icon = {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "GitHub Release History",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.accentGlow
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    isLoading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = colors.accent
                            )
                            Text(
                                text = "Loading releases from GitHub…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText
                            )
                        }
                    }

                    !errorMessage.isNullOrBlank() -> {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    }

                    releases.isEmpty() -> {
                        Text(
                            text = "No published GitHub releases found yet in ${GitHubAppUpdateChecker.REPO_OWNER}/${GitHubAppUpdateChecker.REPO_NAME}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    }

                    else -> {
                        releases.forEachIndexed { idx, rel ->
                            if (idx > 0) {
                                HorizontalDivider(color = colors.border)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${rel.versionTag} • ${rel.releaseTitle}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { onOpenGitHubUrl(rel.releasePageUrl) },
                                        modifier = Modifier.testTag("release_history_open_$idx")
                                    ) {
                                        Text("Open", color = colors.accent)
                                    }
                                }
                                rel.publishedAtIso?.take(10)?.let { dateOnly ->
                                    Text(
                                        text = "Published: $dateOnly",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText
                                    )
                                }
                                if (rel.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = rel.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenGitHubUrl(GitHubAppUpdateChecker.REPO_RELEASES_URL) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("release_history_view_all_button"),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open GitHub Releases", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("release_history_close_button")
            ) {
                Text("Close", color = colors.mutedText)
            }
        }
    )
}
