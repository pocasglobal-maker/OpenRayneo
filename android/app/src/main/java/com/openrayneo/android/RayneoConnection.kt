// Copyright 2026 Tobi1chi
// SPDX-License-Identifier: Apache-2.0
package com.openrayneo.android

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.Executors

@SuppressLint("MissingPermission") // Activity grants SCAN and CONNECT before invoking this controller.
internal class RayneoConnection(private val context: Context, private val listener: Listener) {
    data class Device(val name: String, val bluetooth: BluetoothDevice, val classicAddress: String?)
    interface Listener {
        fun onDevice(device: Device)
        fun onState(text: String, ready: Boolean, busy: Boolean)
        fun onLog(text: String)
        fun onFrame(frame: ProtocolCodec.Frame, source: String) {}
    }

    private val adapter = context.getSystemService(BluetoothManager::class.java).adapter
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var gatt: BluetoothGatt? = null
    @Volatile private var socket: BluetoothSocket? = null
    private var scanning = false
    private var ready = false
    private var expectedAddress: String? = null
    val resolvedClassicAddress: String? get() = expectedAddress
    private var classicAddress = byteArrayOf()
    private var identity = byteArrayOf()
    private var send: BluetoothGattCharacteristic? = null
    private var pairInfo: BluetoothGattCharacteristic? = null
    private var receiveCharacteristic: BluetoothGattCharacteristic? = null
    private val identityGate = BleIdentityGate()
    private var pairingSequence = 0
    private var notificationSequence = 0
    private var bleDecoder = ProtocolCodec.StreamDecoder()
    private var authenticationHandled = false
    private var bleOnly = false
    private var blePayloadSize = 20
    private data class BleWrite(val bytes: ByteArray, val completion: String?)
    private val bleWrites = ArrayDeque<BleWrite>()
    private var bleWriting = false
    @Volatile private var generation = 0
    private var bondReceiver: BroadcastReceiver? = null
    private var connectionStage = K("等待连接", "연결 대기 중")
    private val timeout = Runnable { fail(K("连接超时：$connectionStage", "연결 시간 초과: $connectionStage")) }
    private val stopScanTask = Runnable { stopScan(); state(K("扫描结束，选择眼镜连接", "검색 완료, 연결할 안경을 선택하세요")) }

    fun showBonded() {
        check(adapter.isEnabled) { K("请先开启手机蓝牙", "먼저 휴대폰 블루투스를 켜 주세요") }
        adapter.bondedDevices.filter { it.name?.contains("RayNeo", true) == true }.forEach {
            listener.onDevice(Device(it.name ?: "RayNeo iO", it, it.address))
        }
    }

    fun scan() {
        check(adapter.isEnabled) { K("请先开启手机蓝牙", "먼저 휴대폰 블루투스를 켜 주세요") }
        check(gatt == null) { K("请先断开当前连接", "먼저 현재 연결을 끊어 주세요") }
        stopScan()
        state(K("正在扫描眼镜…", "안경 검색 중…"), busy = true)
        scanning = true
        adapter.bluetoothLeScanner.startScan(null,
            ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCallback)
        main.postDelayed(stopScanTask, 12_000)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            main.post {
                if (!scanning) return@post
                val record = result.scanRecord
                val name = record?.deviceName ?: result.device.name ?: ""
                val manufacturer = record?.getManufacturerSpecificData(0x5716)
                val matches = name.contains("RayNeo iO", true) ||
                    record?.serviceUuids?.any { it.uuid == SERVICE } == true ||
                    (manufacturer != null && manufacturer.size >= 7 && manufacturer[0] == 6.toByte())
                if (!matches) return@post
                val address = manufacturer?.takeIf { it.size >= 7 && it[0] == 6.toByte() }
                    ?.copyOfRange(1, 7)?.let(::addressString)
                listener.onDevice(Device(name.ifEmpty { "RayNeo iO" }, result.device, address))
            }
        }
        override fun onScanFailed(errorCode: Int) {
            main.post { stopScan(); state(K("BLE 扫描失败：$errorCode", "BLE 검색 실패: $errorCode")) }
        }
    }

    fun connect(device: Device, bleOnly: Boolean = false) {
        disconnect()
        this.bleOnly = bleOnly
        expectedAddress = device.classicAddress
        pairingSequence = 0
        bleDecoder = ProtocolCodec.StreamDecoder()
        // Match the verified Mac sequence: classic bond first, then BLE application auth.
        val address = device.classicAddress
        if (!bleOnly && address != null) {
            ensureBond(adapter.getRemoteDevice(address)) { startBle(device) }
        } else {
            startBle(device)
        }
    }

    private fun startBle(device: Device) {
        main.removeCallbacks(timeout)
        state(K("正在连接 BLE…", "BLE 연결 중…"), busy = true)
        main.postDelayed(timeout, 25_000)
        gatt = device.bluetooth.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE,
            BluetoothDevice.PHY_LE_1M_MASK, main)
        check(gatt != null) { K("无法创建 GATT 连接", "GATT 연결을 만들 수 없습니다") }
    }

    private fun ensureBond(target: BluetoothDevice, continuation: () -> Unit) {
        if (target.bondState == BluetoothDevice.BOND_BONDED) {
            log(K("经典蓝牙已配对", "클래식 블루투스 페어링됨"))
            continuation()
            return
        }
        state(K("请完成手机上的系统蓝牙配对…", "휴대폰에서 시스템 블루투스 페어링을 완료해 주세요…"), busy = true)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (bondReceiver !== this || intent.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
                val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                if (device?.address != target.address) return
                val bond = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                log(K("经典蓝牙配对状态=$bond", "클래식 블루투스 페어링 상태=$bond"))
                when (bond) {
                    BluetoothDevice.BOND_BONDED -> {
                        stopObservingBond()
                        main.removeCallbacks(timeout)
                        guarded(continuation)
                    }
                    BluetoothDevice.BOND_NONE -> fail(K("经典蓝牙配对未完成，请保持眼镜可配对并重新连接", "클래식 블루투스 페어링이 완료되지 않았습니다. 안경을 페어링 가능 상태로 두고 다시 연결해 주세요"))
                }
            }
        }
        bondReceiver = receiver
        // Bluetooth broadcasts can originate from the privileged Bluetooth process.
        context.registerReceiver(receiver, IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED), Context.RECEIVER_EXPORTED)
        main.removeCallbacks(timeout)
        main.postDelayed(timeout, 45_000)
        if (target.bondState == BluetoothDevice.BOND_BONDED) {
            stopObservingBond()
            main.removeCallbacks(timeout)
            continuation()
        } else if (target.bondState == BluetoothDevice.BOND_NONE) {
            if (!target.createBond()) fail(K("系统没有受理经典蓝牙配对请求", "시스템이 클래식 블루투스 페어링 요청을 받아들이지 않았습니다"))
        }
    }

    private fun stopObservingBond() {
        val receiver = bondReceiver ?: return
        bondReceiver = null
        context.unregisterReceiver(receiver)
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(connection: BluetoothGatt, status: Int, newState: Int) {
            if (connection !== gatt) return
            if (status != BluetoothGatt.GATT_SUCCESS || newState == BluetoothProfile.STATE_DISCONNECTED) {
                fail(K("BLE 连接结束：status=$status，state=$newState", "BLE 연결 종료: status=$status, state=$newState"))
                return
            }
            if (newState == BluetoothProfile.STATE_CONNECTED) guarded {
                state(K("BLE 已连接，发现服务…", "BLE 연결됨, 서비스 검색 중…"), busy = true)
                check(connection.discoverServices()) { K("无法启动服务发现", "서비스 검색을 시작할 수 없습니다") }
            }
        }

        override fun onServicesDiscovered(connection: BluetoothGatt, status: Int) {
            if (connection !== gatt) return
            guarded {
                check(status == BluetoothGatt.GATT_SUCCESS) { K("服务发现失败：$status", "서비스 검색 실패: $status") }
                if (!identityGate.servicesReady()) return@guarded
                val service = checkNotNull(connection.getService(SERVICE)) { K("设备没有 B81D 服务", "기기에 B81D 서비스가 없습니다") }
                send = checkNotNull(service.getCharacteristic(SEND)) { K("缺少发送特征", "송신 특성이 없습니다") }
                receiveCharacteristic = checkNotNull(service.getCharacteristic(RECEIVE)) { K("缺少接收特征", "수신 특성이 없습니다") }
                pairInfo = checkNotNull(service.getCharacteristic(PAIR_INFO)) { K("缺少身份特征", "식별 특성이 없습니다") }
                state(K("发现 B81D，协商 BLE MTU…", "B81D 발견, BLE MTU 협상 중…"), busy = true)
                check(connection.requestMtu(512)) { K("无法启动 MTU 协商", "MTU 협상을 시작할 수 없습니다") }
            }
        }

        override fun onMtuChanged(connection: BluetoothGatt, mtu: Int, status: Int) {
            if (connection !== gatt) return
            if (!identityGate.mtuReady()) return
            guarded {
                check(status == BluetoothGatt.GATT_SUCCESS && mtu >= 160) {
                    K("BLE MTU 不足：mtu=$mtu，status=$status", "BLE MTU 부족: mtu=$mtu, status=$status")
                }
                log("BLE MTU=$mtu")
                blePayloadSize = mtu - 3
                state(K("正在读取眼镜身份…", "안경 식별 정보 읽는 중…"), busy = true)
                val characteristic = checkNotNull(pairInfo) { K("眼镜身份服务不可用，请重新连接后重试", "안경 식별 서비스를 사용할 수 없습니다. 다시 연결한 뒤 다시 시도해 주세요") }
                check(connection.readCharacteristic(characteristic)) {
                    K("无法读取身份特征", "식별 특성을 읽을 수 없습니다")
                }
            }
        }

        override fun onCharacteristicRead(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic,
                                          value: ByteArray, status: Int) {
            if (connection !== gatt || characteristic.uuid != PAIR_INFO) return
            guarded {
                check(status == BluetoothGatt.GATT_SUCCESS && value.size >= 13) { K("眼镜身份读取失败：$status", "안경 식별 정보 읽기 실패: $status") }
                classicAddress = value.copyOfRange(0, 6)
                val address = addressString(classicAddress)
                check(expectedAddress == null || expectedAddress.equals(address, true)) { K("BLE 与所选经典蓝牙设备不匹配", "BLE와 선택한 클래식 블루투스 기기가 일치하지 않습니다") }
                expectedAddress = address
                val bound = value.copyOfRange(7, 13)
                // Preserve the Mac bridge's bound-identity baseline; unbound devices use the
                // official Android client's six-byte Android ID convention (last 12 hex digits).
                identity = if (bound.any { it != 0.toByte() }) bound else androidIdentity()
                log(K("身份已读取；状态=${value[6].toInt() and 255}；身份来源=${if (bound.any { it != 0.toByte() }) "眼镜绑定" else "本应用 Android ID"}", "식별 정보 읽음; 상태=${value[6].toInt() and 255}; 식별 출처=${if (bound.any { it != 0.toByte() }) "안경 바인딩" else "이 앱의 Android ID"}"))
                val receive = checkNotNull(receiveCharacteristic) { K("眼镜通知服务不可用，请重新连接后重试", "안경 알림 서비스를 사용할 수 없습니다. 다시 연결한 뒤 다시 시도해 주세요") }
                check(connection.setCharacteristicNotification(receive, true)) { K("无法启用 BLE 通知", "BLE 알림을 켤 수 없습니다") }
                val descriptor = checkNotNull(receive.getDescriptor(CCCD)) { K("缺少 CCCD", "CCCD가 없습니다") }
                state(K("正在订阅 BLE 通知…", "BLE 알림 구독 중…"), busy = true)
                check(connection.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS) {
                    K("无法写入 CCCD", "CCCD를 쓸 수 없습니다")
                }
            }
        }

        override fun onDescriptorWrite(connection: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (connection !== gatt || descriptor.uuid != CCCD) return
            guarded {
                check(status == BluetoothGatt.GATT_SUCCESS) { K("订阅 BLE 通知失败：$status", "BLE 알림 구독 실패: $status") }
                state(K("正在交换设备信息…", "기기 정보 교환 중…"), busy = true)
                writePairing(17, listOf(
                    16 to byteArrayOf(1), 17 to identity,
                    18 to (adapter.name ?: "OpenRayneo Android").toByteArray(),
                    19 to byteArrayOf(2), 22 to Build.MANUFACTURER.toByteArray(),
                    23 to Build.MODEL.toByteArray(), 27 to byteArrayOf(1)
                ))
            }
        }

        override fun onCharacteristicWrite(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            if (connection !== gatt || characteristic.uuid != SEND) return
            guarded {
                check(status == BluetoothGatt.GATT_SUCCESS) { K("BLE 写入失败：$status", "BLE 쓰기 실패: $status") }
                bleWriting = false
                bleWrites.removeFirstOrNull()?.completion?.let(::log)
                writeNextBleChunk()
            }
        }

        override fun onCharacteristicChanged(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            if (connection !== gatt || characteristic.uuid != RECEIVE) return
            guarded {
                bleDecoder.append(value).forEach { frame ->
                    if (frame.acknowledgement) {
                        if (bleOnly) log(K("收到 BLE 传输确认：seq=${frame.sequence}", "BLE 전송 확인 수신: seq=${frame.sequence}"))
                    } else {
                        if (frame.requiresAcknowledgement) {
                            enqueueBleFrame(ProtocolCodec.acknowledgement(frame), null)
                        }
                        if (frame.protocol == 0x10) processPairing(frame)
                        else listener.onFrame(frame, "BLE")
                    }
                }
            }
        }
    }

    private fun processPairing(frame: ProtocolCodec.Frame) {
        check(frame.payload.size >= 3) { K("认证响应不完整", "인증 응답이 불완전합니다") }
        val command = frame.payload[0].toInt() and 255
        log(K("收到 BLE 命令 $command", "BLE 명령 $command 수신"))
        when (command) {
            17 -> {
                val fields = ProtocolCodec.pairingFields(frame.payload)
                check(25 !in fields) { K("眼镜要求账户绑定 ECDH，当前验证版不支持", "안경이 계정 바인딩 ECDH를 요구합니다. 현재 검증 버전은 지원하지 않습니다") }
                val random = ByteArray(4).also { SecureRandom().nextBytes(it) }
                state(K("正在进行应用认证…", "앱 인증 진행 중…"), busy = true)
                writePairing(24, listOf(16 to random, 17 to authentication(random)))
            }
            25 -> {
                val fields = ProtocolCodec.pairingFields(frame.payload)
                val random = checkNotNull(fields[16]) { K("认证响应缺少挑战值", "인증 응답에 챌린지 값이 없습니다") }
                check(random.size == 4) { K("认证挑战值长度错误", "인증 챌린지 값 길이가 잘못되었습니다") }
                check(fields[17]?.contentEquals(authentication(random)) == true) { K("应用认证被拒绝", "앱 인증이 거부되었습니다") }
                if (!authenticationHandled) {
                    authenticationHandled = true
                    log(K("BLE 应用认证通过", "BLE 앱 인증 통과"))
                    if (bleOnly) {
                        main.removeCallbacks(timeout)
                        ready = true
                        state(K("BLE 已认证，可尝试通知（完整配对未验证）", "BLE 인증됨, 알림 테스트 가능(전체 페어링 미검증)"), ready = true)
                    } else openRfcomm()
                }
            }
            22, 23 -> log(K("眼镜状态=${frame.payload.getOrNull(3)?.toInt()?.and(255)}", "안경 상태=${frame.payload.getOrNull(3)?.toInt()?.and(255)}"))
        }
    }

    private fun writePairing(command: Int, fields: List<Pair<Int, ByteArray>>) {
        val bytes = ProtocolCodec.pairing(pairingSequence++, command, fields)
        enqueueBleFrame(bytes, K("发出 BLE 命令 $command（${bytes.size} 字节）", "BLE 명령 $command 전송(${bytes.size}바이트)"))
    }

    private fun enqueueBleFrame(bytes: ByteArray, completion: String?) {
        var offset = 0
        while (offset < bytes.size) {
            val end = minOf(offset + blePayloadSize, bytes.size)
            bleWrites.addLast(BleWrite(bytes.copyOfRange(offset, end), if (end == bytes.size) completion else null))
            offset = end
        }
        writeNextBleChunk()
    }

    private fun writeNextBleChunk() {
        if (bleWriting || bleWrites.isEmpty()) return
        val connection = checkNotNull(gatt)
        bleWriting = true
        check(connection.writeCharacteristic(checkNotNull(send), bleWrites.first().bytes,
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) == BluetoothStatusCodes.SUCCESS) { K("BLE 发送未受理", "BLE 전송이 받아들여지지 않았습니다") }
    }

    private fun authentication(random: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(random + identity + classicAddress + AUTH_CONSTANT)

    private fun androidIdentity(): ByteArray {
        val id = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        check(!id.isNullOrEmpty() && id.length >= 12) { K("本应用 Android ID 不可用", "이 앱의 Android ID를 사용할 수 없습니다") }
        return id.takeLast(12).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }

    private fun openRfcomm() {
        val target = adapter.getRemoteDevice(checkNotNull(expectedAddress))
        ensureBond(target) { connectRfcomm(target) }
    }

    private fun connectRfcomm(target: BluetoothDevice) {
        state(K("BLE 已认证，正在连接 SPP…", "BLE 인증됨, SPP 연결 중…"), busy = true)
        val session = generation
        log(K("经典蓝牙配对状态=${target.bondState}；RFCOMM 服务 UUID=$SPP", "클래식 블루투스 페어링 상태=${target.bondState}; RFCOMM 서비스 UUID=$SPP"))
        val pending = target.createRfcommSocketToServiceRecord(SPP)
        socket = pending
        main.removeCallbacks(timeout)
        main.postDelayed(timeout, 20_000)
        io.execute {
            try {
                adapter.cancelDiscovery()
                pending.connect()
                main.post {
                    if (session != generation || socket !== pending) return@post
                    main.removeCallbacks(timeout)
                    ready = true
                    state(K("已连接：BLE 认证与 RFCOMM 均正常", "연결됨: BLE 인증과 RFCOMM 모두 정상"), ready = true)
                    startReader(pending, session)
                }
            } catch (error: Exception) {
                main.post { if (session == generation) fail(K("SPP 连接失败：${error.message}", "SPP 연결 실패: ${error.message}")) }
            }
        }
    }

    private fun startReader(connection: BluetoothSocket, session: Int) {
        Thread({
            val decoder = ProtocolCodec.StreamDecoder()
            val buffer = ByteArray(4096)
            try {
                while (socket === connection) {
                    val count = connection.inputStream.read(buffer)
                    check(count >= 0) { K("眼镜关闭了数据流", "안경이 데이터 스트림을 닫았습니다") }
                    val frames = decoder.append(buffer.copyOf(count))
                    val acks = frames.filter { it.requiresAcknowledgement }
                    if (acks.isNotEmpty()) {
                        io.execute {
                            if (session != generation || socket !== connection) return@execute
                            runCatching {
                                acks.forEach { connection.outputStream.write(ProtocolCodec.acknowledgement(it)) }
                                connection.outputStream.flush()
                            }
                        }
                    }
                    main.post {
                        if (session == generation) frames.forEach {
                            if (!it.acknowledgement) listener.onFrame(it, "SPP")
                        }
                    }
                }
            } catch (error: Exception) {
                main.post { if (session == generation) fail(K("数据连接结束：${error.message}", "데이터 연결 종료: ${error.message}")) }
            }
        }, "rayneo-reader").start()
    }

    fun sendTestNotification() = sendNotification(K("来自小米 13", "샤오미 13에서"), K("安卓直连验证：你好，雷鸟眼镜。", "안드로이드 직접 연결 테스트: 안녕하세요, RayNeo 안경."))

    fun sendNotification(title: String, body: String) {
        check(ready) { K("请先连接眼镜", "먼저 안경을 연결해 주세요") }
        val timestamp = System.currentTimeMillis().toString()
        val payload = JSONObject().apply {
            put("notificationUID", timestamp)
            put("appId", "com.openrayneo.bridge")
            put("appName", "OpenRayneo Android")
            put("title", title)
            put("subtitle", JSONObject.NULL)
            put("content", body)
            put("timestamp", timestamp)
            put("category", 0)
            put("reply", false)
            put("type", 1)
        }
        val frame = ProtocolCodec.notification(notificationSequence++, payload.toString())
        if (bleOnly) {
            enqueueBleFrame(frame, K("BLE 通知已写出，请在眼镜上确认显示", "BLE 알림을 보냈습니다. 안경에 표시되는지 확인해 주세요"))
            return
        }
        sendFrame(frame) { result ->
            result.onSuccess { log(K("通知已写出，请在眼镜上确认显示", "알림을 보냈습니다. 안경에 표시되는지 확인해 주세요")) }.onFailure { log(K("通知发送失败：${it.message}", "알림 전송 실패: ${it.message}")) }
        }
    }

    fun sendFrame(frame: ByteArray, completion: (Result<Unit>) -> Unit) {
        check(ready && !bleOnly) { K("此功能需要完整的 RFCOMM 连接，请关闭 BLE-only 模式", "이 기능은 완전한 RFCOMM 연결이 필요합니다. BLE-only 모드를 꺼 주세요") }
        val session = generation
        val connection = checkNotNull(socket)
        io.execute {
            try {
                check(socket === connection) { K("连接已更换", "연결이 바뀌었습니다") }
                connection.outputStream.write(frame)
                connection.outputStream.flush()
                main.post { completion(if (session == generation) Result.success(Unit) else Result.failure(IllegalStateException(K("连接已更换", "연결이 바뀌었습니다")))) }
            } catch (error: Exception) {
                main.post {
                    completion(Result.failure(error))
                    if (session == generation) fail(K("数据发送失败：${error.message}", "데이터 전송 실패: ${error.message}"))
                }
            }
        }
    }

    private fun stopScan() {
        main.removeCallbacks(stopScanTask)
        if (scanning) adapter.bluetoothLeScanner?.stopScan(scanCallback)
        scanning = false
    }

    fun disconnect() {
        generation++
        main.removeCallbacks(timeout)
        stopObservingBond()
        stopScan()
        ready = false
        authenticationHandled = false
        bleWrites.clear()
        bleWriting = false
        blePayloadSize = 20
        val oldGatt = gatt
        gatt = null
        oldGatt?.disconnect()
        oldGatt?.close()
        val oldSocket = socket
        socket = null
        runCatching { oldSocket?.close() }
        send = null
        pairInfo = null
        receiveCharacteristic = null
        identityGate.reset()
        state(K("已断开", "연결 끊김"))
    }

    fun close() { disconnect(); io.shutdownNow() }

    private fun fail(message: String) { disconnect(); state(message) }
    private fun guarded(action: () -> Unit) {
        try { action() } catch (error: Exception) { fail(error.message ?: error.javaClass.simpleName) }
    }
    private fun state(text: String, ready: Boolean = false, busy: Boolean = false) {
        if (busy) connectionStage = text
        listener.onState(text, ready, busy)
        log(text)
    }
    private fun log(text: String) {
        Log.i("OpenRayneo", text)
        listener.onLog(text)
    }

    companion object {
        private val SERVICE = UUID.fromString("0000B81D-0000-1000-8000-00805F9B34FB")
        private val SEND = UUID.fromString("EA8B70D5-2BD3-49AB-9C31-9C38B2C3C4F9")
        private val RECEIVE = UUID.fromString("7DB3E235-3608-41F3-A03C-955FCBD2EA4B")
        private val PAIR_INFO = UUID.fromString("EA8B60C5-2BD3-49AB-9C31-9D38B1C5C5F9")
        private val CCCD = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
        // RayNeo business service (APK V3/p); standard SPP is used by RNLink log capture.
        private val SPP = UUID.fromString("99999999-9999-9999-9999-999999999999")
        private val AUTH_CONSTANT = intArrayOf(7, 18, 200, 173, 39, 116, 65, 149, 222, 95, 161, 234, 109, 2, 95, 184)
            .map { it.toByte() }.toByteArray()
        private fun addressString(bytes: ByteArray) = bytes.joinToString(":") { "%02X".format(it.toInt() and 255) }
    }
}
