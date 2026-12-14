package com.example.baocaocuoiky.data.local

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal object LocalPasswordHasher {
    private const val PREFIX = "pbkdf2_sha1"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SEPARATOR = "\$"
    private val random = SecureRandom()

    fun isEncoded(value: String): Boolean = value.startsWith(PREFIX + SEPARATOR)

    fun encode(password: String): String {
        if (isEncoded(password)) return password
        val salt = ByteArray(16).also(random::nextBytes)
        val derived = derive(password, salt, ITERATIONS)
        return listOf(PREFIX, ITERATIONS.toString(), toHex(salt), toHex(derived)).joinToString(SEPARATOR)
    }

    fun verify(storedValue: String, candidate: String): Boolean {
        if (!isEncoded(storedValue)) return storedValue == candidate
        return try {
            val parts = storedValue.split(SEPARATOR)
            if (parts.size != 4 || parts[0] != PREFIX) return false
            val iterations = parts[1].toIntOrNull() ?: return false
            if (iterations !in 10_000..1_000_000) return false
            val salt = fromHex(parts[2]) ?: return false
            val expected = fromHex(parts[3]) ?: return false
            MessageDigest.isEqual(expected, derive(candidate, salt, iterations))
        } catch (_: Exception) { false }
    }

    private fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }

    private fun toHex(bytes: ByteArray): String {
        val digits = "0123456789abcdef"
        return buildString(bytes.size * 2) {
            bytes.forEach { byte ->
                val value = byte.toInt() and 0xff
                append(digits[value ushr 4]); append(digits[value and 0x0f])
            }
        }
    }

    private fun fromHex(value: String): ByteArray? {
        if (value.isEmpty() || value.length % 2 != 0) return null
        return try {
            ByteArray(value.length / 2) { index ->
                val high = value[index * 2].digitToInt(16)
                val low = value[index * 2 + 1].digitToInt(16)
                ((high shl 4) or low).toByte()
            }
        } catch (_: IllegalArgumentException) { null }
    }
}
