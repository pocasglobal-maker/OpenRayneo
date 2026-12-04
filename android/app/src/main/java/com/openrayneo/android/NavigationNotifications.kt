// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlin.math.roundToInt
import org.json.JSONObject

/** Navigation apps whose turn-by-turn notifications can be mirrored to the glasses. */
internal object NavigationApps {
    data class App(val packageName: String, val zh: String, val en: String, val ko: String) {
        val label get() = L(zh, en, ko)
    }

    const val AMAP = "com.autonavi.minimap"

    /** Korean-first order: the first installed app is opened by "Open navigation app". */
    val all =
        listOf(
            App("com.locnall.KimGiSa", "Kakao 导航", "KakaoNavi", "카카오내비"),
            App("com.skt.tmap.ku", "TMAP", "TMAP", "티맵"),
            App("com.nhn.android.nmap", "NAVER 地图", "NAVER Map", "네이버 지도"),
            App("com.google.android.apps.maps", "谷歌地图", "Google Maps", "구글 지도"),
            App(AMAP, "高德地图", "Amap", "가오더 지도(Amap)"),
        )

    val packages = all.map { it.packageName }.toSet()

    fun label(packageName: String) = all.firstOrNull { it.packageName == packageName }?.label ?: packageName

    /** Amap first for Chinese users, Korean apps first otherwise. */
    fun launchOrder(preferred: String?): List<String> {
        val base = if (AppLanguage.current == AppLanguageMode.ZH) listOf(AMAP) + all.map { it.packageName } else all.map { it.packageName }
        return (listOfNotNull(preferred) + base).distinct()
    }
}

internal object NavigationFeed {
    data class Entry(
        val key: String,
        val title: String,
        val texts: List<String>,
        val updatedAt: Long,
        val channel: String,
        val packageName: String = NavigationApps.AMAP,
    ) {
        val instruction
            get() =
                if (packageName == NavigationApps.AMAP) GaodeNotificationParser.parse(texts)
                else KoreanNavigationParser.parse(texts) ?: GaodeNotificationParser.parse(texts)

        val appLabel
            get() = NavigationApps.label(packageName)

        /** Amap puts the road in the title; other apps put it in the maneuver line. */
        val roadLabel
            get() = if (packageName == NavigationApps.AMAP) title else KoreanNavigationParser.roadLabel(texts)
    }

    val entries = linkedMapOf<String, Entry>()
    val observers = mutableSetOf<() -> Unit>()
    private var preferences: android.content.SharedPreferences? = null
    var listenerState = NotificationReadState()
        private set

    var lastSnapshotAt = 0L
        private set

    val connected
        get() = listenerState.phase == NotificationReadPhase.CONNECTED

    var selectedKey: String? = null
        private set

    var enabled = false
        private set

    val selected
        get() = if (enabled) entries[selectedKey] else null

    val status: String
        get() =
            when {
                !connected -> listenerState.detail
                !enabled -> L("请在高德开始导航，再选择要跟随的通知", "Start navigating in your map app, then choose the notification to follow", "내비 앱에서 길안내를 시작한 뒤 따라갈 알림을 고르세요")
                selected == null -> L("等待选定的高德通知；若通知已更换，请重新选择", "Waiting for the chosen notification; pick again if it was replaced", "선택한 알림을 기다리는 중입니다. 알림이 바뀌었다면 다시 고르세요")
                selected?.instruction == null -> L("已收到高德通知，但其中没有可识别的转向和距离，请查看高德", "Notification received, but no turn and distance could be read; check the map app", "알림은 받았지만 회전 방향과 거리를 읽지 못했습니다. 내비 앱을 확인하세요")
                else -> selected!!.let { entry -> entry.instruction!!.let { L("跟随高德：${it.direction} · ${it.meters}米", "Following ${entry.appLabel}: ${NavigationFrame.label(it.direction)} · ${it.meters} m", "${entry.appLabel} 따라가는 중: ${NavigationFrame.label(it.direction)} · ${it.meters}m") } }
            }

    val frame: String?
        get() {
            if (!enabled) return null
            if (!connected) return NavigationFrame.status(L("通知读取已断开", "Notifications lost", "알림 연결 끊김"), L("请查看手机", "Check phone", "휴대폰 확인"))
            val entry = selected ?: return NavigationFrame.status(L("等待高德通知", "Waiting for nav", "길안내 대기 중"), L("请以手机导航为准", "Follow phone", "휴대폰 안내 확인"))
            return entry.instruction?.let {
                NavigationFrame.render(it.direction, it.meters, entry.roadLabel)
            } ?: NavigationFrame.unrecognized()
        }

    fun initialize(context: Context) {
        if (preferences != null) return
        preferences = context.getSharedPreferences("navigation_notification", Context.MODE_PRIVATE)
        selectedKey = preferences!!.getString("key", null)
        enabled = false
        preferences!!.edit().putBoolean("enabled", false).remove("automaticSelection").apply()
    }

    fun connection(value: NotificationReadState) {
        listenerState = value
        if (!connected) entries.clear()
        changed()
    }

    fun replace(snapshot: List<Entry>, state: NotificationReadState) {
        listenerState = state
        lastSnapshotAt = System.currentTimeMillis()
        entries.clear()
        snapshot.forEach { entries[it.key] = it }
        changed()
    }

    fun update(entry: Entry) {
        entries[entry.key] = entry
        changed()
    }

    fun remove(key: String) {
        if (entries.remove(key) != null) changed()
    }

    fun follow(key: String) {
        check(entries.containsKey(key)) { L("该通知已消失，请在高德开始导航后刷新", "That notification is gone; start navigating and refresh", "알림이 사라졌습니다. 길안내를 시작한 뒤 새로 고치세요") }
        selectedKey = key
        enabled = true
        preferences
            ?.edit()
            ?.putString("key", key)
            ?.putBoolean("enabled", true)
            ?.apply()
        changed()
    }

    fun stop() {
        enabled = false
        preferences
            ?.edit()
            ?.putBoolean("enabled", false)
            ?.apply()
        changed()
    }

    private fun changed() = observers.toList().forEach { it() }
}

internal class NavigationNotifications : NotificationListenerService() {
    private val reader =
        object : NavigationNotificationReader {
            override fun snapshot(): List<NavigationFeed.Entry> =
                checkNotNull(activeNotifications) { "通知快照不可用" }
                    .filter { it.packageName in NavigationApps.packages }
                    .mapNotNull(::parseSafely)

            override fun unbind() = requestUnbind()
        }

    override fun onCreate() {
        super.onCreate()
        NavigationFeed.initialize(this)
        initialize(this)
    }

    override fun onListenerConnected() {
        recovery!!.connected(reader)
    }

    override fun onListenerDisconnected() {
        recovery!!.disconnected(reader)
    }

    override fun onNotificationPosted(notification: StatusBarNotification) {
        if (notification.packageName !in NavigationApps.packages || recovery?.owns(reader) != true)
            return
        val entry = parseSafely(notification)
        if (entry != null) NavigationFeed.update(entry) else NavigationFeed.remove(notification.key)
    }

    override fun onNotificationRemoved(notification: StatusBarNotification) {
        if (notification.packageName in NavigationApps.packages && recovery?.owns(reader) == true)
            NavigationFeed.remove(notification.key)
    }

    private fun parseSafely(item: StatusBarNotification): NavigationFeed.Entry? =
        try {
            parse(item)
        } catch (failure: Exception) {
            Log.w("OpenRayneo", "导航通知解析失败（${item.packageName}）：${failure.javaClass.simpleName}")
            null
        }

    private fun parse(item: StatusBarNotification): NavigationFeed.Entry? {
        val notification = item.notification
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        if (!isNavigationCandidate(item.packageName, notification)) return null
        val extras = notification.extras ?: Bundle.EMPTY
        val texts =
            buildList {
                    for (key in
                        listOf(
                            Notification.EXTRA_TITLE,
                            Notification.EXTRA_TEXT,
                            Notification.EXTRA_BIG_TEXT,
                            Notification.EXTRA_SUB_TEXT,
                            Notification.EXTRA_SUMMARY_TEXT,
                        )) {
                        extras
                            .getCharSequence(key)
                            ?.toString()
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?.let(::add)
                    }
                    extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { value ->
                        value?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
                    }
                    runCatching { extras.getString("miui.focus.param")?.let(::JSONObject) }
                        .getOrNull()
                        ?.let { focus ->
                            for (key in listOf("title", "content")) focus
                                .optString(key)
                                .takeIf { it.isNotBlank() }
                                ?.let(::add)
                        }
                }
                .distinct()
        return NavigationFeed.Entry(
            item.key,
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
            texts,
            item.postTime,
            notification.channelId.orEmpty(),
            item.packageName,
        )
    }

    /**
     * Amap posts guidance on a known channel. Korean apps and Google Maps use their own channels,
     * so for them any ongoing or navigation-category notification is offered; the parser and the
     * user's pick decide whether it carries a maneuver.
     */
    private fun isNavigationCandidate(packageName: String, notification: Notification): Boolean =
        if (packageName == NavigationApps.AMAP)
            notification.channelId == "ROUTE_CHANNEL_ID" || notification.category == "navigation"
        else
            notification.flags and Notification.FLAG_ONGOING_EVENT != 0 ||
                notification.category == Notification.CATEGORY_NAVIGATION ||
                notification.category == Notification.CATEGORY_TRANSPORT ||
                notification.category == Notification.CATEGORY_SERVICE

    override fun onDestroy() {
        recovery?.disconnected(reader)
        super.onDestroy()
    }

    companion object {
        private var recovery: NotificationRecovery? = null
        private val main = Handler(Looper.getMainLooper())

        private fun initialize(context: Context) {
            if (recovery != null) return
            val application = context.applicationContext
            val component = ComponentName(application, NavigationNotifications::class.java)
            recovery =
                NotificationRecovery(
                    authorized = {
                        application
                            .getSystemService(NotificationManager::class.java)
                            .isNotificationListenerAccessGranted(component)
                    },
                    bind = { requestRebind(component) },
                    resetBinding = { if (Build.VERSION.SDK_INT >= 34) requestUnbind(component) },
                    schedule = { task, delay -> main.postDelayed(task, delay) },
                    cancel = { main.removeCallbacks(it) },
                    changed = NavigationFeed::connection,
                    replace = NavigationFeed::replace,
                    log = { Log.i("OpenRayneo", it) },
                )
        }

        /**
         * App foreground entry and background health checks resnapshot even if already connected.
         */
        fun refresh(context: Context, foreground: Boolean = false) {
            initialize(context)
            recovery!!.refresh(manual = foreground)
        }

        /** User-requested recovery keeps authorization and the selected notification unchanged. */
        fun requestConnection(context: Context) {
            initialize(context)
            recovery!!.refresh(manual = true, restart = true)
        }
    }
}

internal object GaodeNotificationParser {
    data class Instruction(val direction: String, val meters: Int)

    private val actions =
        linkedMapOf(
            "向左前方行驶" to "左前",
            "向右前方行驶" to "右前",
            "向左后方行驶" to "左后",
            "向右后方行驶" to "右后",
            "进入左转专用道" to "靠左",
            "进入左侧辅路" to "靠左",
            "进入右侧辅路" to "靠右",
            "走左侧辅路" to "靠左",
            "走右侧辅路" to "靠右",
            "左侧上匝道" to "靠左",
            "右侧上匝道" to "靠右",
            "左前方转弯" to "左前",
            "右前方转弯" to "右前",
            "向左转弯" to "左转",
            "向右转弯" to "右转",
            "沿主路行驶" to "直行",
            "向左前方" to "左前",
            "向右前方" to "右前",
            "向左后方" to "左后",
            "向右后方" to "右后",
            "前方掉头" to "掉头",
            "左转掉头" to "掉头",
            "右转掉头" to "掉头",
            "继续直行" to "直行",
            "保持直行" to "直行",
            "靠左行驶" to "靠左",
            "靠右行驶" to "靠右",
            "驶入匝道" to "靠右",
            "进入辅路" to "靠右",
            "到达目的地" to "到达",
            "到达终点" to "到达",
            "向左转" to "左转",
            "向右转" to "右转",
            "上匝道" to "靠右",
            "走辅路" to "靠右",
            "直行" to "直行",
            "左转" to "左转",
            "右转" to "右转",
            "掉头" to "掉头",
            "靠左" to "靠左",
            "靠右" to "靠右",
        )
    private val action =
        actions.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    private const val number = "([0-9]+(?:\\.[0-9]+)?)\\s*(公里|千米|米|km|m)"
    private const val roundabout =
        "(?:(?:进入|驶入)?环岛(?:[，,\\s]*(?:从)?第\\s*[0-9一二三四五六七八九十]+\\s*个?出口(?:驶出)?)?|从?第\\s*[0-9一二三四五六七八九十]+\\s*个?出口驶出环岛)"

    // Observed real notification: android.text = "直行314米｜高德导航中".
    private val roundaboutActionFirst =
        Regex("^$roundabout\\s*$number(?:[，,。｜|\\s]|$)", RegexOption.IGNORE_CASE)
    private val roundaboutDistanceFirst =
        Regex(
            "^(?:前方\\s*)?$number\\s*(?:后|处)?[，,\\s]*$roundabout(?:[，,。｜|\\s]|进入|驶入|$)",
            RegexOption.IGNORE_CASE,
        )
    private val roundaboutImmediate =
        Regex(
            "^(?:请\\s*)?(?:(?:进入|驶入)?环岛[，,\\s]*(?:从)?第\\s*[0-9一二三四五六七八九十]+\\s*个?出口(?:驶出)?|从?第\\s*[0-9一二三四五六七八九十]+\\s*个?出口驶出环岛)(?:[，,。｜|\\s]|$)",
        )
    private val actionFirst =
        Regex("^($action)\\s*$number(?:[，,。｜|\\s]|$)", RegexOption.IGNORE_CASE)
    private val distanceFirst =
        Regex(
            "^(?:前方\\s*)?$number\\s*(?:后|处)?[，,\\s]*($action)(?:[，,。｜|\\s]|进入|驶入|沿|$)",
            RegexOption.IGNORE_CASE,
        )
    private val arrivalImmediate =
        Regex("^(?:已|即将)?到达(?:目的地|终点)(?:附近)?(?:[，,。！!｜|\\s]|$)")

    fun parse(texts: List<String>): Instruction? {
        for (text in texts) {
            val normalized = text.trim()
            val rbFirst = roundaboutActionFirst.find(normalized)
            if (rbFirst != null)
                return distanceInstruction("环岛", rbFirst.groupValues[1], rbFirst.groupValues[2])
            val rbSecond = roundaboutDistanceFirst.find(normalized)
            if (rbSecond != null)
                return distanceInstruction("环岛", rbSecond.groupValues[1], rbSecond.groupValues[2])
            if (roundaboutImmediate.containsMatchIn(normalized))
                return Instruction("环岛", 0)
            val first = actionFirst.find(normalized)
            if (first != null)
                return instruction(first.groupValues[1], first.groupValues[2], first.groupValues[3])
            val second = distanceFirst.find(normalized)
            if (second != null)
                return instruction(
                    second.groupValues[3],
                    second.groupValues[1],
                    second.groupValues[2],
                )
            if (arrivalImmediate.containsMatchIn(normalized))
                return Instruction("到达", 0)
        }
        return null
    }

    private fun instruction(action: String, value: String, unit: String): Instruction? {
        val direction = actions[action] ?: return null
        return distanceInstruction(direction, value, unit)
    }

    private fun distanceInstruction(direction: String, value: String, unit: String): Instruction? {
        val distance = value.toDoubleOrNull() ?: return null
        val meters = distance * if (unit.lowercase() in setOf("公里", "千米", "km")) 1000 else 1
        if (!meters.isFinite() || meters !in 0.0..9999.0) return null
        return Instruction(direction, meters.roundToInt())
    }
}
