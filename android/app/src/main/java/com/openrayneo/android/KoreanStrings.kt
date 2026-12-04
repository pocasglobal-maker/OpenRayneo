// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

/**
 * Korean UI text, keyed by the English source string passed to [L].
 * A missing key falls back to the English text, so screens never show Chinese in Korean mode.
 * Strings built from runtime values use the three-argument [L] at the call site instead.
 */
internal object KoreanStrings {
    fun lookup(en: String): String = table[en] ?: en

    internal val table: Map<String, String> = mapOf(
        // Navigation and tabs
        "Settings" to "설정",
        "Phone Model" to "휴대폰 모델",
        "Desktop Link" to "데스크톱 연결",
        "Device & Diagnostics" to "기기 및 진단",
        "Voice & Prompts" to "음성 및 프롬프트",
        "Voice & Speakers" to "음성 및 화자",
        "Glasses Settings" to "안경 설정",
        "Home & Content" to "홈 및 콘텐츠",
        "Teleprompter" to "프롬프터",
        "DSH Go & Agents" to "DSH Go 및 에이전트",
        "Navigation" to "길안내",
        "Assistant" to "어시스턴트",
        "Records" to "기록",
        "Back" to "뒤로",
        "Connected" to "연결됨",
        "Glasses" to "안경",
        "Nav" to "길안내",

        // Navigation notification picker
        "Navigation Notification Source" to "길안내 알림 선택",
        "Select a notification containing turn direction and distance." to "회전 방향과 거리가 들어 있는 알림을 고르세요.",
        "No navigation notifications received yet" to "아직 받은 길안내 알림이 없습니다",
        "Notice" to "알림",
        "OK" to "확인",

        // Connection card
        "Connected · Direct" to "연결됨 · 직접",
        "Connecting" to "연결 중",
        "BLE Only" to "BLE 전용",
        "Disconnected" to "연결 끊김",
        "Manage" to "관리",
        "Display, audio, and navigation are ready on demand." to "화면, 오디오, 길안내를 바로 쓸 수 있습니다.",
        "View Connection Progress" to "연결 진행 상황 보기",
        "Connect Glasses" to "안경 연결",
        "Disconnecting…" to "연결 끊는 중…",
        "Disconnect" to "연결 끊기",
        "Disconnecting stops display, audio, and auto-reconnect while keeping pairing intact." to
            "연결을 끊으면 화면, 오디오, 자동 재연결이 멈춥니다. 페어링은 유지됩니다.",
        "Switching…" to "전환 중…",
        "Official RayNeo App" to "공식 RayNeo 앱",
        "Reconnect Glasses" to "안경 다시 연결",
        "Voice Records" to "음성 기록",
        "External Agents" to "외부 에이전트",

        // Glasses display and audio
        "Glasses Display" to "안경 화면",
        "Live Prompt" to "실시간 프롬프트",
        "Clear Display" to "화면 지우기",
        "Dismiss Answer" to "답변 닫기",
        "Pause Display & Audio" to "화면 및 오디오 일시정지",
        "Clearing the display keeps microphone capture active." to "화면을 지워도 마이크 녹음은 계속됩니다.",
        "Glasses Audio" to "안경 오디오",
        "Capture Status" to "녹음 상태",
        "Mono" to "모노",
        "Ch 1 · Wearer" to "채널 1 · 착용자",
        "Ch 2 · Ambient" to "채널 2 · 주변",

        // Pairing
        "Connect Your Glasses" to "안경 연결하기",
        "Keep your glasses awake and disconnect them from the official app or computer. Confirm the pairing prompt on your phone." to
            "안경이 켜진 상태에서 공식 앱이나 컴퓨터와의 연결을 먼저 끊으세요. 휴대폰에 페어링 요청이 뜨면 확인을 누르세요.",
        "Allow Nearby Devices & Scan" to "근처 기기 권한 허용 후 검색",
        "Open App Permissions" to "앱 권한 열기",
        "Scan for Glasses" to "안경 검색",
        "Tap to connect" to "눌러서 연결",
        "No glasses found. Wake your glasses and scan again." to "안경을 찾지 못했습니다. 안경을 깨운 뒤 다시 검색하세요.",
        "Disconnect Glasses" to "안경 연결 끊기",
        "Cancel" to "취소",

        // Navigation screen
        "Navigation Notification" to "길안내 알림",
        "m" to "m",
        "Pending Navigation Grid" to "대기 중인 길안내 화면",
        "Full road name is shown here; the glasses grid keeps 8 cells in the bottom-right." to
            "전체 도로 이름은 여기에 표시됩니다. 안경 화면에는 오른쪽 아래 8칸만 보입니다.",
        "Following Navigation" to "길안내 따라가는 중",
        "Ready" to "준비됨",
        "Xiaomi / HyperOS background autostart may block notification binding. Enable Autostart for ShinbiRayNeoIO and retry." to
            "샤오미/HyperOS에서는 백그라운드 자동 시작 제한 때문에 알림을 못 읽을 수 있습니다. ShinbiRayNeoIO 자동 시작을 켜고 다시 시도하세요.",
        "Open App Settings" to "앱 설정 열기",
        "Enable Notification Access" to "알림 접근 허용",
        "Open Amap Navigation" to "내비 앱 열기",
        "Resume Glasses Navigation" to "안경 길안내 다시 시작",
        "Stop Following on Glasses" to "안경 길안내 중지",
        "Stops glasses mirroring only; Amap keeps navigating." to "안경 표시만 멈춥니다. 내비 앱은 계속 안내합니다.",
        "Notification Source" to "알림 선택",
        "Waiting for navigation notifications" to "길안내 알림을 기다리는 중",
        "View Route in Amap" to "내비 앱에서 경로 보기",
        "Reconnect Notification Listener" to "알림 읽기 다시 연결",
        "Keeps permission and selection, rebinds listener, and refreshes notifications." to
            "권한과 선택은 그대로 두고 알림 읽기를 다시 연결해 새로 고칩니다.",
        "Preview reflects confirmed writes to the glasses; stale frames clear on close or disconnect." to
            "미리보기는 안경에 실제로 보낸 화면입니다. 닫거나 연결을 끊으면 지워집니다.",

        // Glasses system settings
        "System Language" to "시스템 언어",
        "Apply Language" to "언어 적용",
        "Voice Wake" to "음성 호출",
        "Allow Glasses Voice Wake" to "안경 음성 호출 허용",
        "Controls the glasses wake toggle; pickup behavior is configured under Voice & Prompts." to
            "안경의 음성 호출을 켜고 끕니다. 호출 후 동작은 '음성 및 프롬프트'에서 설정합니다.",
        "Apply Voice Wake" to "음성 호출 적용",
        "Wake Word" to "호출어",
        "Apply Wake Word" to "호출어 적용",
        "Say \"Hey RayNeo\" to wake the glasses and enable auto-answer first" to
            "먼저 자동 답변을 켜고 \"Hey RayNeo\"라고 말해 안경을 깨우세요",
        "Install Amap (Gaode Maps) on your phone first" to "먼저 휴대폰에 내비 앱(카카오내비, 티맵, 네이버 지도 등)을 설치하세요",
        "Grant Nearby Devices permission in Settings before connecting glasses." to "안경을 연결하기 전에 설정에서 근처 기기 권한을 허용하세요.",
        "ShinbiRayNeoIO is already connected to your glasses." to "ShinbiRayNeoIO가 이미 안경에 연결되어 있습니다.",
        "Failed to switch apps" to "앱 전환 실패",

        // Settings hub
        "Connected Services" to "연결된 서비스",
        "Summary Model" to "요약 모델",
        "Not configured" to "설정 안 됨",
        "Saved" to "저장됨",
        "Desktop Codex" to "데스크톱 Codex",
        "Connection settings & config import" to "연결 설정 및 구성 가져오기",
        "DSH Go & External Agents" to "DSH Go 및 외부 에이전트",
        "Voice delegation, glasses tools & local API" to "음성 위임, 안경 도구, 로컬 API",
        "Permissions & Device" to "권한 및 기기",
        "Voice & Summary" to "음성 및 요약",
        "Glasses ASR, speaker profiles & summaries" to "안경 음성 인식, 화자 프로필, 요약",
        "Brightness, display position & wake" to "밝기, 화면 위치, 음성 호출",
        "Widgets, todos, calendar & weather" to "위젯, 할 일, 캘린더, 날씨",
        "Teleprompter Library" to "프롬프터 라이브러리",
        "Local scripts, playback & controls" to "로컬 원고, 재생 및 조작",
        "Self enrollment, contacts & voice profiles" to "내 목소리 등록, 연락처, 음성 프로필",
        "Nearby Devices" to "근처 기기",
        "Granted" to "허용됨",
        "Required to connect glasses" to "안경 연결에 필요",
        "Navigation Notification Access" to "길안내 알림 접근",
        "Required for turn-by-turn following" to "길안내 따라가기에 필요",
        "Background Status Notification" to "백그라운드 상태 알림",
        "Allowed" to "허용됨",
        "Optional, shows background connection status" to "선택 사항, 백그라운드 연결 상태 표시",
        "Logs, test notifications & audio recovery" to "로그, 테스트 알림, 오디오 복구",
        "Language" to "언어",
        "Follow system" to "시스템 설정 따름",
        "Sync glasses language" to "안경 언어 동기화",
        "Keep app UI and glasses system language in sync" to "앱 화면과 안경 시스템 언어를 같게 유지",
        "Appearance" to "화면 모드",
        "Light" to "밝게",
        "Dark" to "어둡게",
        "About ShinbiRayNeoIO" to "ShinbiRayNeoIO 정보",
        "Replay Onboarding" to "처음 설정 다시 보기",
        "Glasses pairing, navigation demo & assistant setup" to "안경 페어링, 길안내 데모, 어시스턴트 설정",
        "Auto-answer after \"Hey RayNeo\" wake" to "\"Hey RayNeo\" 호출 후 자동 답변",
        "Auto-update my voiceprint from \"Hey RayNeo\" wake rounds" to "\"Hey RayNeo\" 호출 음성으로 내 목소리 자동 학습",
    )
}
