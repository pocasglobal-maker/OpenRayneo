// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions

@Composable
internal fun AgentServerScreen(model: AppModel, requestBluetoothPermission: () -> Unit) {
    val context = LocalContext.current
    val state = model.state.agentServer
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(K("DSH Go 与外部 Agent", "DSH Go와 외부 에이전트"), style = MaterialTheme.typography.headlineSmall)
        Note(K("助手聊天和语音输入统一交给本机 Agent。DSH Go 插件负责回复、短提示和任务策略，工具审批与手机操控继续在 DSH Go 中处理，最终回复回到 OpenRayneo 和眼镜。", "어시스턴트 채팅과 음성 입력은 모두 로컬 에이전트가 처리해요. DSH Go 플러그인이 답변, 짧은 알림, 작업 정책을 맡고, 도구 승인과 휴대폰 조작은 DSH Go에서 계속 처리되며, 최종 답변은 OpenRayneo와 안경으로 돌아와요."))
        Note(K("手机持有眼镜蓝牙连接，外部Agent通过此入口调用设备工具。默认关闭；启用后，持有令牌的本机程序可读取记录、修改眼镜内容。", "휴대폰이 안경의 블루투스 연결을 유지하고, 외부 에이전트는 이 입구를 통해 기기 도구를 호출해요. 기본값은 꺼짐이며, 켜면 토큰을 가진 이 기기의 프로그램이 기록을 읽고 안경 내용을 바꿀 수 있어요."))
        Note(state.notice)
        var port by remember(model.config.optString("localAgentPort")) { mutableStateOf(model.config.optString("localAgentPort", "8766")) }
        if (!state.enabled) {
            OutlinedTextField(port, { port = it.filter(Char::isDigit) }, label = { Text(K("本机端口", "로컬 포트")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            TextButton(onClick = { model.saveConfig(mapOf("localAgentPort" to port)) }, enabled = port.toIntOrNull() in 1024..65535) { Text(K("保存端口", "포트 저장")) }
        }
        if (!model.bluetoothAllowed) {
            Note(K("后台设备服务需要 Android 的附近设备权限；此按钮只申请权限，不扫描或连接眼镜。", "백그라운드 기기 서비스에는 Android의 근처 기기 권한이 필요해요. 이 버튼은 권한만 요청하고, 안경을 검색하거나 연결하지 않아요."))
            ToolButton(onClick = requestBluetoothPermission) { Text(K("授予附近设备权限", "근처 기기 권한 허용")) }
        } else ToolButton(onClick = { model.attempt { model.service().enableAgentServer(!state.enabled) } }) { Text(if (state.enabled) K("关闭Agent入口", "에이전트 입구 끄기") else K("启用本机Agent入口", "로컬 에이전트 입구 켜기")) }
        if (state.enabled) {
            Text("http://127.0.0.1:${state.port}")
            ToolOutlinedButton(onClick = { model.attempt {
                val token = model.service().agentServer.tokenForUser()
                context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("OpenRayneo Agent", "http://127.0.0.1:${state.port}\nAuthorization: Bearer $token"))
                model.notice = K("地址与令牌已复制", "주소와 토큰을 복사했어요")
            } }) { Text(K("复制地址与访问令牌", "주소와 액세스 토큰 복사")) }
            TextButton(onClick = { model.attempt { model.service().agentServer.rotate() } }) { Text(K("重置令牌，使旧令牌失效", "토큰 재설정(이전 토큰 무효화)")) }
            Note(K("DSH Go：安装 openrayneo-dsh 插件，先在这里复制地址与访问令牌，再去 DSH 聊天页点“连接眼镜”，允许读取剪贴板以保存凭据。自定义端口需先修改插件的 Service URL。保持两款应用的后台运行权限。", "DSH Go: openrayneo-dsh 플러그인을 설치하고, 여기서 주소와 액세스 토큰을 복사한 뒤 DSH 채팅 화면에서 ‘안경 연결’을 누르고 클립보드 읽기를 허용해 자격 증명을 저장하세요. 포트를 바꿨다면 먼저 플러그인의 Service URL을 수정하세요. 두 앱 모두 백그라운드 실행 권한을 유지하세요."))
            Note(K("电脑经USB访问：adb forward tcp:8766 tcp:${state.port}。随后请求电脑127.0.0.1:8766。服务仅监听手机本机地址，不直接开放到局域网。", "컴퓨터에서 USB로 접근: adb forward tcp:8766 tcp:${state.port} 실행 후 컴퓨터의 127.0.0.1:8766으로 요청하세요. 서비스는 휴대폰 내부 주소에서만 수신하며 로컬 네트워크에 직접 열리지 않아요."))
            Note(K("本机 Agent 可查询记录、调用眼镜工具、领取任务并回传回复。记录同步使用下面的独立入口。", "로컬 에이전트는 기록 조회, 안경 도구 호출, 작업 수령과 답변 회신을 할 수 있어요. 기록 동기화는 아래의 별도 입구를 사용해요."))
        }
        HorizontalDivider()
        SectionLabel(K("手机与电脑相遇同步", "휴대폰과 컴퓨터 동기화"))
        Note(K("同网或USB转发时，电脑补齐记录、转写、人物和总结；分析与笔记回到手机。原始音频按需取得。离线期间各端保留资料与待同步变更。", "같은 네트워크이거나 USB 포워딩 중이면 컴퓨터가 기록, 받아쓰기, 인물, 요약을 보완하고, 분석과 메모는 휴대폰으로 돌아와요. 원본 오디오는 필요할 때 가져가요. 오프라인 동안에는 각 기기가 자료와 동기화 대기 변경 사항을 보관해요."))
        if (model.state.available) {
            val sync = model.service().recordSync
            val syncState = model.state.recordSync
            Note(syncState.notice)
            ToolButton(onClick = { model.attempt { if (syncState.enabled) sync.stop() else sync.start() } }) {
                Text(if (syncState.enabled) K("关闭记录同步", "기록 동기화 끄기") else K("启用记录同步", "기록 동기화 켜기"))
            }
            if (syncState.enabled) {
                val addresses = sync.addresses()
                addresses.forEach { Note(it) }
                if (addresses.isEmpty()) Note(K("当前没有局域网地址，可用USB转发连接。", "현재 로컬 네트워크 주소가 없어요. USB 포워딩으로 연결할 수 있어요."))
                ToolOutlinedButton(onClick = {
                    val address = addresses.firstOrNull() ?: "http://127.0.0.1:${syncState.port}"
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("OpenRayneo 记录同步", "$address\nAuthorization: Bearer ${sync.tokenForUser()}"))
                    model.notice = K("同步地址与独立令牌已复制", "동기화 주소와 전용 토큰을 복사했어요")
                }) { Text(K("复制同步地址与独立令牌", "동기화 주소와 전용 토큰 복사")) }
                TextButton(onClick = { model.attempt { sync.rotate() } }) { Text(K("重置同步令牌", "동기화 토큰 재설정")) }
                Note(K("在 Mac 的记录同步配置中填写地址与令牌。USB连接可运行 adb forward tcp:8767 tcp:${syncState.port}，Mac填写 http://127.0.0.1:8767。", "Mac의 기록 동기화 설정에 주소와 토큰을 입력하세요. USB 연결 시 adb forward tcp:8767 tcp:${syncState.port}를 실행하고 Mac에는 http://127.0.0.1:8767을 입력하세요."))
            }
        } else Note(K("设备服务准备后可启用记录同步。", "기기 서비스가 준비되면 기록 동기화를 켤 수 있어요."))
    }
}

@Composable
internal fun TeleprompterScreen(model: AppModel) {
    val state = model.state.teleprompter
    var selected by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var speed by remember { mutableIntStateOf(2) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(K("提词稿库", "프롬프터 원고함"), style = MaterialTheme.typography.headlineSmall)
        Note(K("稿件保存在手机，不使用官方云。发送时会停止当前显示与收音，再传输到眼镜。", "원고는 휴대폰에 저장되며 공식 클라우드를 쓰지 않아요. 보낼 때 현재 화면 표시와 녹음을 멈춘 뒤 안경으로 전송해요."))
        Note(state.notice)
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.active != null) Row {
            TextButton(onClick = { model.attempt { model.service().teleprompter.control(if (state.paused) "resume" else "pause") {} } }, enabled = !state.busy) { Text(if (state.paused) K("继续", "계속") else K("暂停", "일시정지")) }
            TextButton(onClick = { model.attempt { model.service().teleprompter.control("stop") {} } }, enabled = !state.busy) { Text(K("停止提词", "프롬프터 중지")) }
        }
        state.documents.forEach { document ->
            TextButton(onClick = { selected = document.getString("did"); title = document.getString("title"); text = document.getString("text") }) { Text(document.getString("title")) }
        }
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(K("稿件标题", "원고 제목")) })
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(K("正文", "본문")) }, minLines = 6, maxLines = 16)
        Text(K("滚动速度 $speed", "스크롤 속도 $speed"))
        Slider(speed.toFloat(), { speed = it.toInt() }, valueRange = 1f..10f, steps = 8)
        ToolOutlinedButton(onClick = { model.attempt { selected = model.service().teleprompter.save(title.trim(), text, selected ?: java.util.UUID.randomUUID().toString()); model.notice = K("稿件已保存在手机", "원고를 휴대폰에 저장했어요") } }, enabled = title.isNotBlank() && text.isNotBlank() && !state.busy) { Text(K("保存稿件", "원고 저장")) }
        ToolButton(onClick = { model.attempt { model.service().startTeleprompter(title.trim(), text, speed, selected) {} } },
            enabled = title.isNotBlank() && text.isNotBlank() && !state.busy && model.state.glasses.link.phase == LinkPhase.FULL) { Text(K("保存并在眼镜播放", "저장하고 안경에서 재생")) }
        TextButton(onClick = { selected = null; title = ""; text = "" }) { Text(K("新建稿件", "새 원고")) }
    }
}
