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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.DeepSandalwood
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JasmineCream
import com.example.ui.theme.ListeningEmerald
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.RoastedTeak
import com.example.ui.theme.SoftAmberGlow
import com.example.ui.theme.SoftIvory
import com.example.ui.theme.WarmEspresso
import com.example.ui.theme.WarmTaupe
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
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("app_update_dialog"),
        containerColor = WarmEspresso,
        titleContentColor = SoftAmberGlow,
        textContentColor = SoftIvory,
        icon = {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                tint = MarigoldGold,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.update_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = SoftAmberGlow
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
                    color = MarigoldGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, MarigoldGold.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = stringResource(
                            R.string.update_version_transition,
                            currentVersion,
                            updateInfo.versionTag
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftAmberGlow,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                            .testTag("update_version_badge")
                    )
                }

                Text(
                    text = updateInfo.releaseTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = JasmineCream
                )

                if (updateInfo.releaseNotes.isNotBlank()) {
                    Text(
                        text = updateInfo.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftIvory
                    )
                }

                if (!updateInfo.apkAssetName.isNullOrBlank()) {
                    Text(
                        text = stringResource(
                            R.string.update_apk_asset_available,
                            updateInfo.apkAssetName
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = ListeningEmerald
                    )
                }

                Text(
                    text = stringResource(
                        R.string.update_source_repo_note,
                        GitHubAppUpdateChecker.REPO_GIT_URL
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmTaupe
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
                    containerColor = MarigoldGold,
                    contentColor = DeepSandalwood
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
                    color = WarmTaupe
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
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_app_updates_card"),
        shape = RoundedCornerShape(20.dp),
        color = RoastedTeak,
        border = BorderStroke(1.dp, HairlineOutline)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = MarigoldGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_updates_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = SoftAmberGlow
                    )
                }
                Text(
                    text = "v$currentVersion",
                    style = MaterialTheme.typography.labelMedium,
                    color = WarmTaupe
                )
            }

            Text(
                text = GitHubAppUpdateChecker.REPO_GIT_URL,
                style = MaterialTheme.typography.bodySmall,
                color = WarmTaupe,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Live status banner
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
                is AppUpdateState.UpdateAvailable -> MarigoldGold
                is AppUpdateState.UpToDate -> ListeningEmerald
                else -> SoftIvory
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (updateState is AppUpdateState.Checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MarigoldGold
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
                    text = stringResource(R.string.settings_auto_check_updates),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JasmineCream,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = autoCheckUpdates,
                    onCheckedChange = onToggleAutoCheckUpdates,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = DeepSandalwood,
                        checkedTrackColor = MarigoldGold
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
                        containerColor = MarigoldGold,
                        contentColor = DeepSandalwood
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.update_action_check_now),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { onOpenGitHubUrl(targetUrl) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_github_releases_button"),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, HairlineOutline)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = SoftAmberGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (updateState is AppUpdateState.UpdateAvailable) {
                            stringResource(R.string.update_action_get_update)
                        } else {
                            stringResource(R.string.update_action_releases)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftIvory,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
