// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import org.json.JSONObject
import java.util.concurrent.Executors

/** Claude options stored in the encrypted settings JSON, plus one shared client and worker thread. */
internal object ClaudeSettings {
    const val KEY = "claudeKey"
    const val MODEL = "claudeModel"
    /** "claude" (default) answers with Claude; "agent" keeps the original DSH Go phone agent. */
    const val PROVIDER = "assistantProvider"
    /** Target language name for live caption translation; blank turns translation off. */
    const val TRANSLATE = "claudeTranslate"
    val keys = listOf(KEY, MODEL, PROVIDER, TRANSLATE)

    fun configured(config: JSONObject) = config.optString(KEY).isNotBlank()
    fun answers(config: JSONObject) = configured(config) && config.optString(PROVIDER, "claude") != "agent"
    fun model(config: JSONObject) = config.optString(MODEL).trim().ifBlank { ClaudeClient.DEFAULT_MODEL }
    fun translateTarget(config: JSONObject): String? =
        config.optString(TRANSLATE).trim().takeIf { configured(config) && it.isNotBlank() }

    private val worker = Executors.newFixedThreadPool(2)
    private var cached: Pair<String, ClaudeClient>? = null

    @Synchronized fun client(config: JSONObject): ClaudeClient {
        val id = config.optString(KEY).trim() + "\n" + model(config)
        cached?.let { (key, client) -> if (key == id) return client else client.close() }
        return ClaudeClient(config.optString(KEY).trim(), model(config)).also { cached = id to it }
    }

    /** Runs [work] off the main thread and hands the result to [done] on the thread that [post] uses. */
    fun <T> run(post: (Runnable) -> Unit, work: () -> T, done: (Result<T>) -> Unit) {
        worker.execute {
            val result = runCatching(work)
            post(Runnable { done(result) })
        }
    }
}
