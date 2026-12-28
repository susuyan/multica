package ai.multica.android.ui.inbox

import ai.multica.android.AppContainer
import ai.multica.android.R
import ai.multica.android.data.model.InboxItem
import ai.multica.android.ui.components.EmptyState
import ai.multica.android.ui.components.ErrorState
import ai.multica.android.ui.components.LoadingState
import ai.multica.android.ui.components.ScreenHeader
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    container: AppContainer,
    onOpenIssue: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val api = container.apiClient
    val session = container.sessionManager
    var items by remember { mutableStateOf<List<InboxItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load(refresh: Boolean = false) {
        if (refresh) refreshing = true else loading = items.isEmpty()
        error = null
        scope.launch {
            try {
                items = dedupeInbox(api.listInbox())
                session.refreshUnreadCounts()
            } catch (e: Exception) {
                error = e.message ?: "Failed to load inbox"
            } finally {
                loading = false
                refreshing = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.tab_inbox)) {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = null)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.inbox_mark_all_read)) }, onClick = {
                    menu = false
                    scope.launch { runCatching { api.markAllInboxRead() }; load(true) }
                })
                DropdownMenuItem(text = { Text(stringResource(R.string.inbox_archive_all_read)) }, onClick = {
                    menu = false
                    scope.launch { runCatching { api.archiveAllReadInbox() }; load(true) }
                })
                DropdownMenuItem(text = { Text(stringResource(R.string.inbox_archive_completed)) }, onClick = {
                    menu = false
                    scope.launch { runCatching { api.archiveCompletedInbox() }; load(true) }
                })
                DropdownMenuItem(text = { Text(stringResource(R.string.inbox_archive_all)) }, onClick = {
                    menu = false
                    scope.launch { runCatching { api.archiveAllInbox() }; load(true) }
                })
            }
        }
        when {
            loading -> LoadingState()
            error != null && items.isEmpty() -> ErrorState(error!!, { load() })
            items.isEmpty() -> EmptyState(stringResource(R.string.inbox_empty))
            else -> PullToRefreshBox(isRefreshing = refreshing, onRefresh = { load(true) }) {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(items, key = { it.id }) { item ->
                        InboxRow(item) {
                            scope.launch {
                                runCatching { api.markInboxRead(item.id) }
                                session.refreshUnreadCounts()
                            }
                            item.issueId?.let(onOpenIssue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxRow(item: InboxItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (item.read) MaterialTheme.colorScheme.outline
                    else MaterialTheme.colorScheme.tertiary,
                ),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title.ifBlank { item.type.replace('_', ' ') },
                fontWeight = if (item.read) FontWeight.Normal else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.body.isNullOrBlank()) {
                Text(
                    item.body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                )
            }
            Text(
                item.type.replace('_', ' '),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
    }
}

private fun dedupeInbox(items: List<InboxItem>): List<InboxItem> {
    val seen = mutableSetOf<String>()
    return items.filter { !it.archived }.filter { item ->
        val key = item.issueId ?: item.id
        seen.add(key)
    }
}
