package ai.multica.android.data

import ai.multica.android.BuildConfig
import ai.multica.android.data.api.ApiException
import ai.multica.android.data.api.MulticaApiClient
import ai.multica.android.data.model.MulticaJson
import ai.multica.android.data.model.User
import ai.multica.android.data.model.Workspace
import ai.multica.android.data.realtime.MulticaWebSocketClient
import ai.multica.android.data.storage.PreferencesStorage
import ai.multica.android.data.storage.TokenStorage
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    companion object {
        fun fromStorage(value: String?): ThemeMode = when (value) {
            PreferencesStorage.THEME_LIGHT -> LIGHT
            PreferencesStorage.THEME_DARK -> DARK
            else -> SYSTEM
        }

        fun toStorage(mode: ThemeMode): String = when (mode) {
            LIGHT -> PreferencesStorage.THEME_LIGHT
            DARK -> PreferencesStorage.THEME_DARK
            SYSTEM -> PreferencesStorage.THEME_SYSTEM
        }
    }
}

sealed class AuthState {
    data object Loading : AuthState()
    data object Unauthenticated : AuthState()
    data class Authenticated(val user: User) : AuthState()
}

class SessionManager(
    private val apiClient: MulticaApiClient,
    private val tokenStorage: TokenStorage,
    private val preferencesStorage: PreferencesStorage,
    private val defaultApiUrl: String = BuildConfig.API_URL,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _apiUrl = MutableStateFlow(defaultApiUrl.trimEnd('/'))
    val apiUrl: StateFlow<String> = _apiUrl.asStateFlow()

    private val _lastEmail = MutableStateFlow("")
    val lastEmail: StateFlow<String> = _lastEmail.asStateFlow()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _currentWorkspace = MutableStateFlow<Workspace?>(null)
    val currentWorkspace: StateFlow<Workspace?> = _currentWorkspace.asStateFlow()

    private val _workspaces = MutableStateFlow<List<Workspace>>(emptyList())
    val workspaces: StateFlow<List<Workspace>> = _workspaces.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _inboxUnreadCount = MutableStateFlow(0)
    val inboxUnreadCount: StateFlow<Int> = _inboxUnreadCount.asStateFlow()

    private val _chatUnreadCount = MutableStateFlow(0)
    val chatUnreadCount: StateFlow<Int> = _chatUnreadCount.asStateFlow()

    @Volatile
    var webSocketClient: MulticaWebSocketClient? = null
        private set

    private var eventJob: kotlinx.coroutines.Job? = null
    private var reconnectJob: kotlinx.coroutines.Job? = null
    private var lifecycleBound = false

    fun start() {
        apiClient.onUnauthorized = { scope.launch { handleUnauthorized() } }
        bindLifecycle()
        scope.launch { initialize() }
    }

    suspend fun initialize() {
        _authState.value = AuthState.Loading
        _themeMode.value = ThemeMode.fromStorage(preferencesStorage.getThemeMode())
        val savedApiUrl = preferencesStorage.getCustomApiUrl()
        val effectiveUrl = savedApiUrl?.takeIf { it.isNotBlank() } ?: defaultApiUrl.trimEnd('/')
        _apiUrl.value = effectiveUrl
        apiClient.setApiUrl(effectiveUrl)
        _lastEmail.value = preferencesStorage.getLastEmail().orEmpty()

        val token = withContext(Dispatchers.IO) { tokenStorage.getToken() }
        if (token.isNullOrBlank()) {
            _authState.value = AuthState.Unauthenticated
            return
        }
        apiClient.setToken(token)
        val cachedUser = preferencesStorage.getCachedUserJson()?.let { raw ->
            runCatching { MulticaJson.decodeFromString(User.serializer(), raw) }.getOrNull()
        }
        try {
            val user = apiClient.getMe()
            if (user.id.isBlank()) {
                handleUnauthorized()
                return
            }
            preferencesStorage.setCachedUserJson(MulticaJson.encodeToString(User.serializer(), user))
            _authState.value = AuthState.Authenticated(user)
            restoreWorkspace()
        } catch (e: ApiException) {
            if (e.status == 401) {
                handleUnauthorized()
            } else if (cachedUser != null) {
                // Keep the user signed in on transient 5xx / server hiccups.
                _authState.value = AuthState.Authenticated(cachedUser)
                restoreWorkspace()
            } else {
                _authState.value = AuthState.Unauthenticated
            }
        } catch (_: Exception) {
            if (cachedUser != null) {
                // Keep the user signed in on transient network errors.
                _authState.value = AuthState.Authenticated(cachedUser)
                restoreWorkspace()
            } else {
                _authState.value = AuthState.Unauthenticated
            }
        }
    }

    suspend fun setCustomApiUrl(url: String) {
        val normalized = url.trim().trimEnd('/').ifBlank { defaultApiUrl.trimEnd('/') }
        _apiUrl.value = normalized
        apiClient.setApiUrl(normalized)
        preferencesStorage.setCustomApiUrl(if (normalized == defaultApiUrl.trimEnd('/')) null else normalized)
    }

    suspend fun sendCode(email: String) {
        _lastEmail.value = email.trim()
        preferencesStorage.setLastEmail(email.trim())
        apiClient.sendCode(email)
    }

    suspend fun verifyCode(email: String, code: String): User {
        val login = apiClient.verifyCode(email, code)
        withContext(Dispatchers.IO) { tokenStorage.setToken(login.token) }
        preferencesStorage.setLastEmail(email.trim())
        preferencesStorage.setCachedUserJson(MulticaJson.encodeToString(User.serializer(), login.user))
        apiClient.setToken(login.token)
        _authState.value = AuthState.Authenticated(login.user)
        restoreWorkspace()
        return login.user
    }

    suspend fun logout() {
        teardownRealtime()
        withContext(Dispatchers.IO) { tokenStorage.clearToken() }
        preferencesStorage.setCachedUserJson(null)
        apiClient.setToken(null)
        apiClient.setWorkspace(null, null)
        preferencesStorage.clearWorkspace()
        _currentWorkspace.value = null
        _workspaces.value = emptyList()
        _inboxUnreadCount.value = 0
        _chatUnreadCount.value = 0
        _authState.value = AuthState.Unauthenticated
    }

    suspend fun setUser(user: User) {
        if (_authState.value is AuthState.Authenticated) {
            _authState.value = AuthState.Authenticated(user)
        }
    }

    suspend fun refreshWorkspaces() {
        val list = apiClient.listWorkspaces()
        _workspaces.value = list
        val current = _currentWorkspace.value
        if (current != null) {
            _currentWorkspace.value = list.find { it.id == current.id } ?: current
        }
    }

    suspend fun selectWorkspace(workspace: Workspace) {
        _currentWorkspace.value = workspace
        apiClient.setWorkspace(workspace.slug, workspace.id)
        preferencesStorage.setWorkspace(workspace.slug, workspace.id)
        connectRealtime()
        refreshUnreadCounts()
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        preferencesStorage.setThemeMode(ThemeMode.toStorage(mode))
    }

    suspend fun refreshUnreadCounts() {
        val workspace = _currentWorkspace.value ?: return
        if (_authState.value !is AuthState.Authenticated) return
        try {
            val summary = apiClient.getInboxUnreadSummary()
            _inboxUnreadCount.value = summary.find { it.workspaceId == workspace.id }?.count ?: 0
        } catch (_: Exception) {
        }
        try {
            val sessions = apiClient.listChatSessions()
            _chatUnreadCount.value = sessions.sumOf { it.unreadCount ?: 0 }
        } catch (_: Exception) {
        }
    }

    private suspend fun restoreWorkspace() {
        try {
            refreshWorkspaces()
        } catch (_: Exception) {
            _workspaces.value = emptyList()
        }
        val slug = preferencesStorage.getWorkspaceSlug()
        val match = _workspaces.value.find { it.slug == slug }
            ?: _workspaces.value.singleOrNull()
        if (match != null) {
            selectWorkspace(match)
        }
    }

    private fun connectRealtime() {
        val workspace = _currentWorkspace.value ?: return
        val token = apiClient.getToken() ?: return
        if (_authState.value !is AuthState.Authenticated) return
        teardownRealtime()
        val client = MulticaWebSocketClient(
            apiUrl = _apiUrl.value,
            workspaceSlug = workspace.slug,
            getToken = { apiClient.getToken() ?: token },
        )
        webSocketClient = client
        eventJob = scope.launch {
            client.events.collect { event ->
                if (event.type.startsWith("inbox:") || event.type.startsWith("chat:")) {
                    refreshUnreadCounts()
                }
            }
        }
        reconnectJob = scope.launch {
            client.reconnected.collect { refreshUnreadCounts() }
        }
        client.connect()
    }

    private fun teardownRealtime() {
        eventJob?.cancel()
        reconnectJob?.cancel()
        eventJob = null
        reconnectJob = null
        webSocketClient?.disconnect()
        webSocketClient = null
    }

    private suspend fun handleUnauthorized() {
        teardownRealtime()
        withContext(Dispatchers.IO) { tokenStorage.clearToken() }
        preferencesStorage.setCachedUserJson(null)
        apiClient.setToken(null)
        apiClient.setWorkspace(null, null)
        _authState.value = AuthState.Unauthenticated
        _currentWorkspace.value = null
        _inboxUnreadCount.value = 0
        _chatUnreadCount.value = 0
    }

    private fun bindLifecycle() {
        if (lifecycleBound) return
        lifecycleBound = true
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    webSocketClient?.resume()
                    scope.launch { refreshUnreadCounts() }
                }

                override fun onStop(owner: LifecycleOwner) {
                    webSocketClient?.pause()
                }
            },
        )
    }
}
