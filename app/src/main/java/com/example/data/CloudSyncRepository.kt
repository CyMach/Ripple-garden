package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AcousticEnsemble
import com.example.model.AudioMode
import com.example.model.FlowerStyle
import com.example.model.GameProgress
import com.example.model.GameWorld
import com.example.model.KoiStyle
import com.example.model.ParticleStyle
import com.example.model.PondTheme
import com.example.model.PurchaseHistoryItem
import com.example.model.PurchaseStatus
import com.example.model.SoundscapeStyle
import com.example.model.StoreProduct
import com.example.model.UserSettings
import com.example.model.VerifiedPurchaseEvent
import com.example.security.SecurityIntegrityHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

/**
 * Cloud Firestore synchronization repository strictly scoped to the authenticated Google user's UID.
 * Always targets the named database configured in R.string.firestore_database_id.
 */
class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun userDocRef(uid: String) = db.collection("users").document(uid)
    private fun purchasesColRef(uid: String) = userDocRef(uid).collection("purchases")

    fun observeUserProfile(expectedUid: String): Flow<CloudUserProfile?> = flow {
        val uid = requireUserId()
        if (uid != expectedUid) {
            throw IllegalStateException("Authenticated account does not match requested profile scope.")
        }
        val path = "users/$uid"
        emitAll(
            userDocRef(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        CloudUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePurchaseHistory(expectedUid: String): Flow<List<PurchaseHistoryItem>> = flow {
        val uid = requireUserId()
        if (uid != expectedUid) {
            throw IllegalStateException("Authenticated account does not match requested purchase scope.")
        }
        val path = "users/$uid/purchases"
        emitAll(
            purchasesColRef(uid)
                .orderBy("purchasedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val rec = doc.toObject(
                            CloudPurchaseRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        PurchaseHistoryItem(
                            id = rec.id.ifBlank { doc.id },
                            productId = rec.productId,
                            productTitle = rec.productTitle.ifBlank {
                                StoreProduct.fromProductId(rec.productId)?.title ?: rec.productId
                            },
                            orderId = rec.orderId,
                            priceDisplay = rec.priceDisplay,
                            status = enumValues<PurchaseStatus>().firstOrNull { it.name == rec.status }
                                ?: PurchaseStatus.PURCHASED,
                            purchasedAtMillis = rec.purchasedAt?.toDate()?.time
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchProfileOnce(expectedUid: String): Result<CloudUserProfile?> {
        var docPath = "users/$expectedUid"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val snap = userDocRef(uid).get().await()
            val profile = if (!snap.exists()) null else snap.toObject(
                CloudUserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    /**
     * Creates the initial user profile on first sign-in or merges identity/progress/settings/entitlements
     * safely while preserving immutable createdAt.
     */
    suspend fun upsertMergedProfile(
        displayName: String,
        email: String,
        photoUrl: String?,
        progress: GameProgress,
        settings: UserSettings,
        verifiedProductIds: Set<String>,
        existsRemotely: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanProducts = SecurityIntegrityHelper.sanitizeProductIds(verifiedProductIds).sorted()
            val safeName = displayName.trim().take(120)
            val safeEmail = email.trim().take(200)
            val safePhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 }

            if (!existsRemotely) {
                val payload = buildFullCreateMap(
                    uid = uid,
                    displayName = safeName,
                    email = safeEmail,
                    photoUrl = safePhoto,
                    progress = progress,
                    settings = settings,
                    ownedProductIds = cleanProducts
                )
                userDocRef(uid).set(payload).await()
            } else {
                val updatePayload = buildMap<String, Any?> {
                    put("displayName", safeName)
                    put("email", safeEmail)
                    if (safePhoto != null) put("photoUrl", safePhoto)
                    putAll(buildProgressMap(progress))
                    putAll(buildSettingsMap(settings))
                    put("ownedProductIds", cleanProducts)
                    put("settingsUpdatedAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                userDocRef(uid).update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existsRemotely) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncProgress(progress: GameProgress): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val payload = buildMap<String, Any> {
                putAll(buildProgressMap(progress))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDocRef(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSettings(settings: UserSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val payload = buildMap<String, Any> {
                putAll(buildSettingsMap(settings))
                put("settingsUpdatedAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDocRef(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncEntitlementsMirror(verifiedProductIds: Set<String>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val clean = SecurityIntegrityHelper.sanitizeProductIds(verifiedProductIds).sorted()
            userDocRef(uid).update(
                mapOf(
                    "ownedProductIds" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordPurchaseEvent(event: VerifiedPurchaseEvent): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchases"
        return try {
            val uid = requireUserId()
            if (!SecurityIntegrityHelper.isValidProductId(event.productId)) {
                return Result.failure(IllegalArgumentException("Unknown product ID"))
            }
            val purchaseDocId = buildPurchaseDocId(event.productId, event.orderId)
            val docRef = purchasesColRef(uid).document(purchaseDocId)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            val safeOrderId = event.orderId?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
            val safePrice = event.priceDisplay?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val productTitle = (StoreProduct.fromProductId(event.productId)?.title ?: event.productId).take(80)

            if (!existingSnap.exists()) {
                val createPayload = buildMap<String, Any?> {
                    put("userId", uid)
                    put("productId", event.productId)
                    put("productTitle", productTitle)
                    put("orderId", safeOrderId)
                    put("priceDisplay", safePrice)
                    put("status", event.status.name)
                    put("purchasedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = buildMap<String, Any?> {
                    put("status", event.status.name)
                    if (safePrice != null) put("priceDisplay", safePrice)
                    if (safeOrderId != null) put("orderId", safeOrderId)
                }.filterValues { it != null }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun buildFullCreateMap(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?,
        progress: GameProgress,
        settings: UserSettings,
        ownedProductIds: List<String>
    ): Map<String, Any> {
        return buildMap<String, Any?> {
            put("userId", uid)
            put("displayName", displayName)
            put("email", email)
            put("photoUrl", photoUrl)
            putAll(buildProgressMap(progress))
            putAll(buildSettingsMap(settings))
            put("ownedProductIds", ownedProductIds)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
            put("settingsUpdatedAt", FieldValue.serverTimestamp())
        }.filterValues { it != null }.mapValues { it.value!! }
    }

    private fun buildProgressMap(progress: GameProgress): Map<String, Any> {
        val levelsMap = progress.completedLevels
            .filterKeys { it in 1..GameRepository.MAX_LEVEL_ID }
            .entries
            .associate { (levelId, petals) -> levelId.toString() to petals.coerceIn(1, 3).toLong() }
        val safeDateKey = if (SecurityIntegrityHelper.isValidDateKey(progress.lastCompletedDailyKey)) {
            progress.lastCompletedDailyKey
        } else {
            ""
        }
        return mapOf(
            "completedLevels" to levelsMap,
            "currentLevel" to progress.currentLevel.coerceIn(1, GameRepository.MAX_LEVEL_ID).toLong(),
            "highestEndlessStage" to progress.highestEndlessStage.coerceIn(0, 100_000).toLong(),
            "onboardingCompleted" to progress.onboardingCompleted,
            "freePondTheme" to progress.freePondTheme.name,
            "lastCompletedDailyKey" to safeDateKey,
            "totalDailyBlooms" to progress.totalDailyBlooms.coerceIn(0, 100_000).toLong(),
            "dailyStreak" to progress.dailyStreak.coerceIn(0, 100_000).toLong(),
            "harmonicBloomsCount" to progress.harmonicBloomsCount.coerceIn(0, 1_000_000).toLong()
        )
    }

    private fun buildSettingsMap(settings: UserSettings): Map<String, Any> {
        return mapOf(
            "gameWorld" to settings.gameWorld.name,
            "audioMode" to settings.audioMode.name,
            "musicVolume" to settings.musicVolume.coerceIn(0f, 1f).toDouble(),
            "sfxVolume" to settings.sfxVolume.coerceIn(0f, 1f).toDouble(),
            "ambientVolume" to settings.ambientVolume.coerceIn(0f, 1f).toDouble(),
            "hapticsEnabled" to settings.hapticsEnabled,
            "reducedMotion" to settings.reducedMotion,
            "highContrast" to settings.highContrast,
            "batterySaver30Fps" to settings.batterySaver30Fps,
            "preferredTheme" to settings.preferredTheme.name,
            "flowerStyle" to settings.flowerStyle.name,
            "particleStyle" to settings.particleStyle.name,
            "koiStyle" to settings.koiStyle.name,
            "soundscapeStyle" to settings.soundscapeStyle.name,
            "acousticEnsemble" to settings.acousticEnsemble.name
        )
    }

    companion object {
        /**
         * Builds a deterministic, Firestore-safe document ID matching ^[a-zA-Z0-9_-]+$.
         */
        fun buildPurchaseDocId(productId: String, orderId: String?): String {
            val base = if (!orderId.isNullOrBlank()) {
                val digest = MessageDigest.getInstance("SHA-256")
                    .digest("${productId}:${orderId.trim()}".toByteArray(Charsets.UTF_8))
                val hex = digest.take(10).joinToString("") { "%02x".format(it) }
                "ord_${hex}"
            } else {
                "sku_${productId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}"
            }
            return base.take(120)
        }

        fun mergeProgress(local: GameProgress, remote: CloudUserProfile): GameProgress {
            val remoteLevels = remote.completedLevels.entries.mapNotNull { (k, v) ->
                val levelId = k.toIntOrNull()
                if (levelId != null && levelId in 1..GameRepository.MAX_LEVEL_ID) {
                    levelId to v.toInt().coerceIn(1, 3)
                } else null
            }.toMap()

            val mergedLevels = mutableMapOf<Int, Int>()
            mergedLevels.putAll(local.completedLevels)
            remoteLevels.forEach { (levelId, remotePetals) ->
                val existing = mergedLevels[levelId] ?: 0
                if (remotePetals > existing) mergedLevels[levelId] = remotePetals
            }

            val remoteDailyValid = if (SecurityIntegrityHelper.isValidDateKey(remote.lastCompletedDailyKey)) {
                remote.lastCompletedDailyKey
            } else ""
            val mergedDailyKey = maxOf(local.lastCompletedDailyKey, remoteDailyValid)

            return GameProgress(
                completedLevels = mergedLevels,
                currentLevel = maxOf(local.currentLevel, remote.currentLevel.toInt()).coerceIn(1, GameRepository.MAX_LEVEL_ID),
                highestEndlessStage = maxOf(local.highestEndlessStage, remote.highestEndlessStage.toInt()).coerceAtLeast(0),
                onboardingCompleted = local.onboardingCompleted || remote.onboardingCompleted,
                freePondTheme = parseEnumSafe(remote.freePondTheme, local.freePondTheme),
                lastCompletedDailyKey = mergedDailyKey,
                totalDailyBlooms = maxOf(local.totalDailyBlooms, remote.totalDailyBlooms.toInt()).coerceAtLeast(0),
                dailyStreak = maxOf(local.dailyStreak, remote.dailyStreak.toInt()).coerceAtLeast(0),
                harmonicBloomsCount = maxOf(local.harmonicBloomsCount, remote.harmonicBloomsCount.toInt()).coerceAtLeast(0)
            )
        }

        fun profileToSettings(remote: CloudUserProfile, fallback: UserSettings): UserSettings {
            return UserSettings(
                gameWorld = if (GameWorld.ENABLE_EXTRA_WORLDS) {
                    parseEnumSafe(remote.gameWorld, fallback.gameWorld)
                } else {
                    GameWorld.CLASSIC_GARDEN
                },
                audioMode = parseEnumSafe(remote.audioMode, fallback.audioMode),
                musicVolume = remote.musicVolume.toFloat().coerceIn(0f, 1f),
                sfxVolume = remote.sfxVolume.toFloat().coerceIn(0f, 1f),
                ambientVolume = remote.ambientVolume.toFloat().coerceIn(0f, 1f),
                hapticsEnabled = remote.hapticsEnabled,
                reducedMotion = remote.reducedMotion,
                highContrast = remote.highContrast,
                batterySaver30Fps = remote.batterySaver30Fps,
                preferredTheme = parseEnumSafe(remote.preferredTheme, fallback.preferredTheme),
                flowerStyle = parseEnumSafe(remote.flowerStyle, fallback.flowerStyle),
                particleStyle = parseEnumSafe(remote.particleStyle, fallback.particleStyle),
                koiStyle = parseEnumSafe(remote.koiStyle, fallback.koiStyle),
                soundscapeStyle = parseEnumSafe(remote.soundscapeStyle, fallback.soundscapeStyle),
                acousticEnsemble = parseEnumSafe(remote.acousticEnsemble, fallback.acousticEnsemble)
            )
        }

        private inline fun <reified T : Enum<T>> parseEnumSafe(raw: String?, fallback: T): T {
            if (raw.isNullOrBlank()) return fallback
            return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
        }
    }
}
