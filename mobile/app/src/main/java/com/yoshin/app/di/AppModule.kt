package com.yoshin.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.work.WorkManager
import com.yoshin.app.BuildConfig
import com.yoshin.app.data.local.CheckInDao
import com.yoshin.app.data.local.PatientDao
import com.yoshin.app.data.local.YoshinDatabase
import com.yoshin.app.data.remote.AuthInterceptor
import com.yoshin.app.data.remote.RefreshApi
import com.yoshin.app.data.remote.TokenAuthenticator
import com.yoshin.app.data.remote.YoshinApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): YoshinDatabase =
        Room.databaseBuilder(context, YoshinDatabase::class.java, "yoshin.db").build()

    @Provides fun checkInDao(db: YoshinDatabase): CheckInDao = db.checkInDao()

    @Provides fun patientDao(db: YoshinDatabase): PatientDao = db.patientDao()

    @Provides @Singleton
    fun dataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("session") }

    @Provides @Singleton
    fun workManager(@ApplicationContext context: Context): WorkManager = WorkManager.getInstance(context)

    @Provides @Singleton
    fun clock(): Clock = Clock.systemUTC()

    @Provides @Singleton
    fun json(): Json = Network.json()

    /** Base client: timeouts and (debug only) request lines. Bodies are never logged: they hold PINs and tokens. */
    @Provides @Singleton @Named("base")
    fun baseClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
            }
        }
        .build()

    @Provides @Singleton
    fun refreshApi(@Named("base") client: OkHttpClient, json: Json): RefreshApi =
        Network.refreshApi(BuildConfig.API_BASE_URL, client, json)

    @Provides @Singleton
    fun api(
        @Named("base") client: OkHttpClient,
        json: Json,
        authInterceptor: AuthInterceptor,
        authenticator: TokenAuthenticator,
    ): YoshinApi = Network.api(BuildConfig.API_BASE_URL, client, json, authInterceptor, authenticator)
}

/** Retrofit wiring, shared with the tests (which point it at MockWebServer). */
object Network {
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun refreshApi(baseUrl: String, client: OkHttpClient, json: Json): RefreshApi =
        retrofit(baseUrl, client, json).create(RefreshApi::class.java)

    fun api(
        baseUrl: String,
        client: OkHttpClient,
        json: Json,
        authInterceptor: AuthInterceptor,
        authenticator: TokenAuthenticator,
    ): YoshinApi {
        val authed = client.newBuilder().addInterceptor(authInterceptor).authenticator(authenticator).build()
        return retrofit(baseUrl, authed, json).create(YoshinApi::class.java)
    }

    private fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
