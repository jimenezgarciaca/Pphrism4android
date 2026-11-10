package ua.com.radiokot.photoprism.api.session.service

import java.io.IOException
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import ua.com.radiokot.photoprism.api.session.model.PhotoPrismSession
import ua.com.radiokot.photoprism.api.session.model.PhotoPrismSessionCredentials

interface PhotoPrismSessionService {
    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @POST("v1/session")
    fun createSession(@Body credentials: PhotoPrismSessionCredentials): PhotoPrismSession

    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @GET("v1/session")
    fun getCurrentSession(): PhotoPrismSession

    /**
     * Ends the session with the given ID on the server (logout).
     */
    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @DELETE("v1/session")
    fun deleteSession(
        @Header("X-Session-ID") sessionId: String,
    ): Any // There must be some non-void return type because of Retrofit assertions.
}
