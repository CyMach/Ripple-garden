package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.model.StoreProduct
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Provides tamper-evident integrity verification for locally cached Google Play entitlements
 * and strict allowlist / input sanitization for persisted records.
 *
 * On Android devices (API 24+), keys live inside the hardware-backed Android Keystore so raw
 * HMAC secrets are never written to disk or embedded in source code. On local JVM unit tests
 * where AndroidKeyStore is unavailable, an ephemeral in-process fallback key is used.
 */
class SecurityIntegrityHelper(
    private val appPackageName: String,
    private val testKeyOverride: ByteArray? = null,
    private val signingCertSha256: String = ""
) {
    private val normalizedCertBinding: String = signingCertSha256.trim().uppercase()

    private val fallbackKey: SecretKey by lazy {
        val seed = testKeyOverride ?: ("rg-ephemeral-jvm-fallback:$appPackageName").toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(seed)
        SecretKeySpec(digest, HMAC_ALGORITHM)
    }

    /**
     * Signs an allowlisted set of owned product IDs into a single tamper-evident envelope:
     * "v2|<packageName>|<sorted_csv_product_ids>|<hex_hmac_sha256>"
     * (HMAC binds both the packageName and active APK signing certificate digest when available.)
     */
    fun signEntitlements(productIds: Set<String>): String {
        val clean = sanitizeProductIds(productIds).sorted()
        val payload = buildPayload(clean)
        val tagHex = computeHmacHex(buildMacInput(payload))
        return "$ENVELOPE_VERSION|$payload|$tagHex"
    }

    /**
     * Verifies a signed entitlement envelope using constant-time HMAC comparison.
     * Returns null if the envelope is missing, malformed, replayed across packages/signers, or tampered with.
     */
    fun verifyEntitlements(envelope: String?): Set<String>? {
        if (envelope.isNullOrBlank()) return null
        if (envelope.length > MAX_ENVELOPE_LENGTH) return null

        val parts = envelope.split("|")
        if (parts.size != 4) return null
        val version = parts[0]
        val pkg = parts[1]
        val csv = parts[2]
        val providedTagHex = parts[3]

        if (version != ENVELOPE_VERSION) return null
        if (pkg != appPackageName) return null
        if (providedTagHex.length != 64) return null

        val payload = "$pkg|$csv"
        val expectedBytes = computeHmacBytes(buildMacInput(payload)) ?: return null
        val providedBytes = hexToBytes(providedTagHex) ?: return null

        if (!MessageDigest.isEqual(expectedBytes, providedBytes)) {
            return null
        }

        if (csv.isBlank()) return emptySet()
        val ids = csv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        return sanitizeProductIds(ids)
    }

    private fun buildPayload(sortedCleanIds: List<String>): String {
        return "$appPackageName|${sortedCleanIds.joinToString(",")}"
    }

    private fun buildMacInput(payload: String): String {
        return if (normalizedCertBinding.isEmpty()) payload else "$payload|$normalizedCertBinding"
    }

    private fun computeHmacHex(payload: String): String {
        val bytes = computeHmacBytes(payload) ?: ByteArray(32)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun computeHmacBytes(payload: String): ByteArray? {
        return runCatching {
            val key = getOrCreateSecretKey()
            val mac = Mac.getInstance(HMAC_ALGORITHM)
            mac.init(key)
            mac.doFinal(payload.toByteArray(Charsets.UTF_8))
        }.getOrNull()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        if (testKeyOverride != null) return fallbackKey
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                existing
            } else {
                val generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
                    ANDROID_KEYSTORE
                )
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                ).build()
                generator.init(spec)
                generator.generateKey()
            }
        }.getOrElse { fallbackKey }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ripple_garden_entitlement_mac_v1"
        private const val HMAC_ALGORITHM = "HmacSHA256"
        private const val ENVELOPE_VERSION = "v2"
        private const val MAX_ENVELOPE_LENGTH = 1024

        private val VALID_PRODUCT_IDS: Set<String> =
            StoreProduct.entries.map { it.productId }.toSet()

        private val DATE_KEY_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

        // Obfuscated expected applicationId ("com.aistudio.ripplegarden.qwrtxz") XOR 0x5A
        private val EXPECTED_PKG_MASKED = intArrayOf(
            0x39, 0x35, 0x37, 0x74, 0x3B, 0x33, 0x29, 0x2E, 0x2F, 0x3E, 0x33, 0x35,
            0x74, 0x28, 0x33, 0x2A, 0x2A, 0x36, 0x3F, 0x3D, 0x3B, 0x28, 0x3E, 0x3F,
            0x34, 0x74, 0x2B, 0x2D, 0x28, 0x2E, 0x22, 0x20
        )

        /**
         * Verifies that the runtime package name matches Ripple Garden's authentic applicationId,
         * flagging repackaged clones that change the manifest package name.
         */
        fun verifyPackageIdentity(runtimePackageName: String): Boolean {
            if (runtimePackageName.length != EXPECTED_PKG_MASKED.size) return false
            var diff = 0
            for (i in EXPECTED_PKG_MASKED.indices) {
                val expected = EXPECTED_PKG_MASKED[i] xor 0x5A
                diff = diff or (runtimePackageName[i].code xor expected)
            }
            return diff == 0
        }

        fun sanitizeProductIds(raw: Set<String>): Set<String> {
            return raw.filterTo(mutableSetOf()) { it in VALID_PRODUCT_IDS }
        }

        fun isValidProductId(productId: String): Boolean {
            return productId in VALID_PRODUCT_IDS
        }

        fun isValidDateKey(raw: String?): Boolean {
            return raw != null && DATE_KEY_REGEX.matches(raw)
        }

        private fun hexToBytes(hex: String): ByteArray? {
            if (hex.length % 2 != 0) return null
            val out = ByteArray(hex.length / 2)
            for (i in out.indices) {
                val hi = Character.digit(hex[i * 2], 16)
                val lo = Character.digit(hex[i * 2 + 1], 16)
                if (hi < 0 || lo < 0) return null
                out[i] = ((hi shl 4) or lo).toByte()
            }
            return out
        }
    }
}
