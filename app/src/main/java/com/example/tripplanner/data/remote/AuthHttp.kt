package com.example.tripplanner.data.remote

import com.example.tripplanner.data.session.SessionStore
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.io.IOException

/** Adds "Authorization: Bearer <access>" to every request of a logged-in user (not to login / sign up). */
class AuthInterceptor(private val sessionStore: SessionStore) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath
        val isAuthCall = path.endsWith("/auth/login/") || path.endsWith("/auth/register/") ||
                path.endsWith("/auth/refresh/")
        val token = sessionStore.current?.access
        if (isAuthCall || token == null) return chain.proceed(request)
        return chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())
    }
}

/**
 * Called by OkHttp when the server answers 401 (the access token expired, it lives 30 minutes).
 * Gets a new access token with the refresh token and repeats the request once.
 * If the refresh token is rejected too (expired after 7 days or revoked), the session ends.
 */
class TokenAuthenticator(
    private val sessionStore: SessionStore,
    private val refreshApi: AuthRefreshApi,
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        val sentHeader = response.request.header("Authorization") ?: return null   // the request had no token
        if (response.priorResponse != null) return null                             // already repeated once

        synchronized(this) {
            val session = sessionStore.current ?: return null
            // another request has refreshed the token in the meantime → just use the new one
            if (sentHeader != "Bearer ${session.access}") {
                return response.request.newBuilder().header("Authorization", "Bearer ${session.access}").build()
            }
            val result = try {
                refreshApi.refresh(RefreshRequest(session.refresh)).execute()
            } catch (e: IOException) {
                return null                     // no connection: keep the session, the request fails with 401
            }
            val newAccess = result.body()?.access
            if (!result.isSuccessful || newAccess == null) {
                sessionStore.clearBlocking()    // refresh token expired or revoked → logged out
                return null
            }
            sessionStore.updateAccessBlocking(newAccess)
            return response.request.newBuilder().header("Authorization", "Bearer $newAccess").build()
        }
    }
}