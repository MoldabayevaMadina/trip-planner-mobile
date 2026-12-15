package com.example.tripplanner.data.remote

import retrofit2.Call
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Our Django REST API (the same backend as the web project). */
interface BackendApi {

    // ---------- auth ----------

    @POST("api/auth/register/")
    suspend fun register(@Body body: RegisterRequest): RegisterResponseDto

    @POST("api/auth/login/")
    suspend fun login(@Body body: LoginRequest): TokenPairDto

    /** The refresh token goes to the server's blacklist. */
    @POST("api/auth/logout/")
    suspend fun logout(@Body body: RefreshRequest): DetailDto

    @GET("api/auth/me/")
    suspend fun me(): UserDto

    // ---------- trips of the logged-in user ----------

    @GET("api/trips/")
    suspend fun trips(@Query("page") page: Int, @Query("page_size") pageSize: Int = 50): PageDto<TripDto>

    @POST("api/trips/")
    suspend fun createTrip(@Body body: TripRequest): TripDto

    @PATCH("api/trips/{id}/")
    suspend fun updateTrip(@Path("id") id: Long, @Body body: TripRequest): TripDto

    @DELETE("api/trips/{id}/")
    suspend fun deleteTrip(@Path("id") id: Long): Response<Unit>

    // ---------- public catalog (also for guests) ----------

    @GET("api/countries/")
    suspend fun countries(@Query("page") page: Int, @Query("page_size") pageSize: Int = 50): PageDto<CountryDto>

    @GET("api/places/popular/")
    suspend fun popularPlaces(@Query("limit") limit: Int = 20): List<PopularPlaceDto>
}

/**
 * Only the token refresh. A separate client without the authenticator:
 * a failed refresh must not try to refresh itself again.
 */
interface AuthRefreshApi {
    @POST("api/auth/refresh/")
    fun refresh(@Body body: RefreshRequest): Call<AccessTokenDto>
}