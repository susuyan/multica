package ai.multica.android.ui.update

import ai.multica.android.R
import ai.multica.android.data.update.AppUpdater
import ai.multica.android.data.update.UpdateState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun AutoUpdateDialog(updater: AppUpdater) {
    val state by updater.state.collectAsState()
    val dismissed by updater.dialogDismissed.collectAsState()
    val scope = rememberCoroutineScope()

    if (dismissed) return

    when (val s = state) {
        is UpdateState.Available -> {
            AlertDialog(
                onDismissRequest = { updater.dismissDialog() },
                title = { Text(stringResource(R.string.update_available_title, s.release.versionName)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = s.release.releaseNotes.ifBlank {
                                stringResource(R.string.update_available_default_notes)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch {
                            val file = updater.downloadUpdate(s.release)
                            if (file != null) {
                                updater.installApk(file)
                            }
                        }
                    }) {
                        Text(stringResource(R.string.update_download_now))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { updater.dismissDialog() }) {
                        Text(stringResource(R.string.update_later))
                    }
                },
            )
        }
        is UpdateState.Downloading -> {
            AlertDialog(
                onDismissRequest = { /* Keep visible while downloading */ },
                title = { Text(stringResource(R.string.update_downloading_title, s.release.versionName)) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { s.progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "${(s.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {},
            )
        }
        is UpdateState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = { updater.dismissDialog() },
                title = { Text(stringResource(R.string.update_ready_title)) },
                text = { Text(stringResource(R.string.update_ready_message, s.release.versionName)) },
                confirmButton = {
                    TextButton(onClick = { updater.installApk(s.apkFile) }) {
                        Text(stringResource(R.string.update_install))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { updater.dismissDialog() }) {
                        Text(stringResource(R.string.update_later))
                    }
                },
            )
        }
        else -> Unit
    }
}
