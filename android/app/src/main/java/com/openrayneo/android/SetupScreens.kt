// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

@Composable
internal fun OnboardingScreen(
    model: AppModel,
    actions: UiActions,
    connect: () -> Unit,
    configure: (String) -> Unit,
) {
    val step = model.onboardingStep
    val scroll = rememberScrollState()
    LaunchedEffect(step) { scroll.scrollTo(0) }
    val titles = listOf(
        L("开始使用 ShinbiRayNeoIO", "Get Started with ShinbiRayNeoIO", "ShinbiRayNeoIO 시작하기"),
        L("连接眼镜", "Connect Glasses", "안경 연결"),
        L("开启导航跟随", "Turn On Navigation Following", "길안내 따라가기 켜기"),
        L("配置助手", "Set Up Assistant", "어시스턴트 설정"),
        L("检查设置", "Review Setup", "설정 확인"),
    )
    val subtitles =
        listOf(
            L("欢迎使用 ShinbiRayNeoIO。用几步完成设置，也可以稍后继续。", "Welcome to ShinbiRayNeoIO. Finish setup in a few steps, or continue later.", "ShinbiRayNeoIO에 오신 것을 환영합니다. 몇 단계면 설정이 끝나며, 나중에 이어서 해도 됩니다."),
            L("用手机直接连接 RayNeo iO，导航与回答便能显示在眼前。", "Connect RayNeo iO directly to your phone to see navigation and answers in front of you.", "휴대폰을 RayNeo iO에 직접 연결하면 길안내와 답변이 눈앞에 표시됩니다."),
            L("路线由高德规划，ShinbiRayNeoIO 读取通知，把方向、距离与路名带到眼镜。", "Your map app plans the route; ShinbiRayNeoIO reads its notifications and shows direction, distance and road on the glasses.", "경로는 내비 앱(카카오내비, 티맵, 네이버 지도 등)이 안내하고, ShinbiRayNeoIO가 알림을 읽어 방향·거리·도로명을 안경에 띄웁니다."),
            L("手机通过本机 Agent 处理任务，并独立记录与总结；电脑在线时，也可以把任务交给 Codex。", "Your phone handles tasks with its local Agent and keeps its own records and summaries; when your computer is online, tasks can go to Codex.", "휴대폰의 로컬 에이전트가 작업을 처리하고 기록·요약을 따로 남깁니다. 컴퓨터가 켜져 있으면 Codex에 작업을 맡길 수도 있습니다."),
            L("下面是当前准备情况。未完成的项目随时可以在设置中继续。", "Here is where setup stands. You can finish remaining items in Settings any time.", "현재 준비 상태입니다. 남은 항목은 언제든 설정에서 이어서 할 수 있습니다."),
        )
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("ShinbiRayNeoIO", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = model::finishSetup) { Text(K("稍后设置", "나중에 설정")) }
        }
        LinearProgressIndicator(
            progress = { (step + 1) / 5f },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )
        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                K("开始使用 · ${step + 1} / 5", "시작하기 · ${step + 1} / 5"),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(titles[step], style = MaterialTheme.typography.headlineLarge)
            Note(subtitles[step])
            when (step) {
                0 -> {
                    GlassesArtwork(
                        Modifier.fillMaxWidth().height(132.dp),
                    )
                    SetupRow(Icons.Outlined.NearMe, L("抬眼看导航", "Glanceable Navigation", "눈앞에 길안내"), L("跟随手机高德的真实导航通知", "Follows live navigation notifications from your phone", "휴대폰 내비 앱의 실제 길안내 알림을 따라갑니다"))
                    SetupRow(Icons.Outlined.AutoAwesome, L("随时问助手", "Ask the Assistant", "언제든 어시스턴트에게 질문"), L("连接手机本机 Agent 与电脑 Codex", "Phone Agent and desktop Codex", "휴대폰 에이전트와 컴퓨터 Codex 연결"))
                    SetupRow(Icons.Outlined.Tune, L("由你掌控", "You're in Control", "직접 제어"), L("显示与收音可以随时暂停", "Pause display and listening any time", "화면과 녹음은 언제든 멈출 수 있습니다"))
                }
                1 -> {
                    ContentCard {
                        GlassesArtwork(
                            Modifier.fillMaxWidth().height(132.dp),
                            pose = model.state.glasses.link.phase.glassesPose(),
                        )
                        Text(
                            if (model.state.glasses.link.phase == LinkPhase.FULL) K("眼镜已连接", "안경이 연결됨")
                            else K("连接前的小准备", "연결 전 준비"),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Note(K("1. 唤醒眼镜并靠近手机\n2. 断开官方 App 或电脑的眼镜连接\n3. 在手机上确认系统配对提示", "1. 안경을 깨우고 휴대폰 가까이 두세요\n2. 공식 앱이나 컴퓨터와의 안경 연결을 끊으세요\n3. 휴대폰에 뜨는 시스템 페어링 요청을 확인하세요"))
                        ToolButton(onClick = connect, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (model.state.glasses.link.phase == LinkPhase.FULL) K("查看连接", "연결 보기")
                                else K("连接眼镜", "안경 연결")
                            )
                        }
                    }
                    Note(K("只在连接时申请“附近设备”权限。未连接也可以先配置助手。", "‘근처 기기’ 권한은 연결할 때만 요청합니다. 연결하지 않아도 어시스턴트를 먼저 설정할 수 있습니다."))
                }
                2 -> {
                    ContentCard {
                        Text(
                            if (model.notificationAllowed) L("通知使用权已开启", "Notification access is on", "알림 접근이 켜져 있습니다") else L("允许读取高德导航通知", "Allow reading navigation notifications", "길안내 알림 읽기 허용"),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (model.notificationAllowed) Note(model.state.notificationReadStatus)
                        Note(L("系统会授予通知使用权，应用只处理高德导航通知。通知正文不会发送给模型。", "Android grants notification access; the app only processes navigation app notifications. Notification text is never sent to a model.", "안드로이드가 알림 접근 권한을 줍니다. 앱은 내비 앱 알림만 처리하며, 알림 내용은 AI 모델로 보내지 않습니다."))
                        ToolOutlinedButton(
                            onClick = actions.notificationAccess,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (model.notificationAllowed) L("查看通知权限", "View Notification Access", "알림 권한 보기") else L("前往开启通知使用权", "Turn On Notification Access", "알림 접근 켜러 가기"))
                        }
                    }
                    var example by rememberSaveable { mutableIntStateOf(0) }
                    val samples =
                        if (AppLanguage.isKorean)
                            listOf(
                                Triple("直行", 300, "테헤란로"),
                                Triple("右转", 80, "강남대로"),
                                Triple("左转", 20, "올림픽대로"),
                            )
                        else
                            listOf(
                                Triple("直行", 300, "沿中山路"),
                                Triple("右转", 80, "进入人民路"),
                                Triple("左转", 20, "沿滨河路"),
                            )
                    val sample = samples[example]
                    GridPreview(
                        NavigationFrame.render(sample.first, sample.second, sample.third),
                        L("演示 · 与眼镜相同的导航网格", "Demo · same grid as the glasses", "데모 · 안경과 같은 길안내 화면"),
                    )
                    TextButton(onClick = { example = (example + 1) % samples.size }) {
                        Text(L("切换演示指令", "Next Demo Turn", "다른 데모 보기"))
                    }
                    Note(L("以上是界面演示，不会发送到眼镜或启动导航。真实导航请在高德 App 中开始。", "This is a demo only; nothing is sent to the glasses. Start real navigation in your map app.", "화면 데모일 뿐이며 안경으로 보내지 않습니다. 실제 길안내는 내비 앱에서 시작하세요."))
                }
                3 -> {
                    SetupOption(
                        K("本机 Agent", "로컬 에이전트"),
                        K("启用本机入口，在 DSH Go 插件中连接眼镜。", "로컬 진입점을 켜고 DSH Go 플러그인에서 안경을 연결합니다."),
                        model.state.agentServer.enabled,
                        Icons.Outlined.Smartphone,
                    ) {
                        configure("agent-api")
                    }
                    SetupOption(
                        K("电脑 Codex", "컴퓨터 Codex"),
                        K("导入电脑生成的配置文件，或填写连接参数。USB 联调需电脑开启转发。", "컴퓨터에서 만든 설정 파일을 가져오거나 연결 정보를 입력하세요. USB 연결은 컴퓨터에서 포트 전달을 켜야 합니다."),
                        model.config.optString("codexToken").isNotBlank(),
                        Icons.Outlined.Computer,
                    ) {
                        configure("computer")
                    }
                    Note(K("本机 Agent 的语义策略与模型在 DSH Go 配置；记录总结模型可在语音与总结设置中单独配置。手机语音输入使用手机的识别服务。", "로컬 에이전트의 동작 방식과 모델은 DSH Go에서 설정합니다. 기록 요약 모델은 음성 및 요약 설정에서 따로 설정할 수 있습니다. 휴대폰 음성 입력은 휴대폰의 음성 인식 서비스를 사용합니다."))
                }
                4 -> {
                    ContentCard {
                        CompletionRow(
                            K("眼镜连接", "안경 연결"),
                            model.state.glasses.link.phase == LinkPhase.FULL,
                            K("已连接", "연결됨"),
                            K("稍后连接", "나중에 연결"),
                        )
                        CompletionRow(K("导航通知权限", "길안내 알림 권한"), model.notificationAllowed, K("已开启", "켜짐"), K("稍后授权", "나중에 허용"))
                        CompletionRow(
                            K("本机 Agent", "로컬 에이전트"),
                            model.state.agentServer.enabled,
                            K("入口已启用", "진입점 켜짐"),
                            K("可选，稍后配置", "선택 사항, 나중에 설정"),
                        )
                        CompletionRow(
                            K("电脑 Codex", "컴퓨터 Codex"),
                            model.config.optString("codexToken").isNotBlank(),
                            K("已保存配置", "설정 저장됨"),
                            K("可选，稍后配置", "선택 사항, 나중에 설정"),
                        )
                    }
                    if (!model.backgroundNotifications)
                        ContentCard {
                            Text(K("在后台也能看到连接状态", "백그라운드에서도 연결 상태 보기"), style = MaterialTheme.typography.titleMedium)
                            Note(K("允许状态通知后，可在系统通知栏查看眼镜连接并停止服务。", "상태 알림을 허용하면 알림창에서 안경 연결을 확인하고 서비스를 멈출 수 있습니다."))
                            ToolOutlinedButton(onClick = actions.notificationPermission) {
                                Text(K("允许状态通知", "상태 알림 허용"))
                            }
                        }
                    Note(K("在“设置 → 再看一次使用引导”中，随时回到这里。", "‘설정 → 사용 안내 다시 보기’에서 언제든 여기로 돌아올 수 있습니다."))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > 0) ToolOutlinedButton(onClick = { model.step(step - 1) }) { Text(K("上一步", "이전")) }
            ToolButton(
                onClick = { if (step == 4) model.finishSetup() else model.step(step + 1) },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) {
                Text(if (step == 0) K("开始设置", "설정 시작") else if (step == 4) K("进入 ShinbiRayNeoIO", "ShinbiRayNeoIO 시작") else K("继续", "계속"))
            }
        }
    }
}

@Composable
private fun SetupRow(icon: ImageVector, title: String, description: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Note(description)
        }
    }
}

@Composable
private fun SetupOption(
    title: String,
    description: String,
    saved: Boolean,
    icon: ImageVector,
    click: () -> Unit,
) {
    ContentCard {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge)
        Note(description)
        if (saved) StatusPill(K("已保存配置", "설정 저장됨"))
        ToolOutlinedButton(onClick = click, modifier = Modifier.fillMaxWidth()) {
            Text(if (saved) K("查看配置", "설정 보기") else K("配置$title", "$title 설정"))
        }
    }
}

@Composable
private fun CompletionRow(title: String, done: Boolean, complete: String, incomplete: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            null,
            tint =
                if (done) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Note(if (done) complete else incomplete)
        }
    }
}

@Composable
internal fun SettingsScreen(
    model: AppModel,
    actions: UiActions,
    open: (String) -> Unit,
    replay: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionLabel(L("连接你的服务", "Connected Services"))
        SettingsRow(
            "Claude",
            if (!ClaudeSettings.configured(model.config)) L("尚未配置", "Not configured")
            else ClaudeSettings.model(model.config),
            Icons.Outlined.AutoAwesome,
        ) {
            open("claude")
        }
        SettingsRow(
            L("记录总结模型", "Summary Model"),
            if (!model.mobileModelConfigured) L("尚未配置", "Not configured")
            else model.config.optString("modelName").ifBlank { L("已保存配置", "Saved") },
            Icons.Outlined.Smartphone,
        ) {
            open("model")
        }
        SettingsRow(
            L("电脑 Codex", "Desktop Codex"),
            if (model.state.computerConnected) L("已连接", "Connected") else L("连接参数与配置导入", "Connection settings & config import"),
            Icons.Outlined.Computer,
        ) {
            open("computer")
        }
        SettingsRow(L("DSH Go 与外部 Agent", "DSH Go & External Agents"), L("语音派任务、眼镜工具与本机API", "Voice delegation, glasses tools & local API"), Icons.Outlined.Hub) { open("agent-api") }
        SectionLabel(L("权限与设备", "Permissions & Device"))
        SettingsRow(L("语音与总结", "Voice & Summary"), L("眼镜ASR、人物分析与记录总结", "Glasses ASR, speaker profiles & summaries"), Icons.Outlined.Mic) { open("voice-settings") }
        SettingsRow(L("眼镜设置", "Glasses Settings"), L("亮度、画面位置与唤醒", "Brightness, display position & wake"), Icons.Outlined.Settings) { open("device-settings") }
        SettingsRow(L("首页与内容", "Home & Content"), L("小组件、待办、日程与天气", "Widgets, todos, calendar & weather"), Icons.Outlined.Dashboard) { open("content") }
        SettingsRow(L("提词稿库", "Teleprompter Library"), L("本地稿件、眼镜播放与控制", "Local scripts, playback & controls"), Icons.Outlined.Description) { open("teleprompter") }
        SettingsRow(L("声音与人物", "Voice & Speakers"), L("本人登记、联系人与声音档案", "Self enrollment, contacts & voice profiles"), Icons.Outlined.People) { open("voice-profiles") }
        SettingsRow(
            L("附近设备", "Nearby Devices"),
            if (model.bluetoothAllowed) L("已授权", "Granted") else L("连接眼镜时需要", "Required to connect glasses"),
            Icons.Outlined.Bluetooth,
        ) {
            actions.appSettings()
        }
        SettingsRow(
            L("高德通知使用权", "Navigation Notification Access"),
            if (model.notificationAllowed) L("已授权 · ${model.state.notificationReadStatus}", "Granted · ${model.state.notificationReadStatus}", "허용됨 · ${model.state.notificationReadStatus}")
            else L("导航跟随时需要", "Required for turn-by-turn following"),
            Icons.Outlined.NotificationsNone,
            actions.notificationAccess,
        )
        SettingsRow(
            L("后台状态通知", "Background Status Notification"),
            if (model.backgroundNotifications) L("已允许", "Allowed") else L("可选，查看后台连接状态", "Optional, shows background connection status"),
            Icons.Outlined.NotificationsActive,
        ) {
            if (model.backgroundNotifications) actions.appSettings()
            else actions.notificationPermission()
        }
        SettingsRow(L("设备与诊断", "Device & Diagnostics"), L("连接日志、测试通知与音频恢复", "Logs, test notifications & audio recovery"), Icons.Outlined.Tune) { open("diagnostics") }
        SectionLabel(L("语言", "Language"))
        ContentCard {
            listOf(
                "system" to L("跟随系统", "Follow system"),
                "zh" to "简体中文",
                "en" to "English",
                "ko" to "한국어",
            ).forEach { (key, title) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = model.language == key,
                        onClick = { model.changeLanguage(key) },
                    )
                    TextButton(onClick = { model.changeLanguage(key) }) { Text(title) }
                }
            }
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(L("同步眼镜系统语言", "Sync glasses language"), style = MaterialTheme.typography.bodyMedium)
                    Note(L("切换界面或眼镜语言时自动保持一致", "Keep app UI and glasses system language in sync"))
                }
                Switch(
                    checked = model.syncGlassesLanguage,
                    onCheckedChange = { model.changeSyncGlassesLanguage(it) },
                )
            }
        }
        SectionLabel(L("外观", "Appearance"))
        ContentCard {
            listOf(
                "system" to L("跟随系统", "Follow system"),
                "light" to L("浅色", "Light"),
                "dark" to L("深色", "Dark"),
            ).forEach { (key, title) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = model.appearance == key,
                        onClick = { model.changeAppearance(key) },
                    )
                    TextButton(onClick = { model.changeAppearance(key) }) { Text(title) }
                }
            }
        }
        SectionLabel(L("了解 ShinbiRayNeoIO", "About ShinbiRayNeoIO"))
        SettingsRow(L("再看一次使用引导", "Replay Onboarding"), L("连接眼镜、导航演示与助手配置", "Glasses pairing, navigation demo & assistant setup"), Icons.Outlined.Explore, replay)
        Note(
            L(
                "ShinbiRayNeoIO ${BuildConfig.VERSION_NAME}（基于开源项目 OpenRayneo）\n记录音频在手机加密保存，转写与说话人分析完成后交付。系统语音输入使用手机识别服务。",
                "ShinbiRayNeoIO ${BuildConfig.VERSION_NAME} (based on the open-source OpenRayneo)\nRecorded audio is encrypted locally on your phone; transcripts and speaker analysis are delivered after processing. System voice input uses your phone's speech service.",
                "ShinbiRayNeoIO ${BuildConfig.VERSION_NAME} (오픈소스 OpenRayneo 기반)\n녹음한 오디오는 휴대폰에 암호화해 저장하고, 받아쓰기와 화자 분석은 처리 후 전달합니다. 시스템 음성 입력은 휴대폰의 음성 인식 서비스를 씁니다.",
            ),
            Modifier.padding(vertical = 12.dp),
        )
    }
}

@Composable
private fun SettingsRow(title: String, summary: String, icon: ImageVector, click: () -> Unit) {
    Card(
        onClick = click,
        colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(summary) },
            leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
            trailingContent = { Icon(Icons.Outlined.ChevronRight, null) },
            colors =
                ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
        )
    }
}

@Composable
internal fun ConfigurationScreen(model: AppModel, mobile: Boolean, importConfig: () -> Unit) {
    val urlKey = if (mobile) "modelUrl" else "codexUrl"
    val nameKey = if (mobile) "modelName" else "codexCwd"
    val secretKey = if (mobile) "modelKey" else "codexToken"
    val url = model.formDrafts[urlKey].orEmpty()
    val name = model.formDrafts[nameKey].orEmpty()
    val secret = model.formDrafts[secretKey].orEmpty()
    var showSecret by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val localModel = mobile && MobileModelEndpoint.isLocalAddress(url)
    val ready = url.isNotBlank() && (secret.isNotBlank() || localModel) && (!mobile || name.isNotBlank())
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(
            if (mobile) Icons.Outlined.Smartphone else Icons.Outlined.Computer,
            null,
            Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(if (mobile) K("记录总结模型配置", "기록 요약 모델 설정") else K("电脑连接配置", "컴퓨터 연결 설정"), style = MaterialTheme.typography.headlineMedium)
        Note(
            if (mobile) K("供应用内记录总结使用，支持兼容 Chat Completions 的云端或手机本机服务。本机服务未启用鉴权时，API Key 可留空。", "앱 안의 기록 요약에 사용합니다. Chat Completions 호환 클라우드 서비스나 휴대폰 로컬 서비스를 지원합니다. 로컬 서비스에 인증이 없으면 API Key는 비워 둘 수 있습니다.")
            else K("先在电脑运行 OpenRayneo 的 Codex 连接脚本，再导入它生成的配置。USB 模式还需要开启端口转发。", "먼저 컴퓨터에서 OpenRayneo의 Codex 연결 스크립트를 실행한 뒤, 생성된 설정을 가져오세요. USB 모드는 포트 전달도 켜야 합니다.")
        )
        if (!mobile) {
            ToolButton(onClick = importConfig, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.FileOpen, null)
                Spacer(Modifier.width(8.dp))
                Text(K("导入电脑配置文件", "컴퓨터 설정 파일 가져오기"))
            }
            Note(K("选择 OpenRayneo-setup.json。它包含访问凭据，导入完成后请删除下载目录中的副本。", "OpenRayneo-setup.json을 선택하세요. 접속 자격 증명이 들어 있으니 가져온 뒤 다운로드 폴더의 사본을 삭제하세요."))
            HorizontalDivider()
            Text(K("或手动填写", "또는 직접 입력"), style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            url,
            { model.formDrafts[urlKey] = it },
            Modifier.fillMaxWidth(),
            label = { Text(if (mobile) K("服务地址", "서비스 주소") else K("电脑服务地址", "컴퓨터 서비스 주소")) },
            keyboardOptions =
                KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            placeholder = { Text(if (mobile) K("https://服务商/v1", "https://서비스업체/v1") else "ws://127.0.0.1:4500") },
            singleLine = true,
            supportingText = {
                Text(if (mobile) K("远端使用 HTTPS；手机本机可使用 HTTP，不要把密钥放进地址中", "원격은 HTTPS를 사용하세요. 휴대폰 로컬은 HTTP도 됩니다. 주소에 키를 넣지 마세요") else K("USB：本机地址；无线连接：使用 WSS", "USB: 로컬 주소 / 무선 연결: WSS 사용"))
            },
        )
        OutlinedTextField(
            name,
            { model.formDrafts[nameKey] = it },
            Modifier.fillMaxWidth(),
            label = { Text(if (mobile) K("模型名称", "모델 이름") else K("电脑工作目录（可选）", "컴퓨터 작업 폴더(선택)")) },
            singleLine = true,
        )
        OutlinedTextField(
            secret,
            { model.formDrafts[secretKey] = it },
            Modifier.fillMaxWidth(),
            label = { Text(if (mobile && localModel) K("API Key（本机服务可留空）", "API Key(로컬 서비스는 비워 둬도 됨)") else if (mobile) "API Key" else K("连接令牌", "연결 토큰")) },
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
            visualTransformation =
                if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { showSecret = !showSecret }) {
                    Icon(
                        if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        if (showSecret) K("隐藏密钥", "키 숨기기") else K("显示密钥", "키 보기"),
                    )
                }
            },
        )
        ToolButton(
            onClick = {
                model.saveConfig(
                    if (mobile) mapOf("modelUrl" to url, "modelName" to name, "modelKey" to secret)
                    else mapOf("codexUrl" to url, "codexCwd" to name, "codexToken" to secret)
                )
            },
            enabled = ready,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(K("保存配置", "설정 저장"))
        }
        Note(K("凭据使用 Android Keystore 加密保存。保存不会发起模型请求或电脑任务，连接结果请在助手页查看。", "자격 증명은 Android Keystore로 암호화해 저장합니다. 저장해도 모델 요청이나 컴퓨터 작업은 시작되지 않으며, 연결 결과는 어시스턴트 화면에서 확인하세요."))
        if (!mobile)
            ContentCard {
                Text(K("USB 连接步骤", "USB 연결 단계"), style = MaterialTheme.typography.titleMedium)
                Note(
                    K("1. 电脑安装并登录 Codex CLI\n2. 运行仓库中的 scripts/phone-codex.py\n3. 电脑执行 adb reverse tcp:4500 tcp:4500\n4. 在助手页选择电脑 Codex，点击连接", "1. 컴퓨터에 Codex CLI를 설치하고 로그인\n2. 저장소의 scripts/phone-codex.py 실행\n3. 컴퓨터에서 adb reverse tcp:4500 tcp:4500 실행\n4. 어시스턴트 화면에서 컴퓨터 Codex를 선택하고 연결")
                )
            }
    }
}

@Composable
internal fun DiagnosticsScreen(model: AppModel, actions: UiActions) {
    val context = LocalContext.current
    val s = model.state
    var bleOnly by rememberSaveable { mutableStateOf(false) }
    val ready = s.glasses.link.phase in setOf(LinkPhase.FULL, LinkPhase.BLE_ONLY)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ContentCard {
            Text(K("通知读取", "알림 읽기"), style = MaterialTheme.typography.titleMedium)
            Note(if (model.notificationAllowed) K("系统权限已授权", "시스템 권한 허용됨") else K("系统权限未授权", "시스템 권한 없음"))
            Note(s.notificationReadStatus)
            Note(L("当前高德候选：${s.navigationEntries.size} 条", "Navigation candidates: ${s.navigationEntries.size}", "길안내 알림 후보: ${s.navigationEntries.size}개"))
            if (s.notificationSnapshotAt > 0)
                Note(
                    K("最近快照同步：", "최근 스냅샷 동기화: ") +
                        java.text
                            .SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                            .format(java.util.Date(s.notificationSnapshotAt))
                )
            ToolOutlinedButton(
                onClick = {
                    model.attempt {
                        NavigationNotifications.requestConnection(model.getApplication())
                    }
                },
                enabled = model.notificationAllowed,
            ) {
                Text(K("恢复通知读取", "알림 읽기 복구"))
            }
        }
        ContentCard {
            Text(model.deviceName, style = MaterialTheme.typography.titleLarge)
            Note(s.glasses.link.detail)
            Note(s.glasses.displayDescription)
            Note(s.glasses.audio.detail)
            ToolOutlinedButton(
                onClick = { model.attempt { model.service().connection.sendTestNotification() } },
                enabled = ready,
            ) {
                Text(K("发送测试通知", "테스트 알림 보내기"))
            }
            ToolOutlinedButton(
                onClick = { model.attempt { model.service().retryAudio() } },
                enabled =
                    s.glasses.session?.phase in
                        setOf(PagePhase.LAYOUT, PagePhase.SETTLING, PagePhase.READY),
            ) {
                Text(K("重启音频解码，保持页面", "오디오 디코딩 재시작(화면 유지)"))
            }
            ToolOutlinedButton(
                onClick = { model.attempt { model.service().disconnect() } },
                enabled = ready || s.glasses.link.phase == LinkPhase.CONNECTING,
            ) {
                Text(K("断开眼镜", "안경 연결 끊기"))
            }
        }
        ContentCard {
            Text(K("高级连接诊断", "고급 연결 진단"), style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(bleOnly, { bleOnly = it }, enabled = !ready)
                Text(K("仅 BLE 诊断", "BLE만 진단"), Modifier.padding(start = 12.dp))
            }
            Note(K("仅用于连接排查；导航和助手显示需要完整连接。", "연결 문제 확인용입니다. 길안내와 어시스턴트 표시는 완전한 연결이 필요합니다."))
            if (bleOnly) {
                ToolOutlinedButton(onClick = actions.scan, enabled = !ready) { Text(K("扫描设备", "기기 검색")) }
                s.devices.forEach { device ->
                    TextButton(onClick = { model.connect(device, true) }, enabled = !ready) {
                        Text(K("诊断连接 ${device.name}", "${device.name} 진단 연결"))
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel(K("连接日志", "연결 로그"))
            TextButton(
                onClick = {
                    context
                        .getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(
                            ClipData.newPlainText("ShinbiRayNeoIO", s.logs.joinToString("\n"))
                        )
                    model.notice = K("日志已复制", "로그를 복사했습니다")
                }
            ) {
                Text(K("复制日志", "로그 복사"))
            }
        }
        ContentCard { Note(s.logs.joinToString("\n").ifBlank { K("暂无连接日志", "연결 로그 없음") }) }
    }
}
