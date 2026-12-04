// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

@Composable
internal fun ConversationScreen(model: AppModel, actions: UiActions, open: (String) -> Unit) {
    val state = model.state.conversation
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var liveSpeaker by remember { mutableStateOf<SpeechSegment?>(null) }
    LaunchedEffect(state.activeRecord?.id) { liveSpeaker = null }
    var query by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var monthly by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val openAudio = state.records.any { it.audioPending }
    LaunchedEffect(state.running, openAudio) {
        now = System.currentTimeMillis()
        while (state.running || openAudio) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    val date = LocalDate.parse(dateText)
    val record = state.records.firstOrNull { it.id == selected }
    if (record != null) {
        ConversationDetail(model, record, actions) { selected = null }
        return
    }
    liveSpeaker?.let { segment -> state.activeRecord?.let { active ->
        SpeakerBindingDialog(model, active, segment, actions) { liveSpeaker = null }
    } }
    var source by rememberSaveable { mutableStateOf(ConversationSource.REALTIME) }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            ContentCard {
                Text(K("记录与记忆", "기록과 기억"), style = MaterialTheme.typography.headlineSmall)
                Note(K("全天智记以时间线和总结呈现，独立记录保留各自的起止时间与内容。本人、其他人及未知／混叠发言均保存；点击原话可更正人物归属。", "LifeLog는 타임라인과 요약으로 보여 주고, 개별 기록은 각각의 시작·종료 시간과 내용을 보존해요. 본인, 다른 사람, 알 수 없거나 겹친 발언도 모두 저장되며, 원문을 누르면 인물 지정을 고칠 수 있어요."))
                if (!state.running) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConversationSource.entries.forEach { option -> FilterChip(source == option, { source = option }, label = { Text(option.title) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolButton(onClick = { model.attempt { model.service().startConversation(ConversationMode.DAILY, source) } },
                            enabled = state.modelReady && model.state.glasses.link.phase == LinkPhase.FULL) { Text(K("开始日常", "일상 시작")) }
                        ToolOutlinedButton(onClick = { model.attempt { model.service().startConversation(ConversationMode.MEETING, source) } },
                            enabled = state.modelReady && model.state.glasses.link.phase == LinkPhase.FULL) { Text(K("开始会议", "회의 시작")) }
                    }
                } else {
                    Text(K("${state.mode.title} · ${state.source.title} · 已接收${state.decodedSeconds.toInt()}秒音频", "${state.mode.title} · ${state.source.title} · 오디오 ${state.decodedSeconds.toInt()}초 수신"))
                    ToolButton(onClick = { model.service().conversations.stop() }, enabled = !state.stopping) { Text(if (state.stopping) K("正在收尾…", "마무리 중…") else K("停止记录与收音", "기록 및 녹음 중지")) }
                }
                Note(state.status)
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (!state.modelReady) Note(K("本地声音模型正在准备；加载失败时请查看上方错误。", "로컬 음성 모델을 준비 중이에요. 로드에 실패하면 위의 오류를 확인하세요."))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { open("voice-settings") }) { Text(K("语音与总结", "음성과 요약")) }
                    TextButton(onClick = { open("voice-profiles") }) { Text(K("声音与人物", "목소리와 인물")) }
                }
            }
        }
        if (state.lastHint.isNotBlank()) item {
            ContentCard { Text(K("最近短提示", "최근 짧은 알림"), style = MaterialTheme.typography.titleMedium); Text(state.lastHint) }
        }
        if (state.running && state.segments.isNotEmpty()) {
            item { SectionLabel(K("当前对话", "현재 대화")) }
            items(state.segments.takeLast(12), key = { it.id }) { segment -> SpeechRow(segment, state.people, state.activeRecord) { liveSpeaker = segment } }
        }
        item {
            SectionLabel(K("记录日程", "기록 일정"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!monthly, { monthly = false }, label = { Text(K("按天", "일별")) })
                FilterChip(monthly, { monthly = true }, label = { Text(K("按月", "월별")) })
                TextButton(onClick = { dateText = LocalDate.now().toString() }) { Text(K("今天", "오늘")) }
            }
            Surface(Modifier.fillMaxWidth().padding(top = 10.dp), shape = MaterialTheme.shapes.large,
                color = tokens.cardBackground) {
                Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { dateText = (if (monthly) date.minusMonths(1) else date.minusDays(1)).toString() }) {
                        Icon(Icons.Outlined.ChevronLeft, K("上一${if (monthly) "月" else "天"}", if (monthly) "이전 달" else "이전 날"))
                    }
                    Text(if (monthly) K("${date.year}年${date.monthValue}月", "${date.year}년 ${date.monthValue}월") else K("${date.monthValue}月${date.dayOfMonth}日", "${date.monthValue}월 ${date.dayOfMonth}일"),
                        Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton(onClick = { dateText = (if (monthly) date.plusMonths(1) else date.plusDays(1)).toString() }) {
                        Icon(Icons.Outlined.ChevronRight, K("下一${if (monthly) "月" else "天"}", if (monthly) "다음 달" else "다음 날"))
                    }
                }
            }
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text(K("搜索本时段原话、人物或记忆", "이 기간의 원문, 인물, 기억 검색")) }, singleLine = true,
                shape = MaterialTheme.shapes.medium, leadingIcon = { Icon(Icons.Outlined.Search, null) })
        }
        val begin = (if (monthly) date.withDayOfMonth(1) else date).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val end = (if (monthly) date.withDayOfMonth(1).plusMonths(1) else date.plusDays(1)).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val matchingRecords = state.records.filter { row ->
                query.isBlank() || row.title.contains(query, true) || row.summary.contains(query, true) ||
                    row.segments.any { it.text.contains(query, true) || state.people.firstOrNull { p -> p.id == it.personId }?.name?.contains(query, true) == true } ||
                    row.memories.any { it.subject.contains(query, true) || it.text.contains(query, true) } ||
                    row.summaries.any { it.text.contains(query, true) }
        }
        val records = matchingRecords.filter { row ->
            row.createdAt < end && calendarRecordEnd(row, now) > begin
        }.sortedBy { it.createdAt }
        val recordsByDay = records.flatMap { row -> calendarRecordDays(row, begin, end, now).map { it to row } }
            .groupBy({ it.first }, { it.second })
        val summariesByDay = matchingRecords.flatMap { it.summaries }.filter { it.kind == "day_end" && it.day.isNotBlank() }
            .sortedBy { it.stale }.distinctBy { it.day to it.text }
            .map { LocalDate.parse(it.day) to it }
            .filter { (day, _) -> day >= localDate(begin) && day < localDate(end) }
            .groupBy({ it.first }, { it.second })
        val days = (recordsByDay.keys + summariesByDay.keys).sorted()
        if (days.isEmpty()) item { Note(K("这个时段还没有匹配的记录。可切换日期，或开始一条记录。", "이 기간에 일치하는 기록이 없어요. 날짜를 바꾸거나 새 기록을 시작하세요.")) }
        days.forEach { day ->
            val dayRecords = recordsByDay[day].orEmpty()
            val dayBegin = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val dayEnd = day.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            item(key = "day:$day") { SectionLabel(K("${day.monthValue}月${day.dayOfMonth}日 · ${dayRecords.size}条记录", "${day.monthValue}월 ${day.dayOfMonth}일 · 기록 ${dayRecords.size}개")) }
            summariesByDay[day].orEmpty().forEach { summary -> item {
                ContentCard { Text(K("日总结", "하루 요약"), style = MaterialTheme.typography.titleMedium); Text(summary.text); if (summary.stale) Note(K("关联内容有更正，等待刷新", "연결된 내용이 수정되어 새로 고침을 기다리는 중")) }
            } }
            dayRecords.groupBy { timePeriod(it.createdAt.coerceAtLeast(dayBegin)) }.forEach { (period, periodRecords) ->
                item(key = "period:$day:$period") { Note(period) }
                items(periodRecords, key = { "$day:${it.id}" }) { row ->
                    val daySegments = row.segments.filter { segment ->
                        row.timeOf(segment) < dayEnd && row.endTimeOf(segment) > dayBegin
                    }
                    OutlinedCard(Modifier.fillMaxWidth().clickable { selected = row.id }) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(row.title, style = MaterialTheme.typography.titleMedium)
                            Note(K("${row.source.title} · ${recordTime(row)} · 当天${daySegments.size}条原话", "${row.source.title} · ${recordTime(row)} · 당일 원문 ${daySegments.size}개"))
                            if (row.processingPending) Note(K("音频已保存，转写与说话人分析待补齐", "오디오가 저장되었고, 받아쓰기와 화자 분석은 나중에 채워져요"))
                            if (row.source == ConversationSource.ALWAYS_ON) daySegments.take(3).forEach { segment ->
                                Note("${SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(row.timeOf(segment)))} · ${segment.text}")
                            } else if (row.summary.isNotBlank()) Text(row.summary.take(160))
                            if (row.summaryStale) Note(K("归属有修改，摘要等待重新整理", "화자 지정이 바뀌어 요약을 다시 정리해야 해요"))
                            if (row.derived.any { it.stale }) Note(K("关联 Agent 结果需要刷新", "연결된 에이전트 결과를 새로 고쳐야 해요"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeechRow(segment: SpeechSegment, people: List<VoicePerson>, record: ConversationRecord? = null, action: (() -> Unit)? = null) {
    OutlinedCard(Modifier.fillMaxWidth().then(if (action != null) Modifier.clickable(onClick = action) else Modifier)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val name = people.firstOrNull { it.id == segment.personId }?.name ?: if (segment.speaker == "未知") K("未知说话人", "알 수 없는 화자") else K("说话人${segment.speaker}", "화자 ${segment.speaker}")
            val start = record?.timeOf(segment) ?: segment.timelineAt.takeIf { it > 0 }
            val end = record?.endTimeOf(segment) ?: segment.timelineEndAt.takeIf { it > 0 }
            val clock = SimpleDateFormat("HH:mm:ss", Locale.CHINA)
            val time = start?.let { clock.format(Date(it)) + (end?.let { until -> "–${clock.format(Date(until))}" } ?: "") } ?: formatOffset(segment.beginMS)
            Note((if (segment.timeBasis == "legacy-estimate") K("历史时间估计", "과거 시간 추정") else K("手机接收时间", "휴대폰 수신 시간")) + if (segment.processingMode == "backfill") K(" · 历史音频补齐", " · 과거 오디오 보완") else "")
            Note(K("通道${segment.sourceChannel} · ", "채널 ${segment.sourceChannel} · ") + (when (segment.identityBasis) { "channel1_default_self" -> K("通道1默认本人", "채널1 기본 본인"); "native_wake_self" -> K("唤醒默认本人", "호출 기본 본인"); "voiceprint" -> K("声纹匹配", "목소리 특징 일치"); "manual" -> K("人工更正", "직접 수정"); "mixed" -> K("混合识别", "혼합 인식"); else -> K("身份待识别", "신원 확인 대기") }))
            Note("$time · $name${if (segment.mixed) K(" · 重叠或混合", " · 겹침 또는 혼합") else if (!segment.stable) K(" · 暂定", " · 임시") else ""}")
            if (segment.candidates.isNotEmpty()) {
                Note(K("声纹候选 · ", "목소리 특징 후보 · ") + segment.candidates.joinToString(" · ") { match ->
                    "${people.firstOrNull { it.id == match.personId }?.name ?: K("已移除人物", "삭제된 인물")} ${"%.2f".format(match.score)}"
                })
            } else segment.matchScore?.let { Note(K("声音相似度 ${"%.2f".format(it)}", "목소리 유사도 ${"%.2f".format(it)}")) }
            if (segment.matchReason.isNotBlank()) Note(segment.matchReason)
            Text(segment.text)
        }
    }
}

@Composable
private fun ConversationDetail(model: AppModel, record: ConversationRecord, actions: UiActions, back: () -> Unit) {
    val state = model.state.conversation
    var speakerEdit by remember { mutableStateOf<SpeechSegment?>(null) }
    var memoryEdit by remember { mutableStateOf<AttributedMemory?>(null) }
    var filter by rememberSaveable(record.id) { mutableStateOf<String?>(null) }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TextButton(back) { Text(K("返回记录", "기록으로 돌아가기")) }
            Text(record.title, style = MaterialTheme.typography.headlineSmall)
            Note("${record.source.title} · ${recordTime(record)}")
            Note(if (record.source == ConversationSource.ALWAYS_ON) K("全天智记时间线与总结；点击原话可更正人物。", "LifeLog 타임라인과 요약이에요. 원문을 누르면 인물을 고칠 수 있어요.") else K("${record.mode.title} · 点击原话可更正说话人，点击记忆可更正叙述对象。", "${record.mode.title} · 원문을 누르면 화자를, 기억을 누르면 대상 인물을 고칠 수 있어요."))
            if (record.processingPending) Note(K("原始音频已保存，转写与说话人分析待补齐；完成后一起显示。", "원본 오디오가 저장되었어요. 받아쓰기와 화자 분석이 끝나면 함께 표시돼요."))
            ToolButton(onClick = { model.service().conversations.summarize(record.id) }, enabled = !state.summarizing && record.segments.isNotEmpty()) {
                Text(if (state.summarizing) K("正在整理…", "정리 중…") else K("整理摘要与记忆", "요약과 기억 정리"))
            }
            if (record.audioSamples > 0) {
                Note(K("已保存${record.audioSamples / 16000}秒${record.audioChannels}声道原始音频，在手机加密存储，电脑按需取得。", "${record.audioChannels}채널 원본 오디오 ${record.audioSamples / 16000}초가 휴대폰에 암호화되어 저장되었어요. 컴퓨터는 필요할 때 가져가요."))
                Row {
                    TextButton(onClick = { actions.exportRecording(record.id) }) { Text(K("导出WAV", "WAV 내보내기")) }
                    TextButton(onClick = { model.attempt { model.service().conversations.retranscribe(record.id) } }, enabled = !state.running) { Text(K("从原音频补齐缺失片段", "원본 오디오로 누락 구간 보완")) }
                }
            }
            if (record.summary.isNotBlank()) Text(record.summary)
            if (record.summaryStale) Note(K("内容有更新，请重新整理摘要。", "내용이 바뀌었어요. 요약을 다시 정리하세요."))
            record.summaries.filter { it.kind != "rolling" }.forEach { summary ->
                Text(if (summary.kind == "day_end") K("${summary.day.ifBlank { "日期未记录" }} 日总结", "${summary.day.ifBlank { "날짜 기록 없음" }} 하루 요약") else K("记录结束总结", "기록 종료 요약"), style = MaterialTheme.typography.titleSmall)
                Text(summary.text)
                if (summary.stale) Note(K("来源有更正，等待刷新", "출처가 수정되어 새로 고침을 기다리는 중"))
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        if (record.derived.isNotEmpty()) item { SectionLabel(K("关联的 Agent 分析与笔记", "연결된 에이전트 분석과 메모")) }
        items(record.derived, key = { "derived:${it.id}" }) { derived ->
            ContentCard {
                Text(when (derived.kind) { "analysis" -> K("分析", "분석"); "tags" -> K("标签", "태그"); else -> K("补充笔记", "추가 메모") }, style = MaterialTheme.typography.titleSmall)
                if (derived.text.isNotBlank()) Text(derived.text)
                if (derived.tags.isNotEmpty()) Note(derived.tags.joinToString(" · "))
                if (derived.stale) Note(K("来源有更正，需要由原 Agent 刷新", "출처가 수정되어 원래 에이전트가 새로 고쳐야 해요"))
            }
        }
        if (record.speakerSamples.isNotEmpty()) item {
            SectionLabel(K("已采集的声音 · 点击命名", "수집된 목소리 · 눌러서 이름 지정"))
            record.speakerSamples.forEach { (label, samples) ->
                val segment = record.segments.firstOrNull { it.speaker == label }
                    ?: SpeechSegment("voice:$label", 0, 0, K("本次会话已自动提取${samples.size}段声音特征", "이번 대화에서 목소리 특징 ${samples.size}개를 자동 추출했어요"), speaker = label, personId = record.speakerPeople[label])
                TextButton(onClick = { speakerEdit = segment }) {
                    Text(K("说话人$label · ${state.people.firstOrNull { it.id == segment.personId }?.name ?: "待标注"} · ${samples.size}段样本", "화자 $label · ${state.people.firstOrNull { it.id == segment.personId }?.name ?: "지정 대기"} · 샘플 ${samples.size}개"))
                }
            }
        }
        if (record.memories.isNotEmpty()) item { SectionLabel(K("有来源的记忆", "출처가 있는 기억")) }
        items(record.memories, key = { it.id }) { memory ->
            OutlinedCard(Modifier.fillMaxWidth().clickable { memoryEdit = memory }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${memory.subject} · ${memory.kind}", style = MaterialTheme.typography.titleSmall)
                    Text(memory.text)
                    memory.sourceIds.forEach { id -> record.segments.firstOrNull { it.id == id }?.let { source -> Note(K("原话：${source.text}", "원문: ${source.text}")) } }
                }
            }
        }
        item {
            SectionLabel(K("原话时间线", "원문 타임라인"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(filter == null, { filter = null }, label = { Text(K("全部", "전체")) })
                record.segments.map { it.speaker }.distinct().take(6).forEach { name ->
                    FilterChip(filter == name, { filter = name }, label = { Text(name) })
                }
            }
        }
        record.segments.filter { filter == null || it.speaker == filter }.groupBy { localDate(record.timeOf(it)) }.forEach { (day, segments) ->
            item(key = "timeline:$day") { SectionLabel(K("${day.monthValue}月${day.dayOfMonth}日", "${day.monthValue}월 ${day.dayOfMonth}일")) }
            items(segments, key = { it.id }) { segment ->
                SpeechRow(segment, state.people, record) { speakerEdit = segment }
            }
        }
    }
    speakerEdit?.let { segment -> SpeakerBindingDialog(model, record, segment, actions) { speakerEdit = null } }
    memoryEdit?.let { memory ->
        var subject by remember(memory.id) { mutableStateOf(memory.subject) }
        var text by remember(memory.id) { mutableStateOf(memory.text) }
        AlertDialog(onDismissRequest = { memoryEdit = null }, title = { Text(K("更正记忆归属", "기억 대상 수정")) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(subject, { subject = it }, label = { Text(K("这件事说的是谁", "누구에 대한 내용인가요")) })
                OutlinedTextField(text, { text = it }, label = { Text(K("记忆内容", "기억 내용")) })
                Note(K("说话人和原文来源保留；保存后需重新整理摘要。", "화자와 원문 출처는 유지돼요. 저장한 뒤 요약을 다시 정리해야 해요."))
            }
        }, confirmButton = { TextButton(onClick = {
            model.service().conversations.correctMemory(record.id, memory.id, subject.trim(), text.trim()); memoryEdit = null
        }, enabled = subject.isNotBlank() && text.isNotBlank()) { Text(K("保存更正", "수정 저장")) } }, dismissButton = { TextButton(onClick = { memoryEdit = null }) { Text(K("取消", "취소")) } })
    }
}

@Composable
private fun SpeakerBindingDialog(model: AppModel, record: ConversationRecord, segment: SpeechSegment, actions: UiActions, dismiss: () -> Unit) {
    val people = model.state.conversation.people
    var history by remember { mutableStateOf(false) }
    if (history) {
        HistoricalSpeakerDialog(model, segment.personId, record.id, segment.id, dismiss = dismiss)
        return
    }
    var personId by remember { mutableStateOf(segment.personId ?: record.speakerPeople[segment.speaker]) }
    var name by remember { mutableStateOf("") }
    var all by remember { mutableStateOf(segment.speaker != "未知") }
    var rememberVoice by remember { mutableStateOf(record.speakerSamples[segment.speaker]?.isNotEmpty() == true) }
    val picked = model.selectedContact
    LaunchedEffect(picked) { if (picked != null) { name = picked.name; personId = null } }
    AlertDialog(onDismissRequest = dismiss, title = { Text(K("说话人${segment.speaker}", "화자 ${segment.speaker}")) }, text = {
        Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Note(segment.text)
            TextButton(onClick = { history = true }) { Text(K("选择历史发言并批量更正", "과거 발언을 골라 한꺼번에 수정")) }
            Row { Checkbox(all, { all = it }, enabled = segment.speaker != "未知"); Text(K("应用到本次记录的同一说话人", "이번 기록의 같은 화자에게 적용")) }
            people.forEach { person ->
                Row(Modifier.fillMaxWidth().clickable { personId = person.id }) {
                    RadioButton(personId == person.id, { personId = person.id }); Text(person.name)
                }
            }
            OutlinedTextField(name, { name = it; personId = null }, label = { Text(K("或新建人物名称", "또는 새 인물 이름")) })
            TextButton(onClick = { model.selectedContact = null; actions.contact() }) { Text(K("从联系人选择", "연락처에서 선택")) }
            Row { Checkbox(rememberVoice, { rememberVoice = it }, enabled = all && record.speakerSamples[segment.speaker]?.isNotEmpty() == true)
                Text(K("记住这个声音，供下次识别", "이 목소리를 기억해 다음에 인식")) }
            Note(K("已自动采集${record.speakerSamples[segment.speaker].orEmpty().size}段声纹。勾选后，命名的声音将在下次会话参与匹配；关闭则只改本次标签。相似度是声音对比得分。", "목소리 특징(성문) ${record.speakerSamples[segment.speaker].orEmpty().size}개를 자동 수집했어요. 체크하면 이름 붙인 목소리가 다음 대화에서 매칭에 쓰이고, 끄면 이번 라벨만 바뀌어요. 유사도는 목소리 비교 점수예요."))
        }
    }, confirmButton = { TextButton(onClick = {
        val person = people.firstOrNull { it.id == personId } ?: VoicePerson(name = name.trim(), contactUri = picked?.uri)
        if (all) model.service().conversations.bind(record.id, segment.speaker, person, rememberVoice)
        else {
            model.service().conversations.correctSpeaker(record.id, setOf(segment.id), person.id, person)
        }
        model.selectedContact = null; dismiss()
    }, enabled = personId != null || name.isNotBlank()) { Text(K("保存", "저장")) } }, dismissButton = {
        TextButton(onClick = { model.selectedContact = null; dismiss() }) { Text(K("取消", "취소")) }
    })
}

private fun formatOffset(milliseconds: Long): String = "%02d:%02d".format(milliseconds / 60000, milliseconds / 1000 % 60)

private fun localDate(time: Long): LocalDate = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()
private fun calendarRecordEnd(record: ConversationRecord, now: Long): Long = record.endedAt
    ?: if (record.audioPending) now else record.segments.maxOfOrNull { record.endTimeOf(it) } ?: record.createdAt
private fun calendarRecordDays(record: ConversationRecord, begin: Long, end: Long, now: Long): List<LocalDate> {
    val start = record.createdAt.coerceAtLeast(begin)
    val until = calendarRecordEnd(record, now).coerceAtMost(end)
    if (until <= start) return emptyList()
    val lastDay = localDate(until - 1)
    return generateSequence(localDate(start)) { day -> day.plusDays(1).takeIf { it <= lastDay } }.toList()
}
private fun timePeriod(time: Long): String = when (Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).hour) {
    in 0..5 -> K("凌晨 00:00–06:00", "새벽 00:00–06:00")
    in 6..11 -> K("上午 06:00–12:00", "오전 06:00–12:00")
    in 12..17 -> K("下午 12:00–18:00", "오후 12:00–18:00")
    else -> K("晚间 18:00–24:00", "저녁 18:00–24:00")
}
private fun recordTime(record: ConversationRecord): String {
    val format = SimpleDateFormat(K("M月d日 HH:mm", "M월 d일 HH:mm"), Locale.CHINA)
    return format.format(Date(record.createdAt)) + " → " + (record.endedAt?.let { format.format(Date(it)) } ?: K("结束时间未记录", "종료 시간 기록 없음"))
}

/** Select exact historical turns before changing identity; original ASR and audio remain intact. */
@Composable
internal fun HistoricalSpeakerDialog(
    model: AppModel, personId: String?, initialRecordId: String? = null, initialSegmentId: String? = null,
    split: Boolean = false, dismiss: () -> Unit,
) {
    val state = model.state.conversation
    val rows = state.records.map { record -> record to record.segments.filter { segment ->
        if (personId != null) segment.personId == personId else initialRecordId == null || record.id == initialRecordId
    } }.filter { it.second.isNotEmpty() }.sortedByDescending { it.first.createdAt }
    val selection = remember(personId, initialRecordId, initialSegmentId, split) {
        mutableStateMapOf<String, Set<String>>().apply {
            if (initialRecordId != null && initialSegmentId != null) put(initialRecordId, setOf(initialSegmentId))
        }
    }
    var expanded by remember { mutableStateOf(setOfNotNull(initialRecordId)) }
    var targetId by remember { mutableStateOf(personId) }
    var name by remember { mutableStateOf("") }
    val selected = selection.filterValues { it.isNotEmpty() }
    val count = selected.values.sumOf { it.size }
    AlertDialog(onDismissRequest = dismiss, title = { Text(if (split) K("拆分人物的历史发言", "인물의 과거 발언 분리") else K("批量更正历史人物归属", "과거 발언의 인물 일괄 수정")) }, text = {
        Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Note(K("先选择记录或展开挑选发言。此次将修改 ${selected.size} 条记录、$count 段原话；相关总结和 Agent 结果将标记需刷新，原文与音频保留。", "기록을 선택하거나 펼쳐서 발언을 고르세요. 기록 ${selected.size}개, 원문 ${count}개가 수정돼요. 관련 요약과 에이전트 결과는 새로 고침 필요로 표시되고, 원문과 오디오는 유지돼요."))
            if (split) OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(K("拆分出的新人物名称", "분리할 새 인물 이름")) })
            else {
                Text(K("更正为", "수정할 인물"), style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth().clickable { targetId = null }) {
                    RadioButton(targetId == null, { targetId = null }); Text(K("未知说话人", "알 수 없는 화자"))
                }
                state.people.filter { it.mergedInto == null }.forEach { person ->
                    Row(Modifier.fillMaxWidth().clickable { targetId = person.id }) {
                        RadioButton(targetId == person.id, { targetId = person.id }); Text(person.name)
                    }
                }
            }
            HorizontalDivider()
            if (rows.isEmpty()) Note(K("没有可更正的关联发言。", "수정할 수 있는 관련 발언이 없어요."))
            rows.forEach { (record, turns) ->
                val ids = turns.map { it.id }.toSet()
                Row(Modifier.fillMaxWidth()) {
                    Checkbox(ids.isNotEmpty() && selection[record.id].orEmpty().containsAll(ids), { checked ->
                        selection[record.id] = if (checked) ids else emptySet()
                    })
                    Column(Modifier.weight(1f)) {
                        Text(record.title, style = MaterialTheme.typography.titleSmall)
                        Note(K("${recordTime(record)} · ${selection[record.id].orEmpty().size}/${turns.size}段", "${recordTime(record)} · ${selection[record.id].orEmpty().size}/${turns.size}개"))
                        TextButton(onClick = { expanded = if (record.id in expanded) expanded - record.id else expanded + record.id }) {
                            Text(if (record.id in expanded) K("收起发言", "발언 접기") else K("挑选发言", "발언 고르기"))
                        }
                    }
                }
                if (record.id in expanded) turns.forEach { turn ->
                    Row(Modifier.fillMaxWidth()) {
                        Checkbox(turn.id in selection[record.id].orEmpty(), { checked ->
                            val old = selection[record.id].orEmpty()
                            selection[record.id] = if (checked) old + turn.id else old - turn.id
                        })
                        Column(Modifier.weight(1f).padding(top = 10.dp)) { Note(formatOffset(turn.beginMS)); Text(turn.text) }
                    }
                }
                HorizontalDivider()
            }
        }
    }, confirmButton = { TextButton(onClick = {
        model.attempt {
            if (split) model.service().conversations.splitPerson(requireNotNull(personId), name.trim(), selected)
            else model.service().conversations.correctSpeakers(selected, targetId)
        }
        dismiss()
    }, enabled = count > 0 && (!split || name.isNotBlank())) { Text(K("确认${if (split) "拆分" else "更正"}$count 段", "${count}개 ${if (split) "분리" else "수정"} 확인")) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(K("取消", "취소")) } })
}
