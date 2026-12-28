package ai.multica.android.ui.workspace

import ai.multica.android.R
import ai.multica.android.data.AuthState
import ai.multica.android.data.SessionManager
import ai.multica.android.ui.components.EmptyState
import ai.multica.android.ui.components.ErrorState
import ai.multica.android.ui.components.HairlineCard
import ai.multica.android.ui.components.LoadingState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectWorkspaceScreen(
    session: SessionManager,
    onBack: (() -> Unit)? = null,
) {
    val auth by session.authState.collectAsState()
    val workspaces by session.workspaces.collectAsState()
    val email = (auth as? AuthState.Authenticated)?.user?.email.orEmpty()
    var loading by remember { mutableStateOf(workspaces.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun reload() {
        loading = true
        error = null
        scope.launch {
            try {
                session.refreshWorkspaces()
            } catch (e: Exception) {
                error = e.message ?: "Failed to load workspaces"
            } finally {
                loading = false
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(Unit) { reload() }

    Scaffold(
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = { Text(stringResource(R.string.workspace_switch)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                        }
                    },
                )
            }
        },
    ) { padding ->
        when {
            loading && workspaces.isEmpty() -> LoadingState(Modifier.padding(padding))
            error != null && workspaces.isEmpty() -> ErrorState(error!!, ::reload, Modifier.padding(padding))
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.workspace_signed_in_as),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(email, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.workspace_select_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (workspaces.isEmpty()) {
                    EmptyState(stringResource(R.string.workspace_empty))
                } else {
                    workspaces.forEach { ws ->
                        HairlineCard(onClick = {
                            scope.launch {
                                session.selectWorkspace(ws)
                                onBack?.invoke()
                            }
                        }) {
                            Text(ws.name, fontWeight = FontWeight.SemiBold)
                            Text("/${ws.slug}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!ws.description.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(ws.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                TextButton(onClick = { scope.launch { session.logout() } }) {
                    Text(stringResource(R.string.action_sign_out))
                }
            }
        }
    }
}
