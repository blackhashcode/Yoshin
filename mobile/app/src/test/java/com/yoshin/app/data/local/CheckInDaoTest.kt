package com.yoshin.app.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.yoshin.app.domain.SymptomLevel
import com.yoshin.app.domain.SyncStatus
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class CheckInDaoTest {
    private lateinit var db: YoshinDatabase
    private lateinit var dao: CheckInDao

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), YoshinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.checkInDao()
    }

    @After fun tearDown() = db.close()

    private fun checkIn(id: String, at: String, status: SyncStatus = SyncStatus.PENDING) = CheckInEntity(
        id = id, checkedInAt = Instant.parse(at), pain = 2, breathlessness = SymptomLevel.MILD,
        fatigue = SymptomLevel.NONE, heartRate = 72, systolic = null, diastolic = null,
        chestPain = false, notes = null, syncStatus = status,
    )

    @Test fun `stores and reads back every field`() = runTest {
        val original = checkIn("a", "2026-12-10T01:00:00Z")
        dao.insert(original)
        assertEquals(original, dao.find("a"))
    }

    @Test fun `pending is oldest first and limited`() = runTest {
        dao.insert(checkIn("late", "2026-12-10T03:00:00Z"))
        dao.insert(checkIn("early", "2026-12-10T01:00:00Z"))
        dao.insert(checkIn("synced", "2026-12-09T01:00:00Z", SyncStatus.SYNCED))
        assertEquals(listOf("early", "late"), dao.pending(10).map { it.id })
        assertEquals(listOf("early"), dao.pending(1).map { it.id })
    }

    @Test(expected = android.database.sqlite.SQLiteConstraintException::class)
    fun `check-ins are append-only - the same id cannot be inserted twice`() = runTest {
        dao.insert(checkIn("a", "2026-12-10T01:00:00Z"))
        dao.insert(checkIn("a", "2026-12-10T02:00:00Z"))
    }

    @Test fun `marking synced and rejected updates status and counts`() = runTest {
        dao.insert(checkIn("a", "2026-12-10T01:00:00Z"))
        dao.insert(checkIn("b", "2026-12-10T02:00:00Z"))
        dao.insert(checkIn("c", "2026-12-10T03:00:00Z"))
        dao.observeCount(SyncStatus.PENDING).test {
            assertEquals(3, awaitItem())
            dao.markSynced(listOf("a", "b"))
            assertEquals(1, awaitItem())
            dao.markRejected("c", "pain must be 0-10")
            assertEquals(0, awaitItem())
        }
        assertEquals(SyncStatus.REJECTED, dao.find("c")?.syncStatus)
        assertEquals("pain must be 0-10", dao.find("c")?.syncError)
    }

    @Test fun `latest emits the newest check-in`() = runTest {
        dao.observeLatest().test {
            assertNull(awaitItem())
            dao.insert(checkIn("old", "2026-12-09T01:00:00Z"))
            assertEquals("old", awaitItem()?.id)
            dao.insert(checkIn("new", "2026-12-10T01:00:00Z"))
            assertEquals("new", awaitItem()?.id)
        }
    }

    @Test fun `patient upsert replaces the profile`() = runTest {
        val patients = db.patientDao()
        val p = PatientEntity("p1", "Sample A", "CABG", LocalDate.parse("2026-11-01"), "999", "Asia/Dhaka", "Dr. Sample", Instant.EPOCH)
        patients.upsert(p)
        patients.upsert(p.copy(emergencyPhone = "+8801700000009"))
        patients.observe().test { assertEquals("+8801700000009", awaitItem()?.emergencyPhone) }
    }
}
