// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

internal enum class AnswerSource { MOBILE_AGENT, COMPUTER_CODEX }
internal data class AnswerRef(val source: AnswerSource, val taskId: Long)
internal data class AnswerContent(val ref: AnswerRef, val question: String, val text: String)
internal enum class ReturnTarget { IDLE, PROMPT_STANDBY, NAVIGATION }
internal sealed interface DisplayIntent {
    data object Idle : DisplayIntent
    data object PromptStandby : DisplayIntent
    data object BlankPrompt : DisplayIntent
    data object Navigation : DisplayIntent
    data class Answer(val ref: AnswerRef, val returnTo: ReturnTarget) : DisplayIntent
}
internal enum class DisplayOwnership { APP, YIELDED }
internal enum class LinkPhase { DISCONNECTED, SCANNING, CONNECTING, BLE_ONLY, FULL, RETRY_WAIT, CLOSING }
internal data class LinkState(val phase: LinkPhase = LinkPhase.DISCONNECTED, val detail: String = K("等待连接眼镜", "안경 연결 대기 중"))
internal enum class PageMode { NAVIGATION, PROMPT }
internal enum class PagePhase { STARTING, LAYOUT, SETTLING, READY, CLOSING }
internal data class PageContent(val key: String, val text: String, val answer: String? = null)
internal data class PageSession(
    val id: Long, val mode: PageMode, val phase: PagePhase, val content: PageContent,
    val writtenContent: PageContent? = null,
)
internal data class NavigationState(val enabled: Boolean = false, val key: String? = null, val frame: String? = null)
internal enum class AudioPhase { STOPPED, WAITING_PACKET, WAITING_PCM, RECEIVING, STALLED, FAILED }
internal data class AudioState(val phase: AudioPhase = AudioPhase.STOPPED, val detail: String = K("眼镜收音已停止", "안경 녹음 멈춤"))
internal data class AnswerPermit(val ref: AnswerRef, val revision: Long)
internal data class GlassesState(
    val intent: DisplayIntent = DisplayIntent.Idle,
    val ownership: DisplayOwnership = DisplayOwnership.APP,
    val link: LinkState = LinkState(),
    val navigation: NavigationState = NavigationState(),
    val session: PageSession? = null,
    val audio: AudioState = AudioState(),
    val answer: AnswerContent? = null,
    val revision: Long = 0,
    val nextSession: Long = 1,
    val answerPermit: AnswerPermit? = null,
    val restoreRevision: Long? = null,
    val blockedRevision: Long? = null,
    val error: String? = null,
    val disconnecting: Boolean = false,
) {
    val displayDescription: String get() = when {
        disconnecting -> K("正在关闭眼镜会话", "안경 세션 닫는 중")
        ownership == DisplayOwnership.YIELDED -> K("已让出眼镜显示，请主动选择要恢复的功能", "안경 화면을 양보했습니다. 다시 켤 기능을 직접 선택하세요")
        error != null -> error
        session?.phase == PagePhase.CLOSING -> K("正在关闭原页面", "이전 화면 닫는 중")
        link.phase == LinkPhase.BLE_ONLY -> K("仅 BLE 诊断连接，未启动显示或收音", "BLE 진단 연결만 됨, 화면 표시와 녹음은 꺼져 있음")
        link.phase != LinkPhase.FULL -> link.detail
        session == null -> K("已连接，眼镜显示空闲", "연결됨, 안경 화면 대기 중")
        session.phase == PagePhase.STARTING -> K("等待眼镜确认启动", "안경의 시작 확인 대기 중")
        session.phase == PagePhase.LAYOUT -> K("正在确认导航布局", "길안내 화면 구성 확인 중")
        session.phase == PagePhase.SETTLING -> K("页面已确认，正在发送内容", "화면 확인됨, 내용 보내는 중")
        session.writtenContent != session.content -> K("正在更新眼镜内容", "안경 내용 업데이트 중")
        session.mode == PageMode.NAVIGATION -> K("导航会话已就绪", "길안내 세션 준비됨")
        intent == DisplayIntent.BlankPrompt -> K("屏幕已清空，收音保持开启", "화면을 비웠고 녹음은 계속 켜져 있음")
        intent is DisplayIntent.Answer -> K("回答会话已就绪", "답변 세션 준비됨")
        else -> K("实时提示会话已就绪", "실시간 알림 세션 준비됨")
    }
}
internal sealed interface PageSignal {
    data class AudioAccepted(val channels: Int) : PageSignal
    data object LayoutPending : PageSignal
    data object Settling : PageSignal
    data class Written(val content: PageContent) : PageSignal
    data class Failed(val message: String) : PageSignal
    data class Ended(val message: String) : PageSignal
    data class Closed(val error: String? = null) : PageSignal
}
internal sealed interface GlassesEvent {
    data object BeginConnection : GlassesEvent
    data class LinkChanged(val state: LinkState) : GlassesEvent
    data class NavigationChanged(val state: NavigationState) : GlassesEvent
    data class SelectNavigation(val state: NavigationState) : GlassesEvent
    data object StopNavigation : GlassesEvent
    data object PauseDisplay : GlassesEvent
    data object OpenStandby : GlassesEvent
    data object ClearDisplay : GlassesEvent
    data class ForgetAnswer(val source: AnswerSource) : GlassesEvent
    data object RetryAudio : GlassesEvent
    data object DismissAnswer : GlassesEvent
    data object Disconnect : GlassesEvent
    data class AnswerRequested(val ref: AnswerRef) : GlassesEvent
    data class CancelAnswer(val source: AnswerSource) : GlassesEvent
    data class AnswerCompleted(val content: AnswerContent, val permit: AnswerPermit) : GlassesEvent
    data class RevealAnswer(val content: AnswerContent) : GlassesEvent
    data class SessionSignal(val id: Long, val signal: PageSignal) : GlassesEvent
    data class AudioChanged(val id: Long, val state: AudioState) : GlassesEvent
    data class RestoreAnswer(val id: Long, val revision: Long, val ref: AnswerRef) : GlassesEvent
    data class CloseTimedOut(val id: Long) : GlassesEvent
    data class ExternalPage(val description: String) : GlassesEvent
}
internal sealed interface GlassesEffect {
    data class StartPage(val session: PageSession) : GlassesEffect
    data class UpdatePage(val id: Long, val content: PageContent) : GlassesEffect
    data class ClosePage(val id: Long) : GlassesEffect
    data object ResetPage : GlassesEffect
    data class StartAudio(val id: Long, val channels: Int) : GlassesEffect
    data object StopAudio : GlassesEffect
    data class FollowNavigation(val key: String) : GlassesEffect
    data object StopFollowing : GlassesEffect
    data class ScheduleRestore(val id: Long, val revision: Long, val ref: AnswerRef) : GlassesEffect
    data object CancelRestore : GlassesEffect
    data class ScheduleCloseTimeout(val id: Long) : GlassesEffect
    data object CancelCloseTimeout : GlassesEffect
    data object DisconnectTransport : GlassesEffect
}
internal data class GlassesTransition(val state: GlassesState, val effects: List<GlassesEffect>)
