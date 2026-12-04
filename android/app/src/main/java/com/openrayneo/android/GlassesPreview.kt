// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Renders the logical cells from the exact payload, without generating a second arrow or road
 * label.
 */
@Composable
internal fun NavigationGrid(frame: String, modifier: Modifier = Modifier) {
    val glyph = tokens.hudForeground
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }
    Canvas(
        modifier.fillMaxWidth().aspectRatio(20f / 7f).semantics {
            contentDescription =
                K("眼镜导航布局，20 列 5 行。", "안경 길안내 화면, 20열 5행. ") + frame.replace('█', ' ').replace('　', ' ').trim()
        }
    ) {
        val cellWidth = size.width / 20
        val cellHeight = size.height / 5
        paint.color = glyph.toArgb()
        paint.textSize = cellWidth * .95f
        val baselineOffset = -(paint.ascent() + paint.descent()) / 2
        frame.split('\n').forEachIndexed { row, text ->
            text.forEachIndexed { column, character ->
                if (character == '█') {
                    drawRect(
                        glyph,
                        Offset(column * cellWidth, row * cellHeight),
                        Size(cellWidth, cellHeight),
                    )
                } else if (character != '　' && character != ' ') {
                    drawContext.canvas.nativeCanvas.drawText(
                        character.toString(),
                        (column + .5f) * cellWidth,
                        (row + .5f) * cellHeight + baselineOffset,
                        paint,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GridPreview(frame: String, label: String) {
    Surface(
        color = tokens.hudBackground,
        contentColor = tokens.hudForeground,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, tokens.hudBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            LensHeader(label, live = false)
            NavigationGrid(frame)
        }
    }
}

@Composable
internal fun GlassesOutputPreview(state: GlassesState) {
    val session = state.session
    val content = session?.writtenContent
    val available =
        state.link.phase == LinkPhase.FULL &&
            state.ownership == DisplayOwnership.APP &&
            content != null
    val title =
        when {
            state.ownership == DisplayOwnership.YIELDED -> K("已让出显示", "화면 양보함")
            state.link.phase != LinkPhase.FULL -> K("尚未同步到眼镜", "아직 안경에 동기화되지 않음")
            session == null -> K("未开启应用显示", "앱 화면 표시 꺼짐")
            session.phase == PagePhase.CLOSING ->
                if (state.intent == DisplayIntent.Idle) K("正在关闭画面", "화면 닫는 중") else K("正在切换画面", "화면 전환 중")
            content == null -> K("等待首个画面写出", "첫 화면 전송 대기 중")
            session.content != content -> K("正在更新 · 下方为上次写出内容", "업데이트 중 · 아래는 마지막으로 보낸 내용")
            session.mode == PageMode.NAVIGATION -> K("导航 · 已写出内容", "길안내 · 보낸 내용")
            else -> K("实时提示 · 已写出内容", "실시간 알림 · 보낸 내용")
        }
    Surface(
        color = tokens.hudBackground,
        contentColor = tokens.hudForeground,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, tokens.hudBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LensHeader(title, live = available)
            if (available) {
                if (session.mode == PageMode.NAVIGATION) NavigationGrid(content.text)
                else
                    Column(
                        Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(content.text, style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider(color = tokens.hudDivider)
                        Text(content.answer.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                    }
            } else {
                Text(
                    when {
                        state.ownership == DisplayOwnership.YIELDED -> K("眼镜当前页面由设备控制，手机无法读取。", "지금 안경 화면은 기기가 제어하고 있어 휴대폰에서 읽을 수 없습니다.")
                        state.link.phase != LinkPhase.FULL -> K("完整连接后，显示本次会话写出的内容。", "완전히 연결되면 이번 세션에서 보낸 내용이 표시됩니다.")
                        session != null -> state.displayDescription
                        else -> K("选择导航或打开实时提示。", "길안내를 선택하거나 실시간 알림을 켜세요.")
                    },
                    Modifier.padding(vertical = 18.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.hudSecondaryForeground,
                )
            }
        }
    }
    Note(K("发送记录预览，非实时屏幕截图。", "전송 기록 미리보기이며 실시간 화면 캡처가 아닙니다."), Modifier.padding(start = 4.dp, top = 8.dp))
}

@Composable
private fun LensHeader(text: String, live: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(6.dp)
                .background(if (live) tokens.hudForeground else tokens.hudIndicatorInactive, CircleShape)
        )
        Text(
            text,
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
            color = tokens.hudDescriptionForeground,
        )
    }
}
