// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import org.json.JSONObject
import java.util.UUID

/** Protocol executor. It reports facts; only GlassesCoordinator chooses pages. */
internal class GlassesDisplay(
    private val write: (ByteArray, (Result<Unit>) -> Unit) -> Unit,
    private val schedule: (Runnable, Long) -> Unit,
    private val cancel: (Runnable) -> Unit,
    private val report: (String) -> Unit,
    private val signal: (Long, PageSignal) -> Unit,
    private val onAudio: (Long, ByteArray) -> Unit,
    private val externalPage: (String) -> Unit,
) {
    private var session: PageSession? = null
    private var sid: String? = null
    private var generation = 0
    private var audioAccepted = false
    private var accepted = false
    private var settled = false
    private var writing = false
    private var failed = false
    private var navigationFrameSent = false
    private var sequence = 0x4000
    private var pending: PageContent? = null
    private var lastWritten: PageContent? = null
    private val recentAudioSequences = ArrayDeque<Long>()
    private var audioReported = false
    private var unmatchedAudioReported = false
    private val timeout = Runnable { fail(K("眼镜未确认启动或布局，请主动重试", "안경이 시작 또는 레이아웃을 확인하지 않았습니다. 다시 시도해 주세요")) }
    private val settle = Runnable { settled = true; flush() }

    fun start(next: PageSession) {
        check(session == null) { K("旧显示会话尚未关闭", "이전 표시 세션이 아직 닫히지 않았습니다") }
        reset()
        validate(next.mode, next.content)
        session = next
        val id = UUID.randomUUID().toString().replace("-", "")
        sid = id; pending = next.content
        val body = JSONObject().put("sid", id).put("trigger", 1).put("force", false).put("code", 0)
            .put("settings", JSONObject().put("mode", if (next.mode == PageMode.NAVIGATION) "translation" else "conversation")
                .put("source_language", "zh-CN").put("target_language", "zh-CN")
                .put("save_audio", false).put("direction", "ahead"))
        schedule(timeout, 8_000)
        send(protocol(next.mode), 1, body) { if (sid == id && it.isFailure) fail(K("显示启动发送失败", "표시 시작 전송 실패")) }
    }

    fun update(id: Long, content: PageContent) {
        val active = session ?: return
        if (active.id != id || failed) return
        validate(active.mode, content)
        pending = content
        flush()
    }

    fun receive(frame: ProtocolCodec.Frame, source: String) {
        if (frame.protocol == 0x14) {
            val message = ProtocolCodec.message(frame.payload)
            val json = message.json?.let(::JSONObject)
            val activity = message.type == 9 && message.audio?.isNotEmpty() == true ||
                (message.type in setOf(2, 3, 5, 8) && !json?.optString("did").isNullOrBlank() && json?.optInt("code", 1) == 1)
            if (activity) externalPage(K("检测到眼镜提词器活动，已让出显示", "안경 프롬프터 활동이 감지되어 표시를 넘겼습니다"))
            return
        }
        val active = session ?: return
        val receivingGeneration = generation
        if (frame.protocol != protocol(active.mode) || sid == null || failed) return
        val message = ProtocolCodec.message(frame.payload)
        val json = message.json?.let(::JSONObject) ?: return
        if (json.optString("sid") != sid) {
            if (message.type == 4 && !unmatchedAudioReported) {
                unmatchedAudioReported = true
                report(K("收到 $source 音频包，但会话不匹配，未送入解码器", "$source 오디오 패킷을 받았지만 세션이 일치하지 않아 디코더에 보내지 않았습니다"))
            }
            return
        }
        if (audioAccepted && message.type == 4) {
            message.audio?.takeIf { it.isNotEmpty() }?.let { packet ->
                val number = json.optLong("seq", -1)
                if (number >= 0) {
                    if (number in recentAudioSequences) return
                    recentAudioSequences.addLast(number)
                    if (recentAudioSequences.size > 64) recentAudioSequences.removeFirst()
                }
                if (!audioReported) {
                    audioReported = true
                    report(K("收到首个眼镜音频包：$source，${packet.size} 字节", "첫 안경 오디오 패킷 수신: $source, ${packet.size}바이트"))
                }
                onAudio(active.id, packet)
            }
            return
        }
        if (message.type == 3) {
            val reason = json.optInt("reason_code", -1)
            reset()
            signal(active.id, PageSignal.Ended(K("眼镜请求结束或暂停当前页面（原因 $reason），已让出显示", "안경이 현재 화면 종료 또는 일시정지를 요청해(사유 $reason) 표시를 넘겼습니다")))
            return
        }
        if (accepted) return
        if (!audioAccepted) {
            if (message.type != 2) return
            cancel(timeout)
            if (json.optInt("code") != 1) { fail(K("眼镜拒绝启动会话：${json.optInt("code")}", "안경이 세션 시작을 거부했습니다: ${json.optInt("code")}")); return }
            audioAccepted = true
            signal(active.id, PageSignal.AudioAccepted(if (active.mode == PageMode.NAVIGATION) 1 else 2))
            if (generation != receivingGeneration) return
            if (active.mode == PageMode.NAVIGATION) {
                signal(active.id, PageSignal.LayoutPending)
                if (generation != receivingGeneration) return
                val id = sid
                val config = JSONObject().put("font_size", 2).put("content_width", 100).put("max_lines", 5)
                    .put("position", "center").put("is_display", true).put("straight_view", "original")
                schedule(timeout, 8_000)
                send(0x13, 7, JSONObject().put("sid", id).put("force", false)
                    .put("scope", "temporary").put("config", config)) {
                    if (sid == id && it.isFailure) fail(K("导航布局配置发送失败", "길안내 레이아웃 설정 전송 실패"))
                }
                return
            }
        } else {
            if (active.mode != PageMode.NAVIGATION || message.type != 8) return
            cancel(timeout)
            val config = json.optJSONObject("effective_config")
            if (json.optInt("code") != 1 || config?.optInt("font_size") != 2 || config.optInt("content_width") != 100 || config.optInt("max_lines") != 5) {
                fail(K("眼镜返回的布局不是字体 2／宽度 100／5 行，已停止发送导航网格", "안경이 돌려준 레이아웃이 글꼴 2/너비 100/5줄이 아니어서 길안내 그리드 전송을 중지했습니다"))
                return
            }
        }
        accepted = true
        signal(active.id, PageSignal.Settling)
        if (generation != receivingGeneration) return
        schedule(settle, 500)
    }

    private fun flush() {
        if (!accepted || !settled || writing || failed) return
        val content = pending ?: return
        val id = sid ?: return
        val active = session ?: return
        pending = null
        if (content == lastWritten) return
        writing = true
        val text = (if (active.mode == PageMode.NAVIGATION && navigationFrameSent) "\u3000" else "") + content.text
        val payload = if (active.mode == PageMode.NAVIGATION) NavigationFrame.result(id, text)
            else JSONObject().put("sid", id).put("mode", 4).put("status", 1).put("content", JSONObject()
                .put("source_transcript", text).put("target_translation", content.answer.orEmpty()).put("keyword_info", JSONObject.NULL).put("label", 0))
        send(protocol(active.mode), 5, payload) { result ->
            if (sid != id) return@send
            writing = false
            if (result.isSuccess) {
                lastWritten = content
                if (active.mode == PageMode.NAVIGATION) navigationFrameSent = true
                signal(active.id, PageSignal.Written(content))
                flush()
            } else fail(K("显示更新失败：${result.exceptionOrNull()?.message}", "표시 업데이트 실패: ${result.exceptionOrNull()?.message}"))
        }
    }

    fun stop(token: Long) {
        val active = session; val id = sid
        if (active == null || active.id != token || id == null) { signal(token, PageSignal.Closed()); return }
        reset()
        val closingGeneration = generation
        send(protocol(active.mode), 3, JSONObject().put("sid", id)
            .put("reason_code", if (active.mode == PageMode.NAVIGATION) 10 else 2).put("text", "")) { result ->
            if (generation == closingGeneration) signal(token, PageSignal.Closed(result.exceptionOrNull()?.let { K("关闭命令发送失败：${it.message}", "닫기 명령 전송 실패: ${it.message}") }))
        }
    }
    private fun fail(message: String) {
        val active = session ?: return
        if (failed) return
        failed = true; cancel(timeout); cancel(settle)
        signal(active.id, PageSignal.Failed(message))
    }
    fun reset() {
        generation++
        cancel(timeout); cancel(settle)
        session = null; sid = null; audioAccepted = false; accepted = false; settled = false; writing = false; failed = false
        navigationFrameSent = false; pending = null; lastWritten = null
        recentAudioSequences.clear(); audioReported = false; unmatchedAudioReported = false
    }
    private fun protocol(mode: PageMode) = if (mode == PageMode.NAVIGATION) 0x13 else 0x17
    private fun validate(mode: PageMode, content: PageContent) {
        if (mode == PageMode.NAVIGATION) require(NavigationFrame.isGrid(content.text)) { K("导航画面必须保持 20 列 × 5 行", "길안내 화면은 20열 × 5줄을 유지해야 합니다") }
    }
    private fun send(protocol: Int, type: Int, json: JSONObject, completion: (Result<Unit>) -> Unit) {
        try { write(ProtocolCodec.display(protocol, sequence++ and 65535, type, json.toString()), completion) }
        catch (error: Exception) { completion(Result.failure(error)) }
    }
}

internal object NavigationFrame {
    // A maneuver is always a complete frame. Partial ASR results must not share this path.
    fun result(sid: String, text: String) = JSONObject().put("sid", sid).put("mode", 3).put("status", 1)
        .put("content", JSONObject().put("source_transcript", text))
    fun isGrid(text: String): Boolean =
        text.split('\n').let { rows ->
            rows.size == 5 &&
                rows.all { row ->
                    row.length == 20 &&
                        row.none { ch -> ch.isSurrogate() || Character.isISOControl(ch) }
                }
        }

    private fun grid(): Array<CharArray> = Array(5) { CharArray(20) { '　' } }

    private fun toGridCellChar(codePoint: Int): Char? {
        if (
            codePoint == ' '.code ||
                codePoint == '\n'.code ||
                codePoint == '\r'.code ||
                codePoint == '\t'.code ||
                codePoint == 0x00a0 ||
                codePoint == 0x3000
        ) {
            return '　'
        }
        if (
            codePoint > 0xffff ||
                Character.isISOControl(codePoint) ||
                codePoint in 0x200b..0x200f ||
                codePoint in 0xfe00..0xfe0f ||
                codePoint == 0xfeff
        ) {
            return null
        }
        val category = Character.getType(codePoint).toByte()
        if (
            category == Character.NON_SPACING_MARK ||
                category == Character.ENCLOSING_MARK ||
                category == Character.COMBINING_SPACING_MARK ||
                category == Character.FORMAT ||
                category == Character.SURROGATE ||
                category == Character.PRIVATE_USE ||
                category == Character.UNASSIGNED
        ) {
            return null
        }
        return when (codePoint) {
            in '!'.code..'~'.code -> (codePoint + 0xfee0).toChar()
            '·'.code, '•'.code -> '．'
            '—'.code, '–'.code, '―'.code -> '－'
            '“'.code, '”'.code -> '＂'
            '‘'.code, '’'.code -> '＇'
            else -> codePoint.toChar()
        }
    }

    private fun put(rows: Array<CharArray>, text: String, x: Int, y: Int) {
        if (y !in rows.indices || x >= 20) return
        var col = x.coerceAtLeast(0)
        val iterator = text.codePoints().iterator()
        while (iterator.hasNext() && col < 20) {
            val cell = toGridCellChar(iterator.nextInt()) ?: continue
            rows[y][col++] = cell
        }
    }

    private fun text(rows: Array<CharArray>) = rows.joinToString("\n") { String(it) }

    fun status(title: String, detail: String = ""): String = grid().let {
        put(it, title, 2, 1); put(it, detail, 2, 3); text(it)
    }

    fun unrecognized(): String =
        status(L("指令暂未识别", "Unknown turn", "안내 인식 불가"), L("请查看高德", "Check map app", "내비 앱 확인"))

    /**
     * Display label for an internal maneuver key. Labels fit the 8-cell column right of the arrow.
     * Chinese keeps the original keys unchanged.
     */
    fun label(direction: String): String = when (AppLanguage.current) {
        AppLanguageMode.ZH -> direction
        AppLanguageMode.KO -> koreanLabels[direction] ?: direction
        else -> englishLabels[direction] ?: direction
    }

    private val koreanLabels = mapOf(
        "左转" to "좌회전", "右转" to "우회전", "左前" to "좌측방향", "右前" to "우측방향",
        "左后" to "좌측후방", "右后" to "우측후방", "靠左" to "왼쪽차로", "靠右" to "오른쪽차로",
        "环岛" to "회전교차로", "到达" to "목적지", "掉头" to "유턴", "直行" to "직진",
    )

    private val englishLabels = mapOf(
        "左转" to "Left", "右转" to "Right", "左前" to "Slight L", "右前" to "Slight R",
        "左后" to "Sharp L", "右后" to "Sharp R", "靠左" to "Keep L", "靠右" to "Keep R",
        "环岛" to "Rndabout", "到达" to "Arrive", "掉头" to "U-turn", "直行" to "Straight",
    )

    fun distance(meters: Int): String =
        if (meters <= 0) L("现在", "Now", "지금") else "${meters.coerceAtMost(9999)}" + L("米", "m", "m")

    fun render(direction: String, meters: Int, roadLabel: String = ""): String {
        val left = listOf("  █    ", " █     ", "██████ ", " █   █ ", "  █  █ ")
        val keepLeft = listOf(" █     ", "███    ", " █ █   ", "   █   ", "   █   ")
        val arrow = when (direction) {
            "左转", "左前", "左后" -> left
            "右转", "右前", "右后" -> left.map { it.reversed() }
            "靠左" -> keepLeft
            "靠右" -> keepLeft.map { it.reversed() }
            "环岛" -> listOf("  ███  ", " █   █ ", " █   █ ", "  ███  ", "   █   ")
            "到达" -> listOf("  ███  ", " █ █ █ ", "  ███  ", "   █   ", "  ███  ")
            "掉头" -> listOf("  ████ ", " █   █ ", " █   █ ", "███  █ ", " █   █ ")
            "直行" -> listOf("   █   ", "  ███  ", " █████ ", "   █   ", "   █   ")
            else -> List(5) { "       " }
        }
        val rows = grid()
        arrow.forEachIndexed { i, row -> put(rows, row, 2, i) }
        put(rows, distance(meters), 12, 1)
        put(rows, label(direction), 12, 3)
        put(rows, roadLabel.trim(), 12, 4)
        return text(rows)
    }
}
