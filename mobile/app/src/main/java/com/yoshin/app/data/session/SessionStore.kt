package com.yoshin.app.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

data class Session(
    val accessToken: String,
    val refreshToken: String,
    val patientId: String,
    val displayName: String?,
)

data class SyncMarks(
    /** The last pull's `serverTime`, sent as the next `since`. */
    val watermark: String?,
    val lastSyncedAt: Instant?,
    val lastError: String?,
)

/**
 * Tokens and sync bookkeeping in DataStore. Prototype choice: tokens are stored unencrypted in the
 * app's private storage; encrypt them with an Android Keystore key before a pilot.
 */
@Singleton
class SessionStore @Inject constructor(private val dataStore: DataStore<Preferences>) {

    val session: Flow<Session?> = dataStore.data.map { it.toSession() }.distinctUntilChanged()

    val syncMarks: Flow<SyncMarks> = dataStore.data.map {
        SyncMarks(
            watermark = it[WATERMARK],
            lastSyncedAt = it[LAST_SYNCED_AT]?.let(Instant::ofEpochMilli),
            lastError = it[LAST_ERROR],
        )
    }.distinctUntilChanged()

    suspend fun current(): Session? = session.first()

    suspend fun syncMarksNow(): SyncMarks = syncMarks.first()

    /** Id of the patient whose data is on this phone (kept after an expired sign-in). */
    suspend fun dataOwner(): String? = dataStore.data.first()[DATA_OWNER]

    suspend fun signIn(session: Session) {
        dataStore.edit {
            it[ACCESS] = session.accessToken
            it[REFRESH] = session.refreshToken
            it[PATIENT_ID] = session.patientId
            it[DATA_OWNER] = session.patientId
            session.displayName?.let { name -> it[DISPLAY_NAME] = name } ?: it.remove(DISPLAY_NAME)
        }
    }

    suspend fun updateTokens(accessToken: String, refreshToken: String) {
        dataStore.edit {
            it[ACCESS] = accessToken
            it[REFRESH] = refreshToken
        }
    }

    /** Ends the session but keeps local data, so unsent check-ins go out after the next sign-in. */
    suspend fun expire() {
        dataStore.edit {
            it.remove(ACCESS)
            it.remove(REFRESH)
        }
    }

    /** Signs out and forgets everything, including the sync watermark. */
    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    suspend fun recordSync(watermark: String, at: Instant) {
        dataStore.edit {
            it[WATERMARK] = watermark
            it[LAST_SYNCED_AT] = at.toEpochMilli()
            it.remove(LAST_ERROR)
        }
    }

    suspend fun recordSyncError(message: String) {
        dataStore.edit { it[LAST_ERROR] = message }
    }

    private fun Preferences.toSession(): Session? {
        val access = this[ACCESS] ?: return null
        val refresh = this[REFRESH] ?: return null
        val patientId = this[PATIENT_ID] ?: return null
        return Session(access, refresh, patientId, this[DISPLAY_NAME])
    }

    private companion object {
        val ACCESS = stringPreferencesKey("access_token")
        val REFRESH = stringPreferencesKey("refresh_token")
        val PATIENT_ID = stringPreferencesKey("patient_id")
        val DATA_OWNER = stringPreferencesKey("data_owner")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val WATERMARK = stringPreferencesKey("sync_watermark")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
        val LAST_ERROR = stringPreferencesKey("last_sync_error")
    }
}
