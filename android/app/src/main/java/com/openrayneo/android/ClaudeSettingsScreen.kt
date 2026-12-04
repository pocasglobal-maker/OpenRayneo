// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/** Claude (Anthropic API) key, model, which assistant answers, and live caption translation. */
@Composable
internal fun ClaudeSettingsScreen(model: AppModel) {
    val drafts = model.formDrafts
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Claude", style = MaterialTheme.typography.headlineSmall)
        Note(K("Claude 可回答眼镜语音提问与助手页的输入，整理记录总结与记忆，并把实时提示中的语音翻译成字幕。语音转文字仍使用百炼 ASR。",
            "Claude가 안경 음성 질문과 어시스턴트 화면의 질문에 답하고, 기록 요약과 기억을 정리하고, 실시간 안내의 말을 번역 자막으로 보여 줍니다. 음성을 글자로 바꾸는 일은 계속 '음성 및 요약'의 Bailian ASR이 맡습니다."))

        SectionLabel("API Key")
        OutlinedTextField(drafts[ClaudeSettings.KEY].orEmpty(), { drafts[ClaudeSettings.KEY] = it }, Modifier.fillMaxWidth(),
            label = { Text("Claude API Key (sk-ant-…)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
        Note(K("在 Claude Console 创建 API Key。它与 claude.ai 订阅分开计费，按使用量付费。密钥由 Android Keystore 加密保存。",
            "Claude Console에서 API 키를 만드세요. claude.ai 구독과는 별도로, 쓴 만큼 요금이 나갑니다. 키는 Android Keystore로 암호화해 저장합니다."))
        TextButton(onClick = { uri.openUri("https://platform.claude.com/settings/keys") }) { Text(K("打开 Claude Console", "Claude Console 열기")) }

        SectionLabel(K("模型", "모델"))
        OutlinedTextField(drafts[ClaudeSettings.MODEL].orEmpty(), { drafts[ClaudeSettings.MODEL] = it }, Modifier.fillMaxWidth(),
            label = { Text(K("模型名称（留空使用默认）", "모델 이름(비우면 기본값)")) }, placeholder = { Text(ClaudeClient.DEFAULT_MODEL) }, singleLine = true)
        Note(K("若模型拒绝某个请求，服务器会自动改用备用模型回答。", "모델이 어떤 요청을 거절하면 서버가 자동으로 대체 모델로 다시 답합니다."))

        SectionLabel(K("谁来回答", "누가 답할까요"))
        val provider = drafts[ClaudeSettings.PROVIDER].orEmpty().ifBlank { "claude" }
        Choice(provider == "claude", K("Claude（推荐）", "Claude (기본)")) { drafts[ClaudeSettings.PROVIDER] = "claude" }
        Choice(provider == "agent", K("原有本机 Agent（DSH Go）", "기존 로컬 에이전트 (DSH Go)")) { drafts[ClaudeSettings.PROVIDER] = "agent" }
        Note(K("电脑 Codex 仍可在助手页单独使用。", "컴퓨터 Codex는 어시스턴트 화면에서 따로 계속 쓸 수 있습니다."))

        SectionLabel(K("实时翻译字幕", "실시간 번역 자막"))
        val target = drafts[ClaudeSettings.TRANSLATE].orEmpty()
        listOf("" to K("关闭", "끄기"), "Korean" to "한국어", "English" to "English", "Japanese" to "日本語", "Chinese" to "中文")
            .forEach { (value, label) -> Choice(target == value, label) { drafts[ClaudeSettings.TRANSLATE] = value } }
        Note(K("开启后，实时提示中每句话会在眼镜上显示原文与译文。每句都会调用一次 Claude。",
            "켜면 실시간 안내 중 들리는 문장마다 안경에 원문과 번역을 함께 보여 줍니다. 문장마다 Claude를 한 번씩 호출합니다."))

        ToolButton(onClick = { model.saveConfig(ClaudeSettings.keys.associateWith { drafts[it].orEmpty() }) }, modifier = Modifier.fillMaxWidth()) {
            Text(K("保存 Claude 设置", "Claude 설정 저장"))
        }
    }
}

@Composable
private fun Choice(selected: Boolean, label: String, select: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, onClick = select), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = select)
        Text(label)
    }
}
