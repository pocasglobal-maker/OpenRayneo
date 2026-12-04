// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KoreanNavigationParserTest {
    private fun parse(vararg texts: String) = KoreanNavigationParser.parse(texts.toList())

    private fun instruction(direction: String, meters: Int) =
        GaodeNotificationParser.Instruction(direction, meters)

    @Test
    fun recognizesBasicKoreanTurnsWithDistanceBeforeOrAfter() {
        assertEquals(instruction("右转", 300), parse("300m 앞 우회전"))
        assertEquals(instruction("左转", 150), parse("150m 후 좌회전"))
        assertEquals(instruction("右转", 300), parse("우회전 300m"))
        assertEquals(instruction("直行", 1200), parse("1.2km 직진"))
        assertEquals(instruction("直行", 1200), parse("1,200m 직진"))
        assertEquals(instruction("左转", 80), parse("80미터 앞에서 왼쪽으로 회전"))
        assertEquals(instruction("掉头", 200), parse("200m 앞 유턴"))
        assertEquals(instruction("掉头", 200), parse("200m 앞 U턴"))
    }

    @Test
    fun recognizesSlightTurnsClockDirectionsLanesAndExits() {
        assertEquals(instruction("右前", 400), parse("400m 앞 오른쪽 방향"))
        assertEquals(instruction("左前", 400), parse("400m 앞 11시 방향"))
        assertEquals(instruction("右前", 400), parse("400m 앞 1시 방향"))
        assertEquals(instruction("左后", 90), parse("90m 앞 7시 방향"))
        assertEquals(instruction("靠右", 500), parse("500m 앞 오른쪽 출구"))
        assertEquals(instruction("靠左", 700), parse("700m 앞 왼쪽 차로 유지"))
    }

    @Test
    fun recognizesRoundaboutAndArrival() {
        assertEquals(instruction("环岛", 250), parse("250m 앞 회전교차로에서 2번째 출구"))
        assertEquals(instruction("到达", 60), parse("60m 앞 목적지 도착"))
        assertEquals(instruction("到达", 0), parse("목적지에 도착했습니다"))
    }

    @Test
    fun combinesSeparateDistanceTitleWithManeuverText() {
        // Google Maps style: title is the distance, text is the maneuver.
        assertEquals(instruction("右转", 300), parse("300m", "오른쪽으로 회전 강남대로"))
        assertEquals(instruction("左转", 50), parse("50 m", "Turn left onto Main St"))
    }

    @Test
    fun recognizesGoogleMapsEnglish() {
        assertEquals(instruction("右转", 300), parse("In 300 m, turn right"))
        assertEquals(instruction("靠左", 800), parse("800 m", "Keep left at the fork"))
        assertEquals(instruction("掉头", 100), parse("100 m", "Make a U-turn"))
    }

    @Test
    fun extractsRoadNameFromManeuverLine() {
        assertEquals("강남대로", KoreanNavigationParser.roadLabel(listOf("300m 앞 우회전 강남대로")))
        assertEquals("강남대로", KoreanNavigationParser.roadLabel(listOf("300m", "오른쪽으로 회전 강남대로")))
        assertEquals("Main St", KoreanNavigationParser.roadLabel(listOf("In 300 m, turn right onto Main St")))
        assertEquals("", KoreanNavigationParser.roadLabel(listOf("150m 후 좌회전")))
        assertEquals("", KoreanNavigationParser.roadLabel(listOf("남은 거리 5km 우회전 강남대로")))
    }

    @Test
    fun ignoresTripSummaryLinesAndStatusOnlyNotifications() {
        assertNull(parse("카카오내비 안내 중"))
        assertNull(parse("남은 거리 12.3km · 도착 예정 14:30"))
        // Trip summary distance must not be used for the maneuver.
        assertNull(parse("우회전", "남은 거리 5.3km"))
        assertEquals(instruction("右转", 300), parse("남은 거리 5.3km", "300m 앞 우회전"))
        // Plain turns without any distance are not shown.
        assertNull(parse("우회전"))
        // Beyond the grid's 4-digit limit.
        assertNull(parse("15km 직진"))
    }
}
