package com.example.multiplayer

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "mp_players")
data class PlayerProfileEntity(
    @PrimaryKey val peerId: String,
    val displayName: String,
    val avatarHue: Int,
    val lastSeenEpochMs: Long,
    val totalCoopSessions: Int = 0,
    val totalSharedMinutes: Int = 0,
    val source: String = "MANUAL", // "NEARBY" | "MANUAL" | "SELF"
    val isLocalSelf: Boolean = false
)

@Entity(tableName = "mp_blocked_peers")
data class BlockedPeerEntity(
    @PrimaryKey val peerId: String,
    val displayName: String,
    val blockedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "mp_bar_recency",
    primaryKeys = ["peerId", "worldKey", "barIndex"]
)
data class BarRecencyEntity(
    val peerId: String,
    val worldKey: String,
    val barIndex: Int,
    val lastPlayedEpochMs: Long,
    val sessionsOwnedCount: Int = 1
)

@Entity(tableName = "mp_mutual_sessions")
data class MutualSessionEntity(
    @PrimaryKey val sessionId: String,
    val partnerPeerId: String,
    val worldKey: String,
    val startedAtEpochMs: Long,
    val durationSec: Int,
    val onBeatPairingsSelf: Int,
    val onBeatPairingsPartner: Int,
    val bloomsSelf: Int,
    val bloomsPartner: Int,
    val assistsSelf: Int,
    val assistsPartner: Int,
    val maxHarmonicChain: Int,
    val barsUsedCsv: String,
    val selfBarsCsv: String,
    val partnerBarsCsv: String,
    val bellAlternations: Int,
    val cleanSyncPct: Int,
    val partnerPersonalBestHelped: Boolean = false,
    val selfNewBarAdopted: Boolean = false
)

@Dao
interface PlayerProfileDao {
    @Query("SELECT * FROM mp_players WHERE isLocalSelf = 0 ORDER BY lastSeenEpochMs DESC")
    fun observeOtherPlayers(): Flow<List<PlayerProfileEntity>>

    @Query("SELECT * FROM mp_players WHERE peerId = :peerId LIMIT 1")
    fun observePlayer(peerId: String): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM mp_players WHERE peerId = :peerId LIMIT 1")
    suspend fun getPlayer(peerId: String): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerProfileEntity)

    @Query("DELETE FROM mp_players WHERE peerId = :peerId AND isLocalSelf = 0")
    suspend fun deletePlayer(peerId: String)
}

@Dao
interface BlockedPeerDao {
    @Query("SELECT * FROM mp_blocked_peers ORDER BY blockedAtEpochMs DESC")
    fun observeBlockedPeers(): Flow<List<BlockedPeerEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM mp_blocked_peers WHERE peerId = :peerId)")
    suspend fun isBlocked(peerId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun blockPeer(entity: BlockedPeerEntity)

    @Query("DELETE FROM mp_blocked_peers WHERE peerId = :peerId")
    suspend fun unblockPeer(peerId: String)
}

@Dao
interface BarRecencyDao {
    @Query("SELECT * FROM mp_bar_recency WHERE peerId = :peerId AND worldKey = :worldKey ORDER BY lastPlayedEpochMs DESC")
    fun observeRecency(peerId: String, worldKey: String): Flow<List<BarRecencyEntity>>

    @Query("SELECT * FROM mp_bar_recency WHERE peerId = :peerId AND worldKey = :worldKey ORDER BY lastPlayedEpochMs DESC")
    suspend fun getRecencyDesc(peerId: String, worldKey: String): List<BarRecencyEntity>

    @Query("SELECT * FROM mp_bar_recency WHERE worldKey = :worldKey ORDER BY lastPlayedEpochMs DESC")
    fun observeAllRecencyForWorld(worldKey: String): Flow<List<BarRecencyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecency(entity: BarRecencyEntity)

    @Query("DELETE FROM mp_bar_recency WHERE peerId = :peerId")
    suspend fun deleteForPeer(peerId: String)
}

@Dao
interface MutualSessionDao {
    @Query("SELECT * FROM mp_mutual_sessions WHERE partnerPeerId = :partnerPeerId ORDER BY startedAtEpochMs DESC")
    fun observeSessionsForPartner(partnerPeerId: String): Flow<List<MutualSessionEntity>>

    @Query("SELECT * FROM mp_mutual_sessions WHERE partnerPeerId = :partnerPeerId ORDER BY startedAtEpochMs DESC")
    suspend fun getSessionsForPartner(partnerPeerId: String): List<MutualSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: MutualSessionEntity)

    @Query("DELETE FROM mp_mutual_sessions WHERE partnerPeerId = :partnerPeerId")
    suspend fun deleteSessionsForPartner(partnerPeerId: String)
}

@Database(
    entities = [
        PlayerProfileEntity::class,
        BlockedPeerEntity::class,
        BarRecencyEntity::class,
        MutualSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MultiplayerDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerProfileDao
    abstract fun blockedDao(): BlockedPeerDao
    abstract fun barRecencyDao(): BarRecencyDao
    abstract fun mutualSessionDao(): MutualSessionDao

    companion object {
        @Volatile
        private var instance: MultiplayerDatabase? = null

        fun getInstance(context: Context): MultiplayerDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MultiplayerDatabase::class.java,
                    "ripple_garden_multiplayer.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
