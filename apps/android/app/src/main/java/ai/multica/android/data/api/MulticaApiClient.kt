package ai.multica.android.data.api

import ai.multica.android.data.model.ActiveTasksResponse
import ai.multica.android.data.model.Agent
import ai.multica.android.data.model.AgentTask
import ai.multica.android.data.model.ApiErrorBody
import ai.multica.android.data.model.AppConfigResponse
import ai.multica.android.data.model.AttachLabelRequest
import ai.multica.android.data.model.Attachment
import ai.multica.android.data.model.ChatMessage
import ai.multica.android.data.model.ChatPendingTask
import ai.multica.android.data.model.ChatSession
import ai.multica.android.data.model.Comment
import ai.multica.android.data.model.CountResponse
import ai.multica.android.data.model.CreateChatSessionRequest
import ai.multica.android.data.model.CreateCommentRequest
import ai.multica.android.data.model.CreateIssueRequest
import ai.multica.android.data.model.CreateLabelRequest
import ai.multica.android.data.model.CreatePinRequest
import ai.multica.android.data.model.CreateProjectRequest
import ai.multica.android.data.model.CreateProjectResourceRequest
import ai.multica.android.data.model.EmojiRequest
import ai.multica.android.data.model.InboxItem
import ai.multica.android.data.model.InboxWorkspaceUnread
import ai.multica.android.data.model.Issue
import ai.multica.android.data.model.IssueLabelsResponse
import ai.multica.android.data.model.IssueReaction
import ai.multica.android.data.model.Label
import ai.multica.android.data.model.ListIssueStatusesResponse
import ai.multica.android.data.model.ListIssuesParams
import ai.multica.android.data.model.ListIssuesResponse
import ai.multica.android.data.model.ListLabelsResponse
import ai.multica.android.data.model.ListProjectResourcesResponse
import ai.multica.android.data.model.ListProjectsResponse
import ai.multica.android.data.model.LoginResponse
import ai.multica.android.data.model.MemberWithUser
import ai.multica.android.data.model.MulticaJson
import ai.multica.android.data.model.NotificationPreferenceResponse
import ai.multica.android.data.model.PinnedItem
import ai.multica.android.data.model.Project
import ai.multica.android.data.model.ProjectResource
import ai.multica.android.data.model.Reaction
import ai.multica.android.data.model.RefreshSessionResponse
import ai.multica.android.data.model.ReorderPinsRequest
import ai.multica.android.data.model.RuntimeDevice
import ai.multica.android.data.model.SearchIssuesResponse
import ai.multica.android.data.model.SearchProjectsResponse
import ai.multica.android.data.model.SendChatMessageRequest
import ai.multica.android.data.model.SendChatMessageResponse
import ai.multica.android.data.model.SendCodeRequest
import ai.multica.android.data.model.Squad
import ai.multica.android.data.model.TaskMessagePayload
import ai.multica.android.data.model.TimelineEntry
import ai.multica.android.data.model.UpdateCommentRequest
import ai.multica.android.data.model.UpdateIssueRequest
import ai.multica.android.data.model.UpdateMeRequest
import ai.multica.android.data.model.UpdateNotificationPreferencesRequest
import ai.multica.android.data.model.UpdateProjectRequest
import ai.multica.android.data.model.User
import ai.multica.android.data.model.VerifyCodeRequest
import ai.multica.android.data.model.Workspace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.serializer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.TimeUnit

class ApiException(
    message: String,
    val status: Int,
) : Exception(message)

class MulticaApiClient(
    apiUrl: String,
    private val http: OkHttpClient = defaultClient(),
) {
    @Volatile
    private var apiUrl: String = apiUrl.trimEnd('/')

    @Volatile
    private var token: String? = null

    @Volatile
    private var workspaceSlug: String? = null

    @Volatile
    private var workspaceId: String? = null

    @Volatile
    var onUnauthorized: (() -> Unit)? = null

    fun setApiUrl(url: String) {
        apiUrl = url.trim().trimEnd('/')
    }

    fun getApiUrl(): String = apiUrl

    fun setToken(token: String?) {
        this.token = token
    }

    fun getToken(): String? = token

    fun setWorkspace(slug: String?, id: String?) {
        workspaceSlug = slug
        workspaceId = id
    }

    // --- Auth ---

    suspend fun sendCode(email: String) {
        requestUnit("POST", "/auth/send-code", encode(SendCodeRequest(email)))
    }

    suspend fun verifyCode(email: String, code: String): LoginResponse =
        request("POST", "/auth/verify-code", encode(VerifyCodeRequest(email, code)))

    suspend fun refreshSession(): RefreshSessionResponse =
        request("POST", "/api/auth/refresh")

    suspend fun getMe(): User = request("GET", "/api/me")

    suspend fun updateMe(req: UpdateMeRequest): User =
        request("PATCH", "/api/me", encode(req))

    suspend fun getConfig(): AppConfigResponse = request("GET", "/api/config")

    // --- Workspaces ---

    suspend fun listWorkspaces(): List<Workspace> =
        requestList("GET", "/api/workspaces")

    suspend fun listMembers(workspaceId: String): List<MemberWithUser> =
        requestList(
            "GET",
            "/api/workspaces/$workspaceId/members",
            extraHeaders = mapOf("X-Client-Capabilities" to "workspace-guests-v1"),
        )

    suspend fun listAgents(includeArchived: Boolean = false): List<Agent> {
        val path = if (includeArchived) "/api/agents?include_archived=true" else "/api/agents"
        return requestList("GET", path)
    }

    suspend fun listRuntimes(): List<RuntimeDevice> =
        requestList("GET", "/api/runtimes")

    suspend fun listAgentTaskSnapshot(): List<AgentTask> =
        requestList("GET", "/api/agent-task-snapshot")

    suspend fun listSquads(): List<Squad> =
        requestList("GET", "/api/squads")

    // --- Inbox ---

    suspend fun listInbox(): List<InboxItem> =
        requestList("GET", "/api/inbox")

    suspend fun getInboxUnreadSummary(): List<InboxWorkspaceUnread> =
        requestList("GET", "/api/inbox/unread-summary")

    suspend fun markInboxRead(id: String): InboxItem =
        request("POST", "/api/inbox/$id/read")

    suspend fun archiveInbox(id: String): InboxItem =
        request("POST", "/api/inbox/$id/archive")

    suspend fun markAllInboxRead(): CountResponse =
        request("POST", "/api/inbox/mark-all-read")

    suspend fun archiveAllInbox(): CountResponse =
        request("POST", "/api/inbox/archive-all")

    suspend fun archiveAllReadInbox(): CountResponse =
        request("POST", "/api/inbox/archive-all-read")

    suspend fun archiveCompletedInbox(): CountResponse =
        request("POST", "/api/inbox/archive-completed")

    // --- Issues ---

    suspend fun listIssues(params: ListIssuesParams = ListIssuesParams()): ListIssuesResponse {
        val query = linkedMapOf<String, String>()
        fun put(key: String, value: Any?) {
            if (value == null) return
            when (value) {
                is Collection<*> -> if (value.isNotEmpty()) query[key] = value.joinToString(",")
                else -> query[key] = value.toString()
            }
        }
        put("limit", params.limit)
        put("offset", params.offset)
        put("workspace_id", params.workspaceId)
        put("q", params.q)
        put("status", params.status)
        put("statuses", params.statuses)
        put("status_category", params.statusCategory)
        put("status_categories", params.statusCategories)
        put("priority", params.priority)
        put("priorities", params.priorities)
        put("assignee_id", params.assigneeId)
        put("assignee_ids", params.assigneeIds)
        put("assignee_types", params.assigneeTypes)
        put("creator_id", params.creatorId)
        put("created_by_user_id", params.createdByUserId)
        put("involves_user_id", params.involvesUserId)
        put("project_id", params.projectId)
        put("project_ids", params.projectIds)
        put("include_no_assignee", params.includeNoAssignee)
        put("include_no_project", params.includeNoProject)
        put("label_ids", params.labelIds)
        put("top_level_only", params.topLevelOnly)
        put("ids", params.ids)
        put("blocked", params.blocked)
        put("sort_by", params.sortBy)
        put("sort_direction", params.sortDirection)
        return request("GET", withQuery("/api/issues", query))
    }

    suspend fun searchIssues(
        q: String,
        limit: Int? = null,
        includeClosed: Boolean? = null,
        offset: Int? = null,
    ): SearchIssuesResponse {
        val query = linkedMapOf<String, String>()
        query["q"] = q
        if (limit != null) query["limit"] = limit.toString()
        if (includeClosed != null) query["include_closed"] = includeClosed.toString()
        if (offset != null) query["offset"] = offset.toString()
        return request("GET", withQuery("/api/issues/search", query))
    }

    suspend fun getIssue(id: String): Issue = request("GET", "/api/issues/$id")

    suspend fun createIssue(req: CreateIssueRequest): Issue =
        request("POST", "/api/issues", encode(req))

    suspend fun updateIssue(id: String, req: UpdateIssueRequest): Issue =
        request("PUT", "/api/issues/$id", encode(req))

    suspend fun deleteIssue(id: String) {
        requestUnit("DELETE", "/api/issues/$id")
    }

    suspend fun listTimeline(issueId: String): List<TimelineEntry> =
        requestList("GET", "/api/issues/$issueId/timeline")

    suspend fun listAttachments(issueId: String): List<Attachment> =
        requestList("GET", "/api/issues/$issueId/attachments")

    suspend fun listActiveTasksForIssue(issueId: String): List<AgentTask> {
        val parsed: ActiveTasksResponse = request("GET", "/api/issues/$issueId/active-task")
        return parsed.tasks
    }

    suspend fun listTasksByIssue(issueId: String): List<AgentTask> =
        requestList("GET", "/api/issues/$issueId/task-runs")

    // --- Comments & reactions ---

    suspend fun createComment(
        issueId: String,
        content: String,
        parentId: String? = null,
        attachmentIds: List<String>? = null,
    ): Comment = request(
        "POST",
        "/api/issues/$issueId/comments",
        encode(
            CreateCommentRequest(
                content = content,
                parentId = parentId,
                attachmentIds = attachmentIds,
            ),
        ),
    )

    suspend fun updateComment(commentId: String, content: String): Comment =
        request("PUT", "/api/comments/$commentId", encode(UpdateCommentRequest(content)))

    suspend fun deleteComment(commentId: String) {
        requestUnit("DELETE", "/api/comments/$commentId")
    }

    suspend fun resolveComment(commentId: String): Comment =
        request("POST", "/api/comments/$commentId/resolve")

    suspend fun unresolveComment(commentId: String): Comment =
        request("DELETE", "/api/comments/$commentId/resolve")

    suspend fun addReaction(commentId: String, emoji: String): Reaction =
        request("POST", "/api/comments/$commentId/reactions", encode(EmojiRequest(emoji)))

    suspend fun removeReaction(commentId: String, emoji: String) {
        requestUnit("DELETE", "/api/comments/$commentId/reactions", encode(EmojiRequest(emoji)))
    }

    suspend fun addIssueReaction(issueId: String, emoji: String): IssueReaction =
        request("POST", "/api/issues/$issueId/reactions", encode(EmojiRequest(emoji)))

    suspend fun removeIssueReaction(issueId: String, emoji: String) {
        requestUnit("DELETE", "/api/issues/$issueId/reactions", encode(EmojiRequest(emoji)))
    }

    // --- Labels & statuses ---

    suspend fun listLabels(): ListLabelsResponse = request("GET", "/api/labels")

    suspend fun createLabel(req: CreateLabelRequest): Label =
        request("POST", "/api/labels", encode(req))

    suspend fun attachLabel(issueId: String, labelId: String): IssueLabelsResponse =
        request("POST", "/api/issues/$issueId/labels", encode(AttachLabelRequest(labelId)))

    suspend fun detachLabel(issueId: String, labelId: String): IssueLabelsResponse =
        request("DELETE", "/api/issues/$issueId/labels/$labelId")

    suspend fun listIssueStatuses(includeArchived: Boolean = false): ListIssueStatusesResponse {
        val path = if (includeArchived) {
            "/api/issue-statuses?include_archived=true"
        } else {
            "/api/issue-statuses"
        }
        return request("GET", path)
    }

    // --- Projects ---

    suspend fun listProjects(includeArchived: Boolean = false): ListProjectsResponse {
        val path = if (includeArchived) "/api/projects?include_archived=true" else "/api/projects"
        return request("GET", path)
    }

    suspend fun searchProjects(
        q: String,
        limit: Int? = null,
        includeClosed: Boolean? = null,
        offset: Int? = null,
    ): SearchProjectsResponse {
        val query = linkedMapOf<String, String>()
        query["q"] = q
        if (limit != null) query["limit"] = limit.toString()
        if (includeClosed != null) query["include_closed"] = includeClosed.toString()
        if (offset != null) query["offset"] = offset.toString()
        return request("GET", withQuery("/api/projects/search", query))
    }

    suspend fun getProject(id: String): Project = request("GET", "/api/projects/$id")

    suspend fun createProject(req: CreateProjectRequest): Project =
        request("POST", "/api/projects", encode(req))

    suspend fun updateProject(id: String, req: UpdateProjectRequest): Project =
        request("PUT", "/api/projects/$id", encode(req))

    suspend fun deleteProject(id: String) {
        requestUnit("DELETE", "/api/projects/$id")
    }

    suspend fun listProjectResources(projectId: String): ListProjectResourcesResponse =
        request("GET", "/api/projects/$projectId/resources")

    suspend fun createProjectResource(
        projectId: String,
        req: CreateProjectResourceRequest,
    ): ProjectResource = request("POST", "/api/projects/$projectId/resources", encode(req))

    suspend fun deleteProjectResource(projectId: String, resourceId: String) {
        requestUnit("DELETE", "/api/projects/$projectId/resources/$resourceId")
    }

    // --- Chat ---

    suspend fun listChatSessions(): List<ChatSession> =
        requestList("GET", "/api/chat/sessions")

    suspend fun createChatSession(agentId: String, title: String? = null): ChatSession =
        request("POST", "/api/chat/sessions", encode(CreateChatSessionRequest(agentId, title)))

    suspend fun deleteChatSession(id: String) {
        requestUnit("DELETE", "/api/chat/sessions/$id")
    }

    suspend fun listChatMessages(sessionId: String): List<ChatMessage> =
        requestList("GET", "/api/chat/sessions/$sessionId/messages")

    suspend fun sendChatMessage(
        sessionId: String,
        content: String,
        attachmentIds: List<String>? = null,
        queue: Boolean = false,
    ): SendChatMessageResponse = request(
        "POST",
        "/api/chat/sessions/$sessionId/messages",
        encode(
            SendChatMessageRequest(
                content = content,
                steer = !queue,
                attachmentIds = attachmentIds?.takeIf { it.isNotEmpty() },
            ),
        ),
    )

    suspend fun getPendingChatTask(sessionId: String): ChatPendingTask =
        request("GET", "/api/chat/sessions/$sessionId/pending-task")

    suspend fun markChatSessionRead(sessionId: String) {
        requestUnit("POST", "/api/chat/sessions/$sessionId/read")
    }

    suspend fun cancelTaskById(taskId: String) {
        requestUnit("POST", "/api/tasks/$taskId/cancel")
    }

    suspend fun listTaskMessages(taskId: String): List<TaskMessagePayload> =
        requestList("GET", "/api/tasks/$taskId/messages")

    // --- Pins ---

    suspend fun listPins(): List<PinnedItem> = requestList("GET", "/api/pins")

    suspend fun createPin(itemType: String, itemId: String): PinnedItem =
        request("POST", "/api/pins", encode(CreatePinRequest(itemType, itemId)))

    suspend fun deletePin(itemType: String, itemId: String) {
        requestUnit("DELETE", "/api/pins/$itemType/$itemId")
    }

    suspend fun reorderPins(req: ReorderPinsRequest) {
        requestUnit("PUT", "/api/pins/reorder", encode(req))
    }

    // --- Notifications ---

    suspend fun getNotificationPreferences(): NotificationPreferenceResponse =
        request("GET", "/api/notification-preferences")

    suspend fun updateNotificationPreferences(
        prefs: Map<String, String>,
        workspaceSlug: String? = null,
    ): NotificationPreferenceResponse = request(
        "PATCH",
        "/api/notification-preferences",
        encode(UpdateNotificationPreferencesRequest(prefs)),
        extraHeaders = workspaceSlug?.let { mapOf("X-Workspace-Slug" to it) }.orEmpty(),
    )

    // --- Upload ---

    suspend fun uploadFile(
        bytes: ByteArray,
        filename: String,
        contentType: String,
        issueId: String? = null,
        commentId: String? = null,
    ): Attachment = withContext(Dispatchers.IO) {
        val mediaType = contentType.ifBlank { "application/octet-stream" }.toMediaType()
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", filename, bytes.toRequestBody(mediaType))
            .apply {
                if (!issueId.isNullOrBlank()) addFormDataPart("issue_id", issueId)
                if (!commentId.isNullOrBlank()) addFormDataPart("comment_id", commentId)
            }
            .build()
        val raw = execute("POST", "/api/upload-file", body, jsonContentType = false)
        decode(raw, serializer())
    }

    // --- HTTP ---

    private suspend inline fun <reified T> request(
        method: String,
        path: String,
        body: RequestBody? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ): T {
        val raw = execute(method, path, body, extraHeaders = extraHeaders)
        return decode(raw, serializer())
    }

    private suspend inline fun <reified T> requestList(
        method: String,
        path: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): List<T> {
        val raw = execute(method, path, extraHeaders = extraHeaders)
        return decode(raw, ListSerializer(serializer()))
    }

    private suspend fun requestUnit(
        method: String,
        path: String,
        body: RequestBody? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ) {
        execute(method, path, body, extraHeaders = extraHeaders)
    }

    private inline fun <reified T> encode(body: T): RequestBody {
        val json = MulticaJson.encodeToString(serializer<T>(), body)
        return json.toRequestBody(JSON)
    }

    private fun <T> decode(raw: String, serializer: KSerializer<T>): T {
        if (raw.isBlank()) {
            throw ApiException("Empty response body", 0)
        }
        return try {
            MulticaJson.decodeFromString(serializer, raw)
        } catch (e: Exception) {
            throw ApiException(e.message ?: "Failed to parse response", 0)
        }
    }

    private suspend fun execute(
        method: String,
        path: String,
        body: RequestBody? = null,
        jsonContentType: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String = withContext(Dispatchers.IO) {
        val url = resolveUrl(path)
        val builder = Request.Builder().url(url)
        applyHeaders(builder, jsonContentType && body !is MultipartBody, extraHeaders)
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> if (body != null) builder.delete(body) else builder.delete()
            else -> builder.method(method, body ?: EMPTY_BODY)
        }
        http.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) {
                    onUnauthorized?.invoke()
                }
                throw ApiException(errorMessage(text, response.code, response.message), response.code)
            }
            if (response.code == 204) return@use ""
            text
        }
    }

    private fun applyHeaders(
        builder: Request.Builder,
        jsonContentType: Boolean,
        extraHeaders: Map<String, String>,
    ) {
        if (jsonContentType) {
            builder.header("Content-Type", "application/json")
        }
        builder.header("X-Client-Platform", "mobile")
        builder.header("X-Client-OS", "android")
        builder.header("X-Client-Version", "0.1.0")
        builder.header("X-Request-ID", UUID.randomUUID().toString())
        token?.let { builder.header("Authorization", "Bearer $it") }
        val slug = extraHeaders["X-Workspace-Slug"] ?: workspaceSlug
        if (!slug.isNullOrBlank()) {
            builder.header("X-Workspace-Slug", slug)
            val id = workspaceId
            // A per-call slug for another workspace must not carry the current id.
            if (!id.isNullOrBlank() && extraHeaders["X-Workspace-Slug"] == null) {
                builder.header("X-Workspace-ID", id)
            }
        }
        extraHeaders.forEach { (key, value) ->
            if (key != "X-Workspace-Slug") builder.header(key, value)
        }
        extraHeaders["X-Workspace-Slug"]?.let { builder.header("X-Workspace-Slug", it) }
    }

    private fun resolveUrl(path: String): String {
        val base = apiUrl.trimEnd('/')
        return if (path.startsWith("http://") || path.startsWith("https://")) path else "$base$path"
    }

    private fun withQuery(path: String, query: Map<String, String>): String {
        if (query.isEmpty()) return path
        val url = "http://placeholder$path".toHttpUrl().newBuilder()
        query.forEach { (k, v) -> url.addQueryParameter(k, v) }
        val built = url.build()
        return built.encodedPath + "?" + built.encodedQuery
    }

    private fun errorMessage(body: String, status: Int, statusText: String): String {
        if (body.isNotBlank()) {
            try {
                val parsed = MulticaJson.decodeFromString(ApiErrorBody.serializer(), body)
                parsed.message?.takeIf { it.isNotBlank() }?.let { return it }
                parsed.error?.takeIf { it.isNotBlank() }?.let { return it }
            } catch (_: Exception) {
                // Fall through to the status line.
            }
        }
        return "$status $statusText".trim()
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private val EMPTY_BODY = ByteArray(0).toRequestBody(null)

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
