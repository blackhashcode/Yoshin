package com.yoshin.app.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yoshin.app.data.local.CheckInEntity
import com.yoshin.app.data.repository.SyncOutcome
import com.yoshin.app.domain.SymptomLevel
import com.yoshin.app.domain.SyncStatus
import com.yoshin.app.testing.TestStack
import com.yoshin.app.testing.TestStack.Companion.PATIENT_ID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/** Push-then-pull against a MockWebServer, with real Room, DataStore and Retrofit. */
@RunWith(AndroidJUnit4::class)
class SyncRepositoryTest {
    private val stack = TestStack()
    private val dao = stack.db.checkInDao()

    @After fun tearDown() = stack.close()

    private suspend fun pending(id: String, at: String = "2026-12-10T01:00:00Z", pain: Int = 3) = dao.insert(
        CheckInEntity(id, Instant.parse(at), pain, SymptomLevel.MILD, SymptomLevel.NONE, 80, 120, 80, false, null, SyncStatus.PENDING),
    )

    private fun pushResponse(accepted: List<String>, rejected: Map<String, String> = emptyMap()) =
        """{"accepted":[${accepted.joinToString { "\"$it\"" }}],
            "rejected":[${rejected.entries.joinToString { """{"id":"${it.key}","reason":"${it.value}"}""" }}],
            "serverTime":"2026-12-10T03:00:00Z"}"""

    private val emptyPull = """{"changes":{"patients":[],"medications":[],"checkIns":[],"alerts":[]},"serverTime":"2026-12-10T03:00:01Z"}"""

    @Test fun `pushes pending check-ins then pulls, and remembers the watermark`() = runTest {
        stack.signIn()
        pending("a", "2026-12-10T01:00:00Z")
        pending("b", "2026-12-10T02:00:00Z", pain = 11)
        stack.enqueueJson(pushResponse(listOf("a"), mapOf("b" to "pain: must be at most 10")))
        stack.enqueueJson(
            """{"changes":{"patients":[{"id":"$PATIENT_ID","displayName":"Sample Patient","dateOfBirth":"1960-01-01",
               "emergencyPhone":"999","timezone":"Asia/Dhaka","riskLevel":"LOW","updatedAt":"2026-12-09T00:00:00Z","deletedAt":null}],
               "checkIns":[],"exercisePlans":[]},"serverTime":"2026-12-10T03:00:01Z"}""",
        )

        assertEquals(SyncOutcome.Success, stack.syncRepository.sync())

        val push = stack.server.takeRequest()
        assertEquals("POST", push.method)
        assertEquals("/api/v1/sync/push", push.path)
        assertEquals("Bearer access-1", push.getHeader("Authorization"))
        val body = Json.parseToJsonElement(push.body.readUtf8()).jsonObject
        val sent = body["checkIns"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("a", "b"), sent.map { it["id"]!!.jsonPrimitive.content }) // oldest first
        assertEquals(80, sent[0]["heartRate"]!!.jsonPrimitive.int)
        assertEquals("MILD", sent[0]["breathlessness"]!!.jsonPrimitive.content)
        assertEquals("2026-12-10T01:00:00Z", sent[0]["checkedInAt"]!!.jsonPrimitive.content)

        val pull = stack.server.takeRequest()
        assertEquals("/api/v1/sync/pull", pull.path) // first pull: no since, full snapshot

        assertEquals(SyncStatus.SYNCED, dao.find("a")?.syncStatus)
        assertEquals(SyncStatus.REJECTED, dao.find("b")?.syncStatus)
        assertEquals("pain: must be at most 10", dao.find("b")?.syncError)
        assertEquals("999", stack.db.patientDao().observe().first()?.emergencyPhone)
        val marks = stack.sessionStore.syncMarks.first()
        assertEquals("2026-12-10T03:00:01Z", marks.watermark)
        assertEquals(stack.now, marks.lastSyncedAt)
        assertNull(marks.lastError)
    }

    @Test fun `with nothing pending it only pulls, sending the previous serverTime as since`() = runTest {
        stack.signIn()
        stack.sessionStore.recordSync("2026-12-09T10:00:00Z", Instant.EPOCH)
        stack.enqueueJson(emptyPull)

        assertEquals(SyncOutcome.Success, stack.syncRepository.sync())

        assertEquals("/api/v1/sync/pull?since=2026-12-09T10%3A00%3A00Z", stack.server.takeRequest().path)
        assertEquals(1, stack.server.requestCount)
    }

    @Test fun `pulled check-ins are stored as synced and soft-deleted ones are removed`() = runTest {
        stack.signIn()
        pending("gone")
        dao.markSynced(listOf("gone"))
        stack.enqueueJson(
            """{"changes":{"checkIns":[
                {"id":"web-1","checkedInAt":"2026-12-09T01:00:00Z","pain":1,"breathlessness":"NONE","fatigue":"MILD",
                 "chestPain":false,"emergencyFlag":false,"source":"ONLINE","updatedAt":"2026-12-09T01:00:00Z"},
                {"id":"gone","checkedInAt":"2026-12-10T01:00:00Z","pain":3,"breathlessness":"MILD","fatigue":"NONE",
                 "chestPain":false,"updatedAt":"2026-12-10T02:00:00Z","deletedAt":"2026-12-10T02:00:00Z"}]},
               "serverTime":"2026-12-10T03:00:01Z"}""",
        )

        assertEquals(SyncOutcome.Success, stack.syncRepository.sync())

        assertEquals(SyncStatus.SYNCED, dao.find("web-1")?.syncStatus)
        assertEquals(SymptomLevel.MILD, dao.find("web-1")?.fatigue)
        assertNull(dao.find("gone"))
    }

    @Test fun `server error keeps records pending and asks for a retry`() = runTest {
        stack.signIn()
        pending("a")
        stack.enqueueJson("""{"title":"Internal Server Error"}""", code = 503)

        val outcome = stack.syncRepository.sync()

        assertTrue(outcome is SyncOutcome.Retry)
        assertEquals(SyncStatus.PENDING, dao.find("a")?.syncStatus)
        assertEquals("HTTP 503", stack.sessionStore.syncMarks.first().lastError)
        assertNull(stack.sessionStore.syncMarks.first().watermark) // pull never ran
    }

    @Test fun `no network asks for a retry`() = runTest {
        stack.signIn()
        pending("a")
        stack.server.shutdown()

        assertTrue(stack.syncRepository.sync() is SyncOutcome.Retry)
        assertEquals(SyncStatus.PENDING, dao.find("a")?.syncStatus)
    }

    @Test fun `expired access token is refreshed once and the call retried`() = runTest {
        stack.signIn(access = "old-access", refresh = "refresh-1")
        stack.enqueueJson("""{"title":"Unauthorized"}""", code = 401)
        stack.enqueueJson("""{"accessToken":"new-access","refreshToken":"refresh-2","tokenType":"Bearer","expiresIn":900}""")
        stack.enqueueJson(emptyPull)

        assertEquals(SyncOutcome.Success, stack.syncRepository.sync())

        assertEquals("Bearer old-access", stack.server.takeRequest().getHeader("Authorization"))
        val refresh = stack.server.takeRequest()
        assertEquals("/api/v1/auth/refresh", refresh.path)
        assertNull(refresh.getHeader("Authorization"))
        assertTrue(refresh.body.readUtf8().contains("refresh-1"))
        assertEquals("Bearer new-access", stack.server.takeRequest().getHeader("Authorization"))
        val session = stack.sessionStore.current()!!
        assertEquals("new-access", session.accessToken)
        assertEquals("refresh-2", session.refreshToken)
    }

    @Test fun `failed refresh ends the session but keeps unsent check-ins`() = runTest {
        stack.signIn()
        pending("a")
        stack.enqueueJson("""{"title":"Unauthorized"}""", code = 401)
        stack.enqueueJson("""{"title":"Unauthorized"}""", code = 401)

        assertEquals(SyncOutcome.SignedOut, stack.syncRepository.sync())

        assertNull(stack.sessionStore.current())
        assertEquals(PATIENT_ID, stack.sessionStore.dataOwner())
        assertEquals(SyncStatus.PENDING, dao.find("a")?.syncStatus)
    }

    @Test fun `without a session nothing is sent`() = runTest {
        pending("a")
        assertEquals(SyncOutcome.SignedOut, stack.syncRepository.sync())
        assertEquals(0, stack.server.requestCount)
    }

    @Test fun `more than 500 pending check-ins go in batches of 500`() = runTest {
        stack.signIn()
        val ids = (0 until 501).map { "id-%03d".format(it) }
        ids.forEachIndexed { i, id -> pending(id, Instant.parse("2026-12-01T00:00:00Z").plusSeconds(i.toLong()).toString()) }
        stack.enqueueJson(pushResponse(ids.take(500)))
        stack.enqueueJson(pushResponse(ids.drop(500)))
        stack.enqueueJson(emptyPull)

        assertEquals(SyncOutcome.Success, stack.syncRepository.sync())

        val first = Json.parseToJsonElement(stack.server.takeRequest().body.readUtf8()).jsonObject["checkIns"]!!.jsonArray
        val second = Json.parseToJsonElement(stack.server.takeRequest().body.readUtf8()).jsonObject["checkIns"]!!.jsonArray
        assertEquals(500, first.size)
        assertEquals(1, second.size)
        assertEquals(0, dao.pending(1000).size)
    }
}
