package com.example.security

import com.example.model.CurrentZoneConfig
import com.example.model.FlowerConfig
import com.example.model.GlowPlantConfig
import com.example.model.LevelDefinition
import com.example.model.LilyPadConfig
import com.example.model.PondTheme
import com.example.model.ResonanceBellConfig
import com.example.model.SeedColor
import com.example.model.SeedConfig
import com.example.model.StoneConfig
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/**
 * Proprietary core physics & feel profile unpacked from the sealed tuning vault at runtime.
 */
data class PondPhysicsProfile(
    val rippleBaseStrength: Float = 0.66f,
    val rippleChargeStrength: Float = 0.38f,
    val rippleBaseMaxRadius: Float = 0.72f,
    val rippleChargeMaxRadius: Float = 0.24f,
    val rippleBaseLifetime: Float = 1.35f,
    val rippleChargeLifetime: Float = 0.35f,
    val rippleFalloffExponent: Float = 1.16f,
    val bellEchoStrength: Float = 0.54f,
    val bellEchoMaxRadius: Float = 0.56f,
    val bellEchoLifetime: Float = 1.25f,
    val stoneBounceFactor: Float = 0.38f,
    val stoneGlideFactor: Float = 0.94f,
    val boundaryBounceFactor: Float = 0.58f,
    val flowerPullRangeMultiplier: Float = 1.65f,
    val flowerPullAccel: Float = 0.34f,
    val harmonicChainWindow: Float = 2.6f,
    val shoreMeniscusBand: Float = 0.032f,
    val shoreMeniscusPush: Float = 0.09f
)

/**
 * Seals and unpacks proprietary game content (level layouts and physics feel parameters)
 * using binary serialization, Deflate compression, SHA-256-CTR stream obfuscation,
 * and SHA-256 tamper verification.
 *
 * Pure Kotlin + java.security/java.util.zip implementation so it works identically across
 * Android API 24+, release R8 builds, Robolectric, and plain JVM unit tests.
 */
object PondVaultCodec {

    private const val MAGIC_LEVELS = 0x52474C31 // "RGL1"
    private const val MAGIC_TUNING = 0x52475431 // "RGT1"
    private const val MAC_SIZE = 16
    private const val NONCE_SIZE = 8

    // Split obfuscated key material fragments (assembled via arithmetic so no literal key string sits in DEX)
    private val fragmentA = intArrayOf(0x6B, 0x3D, 0xA4, 0x19, 0xF2, 0x5C, 0x81, 0x0E)
    private val fragmentB = intArrayOf(0xC7, 0x42, 0x1F, 0xE8, 0x39, 0x7A, 0xD3, 0x55)
    private val fragmentC = intArrayOf(0x94, 0xB6, 0x28, 0x61, 0x0D, 0xEA, 0x4F, 0xBC)

    private const val B64_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private val B64_REVERSE = IntArray(128) { -1 }.apply {
        for (i in B64_ALPHABET.indices) {
            this[B64_ALPHABET[i].code] = i
        }
    }

    fun encodeLevels(levels: List<LevelDefinition>): String {
        val raw = serializeLevels(levels)
        val compressed = deflate(raw)
        val sealed = sealPayload(domain = 0x11, plaintext = compressed)
        return encodeBase64(sealed)
    }

    fun decodeLevels(encodedVault: String): List<LevelDefinition> {
        val sealed = decodeBase64(encodedVault)
        val compressed = unsealPayload(domain = 0x11, sealed = sealed)
        val raw = inflate(compressed)
        return deserializeLevels(raw)
    }

    fun encodePhysicsProfile(profile: PondPhysicsProfile): String {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.writeInt(MAGIC_TUNING)
            out.writeFloat(profile.rippleBaseStrength)
            out.writeFloat(profile.rippleChargeStrength)
            out.writeFloat(profile.rippleBaseMaxRadius)
            out.writeFloat(profile.rippleChargeMaxRadius)
            out.writeFloat(profile.rippleBaseLifetime)
            out.writeFloat(profile.rippleChargeLifetime)
            out.writeFloat(profile.rippleFalloffExponent)
            out.writeFloat(profile.bellEchoStrength)
            out.writeFloat(profile.bellEchoMaxRadius)
            out.writeFloat(profile.bellEchoLifetime)
            out.writeFloat(profile.stoneBounceFactor)
            out.writeFloat(profile.stoneGlideFactor)
            out.writeFloat(profile.boundaryBounceFactor)
            out.writeFloat(profile.flowerPullRangeMultiplier)
            out.writeFloat(profile.flowerPullAccel)
            out.writeFloat(profile.harmonicChainWindow)
            out.writeFloat(profile.shoreMeniscusBand)
            out.writeFloat(profile.shoreMeniscusPush)
        }
        val compressed = deflate(baos.toByteArray())
        val sealed = sealPayload(domain = 0x22, plaintext = compressed)
        return encodeBase64(sealed)
    }

    fun decodePhysicsProfile(encodedVault: String): PondPhysicsProfile {
        val sealed = decodeBase64(encodedVault)
        val compressed = unsealPayload(domain = 0x22, sealed = sealed)
        val raw = inflate(compressed)
        DataInputStream(ByteArrayInputStream(raw)).use { inp ->
            val magic = inp.readInt()
            if (magic != MAGIC_TUNING) {
                throw SecurityException("Corrupted tuning vault header")
            }
            return PondPhysicsProfile(
                rippleBaseStrength = inp.readFloat(),
                rippleChargeStrength = inp.readFloat(),
                rippleBaseMaxRadius = inp.readFloat(),
                rippleChargeMaxRadius = inp.readFloat(),
                rippleBaseLifetime = inp.readFloat(),
                rippleChargeLifetime = inp.readFloat(),
                rippleFalloffExponent = inp.readFloat(),
                bellEchoStrength = inp.readFloat(),
                bellEchoMaxRadius = inp.readFloat(),
                bellEchoLifetime = inp.readFloat(),
                stoneBounceFactor = inp.readFloat(),
                stoneGlideFactor = inp.readFloat(),
                boundaryBounceFactor = inp.readFloat(),
                flowerPullRangeMultiplier = inp.readFloat(),
                flowerPullAccel = inp.readFloat(),
                harmonicChainWindow = inp.readFloat(),
                shoreMeniscusBand = inp.readFloat(),
                shoreMeniscusPush = inp.readFloat()
            )
        }
    }

    /**
     * Computes a deterministic SHA-256 fingerprint of a level list to verify lossless round-trips.
     */
    fun fingerprintLevels(levels: List<LevelDefinition>): String {
        val raw = serializeLevels(levels)
        val digest = MessageDigest.getInstance("SHA-256").digest(raw)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun serializeLevels(levels: List<LevelDefinition>): ByteArray {
        val baos = ByteArrayOutputStream(8192)
        DataOutputStream(baos).use { out ->
            out.writeInt(MAGIC_LEVELS)
            out.writeShort(levels.size)
            for (level in levels) {
                out.writeShort(level.id)
                out.writeUTF(level.title)
                out.writeByte(level.theme.ordinal)
                out.writeShort(level.recommendedRipples)
                out.writeBoolean(level.hintMessage != null)
                if (level.hintMessage != null) {
                    out.writeUTF(level.hintMessage)
                }

                out.writeByte(level.seeds.size)
                for (s in level.seeds) {
                    out.writeShort(s.id)
                    out.writeFloat(s.x)
                    out.writeFloat(s.y)
                    out.writeByte(s.color.ordinal)
                    out.writeShort(s.targetFlowerId)
                    out.writeFloat(s.mass)
                    out.writeFloat(s.damping)
                    out.writeFloat(s.maxSpeed)
                }

                out.writeByte(level.flowers.size)
                for (f in level.flowers) {
                    out.writeShort(f.id)
                    out.writeFloat(f.x)
                    out.writeFloat(f.y)
                    out.writeByte(f.color.ordinal)
                    out.writeFloat(f.captureRadius)
                    out.writeBoolean(f.isMoonFlower)
                }

                out.writeByte(level.stones.size)
                for (st in level.stones) {
                    out.writeFloat(st.x)
                    out.writeFloat(st.y)
                    out.writeFloat(st.radius)
                    out.writeFloat(st.seedAngle)
                }

                out.writeByte(level.currents.size)
                for (c in level.currents) {
                    out.writeFloat(c.x)
                    out.writeFloat(c.y)
                    out.writeFloat(c.radius)
                    out.writeFloat(c.dirX)
                    out.writeFloat(c.dirY)
                    out.writeFloat(c.strength)
                    out.writeFloat(c.swirl)
                }

                out.writeByte(level.lilyPads.size)
                for (lp in level.lilyPads) {
                    out.writeFloat(lp.x)
                    out.writeFloat(lp.y)
                    out.writeFloat(lp.radius)
                    out.writeFloat(lp.notchAngle)
                    out.writeFloat(lp.moveRangeX)
                    out.writeFloat(lp.moveRangeY)
                    out.writeFloat(lp.moveSpeed)
                    out.writeBoolean(lp.isObstacle)
                }

                out.writeByte(level.glowPlants.size)
                for (gp in level.glowPlants) {
                    out.writeFloat(gp.x)
                    out.writeFloat(gp.y)
                    out.writeFloat(gp.radius)
                }

                out.writeByte(level.bells.size)
                for (b in level.bells) {
                    out.writeFloat(b.x)
                    out.writeFloat(b.y)
                    out.writeFloat(b.radius)
                    out.writeByte(b.pitchIndex)
                }
            }
        }
        return baos.toByteArray()
    }

    private fun deserializeLevels(raw: ByteArray): List<LevelDefinition> {
        val themes = PondTheme.entries
        val colors = SeedColor.entries
        DataInputStream(ByteArrayInputStream(raw)).use { inp ->
            val magic = inp.readInt()
            if (magic != MAGIC_LEVELS) {
                throw SecurityException("Corrupted level vault header")
            }
            val count = inp.readUnsignedShort()
            val result = ArrayList<LevelDefinition>(count)
            repeat(count) {
                val id = inp.readUnsignedShort()
                val title = inp.readUTF()
                val theme = themes[inp.readUnsignedByte()]
                val recommendedRipples = inp.readUnsignedShort()
                val hintMessage = if (inp.readBoolean()) inp.readUTF() else null

                val seedCount = inp.readUnsignedByte()
                val seeds = List(seedCount) {
                    SeedConfig(
                        id = inp.readShort().toInt(),
                        x = inp.readFloat(),
                        y = inp.readFloat(),
                        color = colors[inp.readUnsignedByte()],
                        targetFlowerId = inp.readShort().toInt(),
                        mass = inp.readFloat(),
                        damping = inp.readFloat(),
                        maxSpeed = inp.readFloat()
                    )
                }

                val flowerCount = inp.readUnsignedByte()
                val flowers = List(flowerCount) {
                    FlowerConfig(
                        id = inp.readShort().toInt(),
                        x = inp.readFloat(),
                        y = inp.readFloat(),
                        color = colors[inp.readUnsignedByte()],
                        captureRadius = inp.readFloat(),
                        isMoonFlower = inp.readBoolean()
                    )
                }

                val stoneCount = inp.readUnsignedByte()
                val stones = List(stoneCount) {
                    StoneConfig(
                        x = inp.readFloat(),
                        y = inp.readFloat(),
                        radius = inp.readFloat(),
                        seedAngle = inp.readFloat()
                    )
                }

                val currentCount = inp.readUnsignedByte()
                val currents = List(currentCount) {
                    CurrentZoneConfig(
                        x = inp.readFloat(),
                        y = inp.readFloat(),
                        radius = inp.readFloat(),
                        dirX = inp.readFloat(),
                        dirY = inp.readFloat(),
                        strength = inp.readFloat(),
                        swirl = inp.readFloat()
                    )
                }

                val padCount = inp.readUnsignedByte()
                val lilyPads = List(padCount) {
                    LilyPadConfig(
                        x = inp.readFloat(),
                        y = inp.readFloat(),
                        radius = inp.readFloat(),
                        notchAngle = inp.readFloat(),
                        moveRangeX = inp.readFloat(),
                        moveRangeY = inp.readFloat(),
                        moveSpeed = inp.readFloat(),
                        isObstacle = inp.readBoolean()
                    )
                }

                val glowCount = inp.readUnsignedByte()
                val glowPlants = List(glowCount) {
                    GlowPlantConfig(
                        x = inp.readFloat(),
                        y = inp.readFloat(),
                        radius = inp.readFloat()
                    )
                }

                val bellCount = inp.readUnsignedByte()
                val bells = List(bellCount) {
                    ResonanceBellConfig(
                        x = inp.readFloat(),
                        y = inp.readFloat(),
                        radius = inp.readFloat(),
                        pitchIndex = inp.readUnsignedByte()
                    )
                }

                result.add(
                    LevelDefinition(
                        id = id,
                        title = title,
                        theme = theme,
                        recommendedRipples = recommendedRipples,
                        seeds = seeds,
                        flowers = flowers,
                        stones = stones,
                        currents = currents,
                        lilyPads = lilyPads,
                        glowPlants = glowPlants,
                        bells = bells,
                        hintMessage = hintMessage
                    )
                )
            }
            return result
        }
    }

    private fun deriveRootKey(domain: Int): ByteArray {
        val material = ByteArray(25)
        for (i in 0 until 8) {
            material[i] = (fragmentA[i] xor ((i * 37 + 0x5A) and 0xFF)).toByte()
            material[8 + i] = ((fragmentB[i] + (i * 19)) and 0xFF).toByte()
            material[16 + i] = (fragmentC[i] xor fragmentA[7 - i]).toByte()
        }
        material[24] = domain.toByte()
        return MessageDigest.getInstance("SHA-256").digest(material)
    }

    private fun sealPayload(domain: Int, plaintext: ByteArray): ByteArray {
        val key = deriveRootKey(domain)
        // Deterministic nonce derived from plaintext hash + domain so builds are reproducible
        val nonceHash = MessageDigest.getInstance("SHA-256").apply {
            update(key)
            update(plaintext)
        }.digest()
        val nonce = nonceHash.copyOfRange(0, NONCE_SIZE)

        val ciphertext = xorKeystream(key, nonce, plaintext)
        val mac = computeTag(key, nonce, ciphertext)

        val out = ByteArray(NONCE_SIZE + ciphertext.size + MAC_SIZE)
        System.arraycopy(nonce, 0, out, 0, NONCE_SIZE)
        System.arraycopy(ciphertext, 0, out, NONCE_SIZE, ciphertext.size)
        System.arraycopy(mac, 0, out, NONCE_SIZE + ciphertext.size, MAC_SIZE)
        return out
    }

    private fun unsealPayload(domain: Int, sealed: ByteArray): ByteArray {
        if (sealed.size <= NONCE_SIZE + MAC_SIZE) {
            throw SecurityException("Vault payload truncated")
        }
        val key = deriveRootKey(domain)
        val nonce = sealed.copyOfRange(0, NONCE_SIZE)
        val cipherLen = sealed.size - NONCE_SIZE - MAC_SIZE
        val ciphertext = sealed.copyOfRange(NONCE_SIZE, NONCE_SIZE + cipherLen)
        val providedTag = sealed.copyOfRange(NONCE_SIZE + cipherLen, sealed.size)

        val expectedTag = computeTag(key, nonce, ciphertext)
        if (!MessageDigest.isEqual(expectedTag, providedTag)) {
            throw SecurityException("Vault integrity check failed")
        }
        return xorKeystream(key, nonce, ciphertext)
    }

    private fun xorKeystream(key: ByteArray, nonce: ByteArray, data: ByteArray): ByteArray {
        val result = ByteArray(data.size)
        val md = MessageDigest.getInstance("SHA-256")
        val counter = ByteArray(4)
        var offset = 0
        var blockIndex = 0
        while (offset < data.size) {
            counter[0] = (blockIndex ushr 24).toByte()
            counter[1] = (blockIndex ushr 16).toByte()
            counter[2] = (blockIndex ushr 8).toByte()
            counter[3] = blockIndex.toByte()

            md.reset()
            md.update(key)
            md.update(nonce)
            md.update(counter)
            val block = md.digest()

            val chunk = minOf(block.size, data.size - offset)
            for (i in 0 until chunk) {
                result[offset + i] = (data[offset + i].toInt() xor block[i].toInt()).toByte()
            }
            offset += chunk
            blockIndex++
        }
        return result
    }

    private fun computeTag(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray): ByteArray {
        val inner = MessageDigest.getInstance("SHA-256").apply {
            update(key)
            update(nonce)
            update(ciphertext)
        }.digest()
        val outer = MessageDigest.getInstance("SHA-256").apply {
            update(key.reversedArray())
            update(inner)
        }.digest()
        return outer.copyOfRange(0, MAC_SIZE)
    }

    private fun deflate(input: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream()
        DeflaterOutputStream(baos, Deflater(Deflater.BEST_COMPRESSION)).use { it.write(input) }
        return baos.toByteArray()
    }

    private fun inflate(input: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream()
        InflaterInputStream(ByteArrayInputStream(input)).use { inflater ->
            val buf = ByteArray(1024)
            while (true) {
                val n = inflater.read(buf)
                if (n < 0) break
                baos.write(buf, 0, n)
            }
        }
        return baos.toByteArray()
    }

    internal fun encodeBase64(data: ByteArray): String {
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val hasB1 = i + 1 < data.size
            val hasB2 = i + 2 < data.size
            val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(B64_ALPHABET[(triple ushr 18) and 0x3F])
            out.append(B64_ALPHABET[(triple ushr 12) and 0x3F])
            out.append(if (hasB1) B64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
            out.append(if (hasB2) B64_ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    internal fun decodeBase64(encoded: String): ByteArray {
        val clean = encoded.filter { !it.isWhitespace() }
        if (clean.isEmpty() || clean.length % 4 != 0) {
            throw SecurityException("Malformed vault encoding")
        }
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val outLen = (clean.length / 4) * 3 - padding
        val out = ByteArray(outLen)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = decodeB64Char(clean[i])
            val c1 = decodeB64Char(clean[i + 1])
            val c2 = if (clean[i + 2] == '=') 0 else decodeB64Char(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') 0 else decodeB64Char(clean[i + 3])

            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < outLen) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
            if (outIdx < outLen) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
            if (outIdx < outLen) out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }

    private fun decodeB64Char(ch: Char): Int {
        val code = ch.code
        val v = if (code in 0..127) B64_REVERSE[code] else -1
        if (v < 0) throw SecurityException("Invalid character in vault payload")
        return v
    }
}
