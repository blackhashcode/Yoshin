package com.yoshin.app.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yoshin.app.domain.CheckInAnswers
import com.yoshin.app.domain.SymptomLevel
import com.yoshin.app.domain.SyncStatus
import com.yoshin.app.sync.SyncScheduler
import com.yoshin.app.testing.TestStack
import com.yoshin.app.testing.TestStack.Companion.PATIENT_ID
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RepositoriesTest {
    private val stack = TestStack()
    private val scheduler = mockk<SyncScheduler>(relaxed = true)
    private val auth = AuthRepository(stack.api, stack.sessionStore, stack.db, scheduler)
    private val checkIns = CheckInRepository(stack.db.checkInDao(), scheduler, stack.clock)

    @After fun tearDown() = stack.close()

    private fun loginResponse(patientId: String?, role: String = "PATIENT") =
        """{"accessToken":"a","refreshToken":"r","tokenType":"Bearer","expiresIn":900,
            "user":{"id":"u1","role":"$role","displayName":"Sample Patient","patientId":${patientId?.let { "\"$it\"" } ?: "null"}}}"""

    @Test fun `check-in is saved locally as pending with a device UUID, then a sync is requested`() = runTest {
        val id = checkIns.save(CheckInAnswers(4, SymptomLevel.MILD, SymptomLevel.SEVERE, false, heartRate = 90))

        UUID.fromString(id) // a valid UUID
        val row = stack.db.checkInDao().find(id)!!
        assertEquals(SyncStatus.PENDING, row.syncStatus)
        assertEquals(stack.now, row.checkedInAt)
        assertEquals(90, row.heartRate)
        verify { scheduler.syncNow() }
        assertEquals(0, stack.server.requestCount) // never calls the API directly
    }

    @Test fun `patient login stores the session and starts syncing`() = runTest {
        stack.enqueueJson(loginResponse(PATIENT_ID))

        assertEquals(LoginResult.Success, auth.login("+8801700000001", "1234"))

        val request = stack.server.takeRequest()
        assertEquals("/api/v1/auth/patient/login", request.path)
        assertEquals("""{"phone":"+8801700000001","pin":"1234"}""", request.body.readUtf8())
        assertEquals(PATIENT_ID, stack.sessionStore.current()?.patientId)
        verify { scheduler.schedulePeriodic(); scheduler.syncNow() }
    }

    @Test fun `wrong PIN, lockout and clinician accounts are reported`() = runTest {
        stack.enqueueJson("""{"title":"Unauthorized"}""", code = 401)
        assertEquals(LoginResult.InvalidCredentials, auth.login("+8801700000001", "0000"))
        stack.enqueueJson("""{"title":"Too Many Requests"}""", code = 429)
        assertEquals(LoginResult.TooManyAttempts, auth.login("+8801700000001", "0000"))
        stack.enqueueJson(loginResponse(null, role = "CLINICIAN"))
        assertEquals(LoginResult.NotAPatient, auth.login("+8801700000001", "1234"))
        assertNull(stack.sessionStore.current())
    }

    @Test fun `a different patient signing in wipes the previous patient's data`() = runTest {
        stack.signIn()
        checkIns.save(CheckInAnswers(1, SymptomLevel.NONE, SymptomLevel.NONE, false))
        stack.sessionStore.expire()
        stack.enqueueJson(loginResponse("22222222-2222-2222-2222-222222222222"))

        auth.login("+8801700000002", "1234")

        assertEquals(0, stack.db.checkInDao().pending(10).size)
        assertEquals("22222222-2222-2222-2222-222222222222", stack.sessionStore.dataOwner())
    }

    @Test fun `the same patient signing in again keeps unsent check-ins`() = runTest {
        stack.signIn()
        checkIns.save(CheckInAnswers(1, SymptomLevel.NONE, SymptomLevel.NONE, false))
        stack.sessionStore.expire()
        stack.enqueueJson(loginResponse(PATIENT_ID))

        auth.login("+8801700000001", "1234")

        assertEquals(1, stack.db.checkInDao().pending(10).size)
    }

    @Test fun `sign out removes everything`() = runTest {
        stack.signIn()
        checkIns.save(CheckInAnswers(1, SymptomLevel.NONE, SymptomLevel.NONE, false))
        auth.signOut()
        assertNull(stack.sessionStore.current())
        assertNull(stack.sessionStore.dataOwner())
        assertEquals(0, stack.db.checkInDao().pending(10).size)
        verify { scheduler.cancelAll() }
        assertNotNull(stack.sessionStore.syncMarks)
    }
}
