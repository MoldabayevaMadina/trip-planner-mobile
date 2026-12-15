package com.example.tripplanner.data.remote

import com.google.gson.JsonParser
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException

/** Turns any error of a network call into a message for the user. */
fun Throwable.toUserMessage(): String = when (this) {
    is IOException -> "No connection to the server. Check the internet and try again."
    is HttpException -> when (code()) {
        401 -> "Your session has expired. Please log in again."
        in 500..599 -> "The server is not available right now (${code()}). Try again later."
        else -> serverMessage() ?: "Request failed (${code()})."
    }
    else -> message ?: "Something went wrong."
}

/**
 * DRF errors look like {"detail": "..."} or {"username": ["..."], "password": ["..."]}.
 * Returns field → message (the general message is under "detail").
 */
fun HttpException.fieldErrors(): Map<String, String> {
    val body = response()?.errorBody()?.string().orEmpty()
    return try {
        val json = JsonParser.parseString(body).asJsonObject
        json.entrySet().associate { (field, value) ->
            val text = when {
                value.isJsonArray -> value.asJsonArray.joinToString(" ") { it.asString }
                value.isJsonPrimitive -> value.asString
                else -> value.toString()
            }
            field to text
        }
    } catch (e: Exception) {
        emptyMap()
    }
}

private fun HttpException.serverMessage(): String? {
    val errors = fieldErrors()
    if (errors.isEmpty()) return null
    errors["detail"]?.let { return it }
    return errors.entries.joinToString("; ") { (field, text) ->
        if (field == "non_field_errors") text else "$field: $text"
    }
}

/**
 * Repeats a network call when the connection fails (e.g. weak mobile network):
 * 3 attempts with growing pauses 0.5 s → 1 s. Server answers (4xx / 5xx) are not repeated.
 */
suspend fun <T> retryIO(times: Int = 3, initialDelayMs: Long = 500, block: suspend () -> T): T {
    var pause = initialDelayMs
    repeat(times - 1) {
        try {
            return block()
        } catch (e: IOException) {
            delay(pause)
            pause *= 2
        }
    }
    return block()
}