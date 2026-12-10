package com.yoshin.app.testing

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yoshin.app.data.local.YoshinDatabase
import com.yoshin.app.data.remote.AuthInterceptor
import com.yoshin.app.data.remote.TokenAuthenticator
import com.yoshin.app.data.repository.SyncRepository
import com.yoshin.app.data.session.Session
import com.yoshin.app.data.session.SessionStore
import com.yoshin.app.di.Network
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import java.io.File
import java.nio.file.Files
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Real Room (in memory), DataStore (temp file) and Retrofit pointed at a MockWebServer. */
class TestStack(val now: Instant = Instant.parse("2026-12-10T03:00:00Z")) : AutoCloseable {
    val context: Context = ApplicationProvider.getApplicationContext()
    val server = MockWebServer().apply { start() }
    val db: YoshinDatabase = Room.inMemoryDatabaseBuilder(context, YoshinDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val dir: File = Files.createTempDirectory("yoshin-test").toFile()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val sessionStore = SessionStore(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "session.preferences_pb") })
    val clock: Clock = Clock.fixed(now, ZoneOffset.UTC)

    private val json = Network.json()
    private val client = OkHttpClient.Builder().build()
    val refreshApi = Network.refreshApi(server.url("/").toString(), client, json)
    val api = Network.api(
        server.url("/").toString(),
        client,
        json,
        AuthInterceptor(sessionStore),
        TokenAuthenticator(sessionStore, refreshApi),
    )
    val syncRepository = SyncRepository(api, db.checkInDao(), db.patientDao(), sessionStore, clock)

    suspend fun signIn(access: String = "access-1", refresh: String = "refresh-1") =
        sessionStore.signIn(Session(access, refresh, PATIENT_ID, "Sample Patient"))

    fun enqueueJson(body: String, code: Int = 200) =
        server.enqueue(MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body))

    override fun close() {
        server.shutdown()
        db.close()
        scope.cancel()
        dir.deleteRecursively()
    }

    companion object {
        const val PATIENT_ID = "11111111-1111-1111-1111-111111111111"
    }
}
