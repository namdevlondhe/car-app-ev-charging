package dev.namdev.charging.data

import dev.namdev.charging.core.GeoPoint
import dev.namdev.charging.core.OsmStations
import dev.namdev.charging.core.OverpassQuery
import dev.namdev.charging.core.Station
import dev.namdev.charging.core.StationSource
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Why the Overpass API gave no stations. */
public sealed class OverpassException(message: String, cause: Throwable? = null) : IOException(message, cause) {
    /** Too many requests or a server-side timeout: try later, after [retryAfterSeconds] if the server said. */
    public class Busy(public val retryAfterSeconds: Int?) : OverpassException("Overpass is busy")

    public class Http(public val code: Int) : OverpassException("Overpass answered HTTP $code")

    public class Malformed(cause: Throwable) : OverpassException("Overpass sent something that is not a station list", cause)
}

/**
 * Charging stations from the public Overpass API (OpenStreetMap data, no key). One POST per query; the caller
 * caches (see StationRepository), as the servers' usage policy asks.
 */
public class OverpassSource(
    private val client: OkHttpClient = defaultClient(),
    private val endpoint: HttpUrl = DEFAULT_ENDPOINT.toHttpUrl(),
    private val userAgent: String = DEFAULT_USER_AGENT,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : StationSource {
    override suspend fun stationsAround(center: GeoPoint, radiusMetres: Int): List<Station> {
        val query = OverpassQuery(center, radiusMetres)
        val request = Request.Builder()
            .url(endpoint)
            .header("User-Agent", userAgent)
            .post(FormBody.Builder().add("data", query.text).build())
            .build()
        val body = client.newCall(request).await().use { response -> read(response) }
        return withContext(io) { parse(body) }
    }

    private fun read(response: Response): String {
        failure(response)?.let { throw it }
        return response.body?.string() ?: throw OverpassException.Http(response.code)
    }

    private fun failure(response: Response): OverpassException? = when {
        response.code == HTTP_TOO_MANY_REQUESTS || response.code == HTTP_GATEWAY_TIMEOUT ->
            OverpassException.Busy(response.header("Retry-After")?.toIntOrNull())
        !response.isSuccessful -> OverpassException.Http(response.code)
        else -> null
    }

    private fun parse(body: String): List<Station> {
        // A query that ran out of time still answers 200, with a "remark" and whatever it found so far.
        if (body.contains("\"remark\"") && body.contains("runtime error")) throw OverpassException.Busy(null)
        return try {
            OsmStations.parse(body)
        } catch (e: IllegalArgumentException) {
            // Also a SerializationException (one of its subclasses): not JSON, or not Overpass JSON.
            throw OverpassException.Malformed(e)
        }
    }

    public companion object {
        public const val DEFAULT_ENDPOINT: String = "https://overpass-api.de/api/interpreter"
        public const val DEFAULT_USER_AGENT: String = "car-app-ev-charging/0.1 (Android)"
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val HTTP_GATEWAY_TIMEOUT = 504
        private const val TIMEOUT_S = 30L

        public fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .callTimeout(TIMEOUT_S, TimeUnit.SECONDS)
            .build()
    }
}

/** Runs the call on OkHttp's threads; cancelling the coroutine cancels the call. */
private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(
        object : Callback {
            override fun onResponse(call: Call, response: Response) = continuation.resume(response)

            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)
        },
    )
}
