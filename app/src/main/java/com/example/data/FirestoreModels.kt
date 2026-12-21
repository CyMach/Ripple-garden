package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

/**
 * Logs structured JSON diagnostics for every Firestore failure without crashing the app.
 */
fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

/**
 * Cloud Firestore user profile, progress, preferences, and verified entitlements mirror.
 * Stored at /users/{userId}. No `is`-prefixed Boolean fields or written `id` field.
 */
@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val completedLevels: Map<String, Long> = emptyMap(),
    val currentLevel: Long = 1L,
    val highestEndlessStage: Long = 0L,
    val onboardingCompleted: Boolean = false,
    val freePondTheme: String = "MORNING",
    val lastCompletedDailyKey: String = "",
    val totalDailyBlooms: Long = 0L,
    val dailyStreak: Long = 0L,
    val harmonicBloomsCount: Long = 0L,
    val gameWorld: String = "CLASSIC_GARDEN",
    val audioMode: String = "MUSIC_AND_EFFECTS",
    val musicVolume: Double = 0.68,
    val sfxVolume: Double = 0.78,
    val ambientVolume: Double = 0.58,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val batterySaver30Fps: Boolean = false,
    val preferredTheme: String = "TWILIGHT",
    val flowerStyle: String = "LOTUS",
    val particleStyle: String = "FIREFLIES",
    val koiStyle: String = "CLASSIC_POND",
    val soundscapeStyle: String = "TRANQUIL_POND",
    val acousticEnsemble: String = "FELT_PIANO",
    val ownedProductIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val settingsUpdatedAt: Timestamp? = null
)

/**
 * Immutable purchase history audit entry stored at /users/{userId}/purchases/{purchaseId}.
 */
@Keep
@IgnoreExtraProperties
data class CloudPurchaseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productTitle: String = "",
    val orderId: String? = null,
    val priceDisplay: String? = null,
    val status: String = "PURCHASED",
    @ServerTimestamp val purchasedAt: Timestamp? = null
)
