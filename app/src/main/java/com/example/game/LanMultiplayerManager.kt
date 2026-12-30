package com.example.game

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketAddress
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class DiscoveredLanHost(
    val serviceName: String,
    val displayName: String,
    val host: String,
    val port: Int,
)

enum class LanConnectionRole {
    NONE,
    HOST,
    GUEST,
}

class LanMultiplayerManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val nsdManager: NsdManager? =
        appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager: WifiManager? =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val localUid: String = "lan_${UUID.randomUUID().toString().take(8)}"

    private val _role = MutableStateFlow(LanConnectionRole.NONE)
    val role: StateFlow<LanConnectionRole> = _role.asStateFlow()

    private val _localIpAddress = MutableStateFlow(findPreferredLocalIpv4() ?: "Unavailable")
    val localIpAddress: StateFlow<String> = _localIpAddress.asStateFlow()

    private val _hostPort = MutableStateFlow(DEFAULT_PORT)
    val hostPort: StateFlow<Int> = _hostPort.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<DiscoveredLanHost>>(emptyList())
    val discoveredHosts: StateFlow<List<DiscoveredLanHost>> = _discoveredHosts.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _activeRoom = MutableStateFlow<DuelRoom?>(null)
    val activeRoom: StateFlow<DuelRoom?> = _activeRoom.asStateFlow()

    private val _opponentInput = MutableStateFlow<DuelInputDoc?>(null)
    val opponentInput: StateFlow<DuelInputDoc?> = _opponentInput.asStateFlow()

    private val _liveState = MutableStateFlow<DuelLiveStateDoc?>(null)
    val liveState: StateFlow<DuelLiveStateDoc?> = _liveState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _pingMs = MutableStateFlow<Int?>(null)
    val pingMs: StateFlow<Int?> = _pingMs.asStateFlow()

    private val _usingUdp = MutableStateFlow(false)
    val usingUdp: StateFlow<Boolean> = _usingUdp.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var activeSocket: Socket? = null
    private var udpSocket: DatagramSocket? = null
    @Volatile private var peerUdpAddress: SocketAddress? = null
    @Volatile private var remoteHostIp: InetAddress? = null
    @Volatile private var remoteUdpPort: Int = 0
    @Volatile private var lastUdpRxMs: Long = 0L
    @Volatile private var peerUdpConfirmedRxMs: Long = 0L
    @Volatile private var lastStateRoundRx: Long = -1L
    @Volatile private var lastStateSeqRx: Long = -1L
    @Volatile private var lastInputSeqRx: Long = -1L

    private var acceptJob: Job? = null
    private var readerJob: Job? = null
    private var writerJob: Job? = null
    private var udpReaderJob: Job? = null
    private var udpWriterJob: Job? = null
    private var pingJob: Job? = null

    private val controlQueue = ConcurrentLinkedQueue<String>()
    private val latestTcpRealtime = AtomicReference<String?>(null)
    private val writerLock = Object()
    private val writerClosed = AtomicBoolean(false)

    private val latestUdpRealtime = AtomicReference<String?>(null)
    private val udpWriterLock = Object()
    private val udpWriterClosed = AtomicBoolean(false)

    // Preserve one-shot edge triggers across fast input bursts
    private val pendingKickLatch = AtomicBoolean(false)
    private val latestStandUpTapsSent = AtomicLong(0L)

    @Volatile private var directInputListener: ((DuelInputDoc) -> Unit)? = null
    @Volatile private var directStateListener: ((DuelLiveStateDoc) -> Unit)? = null

    private var multicastLock: WifiManager.MulticastLock? = null
    private var lowLatencyWifiLock: WifiManager.WifiLock? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var registeredServiceName: String? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val resolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val resolving = AtomicBoolean(false)

    private var onRemoteRematchRequested: (() -> Unit)? = null

    fun setOnRemoteRematchRequested(callback: (() -> Unit)?) {
        onRemoteRematchRequested = callback
    }

    fun setRealtimeListeners(
        onInput: ((DuelInputDoc) -> Unit)?,
        onState: ((DuelLiveStateDoc) -> Unit)?,
    ) {
        directInputListener = onInput
        directStateListener = onState
    }

    fun refreshLocalIp() {
        _localIpAddress.value = findPreferredLocalIpv4() ?: "Unavailable"
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun startDiscovery() {
        refreshLocalIp()
        stopDiscovery()
        val mgr = nsdManager ?: return
        acquireMulticastLock()
        _discoveredHosts.value = emptyList()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _isDiscovering.value = true
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType != SERVICE_TYPE &&
                    !serviceInfo.serviceType.startsWith(SERVICE_TYPE_PREFIX)
                ) {
                    return
                }
                if (registeredServiceName != null && serviceInfo.serviceName == registeredServiceName) {
                    return
                }
                resolveQueue.add(serviceInfo)
                drainResolveQueue()
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _discoveredHosts.value = _discoveredHosts.value.filterNot {
                    it.serviceName == serviceInfo.serviceName
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isDiscovering.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
                Log.w(TAG, "NSD start discovery failed: $errorCode")
                try {
                    mgr.stopServiceDiscovery(this)
                } catch (_: Exception) {
                }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
                Log.w(TAG, "NSD stop discovery failed: $errorCode")
            }
        }
        discoveryListener = listener
        try {
            @Suppress("DEPRECATION")
            mgr.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start NSD discovery", e)
            _isDiscovering.value = false
        }
    }

    fun stopDiscovery() {
        val mgr = nsdManager
        val listener = discoveryListener
        discoveryListener = null
        resolveQueue.clear()
        resolving.set(false)
        _isDiscovering.value = false
        if (mgr != null && listener != null) {
            try {
                mgr.stopServiceDiscovery(listener)
            } catch (_: Exception) {
            }
        }
        if (_role.value == LanConnectionRole.NONE) {
            releaseMulticastLock()
        }
    }

    private fun drainResolveQueue() {
        if (!resolving.compareAndSet(false, true)) return
        val next = resolveQueue.poll()
        if (next == null) {
            resolving.set(false)
            return
        }
        val mgr = nsdManager ?: run {
            resolving.set(false)
            return
        }
        try {
            @Suppress("DEPRECATION")
            mgr.resolveService(
                next,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        resolving.set(false)
                        drainResolveQueue()
                    }

                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val hostAddr = serviceInfo.host?.hostAddress
                        val port = serviceInfo.port
                        if (!hostAddr.isNullOrBlank() && port > 0) {
                            val label = serviceInfo.serviceName
                                .removePrefix("Ironbound-")
                                .ifBlank { "Knight Pit" }
                            val entry = DiscoveredLanHost(
                                serviceName = serviceInfo.serviceName,
                                displayName = label,
                                host = hostAddr,
                                port = port,
                            )
                            val updated = _discoveredHosts.value
                                .filterNot { it.serviceName == entry.serviceName || (it.host == entry.host && it.port == entry.port) } +
                                entry
                            _discoveredHosts.value = updated
                        }
                        resolving.set(false)
                        drainResolveQueue()
                    }
                },
            )
        } catch (_: Exception) {
            resolving.set(false)
        }
    }

    fun startHosting(knightName: String, progress: ProgressState) {
        disconnectAndReset()
        refreshLocalIp()
        acquireLowLatencyWifiLock()
        _errorMessage.value = null
        _statusMessage.value = "Opening Wi-Fi / Hotspot pit..."
        _role.value = LanConnectionRole.HOST

        val cleanName = sanitizeKnightName(knightName)
        val armorNames = listOf(
            progress.selectedHelmet.name,
            progress.selectedChestplate.name,
            progress.selectedLeggings.name,
            progress.selectedFootings.name,
        )

        acceptJob = scope.launch {
            try {
                val srv = try {
                    ServerSocket(DEFAULT_PORT)
                } catch (_: Exception) {
                    ServerSocket(0)
                }
                srv.reuseAddress = true
                serverSocket = srv
                val boundPort = srv.localPort
                _hostPort.value = boundPort
                refreshLocalIp()
                openUdpSocket(preferredPort = boundPort, isHost = true)

                val initialRoom = DuelRoom(
                    id = "LAN-$boundPort",
                    roomCode = "LAN-$boundPort",
                    title = "$cleanName's Pit",
                    hostId = localUid,
                    hostName = cleanName,
                    hostWeapon = progress.selectedWeapon.name,
                    hostTier = progress.selectedPlayerTier.name,
                    hostArmor = armorNames,
                    memberUids = listOf(localUid),
                    openPublic = false,
                    publicWaiting = false,
                    status = "waiting",
                    roundNumber = 1L,
                )
                _activeRoom.value = initialRoom
                _statusMessage.value = "Waiting for player 2 on Wi-Fi or hotspot..."
                registerNsdService(cleanName, boundPort)

                while (isActive && serverSocket == srv && !srv.isClosed) {
                    val client = try {
                        srv.accept()
                    } catch (_: Exception) {
                        break
                    }
                    if (activeSocket != null) {
                        try {
                            client.close()
                        } catch (_: Exception) {
                        }
                        continue
                    }
                    configureSocket(client)
                    activeSocket = client
                    remoteHostIp = client.inetAddress
                    lastUdpRxMs = 0L
                    peerUdpConfirmedRxMs = 0L
                    lastInputSeqRx = -1L
                    lastStateSeqRx = -1L
                    lastStateRoundRx = -1L
                    startIoLoops(client, isHost = true)
                    startPingLoop(isHost = true)
                    _activeRoom.value?.let { sendRoomUpdate(it) }
                    sendUdpPortControl()
                }
            } catch (e: Exception) {
                Log.e(TAG, "LAN host failed", e)
                _errorMessage.value = e.localizedMessage ?: "Failed to open LAN host socket."
                disconnectAndReset()
            }
        }
    }

    fun joinHost(
        rawAddress: String,
        knightName: String,
        progress: ProgressState,
    ) {
        val parsed = parseHostAndPort(rawAddress)
        if (parsed == null) {
            _errorMessage.value = "Enter a valid host IP (for example 192.168.43.1)."
            return
        }
        val (host, port) = parsed
        disconnectAndReset()
        acquireLowLatencyWifiLock()
        _role.value = LanConnectionRole.GUEST
        _errorMessage.value = null
        _statusMessage.value = "Connecting to $host:$port..."

        val cleanName = sanitizeKnightName(knightName)
        val armorNames = listOf(
            progress.selectedHelmet.name,
            progress.selectedChestplate.name,
            progress.selectedLeggings.name,
            progress.selectedFootings.name,
        )

        acceptJob = scope.launch {
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(host, port), 5_000)
                configureSocket(sock)
                activeSocket = sock
                remoteHostIp = sock.inetAddress
                remoteUdpPort = port
                openUdpSocket(preferredPort = 0, isHost = false)
                peerUdpAddress = InetSocketAddress(sock.inetAddress, port)
                lastUdpRxMs = 0L
                peerUdpConfirmedRxMs = 0L
                lastInputSeqRx = -1L
                lastStateSeqRx = -1L
                lastStateRoundRx = -1L
                startIoLoops(sock, isHost = false)
                startPingLoop(isHost = false)
                sendControlJson(
                    JSONObject().apply {
                        put("type", "HELLO")
                        put("uid", localUid)
                        put("name", cleanName)
                        put("weapon", progress.selectedWeapon.name)
                        put("tier", progress.selectedPlayerTier.name)
                        put("armor", JSONArray(armorNames))
                        put("udpPort", udpSocket?.localPort ?: 0)
                    },
                )
                sendUdpDatagramNow("UH|$localUid")
                _statusMessage.value = "Connected! Waiting for host to start duel..."
            } catch (e: Exception) {
                Log.e(TAG, "LAN connect failed to $host:$port", e)
                _errorMessage.value = "Could not connect to $host:$port. Check both phones are on the same Wi-Fi or hotspot."
                disconnectAndReset()
            }
        }
    }

    fun toggleReady() {
        val room = _activeRoom.value ?: return
        if (room.status != "waiting") return
        if (_role.value == LanConnectionRole.HOST) {
            val updated = room.copy(hostReady = !room.hostReady)
            _activeRoom.value = updated
            sendRoomUpdate(updated)
        } else if (_role.value == LanConnectionRole.GUEST) {
            sendControlJson(
                JSONObject().apply {
                    put("type", "GUEST_READY")
                    put("ready", !room.guestReady)
                },
            )
        }
    }

    fun launchDuel() {
        if (_role.value != LanConnectionRole.HOST) return
        val room = _activeRoom.value ?: return
        if (room.memberUids.size < 2) {
            _errorMessage.value = "Wait for another player to join first."
            return
        }
        lastInputSeqRx = -1L
        lastStateSeqRx = -1L
        lastStateRoundRx = 1L
        val updated = room.copy(
            status = "dueling",
            roundNumber = 1L,
            winnerId = null,
            hostReady = true,
            guestReady = true,
        )
        _activeRoom.value = updated
        sendRoomUpdate(updated)
    }

    fun advanceRematch(winnerId: String?) {
        val room = _activeRoom.value ?: return
        if (_role.value == LanConnectionRole.HOST) {
            lastInputSeqRx = -1L
            lastStateSeqRx = -1L
            lastStateRoundRx = room.roundNumber + 1L
            val updated = room.copy(
                status = "dueling",
                roundNumber = room.roundNumber + 1L,
                winnerId = winnerId,
            )
            _activeRoom.value = updated
            sendRoomUpdate(updated)
        } else if (_role.value == LanConnectionRole.GUEST) {
            sendControlJson(
                JSONObject().apply {
                    put("type", "REMATCH_REQ")
                },
            )
        }
    }

    fun returnToLobbyFromArena() {
        val room = _activeRoom.value ?: return
        if (_role.value == LanConnectionRole.HOST) {
            val updated = room.copy(
                status = "waiting",
                hostReady = false,
                guestReady = false,
            )
            _activeRoom.value = updated
            sendRoomUpdate(updated)
        } else if (_role.value == LanConnectionRole.GUEST) {
            sendControlJson(
                JSONObject().apply {
                    put("type", "BACK_TO_LOBBY")
                },
            )
        }
    }

    fun updateLocalHostLoadout(knightName: String, progress: ProgressState) {
        val cleanName = sanitizeKnightName(knightName)
        val armorNames = listOf(
            progress.selectedHelmet.name,
            progress.selectedChestplate.name,
            progress.selectedLeggings.name,
            progress.selectedFootings.name,
        )
        val room = _activeRoom.value ?: return
        if (_role.value == LanConnectionRole.HOST && room.status == "waiting") {
            val updated = room.copy(
                title = "$cleanName's Pit",
                hostName = cleanName,
                hostWeapon = progress.selectedWeapon.name,
                hostTier = progress.selectedPlayerTier.name,
                hostArmor = armorNames,
            )
            _activeRoom.value = updated
            sendRoomUpdate(updated)
        } else if (_role.value == LanConnectionRole.GUEST && room.status == "waiting") {
            sendControlJson(
                JSONObject().apply {
                    put("type", "HELLO")
                    put("uid", localUid)
                    put("name", cleanName)
                    put("weapon", progress.selectedWeapon.name)
                    put("tier", progress.selectedPlayerTier.name)
                    put("armor", JSONArray(armorNames))
                    put("udpPort", udpSocket?.localPort ?: 0)
                },
            )
        }
    }

    fun sendLiveState(doc: DuelLiveStateDoc) {
        if (_role.value != LanConnectionRole.HOST || activeSocket == null) return
        val wire = encodeCompactState(doc)
        val forceTcpToo = doc.seq <= 12L || (doc.seq % 18L == 0L) || doc.outcome != "NONE"
        dispatchRealtimeWire(wire, forceTcpToo = forceTcpToo)
    }

    fun sendGuestInput(
        input: FighterControlInput,
        standUpTaps: Long,
        yielded: Boolean,
        seq: Long,
    ) {
        if (_role.value != LanConnectionRole.GUEST || activeSocket == null) return
        if (input.triggerKick) pendingKickLatch.set(true)
        val kickBit = pendingKickLatch.getAndSet(false)
        latestStandUpTapsSent.set(standUpTaps)
        val wire = encodeCompactInput(input, kickBit, standUpTaps, yielded, seq)
        val forceTcpToo = kickBit || yielded || seq <= 8L || (seq % 20L == 0L)
        dispatchRealtimeWire(wire, forceTcpToo = forceTcpToo)
    }

    private fun dispatchRealtimeWire(wire: String, forceTcpToo: Boolean = false) {
        val udpReady = isBidirectionalUdpActive()
        if (peerUdpAddress != null && udpSocket != null) {
            sendUdpDatagramAsync(wire)
        }
        if (udpReady && !forceTcpToo) {
            return
        }
        latestTcpRealtime.set(wire)
        wakeWriter()
    }

    private fun isBidirectionalUdpActive(nowMs: Long = SystemClock.elapsedRealtime()): Boolean =
        shouldUseUdpOnly(
            lastUdpRxMs = lastUdpRxMs,
            peerUdpConfirmedRxMs = peerUdpConfirmedRxMs,
            hasUdpSocketAndAddr = peerUdpAddress != null && udpSocket != null,
            forceTcpToo = false,
            nowMs = nowMs,
        )

    private fun wakeWriter() {
        synchronized(writerLock) {
            writerLock.notifyAll()
        }
    }

    private fun openUdpSocket(preferredPort: Int, isHost: Boolean) {
        closeUdpSocket()
        val sock = try {
            if (preferredPort > 0) DatagramSocket(preferredPort) else DatagramSocket(0)
        } catch (_: Exception) {
            try {
                DatagramSocket(0)
            } catch (_: Exception) {
                return
            }
        }
        try {
            sock.reuseAddress = true
            sock.trafficClass = 0x10 // IPTOS_LOWDELAY
            sock.receiveBufferSize = 32 * 1024
            sock.sendBufferSize = 32 * 1024
        } catch (_: Exception) {
        }
        udpSocket = sock
        udpWriterClosed.set(false)
        udpWriterJob?.cancel()
        udpWriterJob = scope.launch {
            while (isActive && udpSocket === sock && !sock.isClosed && !udpWriterClosed.get()) {
                val payload = latestUdpRealtime.getAndSet(null)
                if (payload != null) {
                    val addr = peerUdpAddress
                    if (addr != null) {
                        sendUdpRaw(sock, addr, payload)
                    }
                    continue
                }
                synchronized(udpWriterLock) {
                    if (latestUdpRealtime.get() == null && !udpWriterClosed.get()) {
                        try {
                            udpWriterLock.wait(50L)
                        } catch (_: InterruptedException) {
                        }
                    }
                }
            }
        }
        udpReaderJob = scope.launch {
            val buf = ByteArray(2048)
            val packet = DatagramPacket(buf, buf.size)
            while (isActive && udpSocket === sock && !sock.isClosed) {
                try {
                    sock.receive(packet)
                    val len = packet.length
                    if (len <= 0) continue
                    val line = String(packet.data, packet.offset, len, Charsets.UTF_8)
                    val srcAddr = packet.socketAddress
                    if (isHost) {
                        peerUdpAddress = srcAddr
                    }
                    val nowMs = SystemClock.elapsedRealtime()
                    val prevRx = lastUdpRxMs
                    lastUdpRxMs = nowMs
                    if (prevRx == 0L || (nowMs - prevRx) >= UDP_ALIVE_TIMEOUT_MS) {
                        controlQueue.add("UC|1")
                        wakeWriter()
                    }
                    val bidir = isBidirectionalUdpActive(nowMs)
                    if (_usingUdp.value != bidir) _usingUdp.value = bidir
                    handleCompactPacket(line, isHost = isHost, fromUdpAddress = srcAddr)
                } catch (_: Exception) {
                    if (!isActive || sock.isClosed) break
                }
            }
        }
    }

    private fun closeUdpSocket() {
        udpWriterClosed.set(true)
        synchronized(udpWriterLock) {
            udpWriterLock.notifyAll()
        }
        udpWriterJob?.cancel()
        udpWriterJob = null
        latestUdpRealtime.set(null)
        udpReaderJob?.cancel()
        udpReaderJob = null
        val s = udpSocket
        udpSocket = null
        peerUdpAddress = null
        lastUdpRxMs = 0L
        peerUdpConfirmedRxMs = 0L
        _usingUdp.value = false
        try {
            s?.close()
        } catch (_: Exception) {
        }
    }

    private fun sendUdpDatagramAsync(payload: String) {
        if (udpSocket == null || peerUdpAddress == null) return
        latestUdpRealtime.set(payload)
        synchronized(udpWriterLock) {
            udpWriterLock.notifyAll()
        }
    }

    private fun sendUdpDatagramNow(payload: String) {
        val sock = udpSocket ?: return
        val addr = peerUdpAddress ?: return
        sendUdpRaw(sock, addr, payload)
    }

    private fun sendUdpRaw(sock: DatagramSocket, addr: SocketAddress, payload: String) {
        try {
            val bytes = payload.toByteArray(Charsets.UTF_8)
            sock.send(DatagramPacket(bytes, bytes.size, addr))
        } catch (_: Exception) {
        }
    }

    private fun sendUdpPortControl() {
        val port = udpSocket?.localPort ?: 0
        if (port > 0) {
            sendControlJson(
                JSONObject().apply {
                    put("type", "UDP_PORT")
                    put("port", port)
                },
            )
        }
    }

    private fun startPingLoop(isHost: Boolean) {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (isActive && activeSocket != null) {
                val nowMs = SystemClock.elapsedRealtime()
                val pingWire = "P|$nowMs"
                val bidirUdp = isBidirectionalUdpActive(nowMs)
                _usingUdp.value = bidirUdp
                val localUdpFresh = lastUdpRxMs > 0L && (nowMs - lastUdpRxMs) < UDP_ALIVE_TIMEOUT_MS
                if (peerUdpAddress != null && udpSocket != null) {
                    sendUdpDatagramNow(pingWire)
                    if (!isHost && !bidirUdp) {
                        sendUdpDatagramNow("UH|$localUid")
                    }
                }
                if (localUdpFresh) {
                    controlQueue.add("UC|1")
                    wakeWriter()
                }
                if (!bidirUdp) {
                    controlQueue.add(pingWire)
                    wakeWriter()
                }
                delay(PING_INTERVAL_MS)
            }
        }
    }

    fun disconnectAndReset() {
        if (activeSocket != null) {
            try {
                controlQueue.add(JSONObject().put("type", "EXIT").toString())
                wakeWriter()
            } catch (_: Exception) {
            }
        }
        unregisterNsdService()
        pingJob?.cancel()
        pingJob = null
        acceptJob?.cancel()
        acceptJob = null
        readerJob?.cancel()
        readerJob = null
        writerClosed.set(true)
        wakeWriter()
        writerJob?.cancel()
        writerJob = null
        closeUdpSocket()

        try {
            activeSocket?.close()
        } catch (_: Exception) {
        }
        activeSocket = null

        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null

        remoteHostIp = null
        remoteUdpPort = 0
        lastInputSeqRx = -1L
        lastStateSeqRx = -1L
        lastStateRoundRx = -1L
        peerUdpConfirmedRxMs = 0L
        pendingKickLatch.set(false)
        latestStandUpTapsSent.set(0L)
        latestTcpRealtime.set(null)
        controlQueue.clear()
        writerClosed.set(false)

        _opponentInput.value = null
        _liveState.value = null
        _activeRoom.value = null
        _pingMs.value = null
        _usingUdp.value = false
        _role.value = LanConnectionRole.NONE
        releaseLowLatencyWifiLock()
        if (discoveryListener == null) {
            releaseMulticastLock()
        }
    }

    fun close() {
        stopDiscovery()
        disconnectAndReset()
        releaseLowLatencyWifiLock()
        releaseMulticastLock()
        scope.cancel()
    }

    private fun startIoLoops(socket: Socket, isHost: Boolean) {
        readerJob?.cancel()
        writerJob?.cancel()
        writerClosed.set(false)

        writerJob = scope.launch {
            try {
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8), 2048)
                while (isActive && !socket.isClosed && !writerClosed.get()) {
                    var wroteAny = false
                    while (true) {
                        val ctrl = controlQueue.poll() ?: break
                        writer.write(ctrl)
                        writer.newLine()
                        wroteAny = true
                    }
                    val rt = latestTcpRealtime.getAndSet(null)
                    if (rt != null) {
                        writer.write(rt)
                        writer.newLine()
                        wroteAny = true
                    }
                    if (wroteAny) {
                        writer.flush()
                        continue
                    }
                    synchronized(writerLock) {
                        if (controlQueue.isEmpty() && latestTcpRealtime.get() == null && !writerClosed.get()) {
                            try {
                                writerLock.wait(50L)
                            } catch (_: InterruptedException) {
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    Log.w(TAG, "LAN writer ended: ${e.message}")
                    handlePeerDisconnected(isHost)
                }
            }
        }

        readerJob = scope.launch {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8), 2048)
                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) continue
                    if (line.length >= 2 && line[1] == '|') {
                        handleCompactPacket(line, isHost = isHost, fromUdpAddress = null)
                    } else {
                        handleIncomingControlJson(line, isHost = isHost)
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    Log.w(TAG, "LAN reader ended: ${e.message}")
                }
            } finally {
                if (isActive) {
                    handlePeerDisconnected(isHost)
                }
            }
        }
    }

    private fun handleCompactPacket(line: String, isHost: Boolean, fromUdpAddress: SocketAddress?) {
        when (line[0]) {
            'I' -> if (isHost) {
                val doc = decodeCompactInput(line, peerId = _activeRoom.value?.guestId ?: "lan_guest") ?: return
                if (doc.seq < lastInputSeqRx && doc.seq > 0L) return
                lastInputSeqRx = doc.seq
                val listener = directInputListener
                if (listener != null) {
                    listener(doc)
                } else {
                    _opponentInput.value = doc
                }
            }

            'S' -> if (!isHost) {
                val doc = decodeCompactState(line, hostId = _activeRoom.value?.hostId ?: "lan_host") ?: return
                if (doc.roundNumber > lastStateRoundRx) {
                    lastStateRoundRx = doc.roundNumber
                    lastStateSeqRx = -1L
                } else if (doc.roundNumber < lastStateRoundRx) {
                    return
                }
                if (doc.seq < lastStateSeqRx && doc.outcome == "NONE" && doc.seq > 0L) return
                lastStateSeqRx = doc.seq
                val listener = directStateListener
                if (listener != null) {
                    listener(doc)
                } else {
                    _liveState.value = doc
                }
            }

            'P' -> {
                val ts = line.substring(2)
                val pong = "Q|$ts"
                if (fromUdpAddress != null) {
                    val sock = udpSocket
                    if (sock != null) sendUdpRaw(sock, fromUdpAddress, pong)
                } else {
                    controlQueue.add(pong)
                    wakeWriter()
                }
            }

            'Q' -> {
                if (fromUdpAddress != null) {
                    peerUdpConfirmedRxMs = SystemClock.elapsedRealtime()
                    _usingUdp.value = isBidirectionalUdpActive()
                }
                val sent = line.substring(2).toLongOrNull() ?: return
                val rtt = (SystemClock.elapsedRealtime() - sent).toInt().coerceIn(0, 9999)
                val prev = _pingMs.value
                _pingMs.value = if (prev == null) rtt else ((prev * 2 + rtt) / 3)
            }

            'U' -> {
                if (line.startsWith("UH|") && isHost) {
                    if (fromUdpAddress != null) {
                        peerUdpAddress = fromUdpAddress
                    }
                    sendUdpDatagramNow("UA|${udpSocket?.localPort ?: 0}")
                } else if (line.startsWith("UA|") && !isHost) {
                    val port = line.substring(3).toIntOrNull() ?: 0
                    val ip = remoteHostIp
                    if (port in 1..65535 && ip != null) {
                        remoteUdpPort = port
                        peerUdpAddress = InetSocketAddress(ip, port)
                    }
                    if (fromUdpAddress != null) {
                        peerUdpConfirmedRxMs = SystemClock.elapsedRealtime()
                    }
                    _usingUdp.value = isBidirectionalUdpActive()
                } else if (line.startsWith("UC|")) {
                    peerUdpConfirmedRxMs = SystemClock.elapsedRealtime()
                    _usingUdp.value = isBidirectionalUdpActive()
                }
            }
        }
    }

    private fun handlePeerDisconnected(isHost: Boolean) {
        if (isHost) {
            closeUdpPeerOnly()
            try {
                activeSocket?.close()
            } catch (_: Exception) {
            }
            activeSocket = null
            _opponentInput.value = null
            _pingMs.value = null
            val room = _activeRoom.value
            if (room != null) {
                _activeRoom.value = room.copy(
                    guestId = null,
                    guestName = null,
                    guestWeapon = null,
                    guestTier = null,
                    guestArmor = null,
                    memberUids = listOf(room.hostId),
                    guestReady = false,
                    status = "waiting",
                )
                _statusMessage.value = "Player 2 disconnected. Waiting for challenger..."
            }
        } else {
            _errorMessage.value = "Disconnected from host."
            disconnectAndReset()
        }
    }

    private fun closeUdpPeerOnly() {
        peerUdpAddress = null
        lastUdpRxMs = 0L
        peerUdpConfirmedRxMs = 0L
        _usingUdp.value = false
    }

    private fun handleIncomingControlJson(line: String, isHost: Boolean) {
        val obj = try {
            JSONObject(line)
        } catch (_: Exception) {
            return
        }
        when (obj.optString("type")) {
            "HELLO" -> if (isHost) {
                val room = _activeRoom.value ?: return
                val guestUid = obj.optString("uid").ifBlank { "lan_guest" }
                val guestName = sanitizeKnightName(obj.optString("name"))
                val guestWeapon = obj.optString("weapon", WeaponType.LONGSWORD.name)
                val guestTier = obj.optString("tier", ArmorTier.PEASANT.name)
                val armorArr = obj.optJSONArray("armor")
                val guestArmor = if (armorArr != null) {
                    List(armorArr.length()) { idx -> armorArr.optString(idx) }
                } else {
                    DuelRoom.defaultArmorNames()
                }
                val guestUdpPort = obj.optInt("udpPort", 0)
                val ip = remoteHostIp
                if (guestUdpPort in 1..65535 && ip != null) {
                    remoteUdpPort = guestUdpPort
                    peerUdpAddress = InetSocketAddress(ip, guestUdpPort)
                    sendUdpDatagramNow("UA|${udpSocket?.localPort ?: 0}")
                }
                val updated = room.copy(
                    guestId = guestUid,
                    guestName = guestName,
                    guestWeapon = guestWeapon,
                    guestTier = guestTier,
                    guestArmor = guestArmor,
                    memberUids = listOf(room.hostId, guestUid),
                    guestReady = false,
                )
                _activeRoom.value = updated
                _statusMessage.value = "$guestName joined! Tap DUEL when ready."
                sendRoomUpdate(updated)
                sendUdpPortControl()
            }

            "UDP_PORT" -> if (!isHost) {
                val hostUdpPort = obj.optInt("port", 0)
                val ip = remoteHostIp
                if (hostUdpPort in 1..65535 && ip != null) {
                    remoteUdpPort = hostUdpPort
                    peerUdpAddress = InetSocketAddress(ip, hostUdpPort)
                    sendUdpDatagramNow("UH|$localUid")
                }
            }

            "GUEST_READY" -> if (isHost) {
                val room = _activeRoom.value ?: return
                val updated = room.copy(guestReady = obj.optBoolean("ready", !room.guestReady))
                _activeRoom.value = updated
                sendRoomUpdate(updated)
            }

            "REMATCH_REQ" -> if (isHost) {
                onRemoteRematchRequested?.invoke() ?: advanceRematch(null)
            }

            "BACK_TO_LOBBY" -> if (isHost) {
                val room = _activeRoom.value ?: return
                val updated = room.copy(status = "waiting", hostReady = false, guestReady = false)
                _activeRoom.value = updated
                sendRoomUpdate(updated)
            }

            "ROOM" -> if (!isHost) {
                val room = decodeRoom(obj.optJSONObject("room") ?: return)
                if (room.status == "dueling" && _activeRoom.value?.roundNumber != room.roundNumber ||
                    _activeRoom.value?.status != "dueling" && room.status == "dueling"
                ) {
                    lastStateRoundRx = room.roundNumber
                    lastStateSeqRx = -1L
                    lastInputSeqRx = -1L
                }
                _activeRoom.value = room
                _statusMessage.value = if (room.status == "dueling") {
                    "Round ${room.roundNumber} underway!"
                } else {
                    "In ${room.hostName}'s pit. Waiting for host to start..."
                }
            }

            "EXIT" -> {
                handlePeerDisconnected(isHost)
            }
        }
    }

    private fun sendRoomUpdate(room: DuelRoom) {
        sendControlJson(
            JSONObject().apply {
                put("type", "ROOM")
                put("room", encodeRoom(room))
            },
        )
    }

    private fun sendControlJson(obj: JSONObject) {
        controlQueue.add(obj.toString())
        wakeWriter()
    }

    private fun registerNsdService(knightName: String, port: Int) {
        unregisterNsdService()
        val mgr = nsdManager ?: return
        acquireMulticastLock()
        val info = NsdServiceInfo().apply {
            serviceName = "Ironbound-$knightName".take(32)
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                registeredServiceName = serviceInfo.serviceName
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.w(TAG, "NSD registration failed: $errorCode")
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                registeredServiceName = null
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.w(TAG, "NSD unregistration failed: $errorCode")
            }
        }
        registrationListener = listener
        try {
            mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register NSD service", e)
        }
    }

    private fun unregisterNsdService() {
        val mgr = nsdManager
        val listener = registrationListener
        registrationListener = null
        registeredServiceName = null
        if (mgr != null && listener != null) {
            try {
                mgr.unregisterService(listener)
            } catch (_: Exception) {
            }
        }
    }

    private fun acquireMulticastLock() {
        try {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("ironbound_lan_nsd")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        } catch (e: Exception) {
            Log.w(TAG, "MulticastLock acquire skipped: ${e.message}")
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    private fun acquireLowLatencyWifiLock() {
        try {
            if (lowLatencyWifiLock == null) {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                lowLatencyWifiLock = wifiManager?.createWifiLock(mode, "ironbound_lan_low_latency")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (lowLatencyWifiLock?.isHeld == false) {
                lowLatencyWifiLock?.acquire()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Low-latency WifiLock skipped: ${e.message}")
        }
    }

    private fun releaseLowLatencyWifiLock() {
        try {
            if (lowLatencyWifiLock?.isHeld == true) {
                lowLatencyWifiLock?.release()
            }
        } catch (_: Exception) {
        }
    }

    private fun configureSocket(socket: Socket) {
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.trafficClass = 0x10 // IPTOS_LOWDELAY
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "LanMultiplayer"
        const val DEFAULT_PORT = 39471
        private const val SERVICE_TYPE = "_ironbound._tcp."
        private const val SERVICE_TYPE_PREFIX = "_ironbound._tcp"
        private const val PING_INTERVAL_MS = 650L
        private const val UDP_ALIVE_TIMEOUT_MS = 2200L

        fun shouldUseUdpOnly(
            lastUdpRxMs: Long,
            peerUdpConfirmedRxMs: Long,
            hasUdpSocketAndAddr: Boolean,
            forceTcpToo: Boolean,
            nowMs: Long,
        ): Boolean {
            if (forceTcpToo || !hasUdpSocketAndAddr) return false
            val localFresh = lastUdpRxMs > 0L && (nowMs - lastUdpRxMs) < UDP_ALIVE_TIMEOUT_MS
            val peerConfirmedFresh = peerUdpConfirmedRxMs > 0L && (nowMs - peerUdpConfirmedRxMs) < UDP_ALIVE_TIMEOUT_MS
            return localFresh && peerConfirmedFresh
        }

        private fun fmt3(v: Double): String = String.format(Locale.US, "%.3f", v)
        private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)

        fun encodeCompactInput(
            input: FighterControlInput,
            triggerKick: Boolean,
            standUpTaps: Long,
            yielded: Boolean,
            seq: Long,
        ): String {
            var flags = 0
            if (input.wantsGuard) flags = flags or 1
            if (input.wantsHalfSword) flags = flags or 2
            if (triggerKick) flags = flags or 4
            if (input.isDraggingBlade) flags = flags or 8
            if (yielded) flags = flags or 16
            return StringBuilder(64)
                .append("I|")
                .append(seq).append('|')
                .append(fmt3(input.moveX.toDouble())).append('|')
                .append(fmt3(input.handTargetX.toDouble())).append('|')
                .append(fmt3(input.handTargetY.toDouble())).append('|')
                .append(fmt3(input.bladeLocalAngle.toDouble())).append('|')
                .append(fmt2(input.thrustBoost.toDouble())).append('|')
                .append(standUpTaps).append('|')
                .append(flags)
                .toString()
        }

        fun decodeCompactInput(line: String, peerId: String): DuelInputDoc? {
            val p = line.split('|')
            if (p.size < 9 || p[0] != "I") return null
            val seq = p[1].toLongOrNull() ?: return null
            val flags = p[8].toIntOrNull() ?: 0
            return DuelInputDoc(
                id = peerId,
                userId = peerId,
                seq = seq,
                moveX = p[2].toDoubleOrNull() ?: 0.0,
                handTargetX = p[3].toDoubleOrNull() ?: 0.36,
                handTargetY = p[4].toDoubleOrNull() ?: 1.24,
                bladeLocalAngle = p[5].toDoubleOrNull() ?: 0.56,
                thrustBoost = p[6].toDoubleOrNull() ?: 0.0,
                standUpTaps = p[7].toLongOrNull() ?: 0L,
                wantsGuard = (flags and 1) != 0,
                wantsHalfSword = (flags and 2) != 0,
                triggerKick = (flags and 4) != 0,
                draggingBlade = (flags and 8) != 0,
                yielded = (flags and 16) != 0,
            )
        }

        fun encodeCompactState(s: DuelLiveStateDoc): String {
            var p1Flags = 0
            if (s.p1Grip == GripMode.HALF_SWORD.name) p1Flags = p1Flags or 1
            if (s.p1Guard) p1Flags = p1Flags or 2
            if (s.p1Fallen) p1Flags = p1Flags or 4
            if (s.p1Dead) p1Flags = p1Flags or 8
            if (s.p1Decap) p1Flags = p1Flags or 16
            if (s.p1HelmOff) p1Flags = p1Flags or 32

            var p2Flags = 0
            if (s.p2Grip == GripMode.HALF_SWORD.name) p2Flags = p2Flags or 1
            if (s.p2Guard) p2Flags = p2Flags or 2
            if (s.p2Fallen) p2Flags = p2Flags or 4
            if (s.p2Dead) p2Flags = p2Flags or 8
            if (s.p2Decap) p2Flags = p2Flags or 16
            if (s.p2HelmOff) p2Flags = p2Flags or 32

            val cleanBanner = s.statusBanner.replace('|', ' ')
            val cleanOutcome = s.outcome.replace('|', '_')
            return StringBuilder(196)
                .append("S|")
                .append(s.seq).append('|')
                .append(s.roundNumber).append('|')
                .append(fmt2(s.boutTime)).append('|')
                .append(cleanOutcome).append('|')
                .append(cleanBanner).append('|')
                .append(s.landedHits).append('|')
                .append(s.parries).append('|')
                .append(s.gapCrits).append('|')
                .append(fmt3(s.p1X)).append('|')
                .append(fmt2(s.p1Vx)).append('|')
                .append(fmt3(s.p1Hp)).append('|')
                .append(fmt2(s.p1Stamina)).append('|')
                .append(fmt2(s.p1Balance)).append('|')
                .append(fmt2(s.p1Bleed)).append('|')
                .append(fmt3(s.p1HandX)).append('|')
                .append(fmt3(s.p1HandY)).append('|')
                .append(fmt3(s.p1BladeAngle)).append('|')
                .append(fmt2(s.p1Lean)).append('|')
                .append(fmt2(s.p1StandUp)).append('|')
                .append(p1Flags).append('|')
                .append(fmt3(s.p2X)).append('|')
                .append(fmt2(s.p2Vx)).append('|')
                .append(fmt3(s.p2Hp)).append('|')
                .append(fmt2(s.p2Stamina)).append('|')
                .append(fmt2(s.p2Balance)).append('|')
                .append(fmt2(s.p2Bleed)).append('|')
                .append(fmt3(s.p2HandX)).append('|')
                .append(fmt3(s.p2HandY)).append('|')
                .append(fmt3(s.p2BladeAngle)).append('|')
                .append(fmt2(s.p2Lean)).append('|')
                .append(fmt2(s.p2StandUp)).append('|')
                .append(p2Flags)
                .toString()
        }

        fun decodeCompactState(line: String, hostId: String): DuelLiveStateDoc? {
            val p = line.split('|')
            if (p.size < 33 || p[0] != "S") return null
            val seq = p[1].toLongOrNull() ?: return null
            val p1Flags = p[20].toIntOrNull() ?: 0
            val p2Flags = p[32].toIntOrNull() ?: 0
            return DuelLiveStateDoc(
                id = "live",
                hostId = hostId,
                seq = seq,
                roundNumber = p[2].toLongOrNull() ?: 1L,
                boutTime = p[3].toDoubleOrNull() ?: 0.0,
                outcome = p[4].ifBlank { "NONE" },
                statusBanner = p[5],
                landedHits = p[6].toLongOrNull() ?: 0L,
                parries = p[7].toLongOrNull() ?: 0L,
                gapCrits = p[8].toLongOrNull() ?: 0L,
                p1X = p[9].toDoubleOrNull() ?: -1.35,
                p1Vx = p[10].toDoubleOrNull() ?: 0.0,
                p1Hp = p[11].toDoubleOrNull() ?: 1.0,
                p1Stamina = p[12].toDoubleOrNull() ?: 1.0,
                p1Balance = p[13].toDoubleOrNull() ?: 1.0,
                p1Bleed = p[14].toDoubleOrNull() ?: 0.0,
                p1HandX = p[15].toDoubleOrNull() ?: -0.99,
                p1HandY = p[16].toDoubleOrNull() ?: 1.24,
                p1BladeAngle = p[17].toDoubleOrNull() ?: 0.58,
                p1Lean = p[18].toDoubleOrNull() ?: 0.0,
                p1StandUp = p[19].toDoubleOrNull() ?: 0.0,
                p1Grip = if ((p1Flags and 1) != 0) GripMode.HALF_SWORD.name else GripMode.STANDARD.name,
                p1Guard = (p1Flags and 2) != 0,
                p1Fallen = (p1Flags and 4) != 0,
                p1Dead = (p1Flags and 8) != 0,
                p1Decap = (p1Flags and 16) != 0,
                p1HelmOff = (p1Flags and 32) != 0,
                p2X = p[21].toDoubleOrNull() ?: 1.35,
                p2Vx = p[22].toDoubleOrNull() ?: 0.0,
                p2Hp = p[23].toDoubleOrNull() ?: 1.0,
                p2Stamina = p[24].toDoubleOrNull() ?: 1.0,
                p2Balance = p[25].toDoubleOrNull() ?: 1.0,
                p2Bleed = p[26].toDoubleOrNull() ?: 0.0,
                p2HandX = p[27].toDoubleOrNull() ?: 0.99,
                p2HandY = p[28].toDoubleOrNull() ?: 1.24,
                p2BladeAngle = p[29].toDoubleOrNull() ?: 2.56,
                p2Lean = p[30].toDoubleOrNull() ?: 0.0,
                p2StandUp = p[31].toDoubleOrNull() ?: 0.0,
                p2Grip = if ((p2Flags and 1) != 0) GripMode.HALF_SWORD.name else GripMode.STANDARD.name,
                p2Guard = (p2Flags and 2) != 0,
                p2Fallen = (p2Flags and 4) != 0,
                p2Dead = (p2Flags and 8) != 0,
                p2Decap = (p2Flags and 16) != 0,
                p2HelmOff = (p2Flags and 32) != 0,
            )
        }

        fun parseHostAndPort(raw: String): Pair<String, Int>? {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return null
            val parts = trimmed.split(":")
            if (parts.size > 2) return null
            val host = parts[0].trim()
            if (host.isBlank()) return null
            val port = if (parts.size == 2) {
                parts[1].trim().toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            } else {
                DEFAULT_PORT
            }
            return host to port
        }

        fun findPreferredLocalIpv4(): String? {
            return try {
                val candidates = ArrayList<Pair<Int, String>>()
                val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
                while (ifaces.hasMoreElements()) {
                    val iface = ifaces.nextElement()
                    if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                    val name = iface.name.lowercase()
                    val priority = when {
                        name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan") -> 0
                        name.startsWith("eth") -> 1
                        else -> 2
                    }
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            candidates.add(priority to (addr.hostAddress ?: continue))
                        }
                    }
                }
                candidates.minByOrNull { it.first }?.second
            } catch (_: Exception) {
                null
            }
        }

        private fun encodeRoom(room: DuelRoom): JSONObject = JSONObject().apply {
            put("id", room.id)
            put("roomCode", room.roomCode)
            put("title", room.title)
            put("hostId", room.hostId)
            put("hostName", room.hostName)
            put("hostWeapon", room.hostWeapon)
            put("hostTier", room.hostTier)
            put("hostArmor", JSONArray(room.hostArmor))
            put("guestId", room.guestId ?: JSONObject.NULL)
            put("guestName", room.guestName ?: JSONObject.NULL)
            put("guestWeapon", room.guestWeapon ?: JSONObject.NULL)
            put("guestTier", room.guestTier ?: JSONObject.NULL)
            put("guestArmor", if (room.guestArmor != null) JSONArray(room.guestArmor) else JSONObject.NULL)
            put("memberUids", JSONArray(room.memberUids))
            put("hostReady", room.hostReady)
            put("guestReady", room.guestReady)
            put("status", room.status)
            put("roundNumber", room.roundNumber)
            put("winnerId", room.winnerId ?: JSONObject.NULL)
        }

        private fun decodeRoom(obj: JSONObject): DuelRoom {
            fun optArrayStrings(key: String): List<String> {
                val arr = obj.optJSONArray(key) ?: return emptyList()
                return List(arr.length()) { idx -> arr.optString(idx) }
            }
            fun optNullable(key: String): String? =
                if (obj.isNull(key)) null else obj.optString(key).takeIf { it.isNotBlank() }

            return DuelRoom(
                id = obj.optString("id"),
                roomCode = obj.optString("roomCode"),
                title = obj.optString("title", "LAN Pit"),
                hostId = obj.optString("hostId"),
                hostName = obj.optString("hostName", "Host Knight"),
                hostWeapon = obj.optString("hostWeapon", WeaponType.LONGSWORD.name),
                hostTier = obj.optString("hostTier", ArmorTier.PEASANT.name),
                hostArmor = optArrayStrings("hostArmor").ifEmpty { DuelRoom.defaultArmorNames() },
                guestId = optNullable("guestId"),
                guestName = optNullable("guestName"),
                guestWeapon = optNullable("guestWeapon"),
                guestTier = optNullable("guestTier"),
                guestArmor = if (obj.isNull("guestArmor")) null else optArrayStrings("guestArmor"),
                memberUids = optArrayStrings("memberUids"),
                openPublic = false,
                publicWaiting = false,
                hostReady = obj.optBoolean("hostReady", false),
                guestReady = obj.optBoolean("guestReady", false),
                status = obj.optString("status", "waiting"),
                roundNumber = obj.optLong("roundNumber", 1L),
                winnerId = optNullable("winnerId"),
            )
        }
    }
}
