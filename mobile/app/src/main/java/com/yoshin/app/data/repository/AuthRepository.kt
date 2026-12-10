package com.yoshin.app.data.repository

import com.yoshin.app.data.local.YoshinDatabase
import com.yoshin.app.data.remote.PatientLoginRequest
import com.yoshin.app.data.remote.YoshinApi
import com.yoshin.app.data.session.Session
import com.yoshin.app.data.session.SessionStore
import com.yoshin.app.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LoginResult {
    data object Success : LoginResult
    data object InvalidCredentials : LoginResult
    data object TooManyAttempts : LoginResult
    data object NotAPatient : LoginResult
    data object Offline : LoginResult
    data object ServerError : LoginResult
}

@Singleton
class AuthRepository @Inject constructor(
    private val api: YoshinApi,
    private val sessionStore: SessionStore,
    private val database: YoshinDatabase,
    private val syncScheduler: SyncScheduler,
) {
    val session: Flow<Session?> = sessionStore.session

    suspend fun login(phone: String, pin: String): LoginResult {
        val tokens = try {
            api.login(PatientLoginRequest(phone = phone, pin = pin))
        } catch (e: HttpException) {
            return when (e.code()) {
                400, 401 -> LoginResult.InvalidCredentials
                429 -> LoginResult.TooManyAttempts
                else -> LoginResult.ServerError
            }
        } catch (e: IOException) {
            return LoginResult.Offline
        }
        val user = tokens.user
        val patientId = user?.patientId
        if (user?.role != "PATIENT" || patientId == null) return LoginResult.NotAPatient

        // Another patient's data must never stay on the phone.
        if (sessionStore.dataOwner().let { it != null && it != patientId }) {
            withContext(Dispatchers.IO) { database.clearAllTables() }
            sessionStore.clear()
        }
        sessionStore.signIn(Session(tokens.accessToken, tokens.refreshToken, patientId, user.displayName))
        syncScheduler.schedulePeriodic()
        syncScheduler.syncNow()
        return LoginResult.Success
    }

    /** Signs out and removes all local data, including check-ins that were not sent yet. */
    suspend fun signOut() {
        syncScheduler.cancelAll()
        withContext(Dispatchers.IO) { database.clearAllTables() }
        sessionStore.clear()
    }
}
