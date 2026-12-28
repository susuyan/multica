package ai.multica.android.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

val MulticaJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
    explicitNulls = false
}

/**
 * Inbox `details` is a free-form JSON object. Some producers write numbers
 * (children_done records `total` / `stage` as ints) or booleans. Keep every
 * scalar as a JsonElement so mixed types never fail the parse; drop nested
 * objects/arrays so one unexpected field cannot blank the inbox list.
 */
object InboxDetailsSerializer : KSerializer<Map<String, JsonElement>?> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun deserialize(decoder: Decoder): Map<String, JsonElement>? {
        val jsonDecoder = decoder as? JsonDecoder ?: return null
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonObject -> element.mapNotNull { (key, value) ->
                when (value) {
                    is JsonPrimitive -> key to value
                    else -> null
                }
            }.toMap()
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: Map<String, JsonElement>?) {
        val jsonEncoder = encoder as JsonEncoder
        if (value == null) {
            jsonEncoder.encodeJsonElement(JsonNull)
        } else {
            jsonEncoder.encodeJsonElement(JsonObject(value))
        }
    }
}

fun JsonElement?.asStringOrNull(): String? = when (this) {
    null, is JsonNull -> null
    is JsonPrimitive -> contentOrNull ?: booleanOrNull?.toString() ?: longOrNull?.toString()
        ?: doubleOrNull?.toString()
    else -> toString()
}

// --- Auth / user ---

@Serializable
data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("onboarded_at") val onboardedAt: String? = null,
    @SerialName("onboarding_questionnaire") val onboardingQuestionnaire: Map<String, JsonElement> = emptyMap(),
    val language: String? = null,
    @SerialName("profile_description") val profileDescription: String = "",
    val timezone: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class LoginResponse(
    val token: String = "",
    val user: User = User(),
)

@Serializable
data class RefreshSessionResponse(
    val token: String? = null,
    @SerialName("expires_at") val expiresAt: String = "",
    val renewed: Boolean = false,
    @SerialName("check_again_in_seconds") val checkAgainInSeconds: Int = 0,
)

@Serializable
data class AppConfigResponse(
    @SerialName("cdn_domain") val cdnDomain: String = "",
    @SerialName("attachment_public_url") val attachmentPublicUrl: String? = null,
    @SerialName("cdn_signed") val cdnSigned: Boolean = false,
    @SerialName("allow_signup") val allowSignup: Boolean = true,
    @SerialName("google_client_id") val googleClientId: String? = null,
    @SerialName("workspace_creation_disabled") val workspaceCreationDisabled: Boolean = false,
    @SerialName("feature_flags") val featureFlags: Map<String, Boolean> = emptyMap(),
    @SerialName("server_version") val serverVersion: String? = null,
)

@Serializable
data class UpdateMeRequest(
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val language: String? = null,
    @SerialName("profile_description") val profileDescription: String? = null,
    val timezone: String? = null,
)

@Serializable
data class SendCodeRequest(val email: String)

@Serializable
data class VerifyCodeRequest(val email: String, val code: String)

// --- Workspace / members / agents ---

@Serializable
data class WorkspaceRepo(
    val url: String = "",
    val description: String? = null,
    @SerialName("sparse_paths") val sparsePaths: List<String>? = null,
)

@Serializable
data class Workspace(
    val id: String = "",
    val name: String = "",
    val slug: String = "",
    val description: String? = null,
    val context: String? = null,
    val settings: Map<String, JsonElement> = emptyMap(),
    val repos: List<WorkspaceRepo> = emptyList(),
    @SerialName("issue_prefix") val issuePrefix: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("feature_flags") val featureFlags: Map<String, Boolean>? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class MemberWithUser(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    @SerialName("user_id") val userId: String = "",
    val role: String = "member",
    @SerialName("created_at") val createdAt: String = "",
    val name: String = "",
    val email: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("project_ids") val projectIds: List<String>? = null,
)

@Serializable
data class ConversationStarter(
    val label: String = "",
    val prompt: String = "",
)

@Serializable
data class AgentInvocationTarget(
    @SerialName("target_type") val targetType: String = "team",
    @SerialName("target_id") val targetId: String? = null,
)

@Serializable
data class Agent(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    @SerialName("runtime_id") val runtimeId: String = "",
    @SerialName("runtime_bound") val runtimeBound: Boolean? = null,
    val name: String = "",
    val description: String = "",
    val instructions: String = "",
    @SerialName("conversation_starters") val conversationStarters: List<ConversationStarter> = emptyList(),
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("runtime_mode") val runtimeMode: String = "daemon",
    @SerialName("runtime_config") val runtimeConfig: Map<String, JsonElement> = emptyMap(),
    @SerialName("custom_args") val customArgs: List<String> = emptyList(),
    @SerialName("has_custom_env") val hasCustomEnv: Boolean? = null,
    @SerialName("custom_env_key_count") val customEnvKeyCount: Int? = null,
    val visibility: String = "workspace",
    @SerialName("permission_mode") val permissionMode: String = "private",
    @SerialName("invocation_targets") val invocationTargets: List<AgentInvocationTarget> = emptyList(),
    val status: String = "active",
    @SerialName("max_concurrent_tasks") val maxConcurrentTasks: Int = 1,
    val model: String = "",
    @SerialName("owner_id") val ownerId: String? = null,
    val skills: List<JsonElement> = emptyList(),
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("archived_at") val archivedAt: String? = null,
    @SerialName("archived_by") val archivedBy: String? = null,
)

@Serializable
data class RuntimeDevice(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    @SerialName("daemon_id") val daemonId: String? = null,
    val name: String = "",
    @SerialName("runtime_mode") val runtimeMode: String = "local",
    val provider: String = "",
    @SerialName("launch_header") val launchHeader: String = "",
    val status: String = "offline",
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    @SerialName("device_info") val deviceInfo: String = "",
    val metadata: Map<String, JsonElement> = emptyMap(),
    @SerialName("owner_id") val ownerId: String? = null,
    val visibility: String = "private",
    val timezone: String = "",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class Squad(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    val name: String = "",
    val description: String = "",
    val instructions: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("leader_id") val leaderId: String = "",
    @SerialName("creator_id") val creatorId: String = "",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("archived_at") val archivedAt: String? = null,
    @SerialName("archived_by") val archivedBy: String? = null,
)

// --- Inbox ---

@Serializable
data class InboxItem(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    @SerialName("recipient_type") val recipientType: String = "member",
    @SerialName("recipient_id") val recipientId: String = "",
    @SerialName("actor_type") val actorType: String? = null,
    @SerialName("actor_id") val actorId: String? = null,
    val type: String = "",
    val severity: String = "info",
    @SerialName("issue_id") val issueId: String? = null,
    val title: String = "",
    val body: String? = null,
    @SerialName("issue_status") val issueStatus: String? = null,
    val read: Boolean = false,
    val archived: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
    @Serializable(with = InboxDetailsSerializer::class)
    val details: Map<String, JsonElement>? = null,
)

@Serializable
data class InboxWorkspaceUnread(
    @SerialName("workspace_id") val workspaceId: String = "",
    val count: Int = 0,
)

@Serializable
data class CountResponse(
    val count: Int = 0,
)

// --- Issues ---

@Serializable
data class IssueReaction(
    val id: String = "",
    @SerialName("issue_id") val issueId: String = "",
    @SerialName("actor_type") val actorType: String = "",
    @SerialName("actor_id") val actorId: String = "",
    val emoji: String = "",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("issue_revision") val issueRevision: Int? = null,
)

@Serializable
data class Label(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    val name: String = "",
    val color: String = "",
    val description: String? = null,
    @SerialName("resource_type") val resourceType: String? = null,
    @SerialName("usage_count") val usageCount: Int? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class Issue(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    val number: Int = 0,
    val identifier: String = "",
    val title: String = "",
    val description: String? = null,
    val status: String = "backlog",
    @SerialName("status_category") val statusCategory: String? = null,
    @SerialName("status_name") val statusName: String? = null,
    val priority: String = "none",
    @SerialName("assignee_type") val assigneeType: String? = null,
    @SerialName("assignee_id") val assigneeId: String? = null,
    @SerialName("creator_type") val creatorType: String = "member",
    @SerialName("creator_id") val creatorId: String = "",
    @SerialName("parent_issue_id") val parentIssueId: String? = null,
    @SerialName("project_id") val projectId: String? = null,
    val position: Double = 0.0,
    val stage: Int? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val metadata: Map<String, JsonElement> = emptyMap(),
    val properties: Map<String, JsonElement> = emptyMap(),
    val reactions: List<IssueReaction>? = null,
    val labels: List<Label>? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val revision: Int? = null,
    @SerialName("description_revision") val descriptionRevision: Int? = null,
    @SerialName("last_activity_at") val lastActivityAt: String? = null,
)

@Serializable
data class ListIssuesResponse(
    val issues: List<Issue> = emptyList(),
    val total: Int = 0,
)

data class ListIssuesParams(
    val limit: Int? = null,
    val offset: Int? = null,
    val workspaceId: String? = null,
    val q: String? = null,
    val status: String? = null,
    val statuses: List<String>? = null,
    val statusCategory: String? = null,
    val statusCategories: List<String>? = null,
    val priority: String? = null,
    val priorities: List<String>? = null,
    val assigneeId: String? = null,
    val assigneeIds: List<String>? = null,
    val assigneeTypes: List<String>? = null,
    val creatorId: String? = null,
    val createdByUserId: String? = null,
    val involvesUserId: String? = null,
    val projectId: String? = null,
    val projectIds: List<String>? = null,
    val includeNoAssignee: Boolean? = null,
    val includeNoProject: Boolean? = null,
    val labelIds: List<String>? = null,
    val topLevelOnly: Boolean? = null,
    val ids: List<String>? = null,
    val blocked: Boolean? = null,
    val sortBy: String? = null,
    val sortDirection: String? = null,
)

@Serializable
data class CreateIssueRequest(
    val title: String,
    val description: String? = null,
    val status: String? = null,
    val priority: String? = null,
    @SerialName("assignee_type") val assigneeType: String? = null,
    @SerialName("assignee_id") val assigneeId: String? = null,
    @SerialName("parent_issue_id") val parentIssueId: String? = null,
    @SerialName("project_id") val projectId: String? = null,
    val stage: Int? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("attachment_ids") val attachmentIds: List<String>? = null,
    @SerialName("label_ids") val labelIds: List<String>? = null,
    val properties: Map<String, JsonElement>? = null,
    @SerialName("suppress_run") val suppressRun: Boolean? = null,
    @SerialName("auto_title") val autoTitle: Boolean? = null,
)

@Serializable
data class UpdateIssueRequest(
    val title: String? = null,
    val description: String? = null,
    val status: String? = null,
    val priority: String? = null,
    @SerialName("assignee_type") val assigneeType: String? = null,
    @SerialName("assignee_id") val assigneeId: String? = null,
    val position: Double? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("parent_issue_id") val parentIssueId: String? = null,
    @SerialName("project_id") val projectId: String? = null,
    val stage: Int? = null,
    @SerialName("attachment_ids") val attachmentIds: List<String>? = null,
    @SerialName("suppress_run") val suppressRun: Boolean? = null,
    @SerialName("expected_revision") val expectedRevision: Int? = null,
)

@Serializable
data class IssueStatusDefinition(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    val key: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "unstarted",
    val color: String = "#6b7280",
    val icon: String? = null,
    @SerialName("is_system") val isSystem: Boolean = false,
    @SerialName("parks_agent") val parksAgent: Boolean? = null,
    val position: Int = 0,
    @SerialName("archived_at") val archivedAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class ListIssueStatusesResponse(
    val statuses: List<IssueStatusDefinition> = emptyList(),
    val categories: List<String> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class ListLabelsResponse(
    val labels: List<Label> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class IssueLabelsResponse(
    val labels: List<Label> = emptyList(),
    @SerialName("issue_revision") val issueRevision: Int? = null,
)

@Serializable
data class CreateLabelRequest(
    val name: String,
    val color: String,
    val description: String? = null,
    @SerialName("resource_type") val resourceType: String? = null,
)

@Serializable
data class AttachLabelRequest(
    @SerialName("label_id") val labelId: String,
)

// --- Comments / timeline / attachments / tasks ---

@Serializable
data class Reaction(
    val id: String = "",
    @SerialName("comment_id") val commentId: String = "",
    @SerialName("actor_type") val actorType: String = "",
    @SerialName("actor_id") val actorId: String = "",
    val emoji: String = "",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("comment_revision") val commentRevision: Int? = null,
)

@Serializable
data class Attachment(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    @SerialName("issue_id") val issueId: String? = null,
    @SerialName("comment_id") val commentId: String? = null,
    @SerialName("chat_session_id") val chatSessionId: String? = null,
    @SerialName("chat_message_id") val chatMessageId: String? = null,
    @SerialName("uploader_type") val uploaderType: String = "",
    @SerialName("uploader_id") val uploaderId: String = "",
    val filename: String = "",
    val url: String = "",
    @SerialName("download_url") val downloadUrl: String = "",
    @SerialName("markdown_url") val markdownUrl: String = "",
    @SerialName("content_type") val contentType: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class Comment(
    val id: String = "",
    @SerialName("issue_id") val issueId: String = "",
    @SerialName("author_type") val authorType: String = "member",
    @SerialName("author_id") val authorId: String = "",
    val content: String = "",
    val type: String = "comment",
    @SerialName("parent_id") val parentId: String? = null,
    val reactions: List<Reaction> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("resolved_at") val resolvedAt: String? = null,
    @SerialName("resolved_by_type") val resolvedByType: String? = null,
    @SerialName("resolved_by_id") val resolvedById: String? = null,
    @SerialName("source_task_id") val sourceTaskId: String? = null,
    @SerialName("deleted_at") val deletedAt: String? = null,
)

@Serializable
data class TimelineEntry(
    val type: String = "comment",
    val id: String = "",
    @SerialName("actor_type") val actorType: String = "",
    @SerialName("actor_id") val actorId: String = "",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("actor_name") val actorName: String? = null,
    @SerialName("actor_avatar_url") val actorAvatarUrl: String? = null,
    val action: String? = null,
    val details: Map<String, JsonElement>? = null,
    val content: String? = null,
    @SerialName("parent_id") val parentId: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    val revision: Int? = null,
    @SerialName("comment_type") val commentType: String? = null,
    val reactions: List<Reaction>? = null,
    val attachments: List<Attachment>? = null,
    @SerialName("resolved_at") val resolvedAt: String? = null,
    @SerialName("resolved_by_type") val resolvedByType: String? = null,
    @SerialName("resolved_by_id") val resolvedById: String? = null,
    @SerialName("source_task_id") val sourceTaskId: String? = null,
    @SerialName("deleted_at") val deletedAt: String? = null,
)

@Serializable
data class AgentTask(
    val id: String = "",
    @SerialName("agent_id") val agentId: String = "",
    @SerialName("runtime_id") val runtimeId: String = "",
    @SerialName("issue_id") val issueId: String = "",
    val status: String = "queued",
    val priority: Int = 0,
    @SerialName("dispatched_at") val dispatchedAt: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    val result: JsonElement? = null,
    val error: String? = null,
    @SerialName("failure_reason") val failureReason: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("chat_session_id") val chatSessionId: String? = null,
    @SerialName("autopilot_run_id") val autopilotRunId: String? = null,
    @SerialName("parent_task_id") val parentTaskId: String? = null,
    val attempt: Int? = null,
    @SerialName("trigger_comment_id") val triggerCommentId: String? = null,
    @SerialName("trigger_summary") val triggerSummary: String? = null,
    val kind: String? = null,
    @SerialName("work_dir") val workDir: String? = null,
)

@Serializable
data class ActiveTasksResponse(
    val tasks: List<AgentTask> = emptyList(),
)

@Serializable
data class TaskMessagePayload(
    @SerialName("call_id") val callId: String? = null,
    @SerialName("task_id") val taskId: String = "",
    @SerialName("issue_id") val issueId: String = "",
    @SerialName("chat_session_id") val chatSessionId: String? = null,
    val seq: Int = 0,
    val type: String = "text",
    val tool: String? = null,
    val content: String? = null,
    val input: Map<String, JsonElement>? = null,
    val output: String? = null,
    @SerialName("output_truncated") val outputTruncated: Boolean? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class CreateCommentRequest(
    val content: String,
    val type: String = "comment",
    @SerialName("parent_id") val parentId: String? = null,
    @SerialName("attachment_ids") val attachmentIds: List<String>? = null,
)

@Serializable
data class UpdateCommentRequest(
    val content: String,
)

@Serializable
data class EmojiRequest(
    val emoji: String,
)

// --- Projects ---

@Serializable
data class Project(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    val title: String = "",
    val description: String? = null,
    val icon: String? = null,
    val status: String = "planned",
    val priority: String = "none",
    @SerialName("lead_type") val leadType: String? = null,
    @SerialName("lead_id") val leadId: String? = null,
    @SerialName("creator_type") val creatorType: String? = null,
    @SerialName("creator_id") val creatorId: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("lead_agent_id") val leadAgentId: String? = null,
    @SerialName("chat_session_id") val chatSessionId: String? = null,
    @SerialName("chat_session_owner_id") val chatSessionOwnerId: String? = null,
    @SerialName("archived_at") val archivedAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("issue_count") val issueCount: Int = 0,
    @SerialName("done_count") val doneCount: Int = 0,
    @SerialName("resource_count") val resourceCount: Int = 0,
)

@Serializable
data class ListProjectsResponse(
    val projects: List<Project> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class CreateProjectRequest(
    val title: String,
    val description: String? = null,
    val icon: String? = null,
    val status: String? = null,
    val priority: String? = null,
    @SerialName("lead_type") val leadType: String? = null,
    @SerialName("lead_id") val leadId: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
)

@Serializable
data class UpdateProjectRequest(
    val title: String? = null,
    val description: String? = null,
    val icon: String? = null,
    val status: String? = null,
    val priority: String? = null,
    @SerialName("lead_type") val leadType: String? = null,
    @SerialName("lead_id") val leadId: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
)

@Serializable
data class ProjectResource(
    val id: String = "",
    @SerialName("project_id") val projectId: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    @SerialName("resource_type") val resourceType: String = "",
    @SerialName("resource_ref") val resourceRef: JsonElement = JsonObject(emptyMap()),
    val label: String? = null,
    val position: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("created_by") val createdBy: String? = null,
)

@Serializable
data class ListProjectResourcesResponse(
    val resources: List<ProjectResource> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class CreateProjectResourceRequest(
    @SerialName("resource_type") val resourceType: String,
    @SerialName("resource_ref") val resourceRef: JsonElement,
    val label: String? = null,
    val position: Int? = null,
)

// --- Chat ---

@Serializable
data class ChatSession(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    @SerialName("agent_id") val agentId: String = "",
    @SerialName("creator_id") val creatorId: String = "",
    val title: String = "",
    val status: String = "active",
    @SerialName("has_unread") val hasUnread: Boolean = false,
    @SerialName("unread_count") val unreadCount: Int? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class ChatQuickAction(
    val label: String = "",
    val prompt: String = "",
    val primary: Boolean? = null,
)

@Serializable
data class ChatMessage(
    val id: String = "",
    @SerialName("chat_session_id") val chatSessionId: String = "",
    val role: String = "assistant",
    val content: String = "",
    @SerialName("task_id") val taskId: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    val attachments: List<Attachment>? = null,
    @SerialName("failure_reason") val failureReason: String? = null,
    @SerialName("elapsed_ms") val elapsedMs: Long? = null,
    @SerialName("message_kind") val messageKind: String? = null,
    @SerialName("quick_actions") val quickActions: List<ChatQuickAction>? = emptyList(),
)

@Serializable
data class ChatQueuedTask(
    @SerialName("task_id") val taskId: String = "",
    val status: String = "queued",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("message_id") val messageId: String? = null,
    @SerialName("message_kind") val messageKind: String? = null,
    @SerialName("wakeup_id") val wakeupId: String? = null,
    val content: String? = null,
)

@Serializable
data class ChatPendingTask(
    @SerialName("task_id") val taskId: String? = null,
    val status: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("supports_queue") val supportsQueue: Boolean? = null,
    @SerialName("can_supplement") val canSupplement: Boolean? = null,
    @SerialName("queued_tasks") val queuedTasks: List<ChatQueuedTask>? = null,
)

@Serializable
data class SendChatMessageResponse(
    @SerialName("message_id") val messageId: String = "",
    @SerialName("task_id") val taskId: String = "",
    @SerialName("supports_queue") val supportsQueue: Boolean? = null,
    val queued: Boolean? = null,
    val steered: Boolean? = null,
    @SerialName("message_task_id") val messageTaskId: String? = null,
    @SerialName("message_created_at") val messageCreatedAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class CreateChatSessionRequest(
    @SerialName("agent_id") val agentId: String,
    val title: String? = null,
)

@Serializable
data class SendChatMessageRequest(
    val content: String,
    val steer: Boolean,
    @SerialName("attachment_ids") val attachmentIds: List<String>? = null,
)

// --- Pins / search / notifications ---

@Serializable
data class PinnedItem(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("item_type") val itemType: String = "issue",
    @SerialName("item_id") val itemId: String = "",
    val position: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class CreatePinRequest(
    @SerialName("item_type") val itemType: String,
    @SerialName("item_id") val itemId: String,
)

@Serializable
data class ReorderPinItem(
    val id: String,
    val position: Int,
)

@Serializable
data class ReorderPinsRequest(
    val items: List<ReorderPinItem>,
)

@Serializable
data class SearchIssueResult(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    val number: Int = 0,
    val identifier: String = "",
    val title: String = "",
    val description: String? = null,
    val status: String = "backlog",
    val priority: String = "none",
    @SerialName("assignee_type") val assigneeType: String? = null,
    @SerialName("assignee_id") val assigneeId: String? = null,
    @SerialName("creator_type") val creatorType: String = "member",
    @SerialName("creator_id") val creatorId: String = "",
    @SerialName("parent_issue_id") val parentIssueId: String? = null,
    @SerialName("project_id") val projectId: String? = null,
    val position: Double = 0.0,
    val stage: Int? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val metadata: Map<String, JsonElement> = emptyMap(),
    val properties: Map<String, JsonElement> = emptyMap(),
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("match_source") val matchSource: String = "title",
    @SerialName("matched_snippet") val matchedSnippet: String? = null,
)

@Serializable
data class SearchIssuesResponse(
    val issues: List<SearchIssueResult> = emptyList(),
)

@Serializable
data class SearchProjectResult(
    val id: String = "",
    @SerialName("workspace_id") val workspaceId: String = "",
    val title: String = "",
    val description: String? = null,
    val icon: String? = null,
    val status: String = "planned",
    val priority: String = "none",
    @SerialName("lead_type") val leadType: String? = null,
    @SerialName("lead_id") val leadId: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("issue_count") val issueCount: Int = 0,
    @SerialName("done_count") val doneCount: Int = 0,
    @SerialName("resource_count") val resourceCount: Int = 0,
    @SerialName("match_source") val matchSource: String = "title",
    @SerialName("matched_snippet") val matchedSnippet: String? = null,
)

@Serializable
data class SearchProjectsResponse(
    val projects: List<SearchProjectResult> = emptyList(),
)

@Serializable
data class NotificationPreferenceResponse(
    @SerialName("workspace_id") val workspaceId: String = "",
    val preferences: Map<String, String> = emptyMap(),
)

@Serializable
data class UpdateNotificationPreferencesRequest(
    val preferences: Map<String, String>,
)

@Serializable
data class ApiErrorBody(
    val message: String? = null,
    val error: String? = null,
)
