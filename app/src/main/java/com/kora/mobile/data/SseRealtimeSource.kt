package com.kora.mobile.data

import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.Reader

/** Opens a long-lived GET on the Engine for [scope] with its session; the HTTP layer provides it. */
fun interface EventStreamOpener {
    suspend fun open(
        scope: Scope,
        path: String,
        query: Map<String, String>,
    ): Reader
}

/** Joins the `data:` lines of server-sent events: [feed] each line, and a blank line hands back one event's data. */
internal class SseParser {
    private val data = StringBuilder()

    fun feed(line: String): String? {
        if (line.isEmpty()) {
            val event = data.toString().takeIf { data.isNotEmpty() }
            data.clear()
            return event
        }
        if (line.startsWith("data:")) {
            if (data.isNotEmpty()) data.append('\n')
            data.append(line.removePrefix("data:").removePrefix(" "))
        }
        return null
    }
}

/** The Engine's server-sent event stream at `/api/v1/system/realtime`, resumed after the last event id. */
class SseRealtimeSource(
    private val opener: EventStreamOpener,
) : RealtimeSource {
    override fun stream(
        scope: Scope,
        after: String?,
    ): Flow<RealtimeFrame> =
        flow {
            val reader = opener.open(scope, PATH, after?.let { mapOf("after" to it) } ?: emptyMap())
            currentCoroutineContext()[Job]?.invokeOnCompletion { runCatching { reader.close() } }
            reader.buffered().use { buffered ->
                emit(RealtimeFrame.Open)
                val parser = SseParser()
                while (true) {
                    val line = buffered.readLine() ?: break
                    parser.feed(line)?.let { emit(RealtimeFrame.Data(it)) }
                }
            }
        }.flowOn(Dispatchers.IO)

    private companion object {
        const val PATH = "/api/v1/system/realtime"
    }
}
