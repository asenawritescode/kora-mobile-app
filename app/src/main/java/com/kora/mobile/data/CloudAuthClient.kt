package com.kora.mobile.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** What Zana Cloud answered to an email and password. */
sealed interface CloudSignInResult {
    /** The account has a workspace: [tenant] is the Engine site and [handoffCode] opens it once. */
    data class Ready(
        val tenant: String,
        val handoffCode: String,
    ) : CloudSignInResult

    /** The account exists but its workspace is still being set up (Cloud answered 202). */
    data object Provisioning : CloudSignInResult

    /** Cloud refused or could not answer; [reason] is what the person is told. */
    data class Refused(
        val reason: SignInFailure,
    ) : CloudSignInResult
}

/** Why a sign-in stopped. Each value maps to one plain sentence on screen; no raw server text is kept. */
enum class SignInFailure { WrongDetails, NoWorkspace, Offline, Unavailable, Unexpected }

/** Calls Zana Cloud's account sign-in. The base URL is a parameter so tests and builds choose it. */
class CloudAuthClient(
    private val cloudBaseUrl: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun signIn(
        email: String,
        password: String,
    ): CloudSignInResult =
        withContext(io) {
            val body = JSONObject().put("email", email.trim()).put("password", password).toString()
            val reply =
                try {
                    post("/api/cloud/auth/signin", body)
                } catch (_: IOException) {
                    return@withContext CloudSignInResult.Refused(SignInFailure.Offline)
                }
            decode(reply)
        }

    private fun decode(reply: Reply): CloudSignInResult =
        when (reply.status) {
            HTTP_OK -> readyOrUnexpected(reply.json)
            HTTP_ACCEPTED -> CloudSignInResult.Provisioning
            HTTP_UNAUTHORIZED -> CloudSignInResult.Refused(SignInFailure.WrongDetails)
            HTTP_FORBIDDEN ->
                CloudSignInResult.Refused(
                    if (reply.json?.optString("code") ==
                        "workspace.none"
                    ) {
                        SignInFailure.NoWorkspace
                    } else {
                        SignInFailure.Unexpected
                    },
                )
            HTTP_CONFLICT, HTTP_TOO_MANY_REQUESTS, in HTTP_SERVER_ERRORS ->
                CloudSignInResult.Refused(SignInFailure.Unavailable)
            else -> CloudSignInResult.Refused(SignInFailure.Unexpected)
        }

    private fun readyOrUnexpected(json: JSONObject?): CloudSignInResult {
        val tenant =
            json?.let {
                listOf(
                    it.optString("tenant_id"),
                    it.optString("hostname"),
                ).firstOrNull(String::isNotBlank)
            }
        val code = json?.optString("handoff_code").orEmpty()
        return if (tenant == null || code.isBlank()) {
            CloudSignInResult.Refused(SignInFailure.Unexpected)
        } else {
            CloudSignInResult.Ready(tenant, code)
        }
    }

    private class Reply(
        val status: Int,
        val json: JSONObject?,
    )

    private fun post(
        path: String,
        body: String,
    ): Reply {
        val connection = URL(cloudBaseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in HTTP_SUCCESS) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return Reply(status, runCatching { JSONObject(raw) }.getOrNull())
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_ACCEPTED = 202
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        const val HTTP_CONFLICT = 409
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 25_000
        val HTTP_SUCCESS = 200..299
        val HTTP_SERVER_ERRORS = 500..599
    }
}
