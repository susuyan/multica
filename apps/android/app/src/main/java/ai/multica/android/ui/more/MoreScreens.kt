package ai.multica.android.ui.more

import ai.multica.android.AppContainer
import ai.multica.android.BuildConfig
import ai.multica.android.R
import ai.multica.android.data.AuthState
import ai.multica.android.data.ThemeMode
import ai.multica.android.data.model.Agent
import ai.multica.android.data.model.PinnedItem
import ai.multica.android.data.model.Project
import ai.multica.android.data.update.UpdateState
import ai.multica.android.ui.components.EmptyState
import ai.multica.android.ui.components.ErrorState
import ai.multica.android.ui.components.HairlineCard
import ai.multica.android.ui.components.LoadingState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
fun PinsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenIssue: (String) -> Unit,
    onOpenProject: (String) -> Unit,
) {
    var pins by remember { mutableStateOf<List<PinnedItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun load() {
        scope.launch {
            try {
                pins = container.apiClient.listPins()
                error = null
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { load() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.more_pinned)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) } },
            )
        },
    ) { padding ->
        when {
            loading -> LoadingState(Modifier.padding(padding))
            error != null && pins.isEmpty() -> ErrorState(error!!, ::load, Modifier.padding(padding))
            pins.isEmpty() -> EmptyState(stringResource(R.string.pins_empty), Modifier.padding(padding))
            else -> LazyColumn(Modifier.padding(padding)) {
                items(pins, key = { it.id }) { pin ->
                    Text(
                        "${pin.itemType} · ${pin.itemId}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (pin.itemType == "project") onOpenProject(pin.itemId) else onOpenIssue(pin.itemId)
                            }
                            .padding(16.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenProject: (String) -> Unit,
) {
    var projects by remember { mutableStateOf<List<Project>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun load() {
        scope.launch {
            try {
                projects = container.apiClient.listProjects().projects
                error = null
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { load() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.more_projects)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) } },
            )
        },
    ) { padding ->
        when {
            loading -> LoadingState(Modifier.padding(padding))
            error != null && projects.isEmpty() -> ErrorState(error!!, ::load, Modifier.padding(padding))
            projects.isEmpty() -> EmptyState(stringResource(R.string.projects_empty), Modifier.padding(padding))
            else -> LazyColumn(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(projects, key = { it.id }) { project ->
                    HairlineCard(onClick = { onOpenProject(project.id) }) {
                        Text(project.title, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${project.status} · ${project.issueCount} issues",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    container: AppContainer,
    projectId: String,
    onBack: () -> Unit,
) {
    var project by remember { mutableStateOf<Project?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun load() {
        scope.launch {
            try {
                project = container.apiClient.getProject(projectId)
                error = null
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(projectId) { load() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(project?.title ?: stringResource(R.string.project_fallback)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) } },
            )
        },
    ) { padding ->
        when {
            loading -> LoadingState(Modifier.padding(padding))
            error != null && project == null -> ErrorState(error!!, ::load, Modifier.padding(padding))
            project == null -> EmptyState(stringResource(R.string.project_not_found), Modifier.padding(padding))
            else -> Column(Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
                Text(project!!.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text("${project!!.status} · ${project!!.priority}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!project!!.description.isNullOrBlank()) {
                    Text(project!!.description!!, modifier = Modifier.padding(top = 12.dp))
                }
                Text(
                    "${project!!.issueCount} issues · ${project!!.doneCount} done",
                    modifier = Modifier.padding(top = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentsScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    var agents by remember { mutableStateOf<List<Agent>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun load() {
        scope.launch {
            try {
                agents = container.apiClient.listAgents()
                error = null
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { load() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.more_agents)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) } },
            )
        },
    ) { padding ->
        when {
            loading -> LoadingState(Modifier.padding(padding))
            error != null && agents.isEmpty() -> ErrorState(error!!, ::load, Modifier.padding(padding))
            agents.isEmpty() -> EmptyState(stringResource(R.string.agents_empty), Modifier.padding(padding))
            else -> LazyColumn(Modifier.padding(padding)) {
                items(agents, key = { it.id }) { agent ->
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(agent.name, fontWeight = FontWeight.SemiBold)
                        Text(agent.status, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onSwitchWorkspace: () -> Unit,
) {
    val session = container.sessionManager
    val auth by session.authState.collectAsState()
    val theme by session.themeMode.collectAsState()
    val workspace by session.currentWorkspace.collectAsState()
    val user = (auth as? AuthState.Authenticated)?.user
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.more_settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(user?.name?.ifBlank { user.email } ?: "", fontWeight = FontWeight.SemiBold)
            Text(user?.email.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.settings_workspace, workspace?.name.orEmpty()))
            TextButton(onClick = onSwitchWorkspace) { Text(stringResource(R.string.workspace_switch)) }
            Text(stringResource(R.string.settings_appearance), fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = theme == ThemeMode.SYSTEM, onClick = { scope.launch { session.setThemeMode(ThemeMode.SYSTEM) } }, label = { Text(stringResource(R.string.theme_system)) })
                FilterChip(selected = theme == ThemeMode.LIGHT, onClick = { scope.launch { session.setThemeMode(ThemeMode.LIGHT) } }, label = { Text(stringResource(R.string.theme_light)) })
                FilterChip(selected = theme == ThemeMode.DARK, onClick = { scope.launch { session.setThemeMode(ThemeMode.DARK) } }, label = { Text(stringResource(R.string.theme_dark)) })
            }

            val updateState by container.appUpdater.state.collectAsState()
            Text(
                text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    when (updateState) {
                        is UpdateState.Available,
                        is UpdateState.Downloading,
                        is UpdateState.ReadyToInstall -> container.appUpdater.reopenDialog()
                        else -> scope.launch { container.appUpdater.checkForUpdate(silent = false) }
                    }
                },
                enabled = updateState !is UpdateState.Checking,
            ) {
                val label = when (val s = updateState) {
                    UpdateState.Checking -> stringResource(R.string.update_checking)
                    UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
                    is UpdateState.Available -> stringResource(R.string.update_available_action, s.release.versionName)
                    is UpdateState.Downloading -> stringResource(R.string.update_downloading_title, s.release.versionName)
                    is UpdateState.ReadyToInstall -> stringResource(R.string.update_install)
                    is UpdateState.Error -> stringResource(R.string.update_check_failed)
                    UpdateState.Idle -> stringResource(R.string.update_check)
                }
                Text(label)
            }

            TextButton(onClick = { scope.launch { session.logout() } }) {
                Text(stringResource(R.string.action_sign_out), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
