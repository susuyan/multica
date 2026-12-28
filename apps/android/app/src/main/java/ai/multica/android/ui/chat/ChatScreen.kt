package ai.multica.android.ui.chat

import ai.multica.android.AppContainer
import ai.multica.android.R
import ai.multica.android.data.model.Agent
import ai.multica.android.data.model.ChatMessage
import ai.multica.android.data.model.ChatSession
import ai.multica.android.ui.components.EmptyState
import ai.multica.android.ui.components.ErrorState
import ai.multica.android.ui.components.LoadingState
import ai.multica.android.ui.components.MarkdownBody
import ai.multica.android.ui.components.PrimaryButton
import ai.multica.android.ui.components.ScreenHeader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val api = container.apiClient
    var sessions by remember { mutableStateOf<List<ChatSession>>(emptyList()) }
    var agents by remember { mutableStateOf<List<Agent>>(emptyList()) }
    var activeId by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var picker by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun loadSessions() {
        scope.launch {
            try {
                sessions = api.listChatSessions()
                agents = api.listAgents()
                if (activeId == null) activeId = sessions.firstOrNull()?.id
                error = null
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    fun loadMessages(id: String) {
        scope.launch {
            try {
                messages = api.listChatMessages(id)
                runCatching { api.markChatSessionRead(id) }
                container.sessionManager.refreshUnreadCounts()
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    LaunchedEffect(Unit) { loadSessions() }
    LaunchedEffect(activeId) { activeId?.let { loadMessages(it) } }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(sessions.find { it.id == activeId }?.title?.ifBlank { null } ?: stringResource(R.string.tab_chat)) {
            IconButton(onClick = { picker = true }) { Icon(Icons.Outlined.Add, contentDescription = null) }
            DropdownMenu(expanded = picker, onDismissRequest = { picker = false }) {
                sessions.forEach { session ->
                    DropdownMenuItem(
                        text = { Text(session.title.ifBlank { stringResource(R.string.chat_untitled) }) },
                        onClick = {
                            picker = false
                            activeId = session.id
                        },
                    )
                }
                agents.take(8).forEach { agent ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.chat_new, agent.name)) },
                        onClick = {
                            picker = false
                            scope.launch {
                                val created = api.createChatSession(agent.id, agent.name)
                                sessions = api.listChatSessions()
                                activeId = created.id
                            }
                        },
                    )
                }
            }
        }
        when {
            loading -> LoadingState()
            error != null && sessions.isEmpty() && activeId == null -> ErrorState(error!!, { loadSessions() })
            activeId == null -> EmptyState(stringResource(R.string.chat_empty))
            else -> {
                val listState = rememberLazyListState()
                LaunchedEffect(messages.size) {
                    if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(messages, key = { it.id }) { message ->
                        val mine = message.role == "user"
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                        ) {
                            MarkdownBody(
                                message.content,
                                modifier = Modifier
                                    .widthIn(max = 320.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (mine) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                color = if (mine) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(stringResource(R.string.chat_message_placeholder)) },
                    )
                    PrimaryButton(
                        text = stringResource(R.string.action_send),
                        enabled = draft.isNotBlank() && !sending,
                        modifier = Modifier.weight(0.4f),
                        onClick = {
                            val id = activeId ?: return@PrimaryButton
                            val text = draft.trim()
                            sending = true
                            scope.launch {
                                try {
                                    api.sendChatMessage(id, text)
                                    draft = ""
                                    messages = api.listChatMessages(id)
                                } catch (_: Exception) {
                                } finally {
                                    sending = false
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
