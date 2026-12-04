// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun GlassesSettingsScreen(model: AppModel) {
    val snapshot = model.state.deviceSettings
    val connected = model.state.glasses.link.phase == LinkPhase.FULL
    val editable = connected && snapshot.loaded && !snapshot.busy
    val status = snapshot.status
    val settings = snapshot.settings
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(K("配置你的眼镜", "안경 설정"), style = MaterialTheme.typography.headlineMedium)
        Note(K("直接通过蓝牙读取和修改设备设置，使用时由 ShinbiRayNeoIO 持有眼镜连接。", "블루투스로 기기 설정을 직접 읽고 바꿉니다. 사용하는 동안 ShinbiRayNeoIO가 안경 연결을 유지합니다."))
        ToolButton(onClick = { model.attempt { model.service().deviceSettings.refresh() } },
            enabled = connected && !snapshot.busy, modifier = Modifier.fillMaxWidth()) { Text(K("读取眼镜设置", "안경 설정 읽기")) }
        if (snapshot.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Note(if (connected) snapshot.notice else K("请先在眼镜页完成连接", "먼저 안경 화면에서 연결을 완료하세요"))
        if (snapshot.loaded) {
            SettingsSection(K("设备信息", "기기 정보")) {
                Text(status.optString("deviceName").ifBlank { model.deviceName }, style = MaterialTheme.typography.titleMedium)
                settings.optString("firmwareVersion").takeIf { it.isNotBlank() }?.let { Note(K("固件 $it", "펌웨어 $it")) }
                status.deviceInt("battery")?.let { Note(K("电量 $it%", "배터리 $it%")) }
                status.deviceFlag("isCharging")?.let { Note(if (it) K("正在充电", "충전 중") else K("未充电", "충전 중 아님")) }
            }
            status.deviceInt("brightness")?.let { current ->
                var value by remember(current) { mutableIntStateOf(current) }
                SettingsSection(K("显示亮度", "화면 밝기")) {
                    Text(K("亮度 $value · 当前设备值 $current", "밝기 $value · 현재 기기 값 $current"))
                    Slider(value.toFloat(), { value = it.toInt() }, valueRange = 1f..17f, steps = 15, enabled = editable)
                    ToolButton(onClick = { model.attempt { model.service().deviceSettings.brightness(value) } }, enabled = editable) { Text(K("应用亮度", "밝기 적용")) }
                    status.deviceFlag("automaticBrightness")?.let { Note(K("自动亮度：", "자동 밝기: ") + if (it) K("开启", "켜짐") else K("关闭", "꺼짐")) }
                }
            }
            val display = settings.optJSONObject("displayConfig")
            val currentHeight = display?.deviceInt("height")
            val currentDistance = display?.deviceInt("distance")
            if (currentHeight != null && currentDistance != null) {
                var height by remember(currentHeight) { mutableIntStateOf(currentHeight) }
                var distance by remember(currentDistance) { mutableIntStateOf(currentDistance) }
                SettingsSection(K("画面位置", "화면 위치")) {
                    Text(K("高度 $height", "높이 $height"))
                    Slider(height.toFloat(), { height = it.toInt() }, valueRange = 1f..6f, steps = 4, enabled = editable)
                    Text(K("距离 $distance", "거리 $distance"))
                    Slider(distance.toFloat(), { distance = it.toInt() }, valueRange = 1f..3f, steps = 1, enabled = editable)
                    ToolButton(onClick = { model.attempt { model.service().deviceSettings.display(height, distance) } }, enabled = editable) { Text(K("应用画面位置", "화면 위치 적용")) }
                }
            }
            settings.deviceInt("autoLockTime")?.let { current ->
                var value by remember(current) { mutableIntStateOf(current) }
                SettingsSection(K("自动休眠", "자동 절전")) {
                    SettingsChoice(K("休眠时间", "절전 시간"), value, listOf(5, 10, 15, 25, 40, 60, 120).map { it to K("$it 秒", "${it}초") }, editable) { value = it }
                    ToolButton(onClick = { model.attempt { model.service().deviceSettings.autoLock(value) } },
                        enabled = editable && value in listOf(5, 10, 15, 25, 40, 60, 120)) { Text(K("应用休眠时间", "절전 시간 적용")) }
                }
            }
            settings.optJSONObject("wakeupConfig")?.let { wake ->
                val current = wake.deviceFlag("headupSwitch"); val currentAngle = wake.deviceInt("headupDegree"); val currentCrown = wake.deviceInt("crownSwitch")
                if (current != null && currentAngle != null && currentCrown != null) {
                    var enabled by remember(current) { mutableStateOf(current) }; var angle by remember(currentAngle) { mutableIntStateOf(currentAngle) }
                    var crown by remember(currentCrown) { mutableIntStateOf(currentCrown) }
                    SettingsSection(K("唤醒方式", "화면 켜기 방식")) {
                        SettingsToggle(K("抬头点亮屏幕", "고개를 들면 화면 켜기"), enabled, editable) { enabled = it }
                        Text(K("抬头角度 $angle°", "고개 드는 각도 $angle°")); Slider(angle.toFloat(), { angle = it.toInt() }, valueRange = 0f..90f, enabled = editable)
                        SettingsChoice(K("旋钮息屏动画", "다이얼 화면 끄기 애니메이션"), crown, listOf(0 to K("关闭", "끄기"), 1 to K("陀螺仪", "자이로"), 2 to K("戳一戳", "톡 치기"), 3 to K("弹珠", "구슬")), editable) { crown = it }
                        ToolButton(onClick = { model.attempt { model.service().deviceSettings.wakeup(enabled, angle, crown) } }, enabled = editable) { Text(K("应用唤醒设置", "화면 켜기 설정 적용")) }
                    }
                }
            }
            settings.optJSONObject("headGestures")?.let { head ->
                val enabledNow = head.deviceFlag("enabled"); val modeNow = head.deviceInt("mode")
                if (enabledNow != null && modeNow != null) {
                    var enabled by remember(enabledNow) { mutableStateOf(enabledNow) }; var mode by remember(modeNow) { mutableIntStateOf(modeNow) }
                    SettingsSection(K("头部控制", "헤드 제스처")) {
                        SettingsToggle(K("允许头控", "헤드 제스처 허용"), enabled, editable) { enabled = it }
                        SettingsChoice(K("设备模式", "기기 모드"), mode, listOf(0 to K("模式0", "모드 0"), 1 to K("模式1", "모드 1")), editable) { mode = it }
                        ToolButton(onClick = { model.attempt { model.service().deviceSettings.headGestures(enabled, mode) } }, enabled = editable) { Text(K("应用头控", "헤드 제스처 적용")) }
                    }
                }
            }
            settings.optJSONObject("crownConfig")?.let { crown ->
                val d = crown.deviceInt("direction"); val c = crown.deviceInt("double"); val l = crown.deviceInt("longPress")
                if (d != null && c != null && l != null) {
                    var direction by remember(d) { mutableIntStateOf(d) }; var double by remember(c) { mutableIntStateOf(c) }; var long by remember(l) { mutableIntStateOf(l) }
                    val choices = listOf(0 to K("助手", "어시스턴트"), 1 to K("首页", "홈"), 2 to K("勿扰", "방해 금지"), 3 to K("录音", "녹음"), 4 to K("字幕", "자막"), 5 to K("提词", "프롬프터"), 6 to K("全天智记", "종일 기록"), 7 to K("无", "없음"), 8 to K("待办", "할 일"), 9 to K("实时提示", "실시간 알림"))
                    SettingsSection(K("旋钮操作", "다이얼 조작")) {
                        SettingsChoice(K("方向", "방향"), direction, listOf(0 to K("方向0", "방향 0"), 1 to K("方向1", "방향 1")), editable) { direction = it }
                        SettingsChoice(K("双击", "두 번 누르기"), double, choices, editable) { double = it }
                        SettingsChoice(K("长按", "길게 누르기"), long, choices.filter { it.first != 6 }, editable) { long = it }
                        ToolButton(onClick = { model.attempt { model.service().deviceSettings.crown(direction, double, long) } }, enabled = editable) { Text(K("应用旋钮操作", "다이얼 조작 적용")) }
                    }
                }
            }
            settings.optJSONArray("supportedLanguages")?.let { languages ->
                val choices = (0 until languages.length()).map { languages.getString(it) }
                var language by remember(settings.optString("currentLang")) { mutableStateOf(settings.optString("currentLang")) }
                if (choices.isNotEmpty() && language.isNotBlank()) SettingsSection(L("系统语言", "System Language")) {
                    choices.forEach { option -> FilterChip(language == option, { language = option }, label = { Text(option) }, enabled = editable) }
                    ToolButton(onClick = { model.applyGlassesLanguage(language) }, enabled = editable) { Text(L("应用语言", "Apply Language")) }
                }
            }
            settings.optJSONObject("privacyConfig")?.let { privacy ->
                val labels = linkedMapOf("mic_switch" to K("眼镜麦克风", "안경 마이크"), "led_light" to K("指示灯", "표시등"), "led_auto_light" to K("指示灯自动亮度", "표시등 자동 밝기"), "log_switch" to K("设备日志", "기기 로그"))
                val values = remember(privacy.toString()) { mutableStateMapOf<String, Boolean>().apply { labels.keys.forEach { key -> privacy.deviceFlag(key)?.let { put(key, it) } } } }
                if (values.isNotEmpty()) SettingsSection(K("隐私与硬件", "개인정보 및 하드웨어")) {
                    labels.forEach { (key, label) -> values[key]?.let { SettingsToggle(label, it, editable) { values[key] = it } } }
                    ToolButton(onClick = { model.attempt { model.service().deviceSettings.privacy(values.toMap()) } }, enabled = editable) { Text(K("应用隐私设置", "개인정보 설정 적용")) }
                }
            }
            settings.optJSONObject("voiceAssistantConfig")?.deviceFlag("voiceWakeup")?.let { current ->
                var enabled by remember(current) { mutableStateOf(current) }
                val currentWakeWord = settings.optJSONObject("voiceAssistantConfig")?.deviceInt("wakeupWord")
                var wakeWord by remember(currentWakeWord) { mutableIntStateOf(currentWakeWord ?: 1) }
                SettingsSection(L("语音唤醒", "Voice Wake")) {
                    SettingsToggle(L("允许唤醒眼镜助手", "Allow Glasses Voice Wake"), enabled, editable) { enabled = it }
                    Note(L("此项修改眼镜唤醒开关；接听方式在“语音与提示词”中配置。", "Controls the glasses wake toggle; pickup behavior is configured under Voice & Prompts."))
                    ToolButton(onClick = { model.attempt { model.service().deviceSettings.voiceWake(enabled) } }, enabled = editable) { Text(L("应用语音唤醒", "Apply Voice Wake")) }
                    if (currentWakeWord != null) {
                        SettingsChoice(
                            L("唤醒词", "Wake Word"),
                            wakeWord,
                            listOf(1 to "小雷小雷", 2 to "OK RayNeo / Hey RayNeo"),
                            editable,
                        ) { wakeWord = it }
                        ToolButton(
                            onClick = { model.attempt { model.service().deviceSettings.wakeWord(wakeWord) } },
                            enabled = editable && wakeWord in 1..2,
                        ) { Text(L("应用唤醒词", "Apply Wake Word")) }
                    }
                }
            }
            val units = settings.optJSONObject("systemUnitsConfig")
            val currentTime = units?.deviceInt("time_format")
            val currentTemp = units?.deviceInt("temp_unit")
            val currentMeasure = units?.deviceInt("measurement")
            if (currentTime != null && currentTemp != null && currentMeasure != null) {
                var time by remember(currentTime) { mutableIntStateOf(currentTime) }
                var temperature by remember(currentTemp) { mutableIntStateOf(currentTemp) }
                var measurement by remember(currentMeasure) { mutableIntStateOf(currentMeasure) }
                SettingsSection(K("时间与单位", "시간 및 단위")) {
                    SettingsChoice(K("时间", "시간"), time, listOf(1 to K("24 小时制", "24시간제"), 2 to K("12 小时制", "12시간제")), editable) { time = it }
                    SettingsChoice(K("温度", "온도"), temperature, listOf(1 to K("摄氏度 °C", "섭씨 °C"), 2 to K("华氏度 °F", "화씨 °F")), editable) { temperature = it }
                    SettingsChoice(K("计量", "단위계"), measurement, listOf(1 to K("公制", "미터법"), 2 to K("英制", "야드파운드법")), editable) { measurement = it }
                    ToolButton(onClick = { model.attempt { model.service().deviceSettings.units(time, temperature, measurement) } },
                        enabled = editable && listOf(time, temperature, measurement).all { it in 1..2 }) { Text(K("应用时间与单位", "시간 및 단위 적용")) }
                    Note(K("日期格式沿用眼镜当前设置。", "날짜 형식은 안경의 현재 설정을 따릅니다."))
                }
            }
            if (settings.optJSONObject("voiceAssistantConfig") == null || units == null) {
                Note(K("语音唤醒与单位选项会在设备报告对应配置后出现。当前未报告的配置不使用默认值覆盖。", "음성 호출과 단위 옵션은 기기가 해당 설정을 알려 준 뒤에 나타납니다. 아직 알려 주지 않은 설정은 기본값으로 덮어쓰지 않습니다."))
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SettingsToggle(title: String, value: Boolean, enabled: Boolean, update: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f)); Switch(value, update, enabled = enabled)
    }
}

@Composable
private fun SettingsChoice(title: String, value: Int, choices: List<Pair<Int, String>>, enabled: Boolean, update: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        ToolOutlinedButton(onClick = { expanded = true }, enabled = enabled) {
            Text("$title${K("：", ": ")}${choices.firstOrNull { it.first == value }?.second ?: K("设备值 $value", "기기 값 $value")}")
        }
        DropdownMenu(expanded, { expanded = false }) {
            choices.forEach { (id, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { update(id); expanded = false }) }
        }
    }
}
