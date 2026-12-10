package com.yoshin.app.data.remote

import com.yoshin.app.data.session.SessionStore
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

/** Adds the access token to every API call except the auth endpoints. */
@Singleton
class AuthInterceptor @Inject constructor(private val sessionStore: SessionStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.encodedPath.contains("/auth/")) return chain.proceed(request)
        val token = runBlocking { sessionStore.current()?.accessToken }
            ?: return chain.proceed(request)
        return chain.proceed(request.withToken(token))
    }
}

/**
 * On a 401, exchanges the refresh token once and retries. Refresh tokens are single-use, so
 * concurrent 401s share one refresh. If the refresh fails, the session ends (local data is kept).
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val sessionStore: SessionStore,
    private val refreshApi: RefreshApi,
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.url.encodedPath.contains("/auth/")) return null
        if (response.priorResponse != null) return null // already retried once
        val sentToken = response.request.header(AUTHORIZATION)?.removePrefix(BEARER) ?: return null

        synchronized(this) {
            val current = runBlocking { sessionStore.current() } ?: return null
            // Another request refreshed while we waited: just retry with the new token.
            if (current.accessToken != sentToken) return response.request.withToken(current.accessToken)

            val refreshed = try {
                refreshApi.refresh(RefreshRequest(current.refreshToken)).execute()
            } catch (e: java.io.IOException) {
                return null // offline: keep the session, the sync worker retries later
            }
            val tokens = refreshed.body()
            if (!refreshed.isSuccessful || tokens == null) {
                runBlocking { sessionStore.expire() }
                return null
            }
            runBlocking { sessionStore.updateTokens(tokens.accessToken, tokens.refreshToken) }
            return response.request.withToken(tokens.accessToken)
        }
    }

    private companion object {
        const val AUTHORIZATION = "Authorization"
        const val BEARER = "Bearer "
    }
}

private fun Request.withToken(token: String): Request =
    newBuilder().header("Authorization", "Bearer $token").build()
