package com.example.security

/**
 * Sealed vault holding the proprietary pond physics and feel tuning profile.
 * Unpacked and integrity-verified once lazily at runtime via [PondVaultCodec].
 */
object PondTuningVault {

    private val sealedProfileParts = arrayOf(
        "IJ/zt6/A0VC22qxZQHeMghAzV+mhP914yvFi5WJ2c63C5coe",
        "15B1b7AFPx+888RnANjZYi0lqA6q+PdA6T9h3rqXZClM1eKd",
        "BZWTD4iyAMgRyO2d4AncnkP7M67GWDOVqb/kf8GlDq6ULQ=="
    )

    val profile: PondPhysicsProfile by lazy {
        PondVaultCodec.decodePhysicsProfile(sealedProfileParts.joinToString(""))
    }
}
