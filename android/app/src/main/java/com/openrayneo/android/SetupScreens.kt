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
            TextButton(onClick = model::finishSetup) { Text("稍后设置") }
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
                "开始使用 · ${step + 1} / 5",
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
                            if (model.state.glasses.link.phase == LinkPhase.FULL) "眼镜已连接"
                            else "连接前的小准备",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Note("1. 唤醒眼镜并靠近手机\n2. 断开官方 App 或电脑的眼镜连接\n3. 在手机上确认系统配对提示")
                        ToolButton(onClick = connect, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (model.state.glasses.link.phase == LinkPhase.FULL) "查看连接"
                                else "连接眼镜"
                            )
                        }
                    }
                    Note("只在连接时申请“附近设备”权限。未连接也可以先配置助手。")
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
                        "本机 Agent",
                        "启用本机入口，在 DSH Go 插件中连接眼镜。",
                        model.state.agentServer.enabled,
                        Icons.Outlined.Smartphone,
                    ) {
                        configure("agent-api")
                    }
                    SetupOption(
                        "电脑 Codex",
                        "导入电脑生成的配置文件，或填写连接参数。USB 联调需电脑开启转发。",
                        model.config.optString("codexToken").isNotBlank(),
                        Icons.Outlined.Computer,
                    ) {
                        configure("computer")
                    }
                    Note("本机 Agent 的语义策略与模型在 DSH Go 配置；记录总结模型可在语音与总结设置中单独配置。手机语音输入使用手机的识别服务。")
                }
                4 -> {
                    ContentCard {
                        CompletionRow(
                            "眼镜连接",
                            model.state.glasses.link.phase == LinkPhase.FULL,
                            "已连接",
                            "稍后连接",
                        )
                        CompletionRow("导航通知权限", model.notificationAllowed, "已开启", "稍后授权")
                        CompletionRow(
                            "本机 Agent",
                            model.state.agentServer.enabled,
                            "入口已启用",
                            "可选，稍后配置",
                        )
                        CompletionRow(
                            "电脑 Codex",
                            model.config.optString("codexToken").isNotBlank(),
                            "已保存配置",
                            "可选，稍后配置",
                        )
                    }
                    if (!model.backgroundNotifications)
                        ContentCard {
                            Text("在后台也能看到连接状态", style = MaterialTheme.typography.titleMedium)
                            Note("允许状态通知后，可在系统通知栏查看眼镜连接并停止服务。")
                            ToolOutlinedButton(onClick = actions.notificationPermission) {
                                Text("允许状态通知")
                            }
                        }
                    Note("在“设置 → 再看一次使用引导”中，随时回到这里。")
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > 0) ToolOutlinedButton(onClick = { model.step(step - 1) }) { Text("上一步") }
            ToolButton(
                onClick = { if (step == 4) model.finishSetup() else model.step(step + 1) },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) {
                Text(if (step == 0) "开始设置" else if (step == 4) "进入 ShinbiRayNeoIO" else "继续")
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
        if (saved) StatusPill("已保存配置")
        ToolOutlinedButton(onClick = click, modifier = Modifier.fillMaxWidth()) {
            Text(if (saved) "查看配置" else "配置$title")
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
        Text(if (mobile) "记录总结模型配置" else "电脑连接配置", style = MaterialTheme.typography.headlineMedium)
        Note(
            if (mobile) "供应用内记录总结使用，支持兼容 Chat Completions 的云端或手机本机服务。本机服务未启用鉴权时，API Key 可留空。"
            else "先在电脑运行 OpenRayneo 的 Codex 连接脚本，再导入它生成的配置。USB 模式还需要开启端口转发。"
        )
        if (!mobile) {
            ToolButton(onClick = importConfig, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.FileOpen, null)
                Spacer(Modifier.width(8.dp))
                Text("导入电脑配置文件")
            }
            Note("选择 OpenRayneo-setup.json。它包含访问凭据，导入完成后请删除下载目录中的副本。")
            HorizontalDivider()
            Text("或手动填写", style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            url,
            { model.formDrafts[urlKey] = it },
            Modifier.fillMaxWidth(),
            label = { Text(if (mobile) "服务地址" else "电脑服务地址") },
            keyboardOptions =
                KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            placeholder = { Text(if (mobile) "https://服务商/v1" else "ws://127.0.0.1:4500") },
            singleLine = true,
            supportingText = {
                Text(if (mobile) "远端使用 HTTPS；手机本机可使用 HTTP，不要把密钥放进地址中" else "USB：本机地址；无线连接：使用 WSS")
            },
        )
        OutlinedTextField(
            name,
            { model.formDrafts[nameKey] = it },
            Modifier.fillMaxWidth(),
            label = { Text(if (mobile) "模型名称" else "电脑工作目录（可选）") },
            singleLine = true,
        )
        OutlinedTextField(
            secret,
            { model.formDrafts[secretKey] = it },
            Modifier.fillMaxWidth(),
            label = { Text(if (mobile && localModel) "API Key（本机服务可留空）" else if (mobile) "API Key" else "连接令牌") },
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
                        if (showSecret) "隐藏密钥" else "显示密钥",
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
            Text("保存配置")
        }
        Note("凭据使用 Android Keystore 加密保存。保存不会发起模型请求或电脑任务，连接结果请在助手页查看。")
        if (!mobile)
            ContentCard {
                Text("USB 连接步骤", style = MaterialTheme.typography.titleMedium)
                Note(
                    "1. 电脑安装并登录 Codex CLI\n2. 运行仓库中的 scripts/phone-codex.py\n3. 电脑执行 adb reverse tcp:4500 tcp:4500\n4. 在助手页选择电脑 Codex，点击连接"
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
            Text("通知读取", style = MaterialTheme.typography.titleMedium)
            Note(if (model.notificationAllowed) "系统权限已授权" else "系统权限未授权")
            Note(s.notificationReadStatus)
            Note(L("当前高德候选：${s.navigationEntries.size} 条", "Navigation candidates: ${s.navigationEntries.size}", "길안내 알림 후보: ${s.navigationEntries.size}개"))
            if (s.notificationSnapshotAt > 0)
                Note(
                    "最近快照同步：" +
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
                Text("恢复通知读取")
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
                Text("发送测试通知")
            }
            ToolOutlinedButton(
                onClick = { model.attempt { model.service().retryAudio() } },
                enabled =
                    s.glasses.session?.phase in
                        setOf(PagePhase.LAYOUT, PagePhase.SETTLING, PagePhase.READY),
            ) {
                Text("重启音频解码，保持页面")
            }
            ToolOutlinedButton(
                onClick = { model.attempt { model.service().disconnect() } },
                enabled = ready || s.glasses.link.phase == LinkPhase.CONNECTING,
            ) {
                Text("断开眼镜")
            }
        }
        ContentCard {
            Text("高级连接诊断", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(bleOnly, { bleOnly = it }, enabled = !ready)
                Text("仅 BLE 诊断", Modifier.padding(start = 12.dp))
            }
            Note("仅用于连接排查；导航和助手显示需要完整连接。")
            if (bleOnly) {
                ToolOutlinedButton(onClick = actions.scan, enabled = !ready) { Text("扫描设备") }
                s.devices.forEach { device ->
                    TextButton(onClick = { model.connect(device, true) }, enabled = !ready) {
                        Text("诊断连接 ${device.name}")
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel("连接日志")
            TextButton(
                onClick = {
                    context
                        .getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(
                            ClipData.newPlainText("ShinbiRayNeoIO", s.logs.joinToString("\n"))
                        )
                    model.notice = "日志已复制"
                }
            ) {
                Text("复制日志")
            }
        }
        ContentCard { Note(s.logs.joinToString("\n").ifBlank { "暂无连接日志" }) }
    }
}
