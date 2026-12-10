package com.yoshin.app.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/** The backend endpoints the patient app uses. Only repositories and the sync worker call these. */
interface YoshinApi {
    @POST("api/v1/auth/patient/login")
    suspend fun login(@Body body: PatientLoginRequest): TokenResponse

    @POST("api/v1/sync/push")
    suspend fun push(@Body body: PushRequest): PushResponse

    /** `since` is the previous pull's `serverTime`; omit it for the first (snapshot) pull. */
    @GET("api/v1/sync/pull")
    suspend fun pull(@Query("since") since: String?): PullResponse
}

/** Token refresh, on a client without the authenticator so it can never loop. */
interface RefreshApi {
    @POST("api/v1/auth/refresh")
    fun refresh(@Body body: RefreshRequest): retrofit2.Call<TokenResponse>
}
