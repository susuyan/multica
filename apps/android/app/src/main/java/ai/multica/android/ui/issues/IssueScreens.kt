package ai.multica.android.ui.issues

import ai.multica.android.AppContainer
import ai.multica.android.R
import ai.multica.android.data.AuthState
import ai.multica.android.data.model.CreateIssueRequest
import ai.multica.android.data.model.Issue
import ai.multica.android.data.model.ListIssuesParams
import ai.multica.android.data.model.TimelineEntry
import ai.multica.android.ui.components.EmptyState
import ai.multica.android.ui.components.ErrorState
import ai.multica.android.ui.components.IssueRow
import ai.multica.android.ui.components.LoadingState
import ai.multica.android.ui.components.MarkdownBody
import ai.multica.android.ui.components.PrimaryButton
import ai.multica.android.ui.components.ScreenHeader
import ai.multica.android.ui.components.StatusChip
import ai.multica.android.ui.components.localizedActivity
import ai.multica.android.ui.components.localizedStatus
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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

private enum class MyScope { ASSIGNED, CREATED, AGENTS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyIssuesScreen(
    container: AppContainer,
    onOpenIssue: (String) -> Unit,
    onNewIssue: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val auth by container.sessionManager.authState.collectAsState()
    val userId = (auth as? AuthState.Authenticated)?.user?.id
    var scope by remember { mutableStateOf(MyScope.ASSIGNED) }
    var issues by remember { mutableStateOf<List<Issue>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val coroutine = rememberCoroutineScope()

    fun load(refresh: Boolean = false) {
        val id = userId ?: return
        if (refresh) refreshing = true else loading = issues.isEmpty()
        error = null
        coroutine.launch {
            try {
                val params = when (scope) {
                    MyScope.ASSIGNED -> ListIssuesParams(assigneeId = id, limit = 100)
                    MyScope.CREATED -> ListIssuesParams(createdByUserId = id, limit = 100)
                    MyScope.AGENTS -> ListIssuesParams(involvesUserId = id, limit = 100)
                }
                issues = container.apiClient.listIssues(params).issues
            } catch (e: Exception) {
                error = e.message ?: "Failed to load issues"
            } finally {
                loading = false
                refreshing = false
            }
        }
    }

    LaunchedEffect(scope, userId) { load() }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.tab_my_issues)) {
            IconButton(onClick = onSearch) { Icon(Icons.Outlined.Search, contentDescription = null) }
            IconButton(onClick = onNewIssue) { Icon(Icons.Outlined.Add, contentDescription = null) }
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = scope == MyScope.ASSIGNED, onClick = { scope = MyScope.ASSIGNED }, label = { Text(stringResource(R.string.issues_assigned)) })
            FilterChip(selected = scope == MyScope.CREATED, onClick = { scope = MyScope.CREATED }, label = { Text(stringResource(R.string.issues_created)) })
            FilterChip(selected = scope == MyScope.AGENTS, onClick = { scope = MyScope.AGENTS }, label = { Text(stringResource(R.string.issues_agents)) })
        }
        when {
            loading -> LoadingState()
            error != null && issues.isEmpty() -> ErrorState(error!!, { load() })
            issues.isEmpty() -> EmptyState(stringResource(R.string.issues_empty))
            else -> PullToRefreshBox(isRefreshing = refreshing, onRefresh = { load(true) }) {
                val grouped = issues.groupBy { it.status }
                LazyColumn(Modifier.fillMaxSize()) {
                    grouped.forEach { (status, rows) ->
                        item(key = "h-$status") {
                            Text(
                                localizedStatus(status),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        items(rows, key = { it.id }) { issue ->
                            IssueRow(issue.identifier, issue.title, issue.status, issue.priority) {
                                onOpenIssue(issue.id)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssuesListScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenIssue: (String) -> Unit,
) {
    var issues by remember { mutableStateOf<List<Issue>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun load() {
        loading = issues.isEmpty()
        scope.launch {
            try {
                issues = container.apiClient.listIssues(ListIssuesParams(limit = 100)).issues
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
                title = { Text(stringResource(R.string.more_issues)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) }
                },
            )
        },
    ) { padding ->
        when {
            loading -> LoadingState(Modifier.padding(padding))
            error != null && issues.isEmpty() -> ErrorState(error!!, ::load, Modifier.padding(padding))
            issues.isEmpty() -> EmptyState(stringResource(R.string.issues_empty), Modifier.padding(padding))
            else -> LazyColumn(Modifier.padding(padding)) {
                items(issues, key = { it.id }) { issue ->
                    IssueRow(issue.identifier, issue.title, issue.status, issue.priority) { onOpenIssue(issue.id) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueDetailScreen(
    container: AppContainer,
    issueId: String,
    onBack: () -> Unit,
) {
    var issue by remember { mutableStateOf<Issue?>(null) }
    var timeline by remember { mutableStateOf<List<TimelineEntry>>(emptyList()) }
    var comment by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load() {
        loading = issue == null
        scope.launch {
            try {
                issue = container.apiClient.getIssue(issueId)
                timeline = container.apiClient.listTimeline(issueId)
                error = null
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(issueId) { load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(issue?.identifier ?: "Issue") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) }
                },
            )
        },
    ) { padding ->
        when {
            loading -> LoadingState(Modifier.padding(padding))
            error != null && issue == null -> ErrorState(error!!, ::load, Modifier.padding(padding))
            issue == null -> EmptyState(stringResource(R.string.issue_not_found), Modifier.padding(padding))
            else -> Column(Modifier.padding(padding).fillMaxSize()) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    Text(issue!!.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip(issue!!.status)
                        if (issue!!.priority != "none" && issue!!.priority.isNotBlank()) {
                            StatusChip(issue!!.priority)
                        }
                    }
                    if (!issue!!.description.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        MarkdownBody(issue!!.description!!)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.issue_activity), fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    timeline.forEach { entry ->
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Text(
                                entry.actorName ?: entry.actorType,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            MarkdownBody(entry.content ?: entry.action?.let { localizedActivity(it) } ?: entry.type)
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(stringResource(R.string.issue_comment_placeholder)) },
                    )
                    PrimaryButton(
                        text = stringResource(R.string.action_send),
                        onClick = {
                            val text = comment.trim()
                            if (text.isEmpty() || sending) return@PrimaryButton
                            sending = true
                            scope.launch {
                                try {
                                    container.apiClient.createComment(issueId, text)
                                    comment = ""
                                    timeline = container.apiClient.listTimeline(issueId)
                                } catch (_: Exception) {
                                } finally {
                                    sending = false
                                }
                            }
                        },
                        enabled = comment.isNotBlank() && !sending,
                        modifier = Modifier.weight(0.4f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewIssueScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onCreated: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.issue_new)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.issue_title)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.issue_description)) }, modifier = Modifier.fillMaxWidth(), minLines = 4)
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            PrimaryButton(
                text = if (saving) stringResource(R.string.issue_creating) else stringResource(R.string.action_create),
                enabled = title.isNotBlank() && !saving,
                onClick = {
                    saving = true
                    scope.launch {
                        try {
                            val created = container.apiClient.createIssue(
                                CreateIssueRequest(title = title.trim(), description = description.trim().ifBlank { null }),
                            )
                            onCreated(created.id)
                        } catch (e: Exception) {
                            error = e.message
                        } finally {
                            saving = false
                        }
                    }
                },
            )
        }
    }
}
