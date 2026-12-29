package com.example.game

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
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
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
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

    private var serverSocket: ServerSocket? = null
    private var activeSocket: Socket? = null
    private var acceptJob: Job? = null
    private var readerJob: Job? = null
    private var writerJob: Job? = null

    private val controlChannel = Channel<String>(capacity = 48)
    private val latestRealtimeJson = AtomicReference<String?>(null)
    private val realtimeSignal = Channel<Unit>(capacity = Channel.CONFLATED)

    private var multicastLock: WifiManager.MulticastLock? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var registeredServiceName: String? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val resolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val resolving = AtomicBoolean(false)

    private var onRemoteRematchRequested: (() -> Unit)? = null

    fun setOnRemoteRematchRequested(callback: (() -> Unit)?) {
        onRemoteRematchRequested = callback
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
                    startIoLoops(client, isHost = true)
                    // Send initial host room immediately in case guest is listening
                    _activeRoom.value?.let { sendRoomUpdate(it) }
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
                startIoLoops(sock, isHost = false)
                sendControlJson(
                    JSONObject().apply {
                        put("type", "HELLO")
                        put("uid", localUid)
                        put("name", cleanName)
                        put("weapon", progress.selectedWeapon.name)
                        put("tier", progress.selectedPlayerTier.name)
                        put("armor", JSONArray(armorNames))
                    },
                )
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
                },
            )
        }
    }

    fun sendLiveState(doc: DuelLiveStateDoc) {
        if (_role.value != LanConnectionRole.HOST || activeSocket == null) return
        val json = encodeLiveState(doc).toString()
        latestRealtimeJson.set(json)
        realtimeSignal.trySend(Unit)
    }

    fun sendGuestInput(
        input: FighterControlInput,
        standUpTaps: Long,
        yielded: Boolean,
        seq: Long,
    ) {
        if (_role.value != LanConnectionRole.GUEST || activeSocket == null) return
        val json = encodeInput(localUid, input, standUpTaps, yielded, seq).toString()
        latestRealtimeJson.set(json)
        realtimeSignal.trySend(Unit)
    }

    fun disconnectAndReset() {
        if (activeSocket != null) {
            try {
                controlChannel.trySend(JSONObject().put("type", "EXIT").toString())
            } catch (_: Exception) {
            }
        }
        unregisterNsdService()
        acceptJob?.cancel()
        acceptJob = null
        readerJob?.cancel()
        readerJob = null
        writerJob?.cancel()
        writerJob = null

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

        latestRealtimeJson.set(null)
        while (controlChannel.tryReceive().isSuccess) {
            // Drain stale messages
        }
        _opponentInput.value = null
        _liveState.value = null
        _activeRoom.value = null
        _role.value = LanConnectionRole.NONE
        if (discoveryListener == null) {
            releaseMulticastLock()
        }
    }

    fun close() {
        stopDiscovery()
        disconnectAndReset()
        releaseMulticastLock()
        scope.cancel()
    }

    private fun startIoLoops(socket: Socket, isHost: Boolean) {
        readerJob?.cancel()
        writerJob?.cancel()

        writerJob = scope.launch {
            try {
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                while (isActive && !socket.isClosed) {
                    var wroteAny = false
                    while (true) {
                        val ctrl = controlChannel.tryReceive().getOrNull() ?: break
                        writer.write(ctrl)
                        writer.newLine()
                        wroteAny = true
                    }
                    val rt = latestRealtimeJson.getAndSet(null)
                    if (rt != null) {
                        writer.write(rt)
                        writer.newLine()
                        wroteAny = true
                    }
                    if (wroteAny) {
                        writer.flush()
                    }
                    // Wait briefly for next signal or control frame
                    val nextCtrl = controlChannel.tryReceive().getOrNull()
                    if (nextCtrl != null) {
                        writer.write(nextCtrl)
                        writer.newLine()
                        writer.flush()
                    } else if (latestRealtimeJson.get() == null) {
                        delay(8L)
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
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) continue
                    handleIncomingLine(line, isHost)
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

    private fun handlePeerDisconnected(isHost: Boolean) {
        if (isHost) {
            try {
                activeSocket?.close()
            } catch (_: Exception) {
            }
            activeSocket = null
            _opponentInput.value = null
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

    private fun handleIncomingLine(line: String, isHost: Boolean) {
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
                _activeRoom.value = room
                _statusMessage.value = if (room.status == "dueling") {
                    "Round ${room.roundNumber} underway!"
                } else {
                    "In ${room.hostName}'s pit. Waiting for host to start..."
                }
            }

            "INPUT" -> if (isHost) {
                _opponentInput.value = decodeInput(obj)
            }

            "STATE" -> if (!isHost) {
                _liveState.value = decodeLiveState(obj)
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
        controlChannel.trySend(obj.toString())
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

    private fun configureSocket(socket: Socket) {
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "LanMultiplayer"
        const val DEFAULT_PORT = 39471
        private const val SERVICE_TYPE = "_ironbound._tcp."
        private const val SERVICE_TYPE_PREFIX = "_ironbound._tcp"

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

        private fun encodeInput(
            uid: String,
            input: FighterControlInput,
            standUpTaps: Long,
            yielded: Boolean,
            seq: Long,
        ): JSONObject = JSONObject().apply {
            put("type", "INPUT")
            put("userId", uid)
            put("moveX", input.moveX.toDouble())
            put("handTargetX", input.handTargetX.toDouble())
            put("handTargetY", input.handTargetY.toDouble())
            put("bladeLocalAngle", input.bladeLocalAngle.toDouble())
            put("wantsGuard", input.wantsGuard)
            put("wantsHalfSword", input.wantsHalfSword)
            put("triggerKick", input.triggerKick)
            put("draggingBlade", input.isDraggingBlade)
            put("thrustBoost", input.thrustBoost.toDouble())
            put("standUpTaps", standUpTaps)
            put("yielded", yielded)
            put("seq", seq)
        }

        private fun decodeInput(obj: JSONObject): DuelInputDoc = DuelInputDoc(
            id = obj.optString("userId"),
            userId = obj.optString("userId"),
            moveX = obj.optDouble("moveX", 0.0),
            handTargetX = obj.optDouble("handTargetX", 0.36),
            handTargetY = obj.optDouble("handTargetY", 1.24),
            bladeLocalAngle = obj.optDouble("bladeLocalAngle", 0.56),
            wantsGuard = obj.optBoolean("wantsGuard", false),
            wantsHalfSword = obj.optBoolean("wantsHalfSword", false),
            triggerKick = obj.optBoolean("triggerKick", false),
            draggingBlade = obj.optBoolean("draggingBlade", false),
            thrustBoost = obj.optDouble("thrustBoost", 0.0),
            standUpTaps = obj.optLong("standUpTaps", 0L),
            yielded = obj.optBoolean("yielded", false),
            seq = obj.optLong("seq", 0L),
        )

        private fun encodeLiveState(s: DuelLiveStateDoc): JSONObject = JSONObject().apply {
            put("type", "STATE")
            put("hostId", s.hostId)
            put("roundNumber", s.roundNumber)
            put("boutTime", s.boutTime)
            put("outcome", s.outcome)
            put("statusBanner", s.statusBanner)
            put("landedHits", s.landedHits)
            put("parries", s.parries)
            put("gapCrits", s.gapCrits)
            put("p1X", s.p1X)
            put("p1Vx", s.p1Vx)
            put("p1Hp", s.p1Hp)
            put("p1Stamina", s.p1Stamina)
            put("p1Balance", s.p1Balance)
            put("p1Bleed", s.p1Bleed)
            put("p1HandX", s.p1HandX)
            put("p1HandY", s.p1HandY)
            put("p1BladeAngle", s.p1BladeAngle)
            put("p1Lean", s.p1Lean)
            put("p1Grip", s.p1Grip)
            put("p1Guard", s.p1Guard)
            put("p1Fallen", s.p1Fallen)
            put("p1Dead", s.p1Dead)
            put("p1Decap", s.p1Decap)
            put("p1HelmOff", s.p1HelmOff)
            put("p1StandUp", s.p1StandUp)
            put("p2X", s.p2X)
            put("p2Vx", s.p2Vx)
            put("p2Hp", s.p2Hp)
            put("p2Stamina", s.p2Stamina)
            put("p2Balance", s.p2Balance)
            put("p2Bleed", s.p2Bleed)
            put("p2HandX", s.p2HandX)
            put("p2HandY", s.p2HandY)
            put("p2BladeAngle", s.p2BladeAngle)
            put("p2Lean", s.p2Lean)
            put("p2Grip", s.p2Grip)
            put("p2Guard", s.p2Guard)
            put("p2Fallen", s.p2Fallen)
            put("p2Dead", s.p2Dead)
            put("p2Decap", s.p2Decap)
            put("p2HelmOff", s.p2HelmOff)
            put("p2StandUp", s.p2StandUp)
            put("seq", s.seq)
        }

        private fun decodeLiveState(obj: JSONObject): DuelLiveStateDoc = DuelLiveStateDoc(
            hostId = obj.optString("hostId"),
            roundNumber = obj.optLong("roundNumber", 1L),
            boutTime = obj.optDouble("boutTime", 0.0),
            outcome = obj.optString("outcome", "NONE"),
            statusBanner = obj.optString("statusBanner", ""),
            landedHits = obj.optLong("landedHits", 0L),
            parries = obj.optLong("parries", 0L),
            gapCrits = obj.optLong("gapCrits", 0L),
            p1X = obj.optDouble("p1X", -1.35),
            p1Vx = obj.optDouble("p1Vx", 0.0),
            p1Hp = obj.optDouble("p1Hp", 1.0),
            p1Stamina = obj.optDouble("p1Stamina", 1.0),
            p1Balance = obj.optDouble("p1Balance", 1.0),
            p1Bleed = obj.optDouble("p1Bleed", 0.0),
            p1HandX = obj.optDouble("p1HandX", -0.99),
            p1HandY = obj.optDouble("p1HandY", 1.24),
            p1BladeAngle = obj.optDouble("p1BladeAngle", 0.58),
            p1Lean = obj.optDouble("p1Lean", 0.0),
            p1Grip = obj.optString("p1Grip", GripMode.STANDARD.name),
            p1Guard = obj.optBoolean("p1Guard", false),
            p1Fallen = obj.optBoolean("p1Fallen", false),
            p1Dead = obj.optBoolean("p1Dead", false),
            p1Decap = obj.optBoolean("p1Decap", false),
            p1HelmOff = obj.optBoolean("p1HelmOff", false),
            p1StandUp = obj.optDouble("p1StandUp", 0.0),
            p2X = obj.optDouble("p2X", 1.35),
            p2Vx = obj.optDouble("p2Vx", 0.0),
            p2Hp = obj.optDouble("p2Hp", 1.0),
            p2Stamina = obj.optDouble("p2Stamina", 1.0),
            p2Balance = obj.optDouble("p2Balance", 1.0),
            p2Bleed = obj.optDouble("p2Bleed", 0.0),
            p2HandX = obj.optDouble("p2HandX", 0.99),
            p2HandY = obj.optDouble("p2HandY", 1.24),
            p2BladeAngle = obj.optDouble("p2BladeAngle", 2.56),
            p2Lean = obj.optDouble("p2Lean", 0.0),
            p2Grip = obj.optString("p2Grip", GripMode.STANDARD.name),
            p2Guard = obj.optBoolean("p2Guard", false),
            p2Fallen = obj.optBoolean("p2Fallen", false),
            p2Dead = obj.optBoolean("p2Dead", false),
            p2Decap = obj.optBoolean("p2Decap", false),
            p2HelmOff = obj.optBoolean("p2HelmOff", false),
            p2StandUp = obj.optDouble("p2StandUp", 0.0),
            seq = obj.optLong("seq", 0L),
        )
    }
}
