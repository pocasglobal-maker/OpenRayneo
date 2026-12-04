# ShinbiRayNeoIO (Android)

**ShinbiRayNeoIO**는 [OpenRayneo](https://github.com/Tobi1chi/OpenRayneo)(Apache-2.0)를 바탕으로 한국에서 **RayNeo iO** 스마트 안경을 쓰기 위해 고친 버전입니다.
RayNeo와는 관계없는 비공식 오픈소스 프로젝트입니다.

## 원본에서 바뀐 점

- **한국어 화면**: 설정 → 언어에 `한국어`를 추가했습니다. 시스템 언어가 한국어면 자동으로 선택됩니다.
  - 메인 화면, 설정, 길안내, 처음 설정 화면이 한국어로 나옵니다.
  - 원본에서도 영어 번역이 안 된 화면(대화 기록, 어시스턴트, 음성 설정, 프롬프터 등)은 아직 중국어로 나옵니다. 다음 단계에서 번역합니다.
  - 안경에 한국어 시스템 언어가 있으면 한국어를, 없으면 영어를 맞춥니다. 호출어는 "OK RayNeo / Hey RayNeo"입니다.
- **한국 내비 길안내**: 가오더 지도(Amap)뿐 아니라 아래 앱의 길안내 알림을 읽어 안경에 방향·거리·도로명을 띄웁니다.
  - 카카오내비 (`com.locnall.KimGiSa`)
  - 티맵 (`com.skt.tmap.ku`)
  - 네이버 지도 (`com.nhn.android.nmap`)
  - 구글 지도 (`com.google.android.apps.maps`, 한국어·영어 안내)
- **안경 길안내 화면**: 한국어 모드에서는 `우회전`, `300m`, `지금`처럼 한국어로 표시합니다.
- **앱 이름·ID**: 앱 이름은 `ShinbiRayNeoIO`, 패키지 ID는 `com.shinbi.rayneoio`입니다. 원본 OpenRayneo 앱과 따로 설치됩니다.
  - 안경과의 블루투스 통신, 데스크톱(Mac) OpenRayneo와의 연동에 쓰는 내부 이름은 호환성을 위해 원본 그대로 두었습니다.
- **자동 빌드**: `.github/workflows/android.yml`이 푸시할 때마다 단위 테스트를 돌리고 APK를 만듭니다.

바뀐 파일: `AppLanguage.kt`, `KoreanStrings.kt`(신규), `KoreanNavigationParser.kt`(신규), `NavigationNotifications.kt`,
`GlassesDisplay.kt`, `GlassesDeviceSettings.kt`, `AppModel.kt`, `BridgeService.kt`, `CompanionApp.kt`, `MainActivity.kt`,
`SetupScreens.kt`, `AssistantScreen.kt`, `GlassesCoordinator.kt`, `GlassesSettingsScreen.kt`, `PhoneLocation.kt`,
`AndroidManifest.xml`, `app/build.gradle.kts`, `res/values*/strings.xml`, 관련 테스트.

## APK 받기

GitHub 저장소의 **Actions** 탭 → 가장 최근 `Android build` 실행 → 아래 **Artifacts**의 `ShinbiRayNeoIO-debug-apk`를 내려받아 압축을 풀고 휴대폰에 설치합니다.

## 알아둘 점

- 내비 앱마다 알림 문구가 다르고 앱 업데이트로 바뀔 수 있습니다. 길안내 탭의 **알림 선택** 화면에서 각 알림의 원문을 볼 수 있으니,
  인식이 안 되면 그 문구를 알려 주세요. 인식 규칙(`KoreanNavigationParser.kt`)에 추가하면 됩니다.
- 안경 펌웨어가 한글 글꼴을 지원하는지는 실제 기기에서 확인해야 합니다.
- 실제 안내는 항상 휴대폰 내비 앱과 도로 상황을 따르세요.

## 라이선스

원본과 같이 [Apache License 2.0](LICENSE)을 따릅니다. 원본 저작권: Copyright 2026 Tobi1chi.
