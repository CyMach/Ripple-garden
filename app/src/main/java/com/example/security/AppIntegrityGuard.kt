package com.example.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.BuildConfig
import java.security.MessageDigest

/**
 * Snapshot of runtime application integrity signals evaluated at startup and before
 * granting or verifying premium entitlements.
 */
data class AppIntegrityReport(
    val isPackageAuthentic: Boolean,
    val isDebuggableTamperFree: Boolean,
    val isSigningCertificateValid: Boolean,
    val isPlayStoreInstall: Boolean,
    val primaryCertSha256: String
) {
    /**
     * True when the app passes all anti-cloning, anti-repackaging, and signature checks.
     */
    val isTrusted: Boolean
        get() = isPackageAuthentic && isDebuggableTamperFree && isSigningCertificateValid
}

/**
 * Evaluates runtime anti-cloning and anti-tampering signals:
 * 1. Verifies runtime packageName matches Ripple Garden's obfuscated applicationId.
 * 2. Detects manifest `android:debuggable="true"` injection on release builds.
 * 3. Extracts the active APK signing certificate SHA-256 digest(s) and checks against
 *    an optional pinned Google Play App Signing fingerprint (`BuildConfig.RELEASE_CERT_SHA256`).
 * 4. Checks whether the package was installed by Google Play (`com.android.vending`).
 *
 * Uses zero dangerous permissions (queries only the app's own PackageInfo).
 */
object AppIntegrityGuard {

    // Obfuscated "com.android.vending" XOR 0x5A
    private val PLAY_INSTALLER_MASKED = intArrayOf(
        0x39, 0x35, 0x37, 0x74, 0x3B, 0x34, 0x3E, 0x28, 0x35, 0x33,
        0x3E, 0x74, 0x2C, 0x3F, 0x34, 0x3E, 0x33, 0x34, 0x3D
    )

    fun evaluate(context: Context): AppIntegrityReport {
        val appContext = context.applicationContext
        val runtimePkg = appContext.packageName
        val isReleaseBuild = !BuildConfig.DEBUG
        val isManifestDebuggable =
            (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val certDigests = extractSigningCertSha256s(appContext)
        val installer = extractInstallerPackageName(appContext)
        return evaluateSignals(
            runtimePackageName = runtimePkg,
            isReleaseBuild = isReleaseBuild,
            isManifestDebuggable = isManifestDebuggable,
            certSha256s = certDigests,
            pinnedReleaseCertSha256 = BuildConfig.RELEASE_CERT_SHA256,
            installerPackageName = installer
        )
    }

    /**
     * Pure-JVM testable evaluation core so every tamper vector can be verified in unit tests.
     */
    fun evaluateSignals(
        runtimePackageName: String,
        isReleaseBuild: Boolean,
        isManifestDebuggable: Boolean,
        certSha256s: Set<String>,
        pinnedReleaseCertSha256: String,
        installerPackageName: String?
    ): AppIntegrityReport {
        val packageOk = SecurityIntegrityHelper.verifyPackageIdentity(runtimePackageName)
        val debuggableOk = !isReleaseBuild || !isManifestDebuggable

        val normalizedCerts = certSha256s
            .map { normalizeHexDigest(it) }
            .filter { it.length == 64 }
            .toSet()

        val normalizedPin = normalizeHexDigest(pinnedReleaseCertSha256)
        val certOk = when {
            !isReleaseBuild -> true
            normalizedCerts.isEmpty() -> false
            normalizedPin.isNotEmpty() -> normalizedCerts.any { constantTimeEquals(it, normalizedPin) }
            else -> true
        }

        val isPlayInstall = installerPackageName != null && matchesMasked(
            installerPackageName,
            PLAY_INSTALLER_MASKED
        )

        return AppIntegrityReport(
            isPackageAuthentic = packageOk,
            isDebuggableTamperFree = debuggableOk,
            isSigningCertificateValid = certOk,
            isPlayStoreInstall = isPlayInstall,
            primaryCertSha256 = normalizedCerts.firstOrNull().orEmpty()
        )
    }

    @Suppress("DEPRECATION")
    private fun extractSigningCertSha256s(context: Context): Set<String> {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val rawSignatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                if (signingInfo == null) {
                    emptyList()
                } else if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners?.toList().orEmpty()
                } else {
                    val history = signingInfo.signingCertificateHistory?.toList().orEmpty()
                    val current = signingInfo.apkContentsSigners?.toList().orEmpty()
                    (current + history).distinctBy { it.toCharsString() }
                }
            } else {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
                info.signatures?.toList().orEmpty()
            }

            rawSignatures.mapNotNull { sig ->
                runCatching {
                    val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                    digest.joinToString("") { "%02X".format(it) }
                }.getOrNull()
            }.toSet()
        }.getOrDefault(emptySet())
    }

    @Suppress("DEPRECATION")
    private fun extractInstallerPackageName(context: Context): String? {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkg).installingPackageName
            } else {
                pm.getInstallerPackageName(pkg)
            }
        }.getOrNull()
    }

    internal fun normalizeHexDigest(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F') {
                sb.append(ch.uppercaseChar())
            }
        }
        return sb.toString()
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    private fun matchesMasked(value: String, masked: IntArray): Boolean {
        if (value.length != masked.size) return false
        var diff = 0
        for (i in masked.indices) {
            diff = diff or (value[i].code xor (masked[i] xor 0x5A))
        }
        return diff == 0
    }
}
