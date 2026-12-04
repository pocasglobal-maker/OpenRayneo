// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import android.os.Handler
import android.os.Looper
import org.json.JSONObject

/** The companion exposes tools and facts; the phone's external Agent owns all response semantics. */
internal class MobileAgent(private val settings: AppSettings, private val repository: ConversationRepository,
    private val restored: (String, String, JSONObject) -> Unit, private val changed: () -> Unit,
    private val tool: (String, JSONObject, () -> Boolean, (Result<JSONObject>) -> Unit) -> Unit,
    private val finalAnswer: (String, String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private var requestId: String? = null
    var running = false; private set
    var status = K("启用本机Agent入口并连接DSH Go后即可使用", "로컬 에이전트 입구를 켜고 DSH Go를 연결하면 사용할 수 있어요"); private set
    var answer = ""; private set
    var question = ""; private set
    var ephemeral = false; private set
    val harness = DshRelay(main, repository, restored) { message -> if (running) { status = message; changed() } }
    fun submit(text: String, context: String = "", allowTools: Boolean = true, retainHistory: Boolean = true, forceDsh: Boolean = true) {
        check(!running) { K("请等待回答，或先停止", "답변을 기다리거나 먼저 중지하세요") }
        val session = ++generation
        question = text; answer = ""; running = true; ephemeral = !retainHistory
        val config = settings.read()
        if (ClaudeSettings.answers(config)) {
            status = K("Claude 正在回答…", "Claude가 답하는 중…"); changed()
            ClaudeSettings.run({ main.post(it) }, { ClaudeSettings.client(config).answer(text, context) }) { result ->
                if (session == generation) {
                    running = false
                    result.fold({ reply -> answer = reply; status = K("Claude 已回答", "Claude가 답했어요"); changed(); finalAnswer(text, reply) },
                        { error -> status = claudeError(error); changed() })
                }
            }
            return
        }
        status = K("等待本机外部Agent接收…", "로컬 외부 에이전트가 받기를 기다리는 중…"); changed()
        requestId = harness.submit(text, context) { result ->
            if (session == generation) {
                requestId = null; running = false
                result.fold({ reply -> answer = reply; status = K("本机Agent本轮已结束", "로컬 에이전트가 이번 작업을 마쳤어요"); changed(); finalAnswer(text, reply) },
                    { error -> status = error.message ?: K("本机Agent任务未完成", "로컬 에이전트 작업이 완료되지 않았어요"); changed() })
            }
        }
    }
    /** Voice request answered by Claude; [done] runs on the main thread. */
    fun claudeVoice(text: String, context: String, done: (Result<String>) -> Unit) {
        val config = settings.read()
        ClaudeSettings.run({ main.post(it) }, { ClaudeSettings.client(config).answer(text, context) }, done)
    }
    fun cancel() { generation++; requestId?.let(harness::cancelRequest); requestId = null; running = false; status = K("已停止；已执行的操作会保留", "중지했어요. 이미 실행된 작업은 유지돼요"); changed() }
    fun clear() { cancel(); question = ""; answer = ""; changed() }
    fun close() { generation++; running = false }
}

internal fun claudeError(error: Throwable): String {
    val message = error.message.orEmpty()
    return when {
        "401" in message || "authentication" in message.lowercase() -> K("Claude API 密钥无效", "Claude API 키가 올바르지 않아요")
        "429" in message -> K("Claude 请求过多，请稍后再试", "Claude 요청이 너무 많아요. 잠시 뒤 다시 시도하세요")
        "credit" in message.lowercase() || "billing" in message.lowercase() -> K("Claude 账户余额不足", "Claude 계정 크레딧이 부족해요")
        else -> K("Claude 出错：", "Claude 오류: ") + message.take(200)
    }
}
