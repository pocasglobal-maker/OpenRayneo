// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun VoiceSettingsScreen(model: AppModel, actions: UiActions) {
    val drafts = model.formDrafts
    val voiceKeys = listOf("asrKey", "asrUrl", "asrModel", "nativeAutoAnswer", "audioChannel", "speakerThreshold", "selfVoiceAutoLearn", "memoryPrompt", "memoryAutoSummary", "answerClearSeconds")
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(K("语音与记忆配置", "음성 및 기억 설정"), style = MaterialTheme.typography.headlineSmall)
        Note(K("声音特征与说话人处理在本机运行，ASR与记录总结使用你配置的服务。回复、短提示和任务判断交给手机本机 Agent；密钥由Android Keystore加密保存。", "목소리 특징 분석과 화자 처리는 이 기기에서 실행되며, ASR과 기록 요약은 직접 설정한 서비스를 사용합니다. 답변, 짧은 안내, 작업 판단은 휴대폰의 로컬 에이전트가 맡고, 키는 Android Keystore로 암호화해 저장합니다."))
        SectionLabel(K("百炼ASR", "Bailian ASR"))
        VoiceField(model, "asrKey", "API Key", secret = true)
        VoiceField(model, "asrUrl", K("WSS地址", "WSS 주소"), "wss://dashscope.aliyuncs.com/api-ws/v1/inference")
        VoiceField(model, "asrModel", K("模型", "모델"), "qwen-audio-3.1-asr-flash-message")
        var auto by remember(model.config) { mutableStateOf(model.config.optBoolean("nativeAutoAnswer")) }
        Row { Checkbox(auto, { auto = it; drafts["nativeAutoAnswer"] = it.toString() }); Text(L("小雷小雷唤醒后自动接听", "Auto-answer after \"Hey RayNeo\" wake")) }
        Note(K("原生唤醒接听后接收音频，由ASR与说话人处理完成后交给本机 Agent。", "기본 호출로 응답한 뒤 오디오를 받아 ASR과 화자 처리를 마치고 로컬 에이전트에 전달합니다."))
        var autoMemory by remember(model.config) { mutableStateOf(model.config.optString("memoryAutoSummary", "true") != "false") }
        Row { Checkbox(autoMemory, { autoMemory = it; drafts["memoryAutoSummary"] = it.toString() }); Text(K("自动生成滚动、日终与记录结束总结", "롤링·하루 마감·기록 종료 요약 자동 생성")) }
        Note(K("全天智记与独立记录自动保存原始音频；声音登记仅保存声音特征。转写延迟时，先保存音频，恢复后补齐转写与说话人分析。", "종일 스마트 기록과 개별 기록은 원본 오디오를 자동 저장하고, 목소리 등록은 목소리 특징만 저장합니다. 받아쓰기가 지연되면 오디오를 먼저 저장하고, 복구 후 받아쓰기와 화자 분석을 보완합니다."))
        VoiceField(model, "answerClearSeconds", K("实时提示回答后清屏秒数；0保留", "실시간 안내 답변 후 화면 지우기(초), 0은 유지"), "0")
        SectionLabel(K("当前位置与天气", "현재 위치와 날씨"))
        Note(K("本机 Agent 可通过工具查询天气；定位工具需要位置权限。后台语音使用眼镜连接的前台服务。", "로컬 에이전트는 도구로 날씨를 조회할 수 있으며, 위치 도구에는 위치 권한이 필요합니다. 백그라운드 음성은 안경 연결 포그라운드 서비스를 사용합니다."))
        TextButton(onClick = actions.locationPermission) { Text(K("允许位置访问", "위치 접근 허용")) }
        SectionLabel(K("声道与识别判断", "채널 및 인식 판단"))
        Note(K("正常双通道同时处理：通道1默认本人，通道2独立识别；全天智记与其他单声道全量识别说话人。此选项仅用于主动登记，不改变记录策略。", "평소에는 두 채널을 동시에 처리합니다. 채널 1은 기본적으로 본인, 채널 2는 별도로 인식하며, 종일 스마트 기록과 기타 단일 채널은 모든 화자를 인식합니다. 이 옵션은 직접 등록할 때만 쓰이며 기록 정책은 바뀌지 않습니다."))
        VoiceField(model, "audioChannel", K("登记诊断声道：0/1通道一、2通道二", "등록 진단 채널: 0/1 채널 1, 2 채널 2"), "0")
        VoiceField(model, "speakerThreshold", K("声音匹配阈值（留空用默认）", "목소리 일치 임계값(비우면 기본값)"), SpeakerEngine.DEFAULT_THRESHOLD.toString())
        var autoLearn by remember(model.config) { mutableStateOf(model.config.optString(SelfVoiceLearning.KEY, "true") != "false") }
        Row { Checkbox(autoLearn, { autoLearn = it; drafts[SelfVoiceLearning.KEY] = it.toString() }); Text(L("“小雷小雷”唤醒轮自动更新我的声音", "Auto-update my voiceprint from \"Hey RayNeo\" wake rounds")) }
        Note(K("唤醒轮按策略默认是你；每轮结束后在手机本机提取声音。还没有档案时累计一致人声满10秒、3段后自动建档；已有档案后只收与档案相似度≥0.50的片段，最多保留10个自动样本，不替换手动登记样本。手机与Mac档案各自独立。下次开始收音生效。", "호출 라운드는 정책상 기본적으로 본인으로 간주하며, 라운드가 끝날 때마다 휴대폰에서 목소리를 추출합니다. 프로필이 없으면 일관된 음성이 10초, 3구간 이상 쌓일 때 자동으로 만들고, 프로필이 있으면 유사도 0.50 이상인 구간만 받아 자동 샘플을 최대 10개 보관하며 수동 등록 샘플은 바꾸지 않습니다. 휴대폰과 Mac 프로필은 서로 독립적입니다. 다음 녹음 시작부터 적용됩니다."))
        SectionLabel(K("记录总结", "기록 요약"))
        VoiceField(model, "modelUrl", K("总结模型服务地址", "요약 모델 서비스 주소"))
        VoiceField(model, "modelName", K("总结模型名称", "요약 모델 이름"))
        VoiceField(model, "modelKey", K("总结模型 API Key", "요약 모델 API Key"), secret = true)
        StructuredVoicePrompt(model, "memoryPrompt", K("记忆归属与整理", "기억 귀속 및 정리"), ConversationPrompts.memory)
        Note(K("此模型只用于应用内记录总结。原话、说话人和叙述对象分别保存；全部可获取转写长期保留。", "이 모델은 앱 내 기록 요약에만 사용됩니다. 원문, 화자, 서술 대상은 따로 저장되며, 가져올 수 있는 받아쓰기는 모두 장기 보관됩니다."))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        ToolButton(onClick = {
            val invalid = listOf("speakerThreshold")
                .firstOrNull { key -> val value = drafts[key].orEmpty(); value.isNotBlank() && value.toDoubleOrNull()?.let { it.isFinite() && it in 0.0..1.0 } != true }
            if (invalid != null) error = K("$invalid 需在0到1之间", "${invalid} 값은 0~1 사이여야 합니다")
            else if (drafts["audioChannel"].orEmpty().isNotBlank() && drafts["audioChannel"]?.toIntOrNull() !in 0..2) error = K("声道应为0、1或2", "채널은 0, 1, 2 중 하나여야 합니다")
            else if (drafts["answerClearSeconds"].orEmpty().isNotBlank() && drafts["answerClearSeconds"]?.toIntOrNull() !in 0..3600) error = K("清屏延时需为0到3600秒", "화면 지우기 지연은 0~3600초여야 합니다")
            else { error = null; model.saveConfig((voiceKeys + listOf("modelUrl", "modelName", "modelKey")).associateWith { drafts[it].orEmpty() }) }
        }, modifier = Modifier.fillMaxWidth()) { Text(K("保存语音配置", "음성 설정 저장")) }
    }
}

@Composable
private fun VoiceField(model: AppModel, key: String, label: String, fallback: String = "", secret: Boolean = false) {
    val value = model.formDrafts[key].orEmpty()
    if (secret) OutlinedTextField(value, { model.formDrafts[key] = it }, Modifier.fillMaxWidth(), label = { Text(label) },
        visualTransformation = PasswordVisualTransformation(), singleLine = true)
    else OutlinedTextField(value, { model.formDrafts[key] = it }, Modifier.fillMaxWidth(), label = { Text(label) }, placeholder = { Text(fallback) }, singleLine = true)
}

@Composable
private fun StructuredVoicePrompt(model: AppModel, key: String, title: String, fallback: String) {
    val raw = model.formDrafts[key].orEmpty()
    var expanded by remember { mutableStateOf(false) }
    val initial = remember(key, model.config) {
        if (raw.trim().startsWith("{")) JSONObject(raw) else JSONObject().put("objective", raw.ifBlank { fallback }).put("rules", JSONArray())
    }
    var role by remember(initial) { mutableStateOf(initial.optString("role")) }
    var objective by remember(initial) { mutableStateOf(initial.optString("objective")) }
    var rules by remember(initial) { mutableStateOf(initial.optJSONArray("rules")?.let { a -> (0 until a.length()).joinToString("\n") { a.getString(it) } }.orEmpty()) }
    fun update() {
        model.formDrafts[key] = JSONObject().put("role", role).put("objective", objective)
            .put("rules", JSONArray(rules.lines().map { it.trim() }.filter { it.isNotEmpty() })).toString()
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = { expanded = !expanded }) { Text(title + if (expanded) K(" · 收起", " · 접기") else K(" · 编辑", " · 편집")) }
            if (expanded) {
                TextButton(onClick = { role = ""; objective = fallback; rules = ""; update() }) { Text(K("恢复本版默认提示词", "이 버전의 기본 프롬프트로 복원")) }
                OutlinedTextField(role, { role = it; update() }, Modifier.fillMaxWidth(), label = { Text(K("角色", "역할")) })
                OutlinedTextField(objective, { objective = it; update() }, Modifier.fillMaxWidth(), label = { Text(K("目标", "목표")) }, minLines = 3)
                OutlinedTextField(rules, { rules = it; update() }, Modifier.fillMaxWidth(), label = { Text(K("规则，每行一条", "규칙(한 줄에 하나)")) }, minLines = 3)
            }
        }
    }
}

@Composable
internal fun VoiceProfilesScreen(model: AppModel) {
    val state = model.state.conversation
    val self = state.people.firstOrNull { it.self }
    var rename by remember { mutableStateOf<VoicePerson?>(null) }
    var merge by remember { mutableStateOf<VoicePerson?>(null) }
    var history by remember { mutableStateOf<VoicePerson?>(null) }
    var split by remember { mutableStateOf<VoicePerson?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(K("声音与人物", "목소리와 인물"), style = MaterialTheme.typography.headlineSmall)
        Note(K("清晰声音会自动建立未命名人物档案，跨记录尝试关联。可命名、合并、拆分或选择历史发言纠正；声音特征只存手机。登记本人时请独自说三四句，每句后稍作停顿。", "선명한 목소리는 이름 없는 인물 프로필로 자동 생성되며, 여러 기록에 걸쳐 연결을 시도합니다. 이름 지정, 병합, 분리하거나 과거 발언을 골라 수정할 수 있으며, 목소리 특징은 휴대폰에만 저장됩니다. 본인을 등록할 때는 혼자서 서너 문장을 말하고 문장마다 잠시 멈춰 주세요."))
        if (state.running && state.mode == ConversationMode.ENROLL) {
            var confirmed by remember { mutableStateOf(false) }
            Text(K("人声${state.enrollmentTotalSeconds.toInt()}秒 · 一致样本${state.enrollmentSeconds.toInt()}秒 · 接收音频${state.decodedSeconds.toInt()}秒", "음성 ${state.enrollmentTotalSeconds.toInt()}초 · 일치 샘플 ${state.enrollmentSeconds.toInt()}초 · 수신 오디오 ${state.decodedSeconds.toInt()}초"))
            if (state.enrollmentCanConfirm && !state.enrollmentReady) {
                Note(K("模型对样本一致性有疑问。确认全程只有你说话时，可手动标注这些样本；有其他人说话时请重新录制。", "모델이 샘플 일관성을 확신하지 못합니다. 처음부터 끝까지 본인만 말했다면 이 샘플을 직접 표시할 수 있고, 다른 사람이 말했다면 다시 녹음해 주세요."))
                Row { Checkbox(confirmed, { confirmed = it }); Text(K("我确认这些人声全部由本人说出", "이 음성은 모두 본인이 말한 것임을 확인합니다")) }
            }
            ToolButton(onClick = { model.service().conversations.saveEnrollment(self?.name ?: "我", true, self?.contactUri, confirmAllSamples = confirmed) }, enabled = !state.stopping && (state.enrollmentReady || state.enrollmentCanConfirm && confirmed)) { Text(K("保存我的声音", "내 목소리 저장")) }
            TextButton(onClick = { model.service().conversations.stop() }) { Text(K("停止登记", "등록 중지")) }
        } else ToolButton(onClick = { model.attempt { model.service().startConversation(ConversationMode.ENROLL, ConversationSource.REALTIME, self) } },
            enabled = !state.running && state.modelReady && model.state.glasses.link.phase == LinkPhase.FULL) { Text(if (self?.references?.isNotEmpty() == true) K("重新登记我的声音", "내 목소리 다시 등록") else K("登记我的声音", "내 목소리 등록")) }
        Note(state.status)
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.people.filter { it.mergedInto == null }.forEach { person ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(person.name + if (person.self) K(" · 我", " · 나") else "", style = MaterialTheme.typography.titleMedium)
                    if (person.unnamed) Note(K("自动建立 · 待命名", "자동 생성 · 이름 지정 필요"))
                    Note(when {
                        person.references.isEmpty() && person.autoPending.isEmpty() -> K("未登记声音", "등록된 목소리 없음")
                        else -> listOfNotNull(K("手动${person.samples.size}个", "수동 ${person.samples.size}개"),
                            if (person.self || person.autoSamples.isNotEmpty()) K("自动${person.autoSamples.size}个", "자동 ${person.autoSamples.size}개") + (person.autoSamples.maxOfOrNull { it.at }
                                ?.let { "（" + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(it)) + "）" } ?: "") else null,
                            person.autoPending.sumOf { it.seconds.toDouble() }.takeIf { it > 0 }?.let { K("待建档${it.toInt()}秒", "프로필 대기 ${it.toInt()}초") }).joinToString(" · ", postfix = K("声音样本", " 목소리 샘플"))
                    })
                    if (person.contactUri != null) Note(K("已关联选定联系人", "선택한 연락처와 연결됨"))
                    Row {
                        TextButton(onClick = { rename = person }) { Text(K("命名", "이름 지정")) }
                        TextButton(onClick = { merge = person }, enabled = state.people.count { it.mergedInto == null } > 1) { Text(K("合并", "병합")) }
                        TextButton(onClick = { split = person }) { Text(K("拆分", "분리")) }
                    }
                    TextButton(onClick = { history = person }) { Text(K("选择历史发言更正", "과거 발언 골라 수정")) }
                    if (person.autoSamples.isNotEmpty() || person.autoPending.isNotEmpty()) TextButton(onClick = { model.service().conversations.clearAutoSamples(person.id) }) { Text(K("清除自动样本", "자동 샘플 지우기")) }
                    if (person.references.isNotEmpty() || person.autoPending.isNotEmpty()) TextButton(onClick = { model.service().conversations.removeVoice(person.id) }) { Text(K("移除声音，保留人物记录", "목소리 삭제(인물 기록 유지)")) }
                }
            }
        }
    }
    rename?.let { person ->
        var name by remember(person.id) { mutableStateOf(person.name) }
        AlertDialog(onDismissRequest = { rename = null }, title = { Text(K("人物命名", "인물 이름 지정")) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(K("人物名称", "인물 이름")) }, singleLine = true)
                Note(K("更新此人物的名称和关联显示，相关总结及 Agent 结果将标记需刷新。", "이 인물의 이름과 연결 표시를 업데이트합니다. 관련 요약과 에이전트 결과는 새로고침 필요로 표시됩니다."))
            }
        }, confirmButton = { TextButton(onClick = { model.attempt { model.service().conversations.renamePerson(person.id, name.trim()) }; rename = null }, enabled = name.isNotBlank()) { Text(K("保存名称", "이름 저장")) } },
            dismissButton = { TextButton(onClick = { rename = null }) { Text(K("取消", "취소")) } })
    }
    merge?.let { PersonMergeDialog(model, it) { merge = null } }
    history?.let { HistoricalSpeakerDialog(model, it.id, dismiss = { history = null }) }
    split?.let { HistoricalSpeakerDialog(model, it.id, split = true, dismiss = { split = null }) }
}

@Composable
private fun PersonMergeDialog(model: AppModel, initial: VoicePerson, dismiss: () -> Unit) {
    val state = model.state.conversation
    val people = state.people.filter { it.mergedInto == null }
    var sourceIds by remember { mutableStateOf(setOf(initial.id)) }
    var targetId by remember { mutableStateOf<String?>(null) }
    var recordIds by remember { mutableStateOf(emptySet<String>()) }
    val records = state.records.filter { record -> record.segments.any { it.personId in sourceIds } }
    val validRecords = records.filter { it.id in recordIds }
    val affected = validRecords.sumOf { record -> record.segments.count { it.personId in sourceIds } }
    AlertDialog(onDismissRequest = dismiss, title = { Text(K("合并人物档案", "인물 프로필 병합")) }, text = {
        Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(K("要合并的档案", "병합할 프로필"), style = MaterialTheme.typography.titleSmall)
            people.filter { it.id != targetId }.forEach { person ->
                Row(Modifier.fillMaxWidth()) {
                    Checkbox(person.id in sourceIds, { checked -> sourceIds = if (checked) sourceIds + person.id else sourceIds - person.id })
                    Text(person.name, Modifier.padding(top = 12.dp))
                }
            }
            Text(K("合并到", "병합 대상"), style = MaterialTheme.typography.titleSmall)
            people.filter { it.id !in sourceIds }.forEach { person ->
                Row(Modifier.fillMaxWidth().clickable { targetId = person.id }) {
                    RadioButton(targetId == person.id, { targetId = person.id }); Text(person.name, Modifier.padding(top = 12.dp))
                }
            }
            Text(K("历史归属的修改范围", "과거 귀속 수정 범위"), style = MaterialTheme.typography.titleSmall)
            records.forEach { record ->
                Row(Modifier.fillMaxWidth()) {
                    Checkbox(record.id in recordIds, { checked -> recordIds = if (checked) recordIds + record.id else recordIds - record.id })
                    Column(Modifier.weight(1f).padding(top = 8.dp)) {
                        Text(record.title)
                        Note(java.text.SimpleDateFormat(K("M月d日 HH:mm", "M월 d일 HH:mm"), java.util.Locale.CHINA).format(java.util.Date(record.createdAt)))
                    }
                }
            }
            Note(K("将合并 ${sourceIds.size} 份声音档案，并更正已选 ${validRecords.size} 条记录、$affected 段发言。相关总结和 Agent 结果将标记需刷新。未选历史原话保留当前归属。", "목소리 프로필 ${sourceIds.size}개를 병합하고, 선택한 기록 ${validRecords.size}개의 발언 ${affected}개를 수정합니다. 관련 요약과 에이전트 결과는 새로고침 필요로 표시됩니다. 선택하지 않은 과거 원문은 현재 귀속을 유지합니다."))
        }
    }, confirmButton = { TextButton(onClick = {
        model.attempt { model.service().conversations.mergePeople(sourceIds, requireNotNull(targetId), validRecords.map { it.id }.toSet()) }
        dismiss()
    }, enabled = sourceIds.isNotEmpty() && targetId != null && targetId !in sourceIds) { Text(K("确认合并", "병합 확인")) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(K("取消", "취소")) } })
}
