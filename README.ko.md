# ShinbiRayNeoIO (Android)

**ShinbiRayNeoIO**는 [OpenRayneo](https://github.com/Tobi1chi/OpenRayneo)(Apache-2.0)를 바탕으로 한국에서 **RayNeo iO** 스마트 안경을 쓰기 위해 고친 버전입니다.
RayNeo와는 관계없는 비공식 오픈소스 프로젝트입니다.

## 원본에서 바뀐 점

- **한국어 화면**: 설정 → 언어에 `한국어`를 추가했습니다. 시스템 언어가 한국어면 자동으로 선택됩니다.
  - 앱의 모든 화면(메인, 설정, 길안내, 처음 설정, 대화 기록, 어시스턴트, 음성 설정, 프롬프터, 진단 등)과 상태·오류 메시지가 한국어로 나옵니다.
  - 내부 처리용 값(길안내 방향 키, 저장 데이터의 키, AI에게 보내는 지시문, 외부 프로그램용 API 응답, 로그)은 호환성을 위해 원본 그대로 두었습니다.
  - 안경에 한국어 시스템 언어가 있으면 한국어를, 없으면 영어를 맞춥니다. 호출어는 "OK RayNeo / Hey RayNeo"입니다.
- **한국 내비 길안내**: 가오더 지도(Amap)뿐 아니라 아래 앱의 길안내 알림을 읽어 안경에 방향·거리·도로명을 띄웁니다.
  - 카카오내비 (`com.locnall.KimGiSa`)
  - 티맵 (`com.skt.tmap.ku`)
  - 네이버 지도 (`com.nhn.android.nmap`)
  - 구글 지도 (`com.google.android.apps.maps`, 한국어·영어 안내)
- **안경 길안내 화면**: 한국어 모드에서는 `우회전`, `300m`, `지금`처럼 한국어로 표시합니다.
- **새 디자인**: 원본의 초록·회색 대신 보라(인디고)와 코랄 포인트 색을 씁니다. 더 둥근 카드와 알약 모양 버튼, 떠 있는 하단 탭, 새 앱 아이콘(안경과 반짝임)을 넣었습니다.
  - 안경 화면 미리보기는 실제 렌즈 색(초록)을 그대로 보여 주도록 두었습니다.
- **앱 이름·ID**: 앱 이름은 `ShinbiRayNeoIO`, 패키지 ID는 `com.shinbi.rayneoio`입니다. 원본 OpenRayneo 앱과 따로 설치됩니다.
  - 안경과의 블루투스 통신, 데스크톱(Mac) OpenRayneo와의 연동에 쓰는 내부 이름은 호환성을 위해 원본 그대로 두었습니다.
- **Claude 연동** (설정 → `Claude`):
  - 안경 음성 질문과 어시스턴트 화면의 질문에 Claude가 답합니다. 기본 모델은 `claude-opus-5-5`이고 설정에서 바꿀 수 있습니다.
  - 대화 기록 요약과 기억 정리를 Claude가 합니다(키가 있으면 '요약 모델' 설정보다 우선).
  - 실시간 안내 중 들리는 문장을 Claude가 번역해 안경에 원문과 번역을 함께 띄웁니다(한국어/영어/일본어/중국어 선택).
  - '누가 답할까요'에서 기존 로컬 에이전트(DSH Go)로 되돌릴 수 있고, 컴퓨터 Codex는 그대로 쓸 수 있습니다.
  - 모델이 요청을 거절하면 서버가 자동으로 대체 모델로 다시 답합니다(server-side fallback).
  - 음성을 글자로 바꾸는 일(ASR)은 Claude가 할 수 없어서, 음성 기능에는 여전히 '음성 및 요약'의 Bailian(DashScope) ASR 키가 필요합니다.
  - Claude는 원본 에이전트와 달리 안경 도구(밝기·할 일·날씨 등)를 직접 조작하지 않고 답변만 합니다.
- **자동 빌드**: `.github/workflows/android.yml`이 푸시할 때마다 단위 테스트를 돌리고 APK를 만듭니다.

바뀐 파일: `AppLanguage.kt`, `KoreanStrings.kt`(신규), `KoreanNavigationParser.kt`(신규), `NavigationNotifications.kt`,
`GlassesDisplay.kt`, `GlassesDeviceSettings.kt`, `AppModel.kt`, `BridgeService.kt`, `CompanionApp.kt`, `MainActivity.kt`,
`SetupScreens.kt`, `AssistantScreen.kt`, `ClaudeClient.kt`·`ClaudeSettings.kt`·`ClaudeSettingsScreen.kt`(신규), `MobileAgent.kt`, `ConversationSummarizer.kt`, 화면 문구가 있는 거의 모든 `.kt` 파일, `GlassesCoordinator.kt`, `GlassesSettingsScreen.kt`, `PhoneLocation.kt`,
`AndroidManifest.xml`, `app/build.gradle.kts`, `res/values*/strings.xml`, 관련 테스트.

## APK 받기

GitHub 저장소의 **Actions** 탭 → 가장 최근 `Android build` 실행 → 아래 **Artifacts**의 `ShinbiRayNeoIO-debug-apk`를 내려받아 압축을 풀고 휴대폰에 설치합니다.

## Claude API 키 만들기

1. https://platform.claude.com 에 가입·로그인합니다 (claude.ai 구독과는 별개 계정·요금).
2. Billing에서 결제 수단을 등록하거나 크레딧을 충전합니다. 쓴 만큼 요금이 나갑니다.
3. API Keys에서 키를 만들고, 앱의 설정 → `Claude` → API Key 칸에 붙여 넣은 뒤 저장합니다.
   키는 휴대폰 안에서 Android Keystore로 암호화해 저장되고, 다른 곳으로 보내지지 않습니다.

## 알아둘 점

- 내비 앱마다 알림 문구가 다르고 앱 업데이트로 바뀔 수 있습니다. 길안내 탭의 **알림 선택** 화면에서 각 알림의 원문을 볼 수 있으니,
  인식이 안 되면 그 문구를 알려 주세요. 인식 규칙(`KoreanNavigationParser.kt`)에 추가하면 됩니다.
- 안경 펌웨어가 한글 글꼴을 지원하는지는 실제 기기에서 확인해야 합니다.
- 실제 안내는 항상 휴대폰 내비 앱과 도로 상황을 따르세요.

## 라이선스

원본과 같이 [Apache License 2.0](LICENSE)을 따릅니다. 원본 저작권: Copyright 2026 Tobi1chi.
