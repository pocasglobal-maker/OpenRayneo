// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import android.os.Handler
import android.os.Looper
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

internal class CodexClient(private val settings: AppSettings, private val changed: () -> Unit,
    private val finalAnswer: (String, String) -> Unit) {
    data class Request(val id: Any, val method: String, val params: JSONObject, val details: String)
    private val main = Handler(Looper.getMainLooper())
    private val http = OkHttpClient.Builder().pingInterval(25, TimeUnit.SECONDS).build()
    private var socket: WebSocket? = null
    private var generation = 0
    private var nextID = 0
    private val pending = mutableMapOf<Int, (JSONObject) -> Unit>()
    private var threadID: String? = null
    private var turnID: String? = null
    private val messages = linkedMapOf<String, String>()
    private val items = linkedMapOf<String, JSONObject>()
    val requests = mutableListOf<Request>()
    var connected = false; private set
    var running = false; private set
    var status = K("电脑尚未连接", "컴퓨터가 아직 연결되지 않았어요"); private set
    var answer = ""; private set
    var question = ""; private set

    fun connect() {
        close()
        val config = settings.read()
        val endpoint = config.optString("codexUrl").trim()
        val uri = URI(endpoint)
        require(uri.scheme == "wss" || (uri.scheme == "ws" && uri.host in setOf("127.0.0.1", "localhost", "::1"))) {
            K("电脑地址使用 wss://；USB 转发使用 ws://127.0.0.1:4500", "컴퓨터 주소는 wss://를 사용하세요. USB 포워딩은 ws://127.0.0.1:4500을 사용해요")
        }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) { K("地址中不要包含令牌", "주소에 토큰을 넣지 마세요") }
        val token = config.optString("codexToken")
        check(token.isNotBlank()) { K("请先配置电脑连接令牌", "먼저 컴퓨터 연결 토큰을 설정하세요") }
        val session = generation
        status = K("正在连接电脑…", "컴퓨터에 연결 중…"); changed()
        socket = http.newWebSocket(okhttp3.Request.Builder().url(endpoint).header("Authorization", "Bearer $token").build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) { main.post {
                    if (session != generation) return@post
                    rpc("initialize", JSONObject().put("clientInfo", JSONObject().put("name", "openrayneo_android")
                        .put("title", "OpenRayneo Android").put("version", BuildConfig.VERSION_NAME))) {
                        send(JSONObject().put("method", "initialized"))
                        openThread(config)
                    }
                } }
                override fun onMessage(webSocket: WebSocket, text: String) { main.post {
                    if (session != generation) return@post
                    try { receive(JSONObject(text)) } catch (_: Exception) { status = K("电脑消息解析失败", "컴퓨터 메시지를 해석하지 못했어요"); changed() }
                } }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { main.post {
                    if (session == generation) disconnected(K("电脑连接失败，请检查服务、网络和令牌${response?.let { "（HTTP ${it.code}）" } ?: ""}", "컴퓨터 연결에 실패했어요. 서비스, 네트워크, 토큰을 확인하세요${response?.let { " (HTTP ${it.code})" } ?: ""}"))
                } }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { main.post {
                    if (session == generation) disconnected(K("电脑连接已关闭；重连后恢复会话，任务不会自动重发", "컴퓨터 연결이 닫혔어요. 다시 연결하면 세션이 복원되며 작업은 자동으로 다시 보내지 않아요"))
                } }
            })
    }

    private fun openThread(config: JSONObject) {
        val saved = config.optString("codexThread").takeIf { it.isNotBlank() }
        val params = JSONObject().put("approvalPolicy", "on-request").put("approvalsReviewer", "user").put("sandbox", "workspace-write")
        val cwd = config.optString("codexCwd").trim()
        if (cwd.isNotEmpty()) params.put("cwd", cwd)
        if (saved != null) params.put("threadId", saved)
        rpc(if (saved == null) "thread/start" else "thread/resume", params) { result ->
            val thread = result.getJSONObject("thread")
            threadID = thread.getString("id")
            val updated = settings.read().put("codexThread", threadID)
            settings.save(updated)
            connected = true
            val turns = thread.optJSONArray("turns")
            val last = turns?.optJSONObject(turns.length() - 1)
            running = last?.optString("status") == "inProgress" || thread.optJSONObject("status")?.optString("type") == "active"
            turnID = if (running) last?.optString("id") else null
            messages.clear(); answer = ""; question = ""
            last?.optJSONArray("items")?.let { items -> for (i in 0 until items.length()) acceptItem(items.getJSONObject(i)) }
            status = if (running) K("已恢复电脑运行中的任务", "컴퓨터에서 실행 중인 작업을 복원했어요") else K("Codex 已连接，可发送任务", "Codex가 연결됐어요. 작업을 보낼 수 있어요")
            changed()
        }
    }

    fun submit(text: String) {
        check(connected && !running) { K("请连接电脑并等待当前任务结束", "컴퓨터를 연결하고 현재 작업이 끝날 때까지 기다리세요") }
        val id = checkNotNull(threadID)
        question = text; answer = ""; messages.clear(); running = true; status = K("电脑正在处理…", "컴퓨터가 처리 중…"); changed()
        rpc("turn/start", JSONObject().put("threadId", id).put("input", JSONArray().put(JSONObject().put("type", "text").put("text", text)))) {
            turnID = it.getJSONObject("turn").getString("id")
        }
    }
    fun cancel() {
        val turn = turnID ?: return
        rpc("turn/interrupt", JSONObject().put("threadId", threadID).put("turnId", turn)) { status = K("已请求停止电脑任务", "컴퓨터 작업 중지를 요청했어요"); changed() }
    }
    fun newConversation() {
        check(!running) { K("请先结束当前电脑任务", "먼저 현재 컴퓨터 작업을 끝내 주세요") }
        close(); settings.save(settings.read().apply { remove("codexThread") }); connect()
    }
    fun reply(request: Request, result: JSONObject) {
        check(connected && requests.contains(request)) { K("该请求已失效", "이 요청은 더 이상 유효하지 않아요") }
        send(JSONObject().put("id", request.id).put("result", result))
        requests.remove(request); changed()
    }

    private fun receive(message: JSONObject) {
        if (message.has("id") && !message.has("method")) {
            val callback = pending.remove(message.getInt("id")) ?: return
            if (message.has("error")) { running = false; status = K("Codex：${message.getJSONObject("error").optString("message")}", "Codex: ${message.getJSONObject("error").optString("message")}"); changed() }
            else callback(message.optJSONObject("result") ?: JSONObject())
            return
        }
        val method = message.optString("method")
        val params = message.optJSONObject("params") ?: JSONObject()
        if (message.has("id")) {
            if (method in setOf("item/commandExecution/requestApproval", "item/fileChange/requestApproval", "item/tool/requestUserInput")) {
                val item = items[params.optString("itemId")]
                val details = listOfNotNull(params.optString("reason").takeIf { it.isNotBlank() && it != "null" },
                    params.optString("cwd").takeIf { it.isNotBlank() && it != "null" }?.let { K("目录：$it", "폴더: $it") },
                    params.optString("command").takeIf { it.isNotBlank() && it != "null" },
                    item?.optJSONArray("changes")?.toString(2),
                    params.optString("grantRoot").takeIf { it.isNotBlank() && it != "null" }?.let { K("文件访问范围：$it", "파일 접근 범위: $it") })
                    .joinToString("\n\n").ifBlank { K("请在电脑端查看此操作详情，再决定是否允许。", "컴퓨터에서 이 작업의 세부 내용을 확인한 뒤 허용 여부를 정하세요.") }
                requests += Request(message.get("id"), method, params, details); status = K("电脑任务需要你的回复", "컴퓨터 작업이 답변을 기다려요"); changed()
            } else send(JSONObject().put("id", message.get("id")).put("error", JSONObject().put("code", -32601).put("message", "Unsupported client request")))
            return
        }
        if (params.has("threadId") && params.optString("threadId") != threadID) return
        when (method) {
            "turn/started" -> { running = true; turnID = params.getJSONObject("turn").getString("id"); status = K("电脑正在处理…", "컴퓨터가 처리 중…") }
            "item/agentMessage/delta" -> {
                val id = params.optString("itemId")
                messages[id] = (messages[id].orEmpty() + params.optString("delta")).takeLast(24000)
                answer = messages.values.joinToString("\n\n").takeLast(24000)
            }
            "item/started", "item/completed" -> {
                val item = params.getJSONObject("item")
                if (item.optString("type") in setOf("fileChange", "commandExecution")) {
                    items[item.optString("id")] = item
                    while (items.size > 32) items.remove(items.keys.first())
                }
                if (method == "item/completed") acceptItem(item)
            }
            "turn/completed" -> {
                running = false; turnID = null; requests.clear()
                val turn = params.getJSONObject("turn")
                status = when (turn.optString("status")) { "completed" -> K("电脑任务完成", "컴퓨터 작업 완료"); "interrupted" -> K("电脑任务已停止", "컴퓨터 작업이 중지됐어요"); else -> K("电脑任务失败：${turn.optJSONObject("error")?.optString("message").orEmpty()}", "컴퓨터 작업 실패: ${turn.optJSONObject("error")?.optString("message").orEmpty()}") }
                if (turn.optString("status") == "completed" && answer.isNotBlank()) finalAnswer(question, answer)
            }
            "error" -> status = K("Codex：${params.optJSONObject("error")?.optString("message").orEmpty()}", "Codex: ${params.optJSONObject("error")?.optString("message").orEmpty()}")
        }
        changed()
    }
    private fun acceptItem(item: JSONObject) {
        if (item.optString("type") == "userMessage") {
            val content = item.optJSONArray("content")
            if (content != null) question = (0 until content.length()).mapNotNull { index ->
                content.optJSONObject(index)?.takeIf { it.optString("type") == "text" }?.optString("text")
            }.joinToString("\n")
        }
        if (item.optString("type") == "agentMessage") {
            messages[item.optString("id")] = item.optString("text").takeLast(24000)
            answer = messages.values.joinToString("\n\n").takeLast(24000)
        }
    }
    private fun rpc(method: String, params: JSONObject, complete: (JSONObject) -> Unit) {
        val id = ++nextID; pending[id] = complete
        if (socket?.send(JSONObject().put("id", id).put("method", method).put("params", params).toString()) != true) {
            pending.remove(id); disconnected(K("电脑连接不可用，请重新连接查询状态", "컴퓨터 연결을 사용할 수 없어요. 다시 연결해 상태를 확인하세요")); return
        }
        main.postDelayed({ if (pending.remove(id) != null) { status = K("电脑请求超时：$method；请重新连接查询状态", "컴퓨터 요청 시간 초과: $method. 다시 연결해 상태를 확인하세요"); connected = false; changed() } }, 30_000)
    }
    private fun send(message: JSONObject) { check(socket?.send(message.toString()) == true) { K("电脑连接不可用", "컴퓨터 연결을 사용할 수 없어요") } }
    private fun disconnected(message: String) { connected = false; pending.clear(); requests.clear(); status = message; changed() }
    fun close() { generation++; socket?.cancel(); socket = null; running = false; turnID = null; items.clear(); disconnected(K("电脑未连接", "컴퓨터 연결 안 됨")) }
}
