// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Parses turn-by-turn notifications from Korean navigation apps (KakaoNavi, TMAP, NAVER Map)
 * and Google Maps (Korean or English UI) into the same [GaodeNotificationParser.Instruction]
 * the glasses grid already renders. Direction keys stay the parser's internal keys
 * ("左转", "右转", …) so [NavigationFrame.render] picks the same arrows.
 *
 * Notification wording differs between apps and versions, so matching is deliberately
 * phrase-based: a maneuver phrase plus a distance in the same line ("300m 앞 우회전",
 * "우회전 300m", "300 m 후 오른쪽으로 회전", "In 300 m, turn right").
 * Remaining-distance / ETA lines ("남은 거리 12km", "도착 예정") are never used as the
 * maneuver distance.
 */
internal object KoreanNavigationParser {
    private val actions: List<Pair<String, String>> =
        listOf(
            // Roundabouts and arrival first: they also contain turn words.
            "회전교차로" to "环岛",
            "로터리" to "环岛",
            "roundabout" to "环岛",
            "목적지에 도착" to "到达",
            "목적지 도착" to "到达",
            "목적지 부근" to "到达",
            "목적지입니다" to "到达",
            "목적지" to "到达",
            "경유지 도착" to "到达",
            "경유지" to "到达",
            "arrive at" to "到达",
            "destination" to "到达",
            // U-turns
            "유턴" to "掉头",
            "u턴" to "掉头",
            "p턴" to "掉头",
            "u-turn" to "掉头",
            "make a u" to "掉头",
            // Clock directions used by Korean apps
            "7시 방향" to "左后",
            "8시 방향" to "左后",
            "4시 방향" to "右后",
            "5시 방향" to "右后",
            "10시 방향" to "左前",
            "11시 방향" to "左前",
            "1시 방향" to "右前",
            "2시 방향" to "右前",
            "9시 방향" to "左转",
            "3시 방향" to "右转",
            "12시 방향" to "直行",
            // Keep lane, exits and ramps
            "왼쪽 차로" to "靠左",
            "좌측 차로" to "靠左",
            "왼쪽 차선" to "靠左",
            "좌측 차선" to "靠左",
            "오른쪽 차로" to "靠右",
            "우측 차로" to "靠右",
            "오른쪽 차선" to "靠右",
            "우측 차선" to "靠右",
            "왼쪽 출구" to "靠左",
            "좌측 출구" to "靠左",
            "오른쪽 출구" to "靠右",
            "우측 출구" to "靠右",
            "왼쪽 유지" to "靠左",
            "좌측 유지" to "靠左",
            "오른쪽 유지" to "靠右",
            "우측 유지" to "靠右",
            "keep left" to "靠左",
            "keep right" to "靠右",
            "take the exit on the left" to "靠左",
            "exit on the left" to "靠左",
            "take the exit" to "靠右",
            "take exit" to "靠右",
            "고속도로 출구" to "靠右",
            "진출로" to "靠右",
            "출구" to "靠右",
            "진출" to "靠右",
            "램프" to "靠右",
            // Slight turns
            "왼쪽 방향" to "左前",
            "좌측 방향" to "左前",
            "오른쪽 방향" to "右前",
            "우측 방향" to "右前",
            "slight left" to "左前",
            "slight right" to "右前",
            "sharp left" to "左后",
            "sharp right" to "右后",
            // Turns
            "좌회전" to "左转",
            "우회전" to "右转",
            "왼쪽으로 회전" to "左转",
            "오른쪽으로 회전" to "右转",
            "좌측으로 회전" to "左转",
            "우측으로 회전" to "右转",
            "왼쪽으로" to "左转",
            "오른쪽으로" to "右转",
            "turn left" to "左转",
            "turn right" to "右转",
            // Straight
            "직진" to "直行",
            "계속 진행" to "直行",
            "도로를 따라" to "直行",
            "continue" to "直行",
            "head " to "直行",
            "straight" to "直行",
        )

    /** Longest phrase first, so "목적지에 도착" wins over "목적지" and "오른쪽으로 회전" over "오른쪽으로". */
    private val actionRegex =
        Regex(
            actions
                .map { it.first }
                .sortedByDescending { it.length }
                .joinToString("|") { Regex.escape(it) }
        )
    private val actionLookup = actions.toMap()

    private val distanceRegex =
        Regex(
            "((?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?)\\s*(킬로미터|km|미터|m|ft|mi)(?![a-z])",
            RegexOption.IGNORE_CASE,
        )

    /** Lines describing the whole trip, not the next maneuver. */
    private val tripLine =
        Regex("남은\\s*거리|남은거리|도착\\s*예정|예상\\s*도착|총\\s*거리|소요|eta|remaining|arrival", RegexOption.IGNORE_CASE)

    fun parse(texts: List<String>): GaodeNotificationParser.Instruction? {
        var fallbackDistance: Int? = null
        var pendingAction: String? = null
        for (raw in texts) {
            val text = raw.trim().lowercase(Locale.ROOT)
            if (text.isEmpty()) continue
            val trip = tripLine.containsMatchIn(text)
            val direction = if (trip) null else firstAction(text)
            val meters = if (trip) null else firstDistance(text)
            if (direction != null && meters != null) return GaodeNotificationParser.Instruction(direction, meters)
            if (direction != null && pendingAction == null) pendingAction = direction
            if (direction == null && meters != null && fallbackDistance == null) fallbackDistance = meters
        }
        val direction = pendingAction ?: return null
        // A separate distance line (for example a title of just "300m") belongs to the maneuver.
        fallbackDistance?.let { return GaodeNotificationParser.Instruction(direction, it) }
        // Without a distance only immediate maneuvers are safe to show.
        return if (direction == "到达" || direction == "环岛") GaodeNotificationParser.Instruction(direction, 0) else null
    }

    private val punctuation = Regex("[,，.。·|｜:：!！]")

    private val fillerWords =
        setOf("앞에서", "앞", "후에", "후", "에서", "으로", "방면", "in", "onto", "toward", "towards", "on", "at", "to", "the", "a")

    /**
     * Road or place name for the glasses grid: what is left of the maneuver line once the
     * distance, the maneuver phrase and filler words are removed ("300m 앞 우회전 강남대로" → "강남대로").
     */
    fun roadLabel(texts: List<String>): String {
        for (raw in texts) {
            val lower = raw.lowercase(Locale.ROOT)
            if (tripLine.containsMatchIn(lower)) continue
            val action = actionRegex.find(lower) ?: continue
            // Lowercasing keeps Hangul and digit offsets, so ranges found on `lower` apply to `raw`.
            var rest = raw.removeRange(action.range)
            distanceRegex.find(rest.lowercase(Locale.ROOT))?.let { rest = rest.removeRange(it.range) }
            val label =
                rest.split(Regex("\\s+"))
                    .map { it.replace(punctuation, "").trim() }
                    .filter { it.isNotEmpty() && it.lowercase(Locale.ROOT) !in fillerWords }
                    .joinToString(" ")
            if (label.isNotEmpty()) return label
        }
        return ""
    }

    private fun firstAction(text: String): String? {
        val match = actionRegex.find(text) ?: return null
        return actionLookup[match.value]
    }

    private fun firstDistance(text: String): Int? {
        val match = distanceRegex.find(text) ?: return null
        val value = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val unit = match.groupValues[2].lowercase(Locale.ROOT)
        val meters =
            value *
                when (unit) {
                    "km", "킬로미터" -> 1000.0
                    "mi" -> 1609.344
                    "ft" -> 0.3048
                    else -> 1.0
                }
        if (!meters.isFinite() || meters !in 0.0..9999.0) return null
        return meters.roundToInt()
    }
}
