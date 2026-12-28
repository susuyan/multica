package ai.multica.android

import ai.multica.android.data.model.AgentTask
import ai.multica.android.data.model.ChatMessage
import ai.multica.android.data.model.InboxItem
import ai.multica.android.data.model.Issue
import ai.multica.android.data.model.MulticaJson
import ai.multica.android.data.model.Project
import ai.multica.android.data.model.User
import ai.multica.android.data.model.asStringOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsSerializationTest {
    @Test
    fun userIgnoresUnknownAndMissingOptionalFields() {
        val json = """
            {
              "id": "user-1",
              "email": "a@example.com",
              "future_flag": true,
              "nested": { "x": 1 }
            }
        """.trimIndent()
        val user = MulticaJson.decodeFromString(User.serializer(), json)
        assertEquals("user-1", user.id)
        assertEquals("a@example.com", user.email)
        assertEquals("", user.name)
        assertNull(user.avatarUrl)
        assertEquals("", user.profileDescription)
        assertTrue(user.onboardingQuestionnaire.isEmpty())
    }

    @Test
    fun issueIgnoresUnknownAndMissingOptionalFields() {
        val json = """
            {
              "id": "iss-1",
              "title": "Ship Android",
              "status": "todo",
              "brand_new_field": "ok",
              "metadata": { "pr": 12, "ready": true, "owner": "sam" }
            }
        """.trimIndent()
        val issue = MulticaJson.decodeFromString(Issue.serializer(), json)
        assertEquals("iss-1", issue.id)
        assertEquals("Ship Android", issue.title)
        assertEquals("todo", issue.status)
        assertEquals("none", issue.priority)
        assertEquals("member", issue.creatorType)
        assertNull(issue.description)
        assertEquals("12", issue.metadata["pr"]?.asStringOrNull())
        assertEquals("true", issue.metadata["ready"]?.asStringOrNull())
        assertEquals("sam", issue.metadata["owner"]?.asStringOrNull())
    }

    @Test
    fun inboxItemParsesNumericAndBooleanDetails() {
        val json = """
            {
              "id": "inb-1",
              "type": "children_done",
              "title": "Children closed",
              "details": {
                "total": 3,
                "stage": 2,
                "done": true,
                "label": "ok",
                "nested": { "drop": true }
              },
              "unknown": [1, 2]
            }
        """.trimIndent()
        val item = MulticaJson.decodeFromString(InboxItem.serializer(), json)
        assertEquals("inb-1", item.id)
        assertEquals("children_done", item.type)
        assertEquals("info", item.severity)
        assertFalse(item.read)
        val details = item.details!!
        assertEquals(3, details["total"]!!.jsonPrimitive.int)
        assertEquals(2, details["stage"]!!.jsonPrimitive.int)
        assertEquals(true, details["done"]!!.jsonPrimitive.content.toBoolean())
        assertEquals("ok", (details["label"] as JsonPrimitive).content)
        assertNull(details["nested"])
    }

    @Test
    fun chatMessageIgnoresUnknownAndMissingOptionalFields() {
        val json = """
            {
              "id": "msg-1",
              "chat_session_id": "sess-1",
              "content": "hello",
              "extra": { "nope": 1 }
            }
        """.trimIndent()
        val message = MulticaJson.decodeFromString(ChatMessage.serializer(), json)
        assertEquals("msg-1", message.id)
        assertEquals("sess-1", message.chatSessionId)
        assertEquals("assistant", message.role)
        assertEquals("hello", message.content)
        assertNull(message.taskId)
        assertEquals("", message.createdAt)
    }

    @Test
    fun agentTaskIgnoresUnknownAndMissingOptionalFields() {
        val json = """
            {
              "id": "task-1",
              "status": "running",
              "result": { "ok": true },
              "future": 9
            }
        """.trimIndent()
        val task = MulticaJson.decodeFromString(AgentTask.serializer(), json)
        assertEquals("task-1", task.id)
        assertEquals("running", task.status)
        assertEquals("", task.agentId)
        assertEquals(0, task.priority)
        assertNull(task.error)
        assertTrue(task.result != null)
    }

    @Test
    fun projectIgnoresUnknownAndMissingOptionalFields() {
        val json = """
            {
              "id": "prj-1",
              "title": "Mobile",
              "status": "in_progress",
              "surprise": "field"
            }
        """.trimIndent()
        val project = MulticaJson.decodeFromString(Project.serializer(), json)
        assertEquals("prj-1", project.id)
        assertEquals("Mobile", project.title)
        assertEquals("in_progress", project.status)
        assertEquals("none", project.priority)
        assertEquals(0, project.issueCount)
        assertNull(project.description)
        assertEquals("", project.workspaceId)
    }
}
