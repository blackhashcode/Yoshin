package com.yoshin.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.yoshin.app.domain.SyncStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface CheckInDao {
    /** New check-ins from the device. A check-in id is never reused, so a clash is a bug. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(checkIn: CheckInEntity)

    @Query("SELECT * FROM check_in ORDER BY checkedInAt DESC LIMIT 1")
    fun observeLatest(): Flow<CheckInEntity?>

    @Query("SELECT COUNT(*) FROM check_in WHERE syncStatus = :status")
    fun observeCount(status: SyncStatus): Flow<Int>

    /** Oldest first: the server evaluates rules in order. */
    @Query("SELECT * FROM check_in WHERE syncStatus = 'PENDING' ORDER BY checkedInAt ASC LIMIT :limit")
    suspend fun pending(limit: Int): List<CheckInEntity>

    @Query("UPDATE check_in SET syncStatus = 'SYNCED', syncError = NULL WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("UPDATE check_in SET syncStatus = 'REJECTED', syncError = :reason WHERE id = :id")
    suspend fun markRejected(id: String, reason: String)

    /** Server copies win: they are what the clinician sees. */
    @Upsert
    suspend fun upsertAll(checkIns: List<CheckInEntity>)

    @Query("DELETE FROM check_in WHERE id IN (:ids)")
    suspend fun deleteAll(ids: List<String>)

    @Query("SELECT * FROM check_in WHERE id = :id")
    suspend fun find(id: String): CheckInEntity?

    @Query("DELETE FROM check_in")
    suspend fun clear()
}

@Dao
interface PatientDao {
    @Query("SELECT * FROM patient LIMIT 1")
    fun observe(): Flow<PatientEntity?>

    @Upsert
    suspend fun upsert(patient: PatientEntity)

    @Query("DELETE FROM patient WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM patient")
    suspend fun clear()
}
