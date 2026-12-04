package com.kora.mobile.feature.signin

import com.kora.mobile.data.CodeRequestResult
import com.kora.mobile.data.SignInFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What is known about the code being emailed: a request in flight, the wait before another, how it went. */
internal data class CodeDelivery(
    val sending: Boolean = false,
    val waitSeconds: Int = 0,
    val resent: Boolean = false,
    val codeLength: Int = SignInUiState.DEFAULT_CODE_LENGTH,
    val failure: SignInFailure? = null,
)

/**
 * Asks Cloud for emailed codes and counts down the wait before the next one, which starts with every request.
 * Cloud answers the same when it is rate limiting, so the wait is kept here. Each change goes out through [update].
 */
internal class CodeSender(
    private val scope: CoroutineScope,
    private val ask: suspend (String) -> CodeRequestResult,
    private val update: ((CodeDelivery) -> CodeDelivery) -> Unit,
) {
    private var request: Job? = null
    private var wait: Job? = null

    /** Emails a code to [email]. [again] is true for a new code asked for on the code step. */
    fun send(
        email: String,
        again: Boolean,
    ) {
        stop()
        update { it.copy(sending = true, resent = false, failure = null) }
        wait =
            scope.launch {
                for (left in WAIT_SECONDS downTo 1) {
                    update { it.copy(waitSeconds = left) }
                    delay(ONE_SECOND_MS)
                }
                update { it.copy(waitSeconds = 0) }
            }
        request =
            scope.launch {
                when (val result = ask(email)) {
                    is CodeRequestResult.Sent ->
                        update { it.copy(sending = false, codeLength = result.codeLength, resent = again) }
                    is CodeRequestResult.Refused -> {
                        wait?.cancel()
                        update { it.copy(sending = false, waitSeconds = 0, failure = result.reason) }
                    }
                }
            }
    }

    /** Drops a request that is still out and the wait; the screen has moved on. */
    fun stop() {
        request?.cancel()
        wait?.cancel()
    }

    private companion object {
        const val WAIT_SECONDS = 30
        const val ONE_SECOND_MS = 1_000L
    }
}
