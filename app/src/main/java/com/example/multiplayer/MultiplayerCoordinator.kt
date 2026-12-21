package com.example.multiplayer

import android.content.Context
import com.example.model.GameWorld
import com.example.model.PondTheme
import com.example.model.SimulationEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

data class MultiplayerUiState(
    val localPeerId: String = "",
    val localDisplayName: String = "You",
    val hasPermissions: Boolean = false,
    val isScanning: Boolean = false,
    val activeWorld: GameWorld = GameWorld.DEFAULT,
    val activeTheme: PondTheme = PondTheme.TWILIGHT,
    val maxPlayersForWorld: Int = 8,
    val barSlots: List<BarSlotInfo> = emptyList(),
    val localBarRecency: List<BarRecencyRecord> = emptyList(),
    val nearbyPeers: List<NearbyPeer> = emptyList(),
    val savedPlayers: List<PlayerProfileSummary> = emptyList(),
    val blockedPeers: List<BlockedPeerEntity> = emptyList(),
    val incomingInvites: List<PendingGameInvite> = emptyList(),
    val selectedProfilePeerId: String? = null,
    val selectedProfile: PlayerProfileSummary? = null,
    val selectedProfileAchievements: List<MutualAchievement> = emptyList(),
    val activeSession: ActiveMultiplayerSession? = null,
    val statusBanner: String? = null
)

/**
 * Coordinates Google Play Services Nearby peer mesh, block-list enforcement,
 * reverse-recency bar allocation, deterministic input broadcast, RTT health monitoring,
 * and mutual achievement recording inside Room.
 */
class MultiplayerCoordinator(
    context: Context,
    private val scope: CoroutineScope,
    val localPeerId: String,
    private var localDisplayName: String,
    private val onStartSharedPond: (ActiveMultiplayerSession) -> Unit,
    private val onRemoteInputReceived: (ScheduledMultiplayerInput) -> Unit,
    private val onRequestLocalStateHash: () -> Pair<Long, Long>, // (simTick, stateHash)
    private val onLocalSessionEnded: () -> Unit
) {
    private val database = MultiplayerDatabase.getInstance(context)
    private val repository = MultiplayerRepository(database)

    @Volatile
    private var blockedIdsCache: Set<String> = emptySet()

    private val peerRecencyCache = mutableMapOf<String, List<Int>>()
    private val pendingInviteTargetByEndpoint = mutableMapOf<String, Pair<String, String>>() // endpoint -> (inviteId, peerId)
    private var inputSeq = 0L
    private var pingSeq = 0L
    private var heartbeatJob: Job? = null
    private var statusClearJob: Job? = null
    private var profileObserveJob: Job? = null
    private var worldRecencyJob: Job? = null

    // Active session mutual achievement accumulators
    private val accumByPartner = mutableMapOf<String, PartnerAccumulator>()
    private var totalHeartbeatsSent = 0
    private var healthyHeartbeats = 0

    private class PartnerAccumulator(
        var onBeatSelf: Int = 0,
        var onBeatPartner: Int = 0,
        var bloomsSelf: Int = 0,
        var bloomsPartner: Int = 0,
        var assistsSelf: Int = 0,
        var assistsPartner: Int = 0,
        var maxChain: Int = 1,
        var bellAlternations: Int = 0,
        var lastBellPeerId: String = "",
        var selfBars: MutableSet<Int> = linkedSetOf(),
        var partnerBars: MutableSet<Int> = linkedSetOf()
    )

    private val nearbyManager = NearbyConnectionsManager(
        context = context,
        isPeerBlocked = { peerId -> peerId in blockedIdsCache },
        onEndpointDiscovered = ::handleEndpointDiscovered,
        onEndpointLost = ::handleEndpointLost,
        onPeerConnected = ::handlePeerConnected,
        onPeerDisconnected = ::handlePeerDisconnected,
        onPayloadBytes = ::handlePayloadReceived,
        onTransportError = { msg -> showBanner(msg) }
    )

    private val _state = MutableStateFlow(
        MultiplayerUiState(
            localPeerId = localPeerId,
            localDisplayName = localDisplayName.ifBlank { "You" },
            hasPermissions = nearbyManager.hasPermissions(),
            maxPlayersForWorld = BarAllocationEngine.maxBarsFor(GameWorld.DEFAULT, PondTheme.TWILIGHT),
            barSlots = BarAllocationEngine.describeBars(GameWorld.DEFAULT, PondTheme.TWILIGHT)
        )
    )
    val state: StateFlow<MultiplayerUiState> = _state.asStateFlow()

    init {
        scope.launch {
            repository.ensureLocalSelf(localPeerId, localDisplayName.ifBlank { "You" })
        }

        scope.launch {
            combine(
                repository.otherPlayers,
                repository.blockedPeers,
                _state
            ) { players, blocked, current ->
                Triple(players, blocked, current.nearbyPeers)
            }.collect { (players, blocked, nearby) ->
                val blockedSet = blocked.map { it.peerId }.toSet()
                blockedIdsCache = blockedSet
                val nearbyIds = nearby.map { it.peerId }.toSet()
                val sessionPeers = _state.value.activeSession?.peers.orEmpty()
                val summaries = players
                    .filter { it.peerId !in blockedSet }
                    .map { entity ->
                        PlayerProfileSummary(
                            peerId = entity.peerId,
                            displayName = entity.displayName,
                            avatarHue = entity.avatarHue,
                            lastSeenEpochMs = entity.lastSeenEpochMs,
                            totalCoopSessions = entity.totalCoopSessions,
                            totalSharedMinutes = entity.totalSharedMinutes,
                            source = entity.source,
                            isLocalSelf = false,
                            isOnlineNearby = entity.peerId in nearbyIds,
                            isConnectedInSession = entity.peerId in sessionPeers,
                            assignedBarIndex = sessionPeers[entity.peerId]?.assignedBarIndex
                        )
                    }
                _state.update { s ->
                    s.copy(
                        savedPlayers = summaries,
                        blockedPeers = blocked,
                        incomingInvites = s.incomingInvites.filter { it.fromPeerId !in blockedSet },
                        nearbyPeers = s.nearbyPeers.filter { it.peerId !in blockedSet }
                    )
                }
            }
        }

        observeWorldMetadata(GameWorld.DEFAULT, PondTheme.TWILIGHT)
    }

    fun updateWorldAndTheme(world: GameWorld, theme: PondTheme) {
        val current = _state.value
        if (current.activeWorld == world && current.activeTheme == theme) return
        val bars = BarAllocationEngine.describeBars(world, theme)
        _state.update {
            it.copy(
                activeWorld = world,
                activeTheme = theme,
                maxPlayersForWorld = bars.size,
                barSlots = bars
            )
        }
        observeWorldMetadata(world, theme)
    }

    private fun observeWorldMetadata(world: GameWorld, theme: PondTheme) {
        worldRecencyJob?.cancel()
        worldRecencyJob = scope.launch {
            repository.observeBarRecency(localPeerId, world.name).collect { records ->
                _state.update { it.copy(localBarRecency = records) }
            }
        }
        val selectedId = _state.value.selectedProfilePeerId
        if (selectedId != null) {
            observeProfile(selectedId)
        }
    }

    fun refreshPermissions() {
        _state.update { it.copy(hasPermissions = nearbyManager.hasPermissions()) }
    }

    fun startScanning() {
        refreshPermissions()
        if (!_state.value.hasPermissions) {
            showBanner("Grant Nearby Devices permissions to discover friends.")
            return
        }
        nearbyManager.startMesh(localPeerId, localDisplayName.ifBlank { "You" })
        _state.update { it.copy(isScanning = true) }
        showBanner("Scanning nearby via Google Play Services…")
    }

    fun stopScanning() {
        nearbyManager.stopMesh()
        _state.update { it.copy(isScanning = false) }
    }

    fun addManualPlayer(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            showBanner("Enter a player name first.")
            return
        }
        val peerId = "local_${UUID.randomUUID().toString().take(8)}"
        scope.launch {
            repository.addOrUpdatePlayer(peerId, clean, source = "MANUAL")
            // Seed initial bar recency metadata so the player immediately owns a dynamic bar lane
            val maxBars = _state.value.maxPlayersForWorld
            val initialBar = (peerId.hashCode().and(Int.MAX_VALUE)) % maxBars
            repository.recordBarPlayed(peerId, _state.value.activeWorld.name, initialBar)
            showBanner("Added $clean to your roster.")
        }
    }

    fun addNearbyPlayerToRoster(peer: NearbyPeer) {
        if (peer.peerId in blockedIdsCache) return
        scope.launch {
            repository.addOrUpdatePlayer(peer.peerId, peer.displayName, source = "NEARBY")
            nearbyManager.requestConnection(peer.endpointId)
            showBanner("Saved ${peer.displayName} and connecting…")
        }
    }

    fun deletePlayer(peerId: String) {
        scope.launch {
            repository.deletePlayer(peerId)
            if (_state.value.selectedProfilePeerId == peerId) {
                closeProfile()
            }
            nearbyManager.connectedEndpointForPeer(peerId)?.let { endpoint ->
                nearbyManager.disconnectEndpoint(endpoint)
            }
            showBanner("Player removed from local roster.")
        }
    }

    fun blockPlayer(peerId: String, displayName: String) {
        scope.launch {
            repository.blockPlayer(peerId, displayName)
            blockedIdsCache = blockedIdsCache + peerId
            nearbyManager.connectedEndpointForPeer(peerId)?.let { endpoint ->
                nearbyManager.disconnectEndpoint(endpoint)
            }
            _state.update { s ->
                s.copy(
                    nearbyPeers = s.nearbyPeers.filterNot { it.peerId == peerId },
                    incomingInvites = s.incomingInvites.filterNot { it.fromPeerId == peerId },
                    activeSession = s.activeSession?.let { sess ->
                        val updatedPeers = sess.peers - peerId
                        sess.copy(
                            peers = updatedPeers,
                            connectionAlert = sess.connectionAlert?.takeUnless { it.affectedPeerId == peerId }
                        )
                    }
                )
            }
            showBanner("$displayName blocked. Future requests will be ignored.")
        }
    }

    fun unblockPlayer(peerId: String) {
        scope.launch {
            repository.unblockPlayer(peerId)
            blockedIdsCache = blockedIdsCache - peerId
            showBanner("Player unblocked.")
        }
    }

    fun openProfile(peerId: String) {
        _state.update { it.copy(selectedProfilePeerId = peerId) }
        observeProfile(peerId)
    }

    fun closeProfile() {
        profileObserveJob?.cancel()
        _state.update {
            it.copy(
                selectedProfilePeerId = null,
                selectedProfile = null,
                selectedProfileAchievements = emptyList()
            )
        }
    }

    private fun observeProfile(peerId: String) {
        profileObserveJob?.cancel()
        val worldKey = _state.value.activeWorld.name
        val maxBars = _state.value.maxPlayersForWorld
        profileObserveJob = scope.launch {
            combine(
                repository.observePlayer(peerId),
                repository.observeBarRecency(peerId, worldKey),
                repository.observeMutualSessions(peerId)
            ) { entity, recency, sessions ->
                Triple(entity, recency, sessions)
            }.collect { (entity, recency, sessions) ->
                if (entity == null) return@collect
                val nearbyOnline = _state.value.nearbyPeers.any { it.peerId == peerId }
                val sessionPeer = _state.value.activeSession?.peers?.get(peerId)
                val preferredBar = sessionPeer?.assignedBarIndex
                    ?: BarAllocationEngine.preferredBarIndex(
                        world = _state.value.activeWorld,
                        theme = _state.value.activeTheme,
                        recencyDesc = recency,
                        fallbackSeed = peerId
                    )
                val summary = PlayerProfileSummary(
                    peerId = entity.peerId,
                    displayName = entity.displayName,
                    avatarHue = entity.avatarHue,
                    lastSeenEpochMs = entity.lastSeenEpochMs,
                    totalCoopSessions = entity.totalCoopSessions,
                    totalSharedMinutes = entity.totalSharedMinutes,
                    source = entity.source,
                    isLocalSelf = entity.isLocalSelf,
                    isOnlineNearby = nearbyOnline,
                    isConnectedInSession = sessionPeer != null,
                    assignedBarIndex = preferredBar,
                    barRecency = recency
                )
                val achievements = MutualAchievementEngine.compute(
                    partnerName = entity.displayName,
                    sessions = sessions,
                    maxPossibleBars = maxBars
                )
                _state.update {
                    it.copy(
                        selectedProfile = summary,
                        selectedProfileAchievements = achievements
                    )
                }
            }
        }
    }

    /**
     * Sends a direct Google Play Services Nearby play request to [targetPeerId].
     */
    fun sendGameInvite(targetPeerId: String, targetDisplayName: String) {
        if (targetPeerId in blockedIdsCache) {
            showBanner("Unblock $targetDisplayName before inviting them.")
            return
        }
        val endpoint = nearbyManager.connectedEndpointForPeer(targetPeerId)
            ?: _state.value.nearbyPeers.firstOrNull { it.peerId == targetPeerId }?.endpointId

        val inviteId = UUID.randomUUID().toString()
        val world = _state.value.activeWorld
        val theme = _state.value.activeTheme
        val seed = System.currentTimeMillis() and 0x7FFFFFFFL

        scope.launch {
            val myRecency = repository.getRecencyBarOrderDesc(localPeerId, world.name)
            if (endpoint != null && nearbyManager.connectedEndpointForPeer(targetPeerId) != null) {
                val payload = MultiplayerPacketCodec.encodeInvite(
                    inviteId = inviteId,
                    fromPeerId = localPeerId,
                    fromName = localDisplayName.ifBlank { "You" },
                    world = world,
                    theme = theme,
                    sessionSeed = seed,
                    recencyBars = myRecency
                )
                nearbyManager.sendBytes(endpoint, payload)
                showBanner("Sent play request to $targetDisplayName.")
            } else if (endpoint != null) {
                pendingInviteTargetByEndpoint[endpoint] = inviteId to targetPeerId
                nearbyManager.requestConnection(endpoint)
                showBanner("Connecting to $targetDisplayName to send invite…")
            } else {
                showBanner("Bring $targetDisplayName nearby with Bluetooth/Wi-Fi on to invite.")
            }
        }
    }

    fun acceptInvite(invite: PendingGameInvite) {
        if (invite.fromPeerId in blockedIdsCache) {
            _state.update { it.copy(incomingInvites = it.incomingInvites - invite) }
            return
        }
        scope.launch {
            repository.addOrUpdatePlayer(invite.fromPeerId, invite.fromDisplayName, source = "NEARBY")
            val myRecency = repository.getRecencyBarOrderDesc(localPeerId, invite.gameWorld.name)
            peerRecencyCache[invite.fromPeerId] = invite.hostBarRecencyOrder
            val payload = MultiplayerPacketCodec.encodeAccept(
                inviteId = invite.inviteId,
                peerId = localPeerId,
                displayName = localDisplayName.ifBlank { "You" },
                recencyBars = myRecency
            )
            nearbyManager.sendBytes(invite.fromEndpointId, payload)
            _state.update { it.copy(incomingInvites = it.incomingInvites.filterNot { i -> i.inviteId == invite.inviteId }) }
            showBanner("Joining ${invite.fromDisplayName}'s pond…")
        }
    }

    fun declineInvite(invite: PendingGameInvite) {
        val payload = MultiplayerPacketCodec.encodeDecline(invite.inviteId, localPeerId)
        nearbyManager.sendBytes(invite.fromEndpointId, payload)
        _state.update { it.copy(incomingInvites = it.incomingInvites.filterNot { i -> i.inviteId == invite.inviteId }) }
    }

    /**
     * Launches a synchronized solo-host preview pond (e.g., if testing or waiting for friends)
     * or starts a full multi-device session when peers accept.
     */
    fun startHostSessionForConnectedPeers() {
        val world = _state.value.activeWorld
        val theme = _state.value.activeTheme
        val seed = System.currentTimeMillis() and 0x7FFFFFFFL
        scope.launch {
            val myRecency = repository.getRecencyBarOrderDesc(localPeerId, world.name)
            peerRecencyCache[localPeerId] = myRecency
            val connected = _state.value.nearbyPeers.mapNotNull { np ->
                val ep = nearbyManager.connectedEndpointForPeer(np.peerId)
                if (ep != null && np.peerId !in blockedIdsCache) np to ep else null
            }
            val orderedIds = buildList {
                add(localPeerId)
                connected.forEach { (np, _) -> add(np.peerId) }
            }
            val maxBars = BarAllocationEngine.maxBarsFor(world, theme)
            val barMap = BarAllocationEngine.allocateBars(
                world = world,
                theme = theme,
                orderedPeerIds = orderedIds,
                reverseRecencyByPeer = peerRecencyCache
            )
            val namesMap = buildMap {
                put(localPeerId, localDisplayName.ifBlank { "You" })
                connected.forEach { (np, _) -> put(np.peerId, np.displayName) }
            }
            val sessionId = UUID.randomUUID().toString()
            val startEpochMs = System.currentTimeMillis() + 500L

            if (connected.isNotEmpty()) {
                val startBytes = MultiplayerPacketCodec.encodeStartSession(
                    sessionId = sessionId,
                    world = world,
                    theme = theme,
                    seed = seed,
                    startEpochMs = startEpochMs,
                    barAssignments = barMap,
                    peerNames = namesMap
                )
                nearbyManager.broadcastBytes(startBytes)
            }

            activateSession(
                sessionId = sessionId,
                isHost = true,
                world = world,
                theme = theme,
                seed = seed,
                startEpochMs = startEpochMs,
                barMap = barMap,
                namesMap = namesMap,
                maxBars = maxBars
            )
        }
    }

    private fun activateSession(
        sessionId: String,
        isHost: Boolean,
        world: GameWorld,
        theme: PondTheme,
        seed: Long,
        startEpochMs: Long,
        barMap: Map<String, Int>,
        namesMap: Map<String, String>,
        maxBars: Int
    ) {
        accumByPartner.clear()
        totalHeartbeatsSent = 0
        healthyHeartbeats = 0
        val now = System.currentTimeMillis()
        val peers = barMap.mapValues { (pid, barIdx) ->
            val ep = nearbyManager.connectedEndpointForPeer(pid).orEmpty()
            if (pid != localPeerId) {
                accumByPartner[pid] = PartnerAccumulator(
                    selfBars = mutableSetOf(barMap[localPeerId] ?: 0),
                    partnerBars = mutableSetOf(barIdx)
                )
            }
            ConnectedPeer(
                peerId = pid,
                endpointId = ep,
                displayName = namesMap[pid] ?: "Player",
                assignedBarIndex = barIdx,
                linkHealth = LinkHealth.GOOD,
                lastHeartbeatEpochMs = now,
                isHost = isHost && pid == localPeerId,
                isLocalSelf = pid == localPeerId,
                recencyBarOrder = peerRecencyCache[pid].orEmpty()
            )
        }

        val session = ActiveMultiplayerSession(
            sessionId = sessionId,
            isActive = true,
            isHost = isHost,
            gameWorld = world,
            theme = theme,
            sessionSeed = seed,
            startEpochMs = startEpochMs,
            maxPlayers = maxBars,
            peers = peers,
            localBarIndex = barMap[localPeerId] ?: 0,
            sessionStartedRealMs = now
        )

        scope.launch {
            barMap.forEach { (pid, barIdx) ->
                repository.recordBarPlayed(pid, world.name, barIdx)
            }
        }

        _state.update { it.copy(activeSession = session) }
        startHeartbeatMonitor()
        onStartSharedPond(session)
    }

    fun broadcastLocalInput(action: String, x: Float, y: Float, power: Float, simTick: Long): ScheduledMultiplayerInput? {
        val sess = _state.value.activeSession ?: return null
        val input = ScheduledMultiplayerInput(
            seq = ++inputSeq,
            senderPeerId = localPeerId,
            barIndex = sess.localBarIndex,
            simTick = simTick,
            action = action,
            x = x,
            y = y,
            power = power
        )
        val payload = MultiplayerPacketCodec.encodeInput(input)
        nearbyManager.broadcastBytes(payload)
        trackBeatEntrainment(senderPeerId = localPeerId, tick = simTick)
        return input
    }

    fun updateActiveBeatBar(globalBarIndex: Int) {
        _state.update { s ->
            val sess = s.activeSession ?: return@update s
            val wrapped = globalBarIndex.mod(sess.maxPlayers.coerceAtLeast(1))
            if (sess.activeBeatBarIndex == wrapped) s
            else s.copy(activeSession = sess.copy(activeBeatBarIndex = wrapped))
        }
    }

    fun recordSimulationEvent(event: SimulationEvent) {
        val sess = _state.value.activeSession ?: return
        when (event) {
            is SimulationEvent.FlowerBloomed -> {
                val owner = event.ownerPeerId
                val assist = event.assistPeerId
                accumByPartner.forEach { (partnerId, acc) ->
                    if (event.harmonicChain > acc.maxChain) {
                        acc.maxChain = event.harmonicChain
                    }
                    if (owner == localPeerId) acc.bloomsSelf++
                    else if (owner == partnerId) acc.bloomsPartner++
                    if (assist == localPeerId && owner != localPeerId) acc.assistsSelf++
                    else if (assist == partnerId && owner != partnerId) acc.assistsPartner++
                }
            }
            is SimulationEvent.BellChimed -> {
                val ringer = event.ringerPeerId
                if (ringer.isEmpty()) return
                accumByPartner.forEach { (_, acc) ->
                    if (acc.lastBellPeerId.isNotEmpty() && acc.lastBellPeerId != ringer) {
                        acc.bellAlternations++
                    }
                    acc.lastBellPeerId = ringer
                }
            }
            else -> Unit
        }
    }

    fun retrySync() {
        val sess = _state.value.activeSession ?: return
        val (tick, hash) = onRequestLocalStateHash()
        val now = System.currentTimeMillis()
        val ping = MultiplayerPacketCodec.encodePing(localPeerId, ++pingSeq, now, tick, hash)
        nearbyManager.broadcastBytes(ping)
        _state.update { s ->
            s.copy(
                activeSession = sess.copy(
                    isSyncPaused = false,
                    connectionAlert = null
                )
            )
        }
        showBanner("Rechecking direct connection with peers…")
    }

    fun dismissAlertAndKeepWaiting() {
        _state.update { s ->
            val sess = s.activeSession ?: return@update s
            s.copy(
                activeSession = sess.copy(
                    connectionAlert = null,
                    isSyncPaused = false
                )
            )
        }
    }

    fun leaveSession() {
        heartbeatJob?.cancel()
        val sess = _state.value.activeSession ?: return
        val durationSec = ((System.currentTimeMillis() - sess.sessionStartedRealMs) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        val cleanPct = if (totalHeartbeatsSent > 0) {
            ((healthyHeartbeats * 100f) / totalHeartbeatsSent).toInt().coerceIn(0, 100)
        } else 100

        // Broadcast leave + mutual session summaries to connected peers
        nearbyManager.broadcastBytes(MultiplayerPacketCodec.encodeLeave(localPeerId, sess.sessionId))

        scope.launch {
            accumByPartner.forEach { (partnerId, acc) ->
                val partnerPeer = sess.peers[partnerId] ?: return@forEach
                val barsUsed = (acc.selfBars + acc.partnerBars).sorted().joinToString(",")
                val selfBarsCsv = acc.selfBars.sorted().joinToString(",")
                val partnerBarsCsv = acc.partnerBars.sorted().joinToString(",")
                val summaryBytes = MultiplayerPacketCodec.encodeSessionSummary(
                    sessionId = "${sess.sessionId}_$partnerId",
                    fromPeerId = localPeerId,
                    world = sess.gameWorld,
                    durationSec = durationSec,
                    onBeatPairingsFromSender = acc.onBeatSelf,
                    bloomsFromSender = acc.bloomsSelf,
                    assistsFromSender = acc.assistsSelf,
                    maxChain = acc.maxChain,
                    barsUsed = acc.selfBars + acc.partnerBars,
                    bellAlternations = acc.bellAlternations,
                    cleanSyncPct = cleanPct
                )
                if (partnerPeer.endpointId.isNotEmpty()) {
                    nearbyManager.sendBytes(partnerPeer.endpointId, summaryBytes)
                }

                val previousRecency = repository.getRecencyBarOrderDesc(localPeerId, sess.gameWorld.name)
                val adoptedNewBar = previousRecency.firstOrNull() != sess.localBarIndex
                repository.recordMutualSession(
                    session = MutualSessionEntity(
                        sessionId = "${sess.sessionId}_$partnerId",
                        partnerPeerId = partnerId,
                        worldKey = sess.gameWorld.name,
                        startedAtEpochMs = sess.sessionStartedRealMs,
                        durationSec = durationSec,
                        onBeatPairingsSelf = acc.onBeatSelf,
                        onBeatPairingsPartner = acc.onBeatPartner,
                        bloomsSelf = acc.bloomsSelf,
                        bloomsPartner = acc.bloomsPartner,
                        assistsSelf = acc.assistsSelf,
                        assistsPartner = acc.assistsPartner,
                        maxHarmonicChain = acc.maxChain,
                        barsUsedCsv = barsUsed,
                        selfBarsCsv = selfBarsCsv,
                        partnerBarsCsv = partnerBarsCsv,
                        bellAlternations = acc.bellAlternations,
                        cleanSyncPct = cleanPct,
                        partnerPersonalBestHelped = acc.assistsSelf > 0 && acc.bloomsPartner > 0,
                        selfNewBarAdopted = adoptedNewBar
                    ),
                    partnerDisplayName = partnerPeer.displayName
                )
            }
        }

        _state.update { it.copy(activeSession = null) }
        onLocalSessionEnded()
    }

    private fun startHeartbeatMonitor() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (true) {
                delay(1000L)
                val sess = _state.value.activeSession ?: break
                val remotePeers = sess.peers.values.filter { !it.isLocalSelf }
                if (remotePeers.isEmpty()) continue

                val now = System.currentTimeMillis()
                val (tick, hash) = onRequestLocalStateHash()
                val ping = MultiplayerPacketCodec.encodePing(localPeerId, ++pingSeq, now, tick, hash)
                nearbyManager.broadcastBytes(ping)
                totalHeartbeatsSent++

                var worstAlert: ConnectionIssueAlert? = null
                var allGood = true
                val updatedPeers = sess.peers.toMutableMap()

                for (peer in remotePeers) {
                    val silentMs = now - peer.lastHeartbeatEpochMs
                    val health = when {
                        silentMs > 2800L || peer.rttMs > 450L -> LinkHealth.POOR
                        silentMs > 1600L || peer.rttMs > 180L -> LinkHealth.DEGRADED
                        else -> LinkHealth.GOOD
                    }
                    if (health != LinkHealth.GOOD) allGood = false
                    updatedPeers[peer.peerId] = peer.copy(linkHealth = health)

                    if (health == LinkHealth.POOR) {
                        worstAlert = ConnectionIssueAlert(
                            affectedPeerId = peer.peerId,
                            affectedPeerName = peer.displayName,
                            localPlayerName = localDisplayName.ifBlank { "You" },
                            reason = if (silentMs > 2800L) {
                                "Slow or interrupted signal between you and ${peer.displayName}."
                            } else {
                                "High latency (${peer.rttMs} ms) between you and ${peer.displayName}."
                            },
                            rttMs = peer.rttMs,
                            isPausedForSync = true
                        )
                    }
                }
                if (allGood) healthyHeartbeats++

                _state.update { s ->
                    val active = s.activeSession ?: return@update s
                    s.copy(
                        activeSession = active.copy(
                            peers = updatedPeers,
                            connectionAlert = worstAlert ?: active.connectionAlert,
                            isSyncPaused = worstAlert != null
                        )
                    )
                }
            }
        }
    }

    private fun trackBeatEntrainment(senderPeerId: String, tick: Long) {
        _state.update { s ->
            val sess = s.activeSession ?: return@update s
            val updated = if (senderPeerId == localPeerId) {
                val paired = sess.lastPartnerInputTick >= 0 && abs(tick - sess.lastPartnerInputTick) <= 18L
                if (paired) accumByPartner.values.forEach { it.onBeatSelf++ }
                sess.copy(lastLocalInputTick = tick)
            } else {
                val paired = sess.lastLocalInputTick >= 0 && abs(tick - sess.lastLocalInputTick) <= 18L
                if (paired) accumByPartner[senderPeerId]?.let { it.onBeatPartner++ }
                sess.copy(lastPartnerInputTick = tick)
            }
            s.copy(activeSession = updated)
        }
    }

    private fun handleEndpointDiscovered(endpointId: String, peerId: String, displayName: String) {
        if (peerId in blockedIdsCache) return
        _state.update { s ->
            val filtered = s.nearbyPeers.filterNot { it.peerId == peerId || it.endpointId == endpointId }
            s.copy(nearbyPeers = filtered + NearbyPeer(endpointId, peerId, displayName))
        }
    }

    private fun handleEndpointLost(endpointId: String) {
        _state.update { s ->
            s.copy(nearbyPeers = s.nearbyPeers.filterNot { it.endpointId == endpointId })
        }
    }

    private fun handlePeerConnected(endpointId: String, peerId: String, displayName: String) {
        if (peerId in blockedIdsCache) {
            nearbyManager.disconnectEndpoint(endpointId)
            return
        }
        scope.launch {
            repository.addOrUpdatePlayer(peerId, displayName, source = "NEARBY")
            val myRecency = repository.getRecencyBarOrderDesc(localPeerId, _state.value.activeWorld.name)
            nearbyManager.sendBytes(
                endpointId,
                MultiplayerPacketCodec.encodeHello(localPeerId, localDisplayName.ifBlank { "You" }, myRecency)
            )
            pendingInviteTargetByEndpoint.remove(endpointId)?.let { (inviteId, _) ->
                val payload = MultiplayerPacketCodec.encodeInvite(
                    inviteId = inviteId,
                    fromPeerId = localPeerId,
                    fromName = localDisplayName.ifBlank { "You" },
                    world = _state.value.activeWorld,
                    theme = _state.value.activeTheme,
                    sessionSeed = System.currentTimeMillis() and 0x7FFFFFFFL,
                    recencyBars = myRecency
                )
                nearbyManager.sendBytes(endpointId, payload)
            }
        }
    }

    private fun handlePeerDisconnected(endpointId: String) {
        _state.update { s ->
            val sess = s.activeSession ?: return@update s
            val lostPeer = sess.peers.values.firstOrNull { it.endpointId == endpointId } ?: return@update s
            val alert = ConnectionIssueAlert(
                affectedPeerId = lostPeer.peerId,
                affectedPeerName = lostPeer.displayName,
                localPlayerName = localDisplayName.ifBlank { "You" },
                reason = "Lost direct connection between you and ${lostPeer.displayName}.",
                rttMs = lostPeer.rttMs,
                isPausedForSync = true
            )
            val updated = sess.peers.toMutableMap().apply {
                put(lostPeer.peerId, lostPeer.copy(linkHealth = LinkHealth.DISCONNECTED))
            }
            s.copy(activeSession = sess.copy(peers = updated, connectionAlert = alert, isSyncPaused = true))
        }
    }

    private fun handlePayloadReceived(endpointId: String, bytes: ByteArray) {
        val json = MultiplayerPacketCodec.decode(bytes) ?: return
        val senderId = json.optString("peerId")
        if (senderId.isNotEmpty() && senderId in blockedIdsCache) return

        when (json.optString("type")) {
            MultiplayerPacketCodec.TYPE_HELLO -> {
                val recency = with(MultiplayerPacketCodec) { json.optJSONArray("recency").toIntList() }
                peerRecencyCache[senderId] = recency
                val name = json.optString("name", "Player")
                scope.launch {
                    repository.addOrUpdatePlayer(senderId, name, source = "NEARBY")
                }
            }

            MultiplayerPacketCodec.TYPE_INVITE -> {
                val inviteId = json.optString("inviteId")
                val name = json.optString("name", "Player")
                val world = runCatching { GameWorld.valueOf(json.optString("world")) }
                    .getOrDefault(GameWorld.DEFAULT)
                val theme = runCatching { PondTheme.valueOf(json.optString("theme")) }
                    .getOrDefault(PondTheme.TWILIGHT)
                val seed = json.optLong("seed", 202612L)
                val recency = with(MultiplayerPacketCodec) { json.optJSONArray("recency").toIntList() }
                peerRecencyCache[senderId] = recency
                val invite = PendingGameInvite(
                    inviteId = inviteId,
                    fromPeerId = senderId,
                    fromEndpointId = endpointId,
                    fromDisplayName = name,
                    gameWorld = world,
                    theme = theme,
                    sessionSeed = seed,
                    hostBarRecencyOrder = recency
                )
                _state.update { s ->
                    s.copy(incomingInvites = s.incomingInvites.filterNot { it.fromPeerId == senderId } + invite)
                }
                showBanner("$name invited you to play together!")
            }

            MultiplayerPacketCodec.TYPE_ACCEPT -> {
                val name = json.optString("name", "Player")
                val recency = with(MultiplayerPacketCodec) { json.optJSONArray("recency").toIntList() }
                peerRecencyCache[senderId] = recency
                scope.launch {
                    repository.addOrUpdatePlayer(senderId, name, source = "NEARBY")
                    startHostSessionForConnectedPeers()
                }
            }

            MultiplayerPacketCodec.TYPE_DECLINE -> {
                showBanner("Your game request was declined.")
            }

            MultiplayerPacketCodec.TYPE_START_SESSION -> handleStartSessionPacket(json)

            MultiplayerPacketCodec.TYPE_INPUT -> {
                val input = ScheduledMultiplayerInput(
                    seq = json.optLong("seq"),
                    senderPeerId = senderId,
                    barIndex = json.optInt("bar", 0),
                    simTick = json.optLong("tick"),
                    action = json.optString("action", "RIPPLE"),
                    x = json.optDouble("x", 0.5).toFloat(),
                    y = json.optDouble("y", 0.75).toFloat(),
                    power = json.optDouble("power", 0.0).toFloat()
                )
                trackBeatEntrainment(senderId, input.simTick)
                onRemoteInputReceived(input)
            }

            MultiplayerPacketCodec.TYPE_PING -> {
                val seq = json.optLong("seq")
                val sentMs = json.optLong("sentMs")
                val (tick, hash) = onRequestLocalStateHash()
                val pong = MultiplayerPacketCodec.encodePong(localPeerId, seq, sentMs, tick, hash)
                nearbyManager.sendBytes(endpointId, pong)
                markPeerAlive(senderId, rttMs = 0L, remoteHash = json.optLong("hash"))
            }

            MultiplayerPacketCodec.TYPE_PONG -> {
                val sentMs = json.optLong("sentMs")
                val rtt = (System.currentTimeMillis() - sentMs).coerceAtLeast(0L)
                markPeerAlive(senderId, rttMs = rtt, remoteHash = json.optLong("hash"))
            }

            MultiplayerPacketCodec.TYPE_SESSION_SUMMARY -> {
                val sessionId = json.optString("sessionId")
                val durationSec = json.optInt("durationSec", 60)
                val partnerOnBeat = json.optInt("onBeat", 0)
                val partnerBlooms = json.optInt("blooms", 0)
                val partnerAssists = json.optInt("assists", 0)
                val maxChain = json.optInt("maxChain", 1)
                val bellAlt = json.optInt("bellAlt", 0)
                val cleanPct = json.optInt("cleanSyncPct", 100)
                val acc = accumByPartner[senderId]
                scope.launch {
                    val existingPartner = repository.observePlayer(senderId)
                    repository.recordMutualSession(
                        session = MutualSessionEntity(
                            sessionId = sessionId,
                            partnerPeerId = senderId,
                            worldKey = _state.value.activeWorld.name,
                            startedAtEpochMs = System.currentTimeMillis() - durationSec * 1000L,
                            durationSec = durationSec,
                            onBeatPairingsSelf = acc?.onBeatSelf ?: 0,
                            onBeatPairingsPartner = maxOf(partnerOnBeat, acc?.onBeatPartner ?: 0),
                            bloomsSelf = acc?.bloomsSelf ?: 0,
                            bloomsPartner = maxOf(partnerBlooms, acc?.bloomsPartner ?: 0),
                            assistsSelf = acc?.assistsSelf ?: 0,
                            assistsPartner = maxOf(partnerAssists, acc?.assistsPartner ?: 0),
                            maxHarmonicChain = maxOf(maxChain, acc?.maxChain ?: 1),
                            barsUsedCsv = (acc?.selfBars.orEmpty() + acc?.partnerBars.orEmpty()).sorted().joinToString(","),
                            selfBarsCsv = acc?.selfBars.orEmpty().sorted().joinToString(","),
                            partnerBarsCsv = acc?.partnerBars.orEmpty().sorted().joinToString(","),
                            bellAlternations = maxOf(bellAlt, acc?.bellAlternations ?: 0),
                            cleanSyncPct = cleanPct
                        ),
                        partnerDisplayName = _state.value.savedPlayers.firstOrNull { it.peerId == senderId }?.displayName ?: "Partner"
                    )
                    // Keep reference unused warning away
                    existingPartner.let { Unit }
                }
            }

            MultiplayerPacketCodec.TYPE_LEAVE -> {
                showBanner("A player left the pond.")
                handlePeerDisconnected(endpointId)
            }
        }
    }

    private fun handleStartSessionPacket(json: JSONObject) {
        val sessionId = json.optString("sessionId")
        val world = runCatching { GameWorld.valueOf(json.optString("world")) }.getOrDefault(GameWorld.DEFAULT)
        val theme = runCatching { PondTheme.valueOf(json.optString("theme")) }.getOrDefault(PondTheme.TWILIGHT)
        val seed = json.optLong("seed", 202612L)
        val startEpochMs = json.optLong("startEpochMs", System.currentTimeMillis())
        val barsObj = json.optJSONObject("bars") ?: return
        val namesObj = json.optJSONObject("names") ?: JSONObject()

        val barMap = linkedMapOf<String, Int>()
        val namesMap = linkedMapOf<String, String>()
        val keys = barsObj.keys()
        while (keys.hasNext()) {
            val pid = keys.next()
            barMap[pid] = barsObj.optInt(pid, 0)
            namesMap[pid] = namesObj.optString(pid, "Player")
        }
        val maxBars = BarAllocationEngine.maxBarsFor(world, theme)
        activateSession(
            sessionId = sessionId,
            isHost = false,
            world = world,
            theme = theme,
            seed = seed,
            startEpochMs = startEpochMs,
            barMap = barMap,
            namesMap = namesMap,
            maxBars = maxBars
        )
    }

    private fun markPeerAlive(peerId: String, rttMs: Long, remoteHash: Long) {
        val (_, localHash) = onRequestLocalStateHash()
        val now = System.currentTimeMillis()
        _state.update { s ->
            val sess = s.activeSession ?: return@update s
            val peer = sess.peers[peerId] ?: return@update s
            val effectiveRtt = if (rttMs > 0L) rttMs else peer.rttMs
            val health = when {
                effectiveRtt > 450L -> LinkHealth.POOR
                effectiveRtt > 180L -> LinkHealth.DEGRADED
                else -> LinkHealth.GOOD
            }
            val updated = sess.peers.toMutableMap().apply {
                put(
                    peerId,
                    peer.copy(
                        linkHealth = health,
                        rttMs = effectiveRtt,
                        lastHeartbeatEpochMs = now,
                        lastStateHash = remoteHash
                    )
                )
            }
            val clearAlert = health == LinkHealth.GOOD &&
                sess.connectionAlert?.affectedPeerId == peerId &&
                (remoteHash == 0L || remoteHash == localHash)
            s.copy(
                activeSession = sess.copy(
                    peers = updated,
                    connectionAlert = if (clearAlert) null else sess.connectionAlert,
                    isSyncPaused = if (clearAlert) false else sess.isSyncPaused
                )
            )
        }
    }

    private fun showBanner(message: String) {
        statusClearJob?.cancel()
        _state.update { it.copy(statusBanner = message) }
        statusClearJob = scope.launch {
            delay(3600L)
            _state.update { it.copy(statusBanner = null) }
        }
    }

    fun release() {
        heartbeatJob?.cancel()
        statusClearJob?.cancel()
        profileObserveJob?.cancel()
        worldRecencyJob?.cancel()
        nearbyManager.release()
    }
}
