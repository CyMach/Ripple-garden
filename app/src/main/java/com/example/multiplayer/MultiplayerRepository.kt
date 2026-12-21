package com.example.multiplayer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MultiplayerRepository(private val database: MultiplayerDatabase) {

    private val playerDao = database.playerDao()
    private val blockedDao = database.blockedDao()
    private val barRecencyDao = database.barRecencyDao()
    private val mutualSessionDao = database.mutualSessionDao()

    val otherPlayers: Flow<List<PlayerProfileEntity>> = playerDao.observeOtherPlayers()
    val blockedPeers: Flow<List<BlockedPeerEntity>> = blockedDao.observeBlockedPeers()

    fun observePlayer(peerId: String): Flow<PlayerProfileEntity?> =
        playerDao.observePlayer(peerId)

    fun observeBarRecency(peerId: String, worldKey: String): Flow<List<BarRecencyRecord>> =
        barRecencyDao.observeRecency(peerId, worldKey).map { list ->
            list.map { BarRecencyRecord(it.barIndex, it.lastPlayedEpochMs, it.sessionsOwnedCount) }
        }

    fun observeAllBarRecencyForWorld(worldKey: String): Flow<List<BarRecencyEntity>> =
        barRecencyDao.observeAllRecencyForWorld(worldKey)

    fun observeMutualSessions(partnerPeerId: String): Flow<List<MutualSessionEntity>> =
        mutualSessionDao.observeSessionsForPartner(partnerPeerId)

    suspend fun getRecencyBarOrderDesc(peerId: String, worldKey: String): List<Int> =
        barRecencyDao.getRecencyDesc(peerId, worldKey).map { it.barIndex }

    suspend fun isBlocked(peerId: String): Boolean =
        blockedDao.isBlocked(peerId)

    suspend fun ensureLocalSelf(peerId: String, displayName: String) {
        val existing = playerDao.getPlayer(peerId)
        playerDao.upsertPlayer(
            PlayerProfileEntity(
                peerId = peerId,
                displayName = displayName.ifBlank { "Pond Player" },
                avatarHue = (peerId.hashCode().and(Int.MAX_VALUE)) % 360,
                lastSeenEpochMs = System.currentTimeMillis(),
                totalCoopSessions = existing?.totalCoopSessions ?: 0,
                totalSharedMinutes = existing?.totalSharedMinutes ?: 0,
                source = "SELF",
                isLocalSelf = true
            )
        )
    }

    suspend fun addOrUpdatePlayer(
        peerId: String,
        displayName: String,
        source: String
    ) {
        val existing = playerDao.getPlayer(peerId)
        val cleanName = displayName.trim().ifBlank { "Guest Player" }
        playerDao.upsertPlayer(
            PlayerProfileEntity(
                peerId = peerId,
                displayName = cleanName,
                avatarHue = existing?.avatarHue ?: ((peerId.hashCode().and(Int.MAX_VALUE)) % 360),
                lastSeenEpochMs = System.currentTimeMillis(),
                totalCoopSessions = existing?.totalCoopSessions ?: 0,
                totalSharedMinutes = existing?.totalSharedMinutes ?: 0,
                source = existing?.source?.takeIf { it == "NEARBY" } ?: source,
                isLocalSelf = false
            )
        )
    }

    suspend fun deletePlayer(peerId: String) {
        playerDao.deletePlayer(peerId)
        barRecencyDao.deleteForPeer(peerId)
        mutualSessionDao.deleteSessionsForPartner(peerId)
    }

    suspend fun blockPlayer(peerId: String, displayName: String) {
        blockedDao.blockPeer(
            BlockedPeerEntity(
                peerId = peerId,
                displayName = displayName.ifBlank { "Blocked Player" },
                blockedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun unblockPlayer(peerId: String) {
        blockedDao.unblockPeer(peerId)
    }

    suspend fun recordBarPlayed(peerId: String, worldKey: String, barIndex: Int) {
        val existing = barRecencyDao.getRecencyDesc(peerId, worldKey)
            .firstOrNull { it.barIndex == barIndex }
        barRecencyDao.upsertRecency(
            BarRecencyEntity(
                peerId = peerId,
                worldKey = worldKey,
                barIndex = barIndex,
                lastPlayedEpochMs = System.currentTimeMillis(),
                sessionsOwnedCount = (existing?.sessionsOwnedCount ?: 0) + 1
            )
        )
    }

    suspend fun recordMutualSession(session: MutualSessionEntity, partnerDisplayName: String) {
        mutualSessionDao.insertSession(session)
        val existing = playerDao.getPlayer(session.partnerPeerId)
        val addedMinutes = (session.durationSec / 60).coerceAtLeast(1)
        playerDao.upsertPlayer(
            PlayerProfileEntity(
                peerId = session.partnerPeerId,
                displayName = existing?.displayName ?: partnerDisplayName.ifBlank { "Partner" },
                avatarHue = existing?.avatarHue ?: ((session.partnerPeerId.hashCode().and(Int.MAX_VALUE)) % 360),
                lastSeenEpochMs = System.currentTimeMillis(),
                totalCoopSessions = (existing?.totalCoopSessions ?: 0) + 1,
                totalSharedMinutes = (existing?.totalSharedMinutes ?: 0) + addedMinutes,
                source = existing?.source ?: "NEARBY",
                isLocalSelf = false
            )
        )
    }
}
