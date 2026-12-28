package ai.multica.android.ui

import ai.multica.android.AppContainer
import ai.multica.android.data.AuthState
import ai.multica.android.ui.auth.LoginScreen
import ai.multica.android.ui.auth.VerifyScreen
import ai.multica.android.ui.chat.ChatScreen
import ai.multica.android.ui.components.LoadingState
import ai.multica.android.ui.inbox.InboxScreen
import ai.multica.android.ui.issues.IssueDetailScreen
import ai.multica.android.ui.issues.IssuesListScreen
import ai.multica.android.ui.issues.MyIssuesScreen
import ai.multica.android.ui.issues.NewIssueScreen
import ai.multica.android.ui.more.AgentsScreen
import ai.multica.android.ui.more.PinsScreen
import ai.multica.android.ui.more.ProjectDetailScreen
import ai.multica.android.ui.more.ProjectsScreen
import ai.multica.android.ui.more.SettingsScreen
import ai.multica.android.ui.search.SearchScreen
import ai.multica.android.ui.theme.MulticaTheme
import ai.multica.android.ui.update.AutoUpdateDialog
import ai.multica.android.ui.workspace.SelectWorkspaceScreen
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ai.multica.android.R

private object Routes {
    const val LOGIN = "login"
    const val VERIFY = "verify/{email}"
    const val SELECT_WORKSPACE = "select-workspace"
    const val MAIN = "main"
    const val ISSUE = "issue/{id}"
    const val NEW_ISSUE = "new-issue"
    const val SEARCH = "search"
    const val PINS = "pins"
    const val ALL_ISSUES = "all-issues"
    const val PROJECTS = "projects"
    const val PROJECT = "project/{id}"
    const val AGENTS = "agents"
    const val SETTINGS = "settings"
    const val SWITCH_WORKSPACE = "switch-workspace"

    fun verify(email: String) = "verify/${android.net.Uri.encode(email)}"
    fun issue(id: String) = "issue/$id"
    fun project(id: String) = "project/$id"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MulticaRoot(container: AppContainer) {
    val session = container.sessionManager
    val themeMode by session.themeMode.collectAsState()
    val auth by session.authState.collectAsState()
    val workspace by session.currentWorkspace.collectAsState()

    MulticaTheme(themeMode) {
        LaunchedEffect(Unit) {
            container.appUpdater.checkForUpdate(silent = true)
        }
        AutoUpdateDialog(container.appUpdater)

        val nav = rememberNavController()
        when (auth) {
            AuthState.Loading -> LoadingState()
            AuthState.Unauthenticated -> {
                NavHost(navController = nav, startDestination = Routes.LOGIN) {
                    composable(Routes.LOGIN) {
                        LoginScreen(
                            session = session,
                            onCodeSent = { email -> nav.navigate(Routes.verify(email)) },
                        )
                    }
                    composable(
                        Routes.VERIFY,
                        arguments = listOf(navArgument("email") { type = NavType.StringType }),
                    ) { entry ->
                        val email = android.net.Uri.decode(entry.arguments?.getString("email").orEmpty())
                        VerifyScreen(
                            session = session,
                            email = email,
                            onBack = { nav.popBackStack() },
                        )
                    }
                }
            }
            is AuthState.Authenticated -> {
                if (workspace == null) {
                    SelectWorkspaceScreen(session = session)
                } else {
                    var tab by remember { mutableStateOf("inbox") }
                    var moreOpen by remember { mutableStateOf(false) }
                    val inboxUnread by session.inboxUnreadCount.collectAsState()
                    val chatUnread by session.chatUnreadCount.collectAsState()
                    NavHost(navController = nav, startDestination = Routes.MAIN) {
                        composable(Routes.MAIN) {
                            Scaffold(
                                bottomBar = {
                                    NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
                                        NavigationBarItem(
                                            selected = tab == "inbox",
                                            onClick = { tab = "inbox" },
                                            icon = {
                                                BadgedBox(badge = {
                                                    if (inboxUnread > 0) {
                                                        Badge { Text(if (inboxUnread > 99) "99+" else inboxUnread.toString()) }
                                                    }
                                                }) {
                                                    Icon(Icons.Outlined.Inbox, contentDescription = null)
                                                }
                                            },
                                            label = { Text(stringResource(R.string.tab_inbox)) },
                                        )
                                        NavigationBarItem(
                                            selected = tab == "my-issues",
                                            onClick = { tab = "my-issues" },
                                            icon = { Icon(Icons.Outlined.Checklist, contentDescription = null) },
                                            label = { Text(stringResource(R.string.tab_my_issues)) },
                                        )
                                        NavigationBarItem(
                                            selected = tab == "chat",
                                            onClick = { tab = "chat" },
                                            icon = {
                                                BadgedBox(badge = {
                                                    if (chatUnread > 0) {
                                                        Badge { Text(if (chatUnread > 99) "99+" else chatUnread.toString()) }
                                                    }
                                                }) {
                                                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null)
                                                }
                                            },
                                            label = { Text(stringResource(R.string.tab_chat)) },
                                        )
                                        NavigationBarItem(
                                            selected = false,
                                            onClick = { moreOpen = true },
                                            icon = { Icon(Icons.Outlined.MoreHoriz, contentDescription = null) },
                                            label = { Text(stringResource(R.string.tab_more)) },
                                        )
                                    }
                                },
                            ) { padding ->
                                when (tab) {
                                    "my-issues" -> MyIssuesScreen(
                                        container = container,
                                        modifier = Modifier.padding(padding),
                                        onOpenIssue = { nav.navigate(Routes.issue(it)) },
                                        onNewIssue = { nav.navigate(Routes.NEW_ISSUE) },
                                        onSearch = { nav.navigate(Routes.SEARCH) },
                                    )
                                    "chat" -> ChatScreen(
                                        container = container,
                                        modifier = Modifier.padding(padding),
                                    )
                                    else -> InboxScreen(
                                        container = container,
                                        modifier = Modifier.padding(padding),
                                        onOpenIssue = { nav.navigate(Routes.issue(it)) },
                                    )
                                }
                            }
                            if (moreOpen) {
                                ModalBottomSheet(onDismissRequest = { moreOpen = false }) {
                                    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                                        TextButton(
                                            onClick = {
                                                moreOpen = false
                                                nav.navigate(Routes.SWITCH_WORKSPACE)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(workspace?.name ?: stringResource(R.string.workspace_switch)) }
                                        TextButton(
                                            onClick = { moreOpen = false; nav.navigate(Routes.PINS) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.more_pinned)) }
                                        TextButton(
                                            onClick = { moreOpen = false; nav.navigate(Routes.ALL_ISSUES) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.more_issues)) }
                                        TextButton(
                                            onClick = { moreOpen = false; nav.navigate(Routes.PROJECTS) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.more_projects)) }
                                        TextButton(
                                            onClick = { moreOpen = false; nav.navigate(Routes.AGENTS) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.more_agents)) }
                                        TextButton(
                                            onClick = { moreOpen = false; nav.navigate(Routes.SETTINGS) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.more_settings)) }
                                    }
                                }
                            }
                        }
                        composable(Routes.ISSUE, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                            IssueDetailScreen(
                                container = container,
                                issueId = it.arguments?.getString("id").orEmpty(),
                                onBack = { nav.popBackStack() },
                            )
                        }
                        composable(Routes.NEW_ISSUE) {
                            NewIssueScreen(container, onBack = { nav.popBackStack() }, onCreated = { id ->
                                nav.popBackStack()
                                nav.navigate(Routes.issue(id))
                            })
                        }
                        composable(Routes.SEARCH) {
                            SearchScreen(container, onBack = { nav.popBackStack() }, onOpenIssue = { nav.navigate(Routes.issue(it)) })
                        }
                        composable(Routes.PINS) {
                            PinsScreen(container, onBack = { nav.popBackStack() }, onOpenIssue = { nav.navigate(Routes.issue(it)) }, onOpenProject = { nav.navigate(Routes.project(it)) })
                        }
                        composable(Routes.ALL_ISSUES) {
                            IssuesListScreen(container, onBack = { nav.popBackStack() }, onOpenIssue = { nav.navigate(Routes.issue(it)) })
                        }
                        composable(Routes.PROJECTS) {
                            ProjectsScreen(container, onBack = { nav.popBackStack() }, onOpenProject = { nav.navigate(Routes.project(it)) })
                        }
                        composable(Routes.PROJECT, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                            ProjectDetailScreen(container, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
                        }
                        composable(Routes.AGENTS) {
                            AgentsScreen(container, onBack = { nav.popBackStack() })
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(container, onBack = { nav.popBackStack() }, onSwitchWorkspace = { nav.navigate(Routes.SWITCH_WORKSPACE) })
                        }
                        composable(Routes.SWITCH_WORKSPACE) {
                            SelectWorkspaceScreen(session = session, onBack = { nav.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
