package ai.multica.android

import ai.multica.android.data.api.ApiException
import ai.multica.android.data.api.MulticaApiClient
import ai.multica.android.data.model.ListIssuesParams
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean

class MulticaApiClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: MulticaApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = MulticaApiClient(server.url("/").toString().trimEnd('/'))
        client.setToken("tok-123")
        client.setWorkspace("acme", "ws-1")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun requestsSendAndroidAndAuthHeaders() = runBlocking {
        server.enqueue(MockResponse().setBody("[]").setHeader("Content-Type", "application/json"))
        client.listAgents()
        val recorded = server.takeRequest()
        assertEquals("android", recorded.getHeader("X-Client-OS"))
        assertEquals("mobile", recorded.getHeader("X-Client-Platform"))
        assertEquals("0.1.0", recorded.getHeader("X-Client-Version"))
        assertEquals("Bearer tok-123", recorded.getHeader("Authorization"))
        assertEquals("acme", recorded.getHeader("X-Workspace-Slug"))
        assertEquals("ws-1", recorded.getHeader("X-Workspace-ID"))
        assertNotNull(recorded.getHeader("X-Request-ID"))
        assertEquals("/api/agents", recorded.path)
    }

    @Test
    fun sendCodePostsEmail() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204))
        client.sendCode("dev@example.com")
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/auth/send-code", recorded.path)
        assertTrue(recorded.body.readUtf8().contains("dev@example.com"))
    }

    @Test
    fun verifyCodeParsesLoginResponse() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "token": "session-token",
                  "user": { "id": "u1", "name": "Ada", "email": "ada@example.com" }
                }
                """.trimIndent(),
            ).setHeader("Content-Type", "application/json"),
        )
        val login = client.verifyCode("ada@example.com", "123456")
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/auth/verify-code", recorded.path)
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("ada@example.com"))
        assertTrue(body.contains("123456"))
        assertEquals("session-token", login.token)
        assertEquals("u1", login.user.id)
        assertEquals("Ada", login.user.name)
    }

    @Test
    fun listInboxParsesNumericDetails() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                [
                  {
                    "id": "inb-1",
                    "type": "children_done",
                    "title": "Done",
                    "details": { "total": 4, "stage": 1 }
                  }
                ]
                """.trimIndent(),
            ).setHeader("Content-Type", "application/json"),
        )
        val items = client.listInbox()
        val recorded = server.takeRequest()
        assertEquals("/api/inbox", recorded.path)
        assertEquals(1, items.size)
        assertEquals("inb-1", items[0].id)
        assertEquals("4", items[0].details?.get("total")?.toString()?.trim('"'))
    }

    @Test
    fun listIssuesSendsQueryParams() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{ "issues": [ { "id": "iss-1", "title": "One" } ], "total": 1 }""",
            ).setHeader("Content-Type", "application/json"),
        )
        val response = client.listIssues(
            ListIssuesParams(limit = 20, status = "todo", statuses = listOf("todo", "in_progress")),
        )
        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertTrue(recorded.path!!.startsWith("/api/issues?"))
        assertTrue(recorded.path!!.contains("limit=20"))
        assertTrue(recorded.path!!.contains("status=todo"))
        assertTrue(recorded.path!!.contains("statuses=todo%2Cin_progress") || recorded.path!!.contains("statuses=todo,in_progress"))
        assertEquals(1, response.total)
        assertEquals("iss-1", response.issues[0].id)
        assertEquals("One", response.issues[0].title)
    }

    @Test
    fun createCommentPostsContentAndParent() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "id": "cmt-1",
                  "issue_id": "iss-1",
                  "content": "Looks good",
                  "parent_id": "cmt-0"
                }
                """.trimIndent(),
            ).setHeader("Content-Type", "application/json"),
        )
        val comment = client.createComment(
            issueId = "iss-1",
            content = "Looks good",
            parentId = "cmt-0",
            attachmentIds = listOf("att-1"),
        )
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/issues/iss-1/comments", recorded.path)
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("Looks good"))
        assertTrue(body.contains("cmt-0"))
        assertTrue(body.contains("att-1"))
        assertEquals("cmt-1", comment.id)
        assertEquals("Looks good", comment.content)
    }

    @Test
    fun unauthorizedInvokesCallback() = runBlocking {
        val called = AtomicBoolean(false)
        client.onUnauthorized = { called.set(true) }
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{ "message": "unauthorized" }""")
                .setHeader("Content-Type", "application/json"),
        )
        try {
            client.getMe()
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertEquals(401, e.status)
            assertEquals("unauthorized", e.message)
        }
        assertTrue(called.get())
    }
}
