package com.example.multiplayer

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.audio.InstrumentKind
import com.example.model.GameWorld
import com.example.model.PondTheme
import org.json.JSONArray
import org.json.JSONObject

/**
 * Deterministic 8-bar color spectrum tuned to blend luminously over Ripple Garden water.
 */
object MultiplayerBarPalette {
    val barColors: List<Color> = listOf(
        Color(0xFFF5C973), // Bar 0 - Amber Light
        Color(0xFFF2A4BC), // Bar 1 - Blossom Rose
        Color(0xFF8BE2DF), // Bar 2 - Dewdrop Cyan
        Color(0xFFC2A8EB), // Bar 3 - Wisteria
        Color(0xFF8CE0AE), // Bar 4 - Jade Mist
        Color(0xFFF5A97F), // Bar 5 - Sunset Coral
        Color(0xFFD8E7F5), // Bar 6 - Moon Silver
        Color(0xFF8EC5FC)  // Bar 7 - Sky Lantern
    )

    fun colorForBar(barIndex: Int): Color =
        barColors[barIndex.mod(barColors.size)]
}

/**
 * Describes one exclusive deterministic musical bar lane inside a world's chord cycle.
 * Each connected player owns one bar lane so polyphonic layers never clash or sound noisy.
 */
@Immutable
data class BarSlotInfo(
    val barIndex: Int,
    val chordIndex: Int,
    val phraseRole: String,
    val label: String,
    val instrumentLabel: String,
    val instrumentKind: InstrumentKind,
    val stereoPan: Float,
    val octaveLift: Boolean,
    val color: Color
)

@Immutable
data class BarRecencyRecord(
    val barIndex: Int,
    val lastPlayedEpochMs: Long,
    val sessionsOwnedCount: Int
)

enum class LinkHealth {
    GOOD,
    DEGRADED,
    POOR,
    DISCONNECTED
}

@Immutable
data class NearbyPeer(
    val endpointId: String,
    val peerId: String,
    val displayName: String,
    val discoveredAtEpochMs: Long = System.currentTimeMillis()
)

@Immutable
data class ConnectedPeer(
    val peerId: String,
    val endpointId: String,
    val displayName: String,
    val assignedBarIndex: Int,
    val linkHealth: LinkHealth = LinkHealth.GOOD,
    val rttMs: Long = 0L,
    val lastHeartbeatEpochMs: Long = System.currentTimeMillis(),
    val lastSeqSeen: Long = 0L,
    val lastStateHash: Long = 0L,
    val isHost: Boolean = false,
    val isLocalSelf: Boolean = false,
    val recencyBarOrder: List<Int> = emptyList()
)

@Immutable
data class PendingGameInvite(
    val inviteId: String,
    val fromPeerId: String,
    val fromEndpointId: String,
    val fromDisplayName: String,
    val gameWorld: GameWorld,
    val theme: PondTheme,
    val sessionSeed: Long,
    val hostBarRecencyOrder: List<Int>,
    val receivedAtEpochMs: Long = System.currentTimeMillis()
)

@Immutable
data class ConnectionIssueAlert(
    val affectedPeerId: String,
    val affectedPeerName: String,
    val localPlayerName: String,
    val reason: String,
    val rttMs: Long,
    val isPausedForSync: Boolean
)

@Immutable
data class MutualAchievement(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progressCurrent: Int,
    val progressTarget: Int,
    val selfContributionLabel: String,
    val partnerContributionLabel: String,
    val selfContributionValue: Int,
    val partnerContributionValue: Int
) {
    val progressFraction: Float
        get() = (progressCurrent.toFloat() / progressTarget.coerceAtLeast(1)).coerceIn(0f, 1f)
}

@Immutable
data class PlayerProfileSummary(
    val peerId: String,
    val displayName: String,
    val avatarHue: Int,
    val lastSeenEpochMs: Long,
    val totalCoopSessions: Int,
    val totalSharedMinutes: Int,
    val source: String,
    val isLocalSelf: Boolean,
    val isOnlineNearby: Boolean = false,
    val isConnectedInSession: Boolean = false,
    val assignedBarIndex: Int? = null,
    val barRecency: List<BarRecencyRecord> = emptyList()
)

@Immutable
data class ScheduledMultiplayerInput(
    val seq: Long,
    val senderPeerId: String,
    val barIndex: Int,
    val simTick: Long,
    val action: String, // "RIPPLE" | "SKIM" | "BELL"
    val x: Float,
    val y: Float,
    val power: Float
)

@Immutable
data class ActiveMultiplayerSession(
    val sessionId: String,
    val isActive: Boolean = false,
    val isHost: Boolean = false,
    val gameWorld: GameWorld = GameWorld.DEFAULT,
    val theme: PondTheme = PondTheme.TWILIGHT,
    val sessionSeed: Long = 202612L,
    val startEpochMs: Long = 0L,
    val maxPlayers: Int = 8,
    val peers: Map<String, ConnectedPeer> = emptyMap(),
    val localBarIndex: Int = 0,
    val activeBeatBarIndex: Int = 0,
    val isSyncPaused: Boolean = false,
    val connectionAlert: ConnectionIssueAlert? = null,
    val sessionStartedRealMs: Long = 0L,
    val lastLocalInputTick: Long = -1L,
    val lastPartnerInputTick: Long = -1L,
    val lastBellPeerId: String = "",
    val lastBellCycle: Int = -1
) {
    val activePlayerCount: Int
        get() = peers.size.coerceAtLeast(1)

    val orderedPeers: List<ConnectedPeer>
        get() = peers.values.sortedBy { it.assignedBarIndex }
}

/**
 * Compact, dependency-free JSON packet codec for direct Google Play Services Nearby payloads.
 */
object MultiplayerPacketCodec {

    const val TYPE_HELLO = "HELLO"
    const val TYPE_INVITE = "INVITE"
    const val TYPE_ACCEPT = "ACCEPT"
    const val TYPE_DECLINE = "DECLINE"
    const val TYPE_START_SESSION = "START_SESSION"
    const val TYPE_INPUT = "INPUT"
    const val TYPE_PING = "PING"
    const val TYPE_PONG = "PONG"
    const val TYPE_STATE_HASH = "STATE_HASH"
    const val TYPE_SESSION_SUMMARY = "SESSION_SUMMARY"
    const val TYPE_LEAVE = "LEAVE"

    fun encodeHello(peerId: String, displayName: String, recencyBars: List<Int>): ByteArray {
        val obj = JSONObject()
            .put("type", TYPE_HELLO)
            .put("peerId", peerId)
            .put("name", displayName)
            .put("recency", JSONArray(recencyBars))
        return obj.toString().toByteArray(Charsets.UTF_8)
    }

    fun encodeInvite(
        inviteId: String,
        fromPeerId: String,
        fromName: String,
        world: GameWorld,
        theme: PondTheme,
        sessionSeed: Long,
        recencyBars: List<Int>
    ): ByteArray {
        val obj = JSONObject()
            .put("type", TYPE_INVITE)
            .put("inviteId", inviteId)
            .put("peerId", fromPeerId)
            .put("name", fromName)
            .put("world", world.name)
            .put("theme", theme.name)
            .put("seed", sessionSeed)
            .put("recency", JSONArray(recencyBars))
        return obj.toString().toByteArray(Charsets.UTF_8)
    }

    fun encodeAccept(
        inviteId: String,
        peerId: String,
        displayName: String,
        recencyBars: List<Int>
    ): ByteArray {
        val obj = JSONObject()
            .put("type", TYPE_ACCEPT)
            .put("inviteId", inviteId)
            .put("peerId", peerId)
            .put("name", displayName)
            .put("recency", JSONArray(recencyBars))
        return obj.toString().toByteArray(Charsets.UTF_8)
    }

    fun encodeDecline(inviteId: String, peerId: String): ByteArray =
        JSONObject()
            .put("type", TYPE_DECLINE)
            .put("inviteId", inviteId)
            .put("peerId", peerId)
            .toString()
            .toByteArray(Charsets.UTF_8)

    fun encodeStartSession(
        sessionId: String,
        world: GameWorld,
        theme: PondTheme,
        seed: Long,
        startEpochMs: Long,
        barAssignments: Map<String, Int>,
        peerNames: Map<String, String>
    ): ByteArray {
        val barObj = JSONObject()
        barAssignments.forEach { (pid, bar) -> barObj.put(pid, bar) }
        val namesObj = JSONObject()
        peerNames.forEach { (pid, name) -> namesObj.put(pid, name) }
        return JSONObject()
            .put("type", TYPE_START_SESSION)
            .put("sessionId", sessionId)
            .put("world", world.name)
            .put("theme", theme.name)
            .put("seed", seed)
            .put("startEpochMs", startEpochMs)
            .put("bars", barObj)
            .put("names", namesObj)
            .toString()
            .toByteArray(Charsets.UTF_8)
    }

    fun encodeInput(input: ScheduledMultiplayerInput): ByteArray =
        JSONObject()
            .put("type", TYPE_INPUT)
            .put("seq", input.seq)
            .put("peerId", input.senderPeerId)
            .put("bar", input.barIndex)
            .put("tick", input.simTick)
            .put("action", input.action)
            .put("x", input.x.toDouble())
            .put("y", input.y.toDouble())
            .put("power", input.power.toDouble())
            .toString()
            .toByteArray(Charsets.UTF_8)

    fun encodePing(peerId: String, seq: Long, sentEpochMs: Long, simTick: Long, stateHash: Long): ByteArray =
        JSONObject()
            .put("type", TYPE_PING)
            .put("peerId", peerId)
            .put("seq", seq)
            .put("sentMs", sentEpochMs)
            .put("tick", simTick)
            .put("hash", stateHash)
            .toString()
            .toByteArray(Charsets.UTF_8)

    fun encodePong(peerId: String, seq: Long, echoedSentMs: Long, simTick: Long, stateHash: Long): ByteArray =
        JSONObject()
            .put("type", TYPE_PONG)
            .put("peerId", peerId)
            .put("seq", seq)
            .put("sentMs", echoedSentMs)
            .put("tick", simTick)
            .put("hash", stateHash)
            .toString()
            .toByteArray(Charsets.UTF_8)

    fun encodeSessionSummary(
        sessionId: String,
        fromPeerId: String,
        world: GameWorld,
        durationSec: Int,
        onBeatPairingsFromSender: Int,
        bloomsFromSender: Int,
        assistsFromSender: Int,
        maxChain: Int,
        barsUsed: Set<Int>,
        bellAlternations: Int,
        cleanSyncPct: Int
    ): ByteArray =
        JSONObject()
            .put("type", TYPE_SESSION_SUMMARY)
            .put("sessionId", sessionId)
            .put("peerId", fromPeerId)
            .put("world", world.name)
            .put("durationSec", durationSec)
            .put("onBeat", onBeatPairingsFromSender)
            .put("blooms", bloomsFromSender)
            .put("assists", assistsFromSender)
            .put("maxChain", maxChain)
            .put("bars", JSONArray(barsUsed.sorted()))
            .put("bellAlt", bellAlternations)
            .put("cleanSyncPct", cleanSyncPct)
            .toString()
            .toByteArray(Charsets.UTF_8)

    fun encodeLeave(peerId: String, sessionId: String): ByteArray =
        JSONObject()
            .put("type", TYPE_LEAVE)
            .put("peerId", peerId)
            .put("sessionId", sessionId)
            .toString()
            .toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): JSONObject? = runCatching {
        JSONObject(String(bytes, Charsets.UTF_8))
    }.getOrNull()

    fun JSONArray?.toIntList(): List<Int> {
        if (this == null) return emptyList()
        val list = ArrayList<Int>(length())
        for (i in 0 until length()) {
            list.add(optInt(i))
        }
        return list
    }
}
