// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.models.beta.messages.BetaJsonOutputFormat
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import java.time.Duration

/**
 * Claude (Anthropic API) for ShinbiRayNeoIO: glasses answers, live caption translation and
 * conversation summaries. Calls block, so run them off the main thread.
 *
 * Server-side refusal fallbacks are on: if the chosen model declines a request, the API retries
 * it on a fallback model instead of returning a refusal.
 */
internal class ClaudeClient(apiKey: String, private val model: String = DEFAULT_MODEL) {
    private val client: AnthropicClient = AnthropicOkHttpClient.builder()
        .apiKey(apiKey)
        .timeout(Duration.ofSeconds(90))
        .maxRetries(2)
        .build()

    /** Short answer meant for the small glasses display. */
    fun answer(question: String, context: String = ""): String = complete(
        system = ANSWER_SYSTEM + languageRule(),
        user = if (context.isBlank()) question else "$context\n\n$question",
        effort = BetaOutputConfig.Effort.LOW,
        maxTokens = 4000,
    )

    /** One caption line translated into [targetLanguage] (e.g. "Korean", "English"). Returns the translation only. */
    fun translate(text: String, targetLanguage: String): String = complete(
        system = "You translate live speech captions for smart glasses. Translate the user's text into " +
            "$targetLanguage. Reply with the translation only: no quotes, notes or explanations. " +
            "If the text is already in $targetLanguage, return it unchanged.",
        user = text,
        effort = BetaOutputConfig.Effort.LOW,
        maxTokens = 2000,
    )

    /**
     * Conversation summary as a JSON string with `summary` and `memories`
     * (each: source_ids, subject, text, kind, optional subject_id), the same shape
     * [ConversationSummarizer] parses from other models.
     */
    fun summarize(system: String, user: String): String = complete(
        system = system + "\n\n" + languageRule(summary = true),
        user = user,
        effort = BetaOutputConfig.Effort.MEDIUM,
        maxTokens = 16000,
        schema = SUMMARY_SCHEMA,
    )

    fun close() = client.close()

    private fun complete(
        system: String,
        user: String,
        effort: BetaOutputConfig.Effort,
        maxTokens: Long,
        schema: Map<String, Any>? = null,
    ): String {
        val output = BetaOutputConfig.builder().effort(effort).apply {
            if (schema != null) {
                val schemaValue = BetaJsonOutputFormat.Schema.builder().apply {
                    schema.forEach { (key, value) -> putAdditionalProperty(key, JsonValue.from(value)) }
                }.build()
                format(BetaJsonOutputFormat.builder().schema(schemaValue).build())
            }
        }.build()
        val params = MessageCreateParams.builder()
            .model(model)
            .maxTokens(maxTokens)
            .system(system)
            .addUserMessage(user)
            .outputConfig(output)
            .addBeta(FALLBACK_BETA)
            .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
            .build()
        val response = client.beta().messages().create(params)
        when (response.stopReason().orElse(null)) {
            BetaStopReason.REFUSAL -> error(K("Claude 拒绝回答此请求", "Claude가 이 요청에 답하지 않았습니다"))
            BetaStopReason.MAX_TOKENS -> error(K("Claude 回答过长，已被截断", "Claude 답변이 너무 길어 잘렸습니다"))
            else -> Unit
        }
        val text = response.content().mapNotNull { block -> block.text().orElse(null)?.text() }
            .joinToString("").trim()
        check(text.isNotEmpty()) { K("Claude 没有返回文字", "Claude가 글자를 돌려주지 않았습니다") }
        return text
    }

    private fun languageRule(summary: Boolean = false): String = when {
        summary && AppLanguage.isKorean -> "Write the summary and every memory text in Korean."
        summary -> "Write the summary and memory texts in the language of the conversation."
        AppLanguage.isKorean -> " Answer in Korean."
        else -> " Answer in the language of the question."
    }

    companion object {
        const val DEFAULT_MODEL = "claude-opus-5-5"
        private const val FALLBACK_BETA = "server-side-fallback-2026-07-01"
        private const val ANSWER_SYSTEM = "You are the assistant on RayNeo smart glasses. The answer is shown on a tiny " +
            "display, so reply in at most three short sentences of plain text: no markdown, lists, links or emoji. " +
            "Give the answer first. The question may come from speech recognition and contain errors; read it charitably."

        private val SUMMARY_SCHEMA: Map<String, Any> = mapOf(
            "type" to "object",
            "additionalProperties" to false,
            "required" to listOf("summary", "memories"),
            "properties" to mapOf(
                "summary" to mapOf("type" to "string"),
                "memories" to mapOf(
                    "type" to "array",
                    "items" to mapOf(
                        "type" to "object",
                        "additionalProperties" to false,
                        "required" to listOf("source_ids", "subject", "text", "kind"),
                        "properties" to mapOf(
                            "source_ids" to mapOf("type" to "array", "items" to mapOf("type" to "string")),
                            "subject" to mapOf("type" to "string"),
                            "text" to mapOf("type" to "string"),
                            "kind" to mapOf("type" to "string"),
                            "subject_id" to mapOf("type" to "string"),
                        ),
                    ),
                ),
            ),
        )
    }
}
