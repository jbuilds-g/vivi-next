package com.music.vivi.utils

import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal data class BackupSelection(
    val library: Boolean = true,
    val settings: Boolean = true,
    val logins: Boolean = false,
    val apiKeys: Boolean = false,
) {
    val sensitive
        get() = logins || apiKeys

    val hasContent
        get() = library || settings || sensitive
}

internal object BackupProtection {
    const val MIN_PASSWORD_LENGTH = 12
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val TAG_SIZE = 16
    const val OVERHEAD = SALT_SIZE + IV_SIZE + TAG_SIZE
    private const val ITERATIONS = 600_000
    private val random = SecureRandom()

    class PasswordRequired : Exception()

    class IncorrectPassword : Exception()

    fun encrypt(data: ByteArray, password: CharArray): ByteArray {
        require(password.size >= MIN_PASSWORD_LENGTH && password.any { !it.isWhitespace() })
        val salt = ByteArray(SALT_SIZE).also(random::nextBytes)
        val iv = ByteArray(IV_SIZE).also(random::nextBytes)
        return salt + iv + cipher(Cipher.ENCRYPT_MODE, password, salt, iv).doFinal(data)
    }

    fun decrypt(data: ByteArray, password: CharArray?): ByteArray {
        require(data.size > OVERHEAD) { "Invalid protected backup" }
        if (password == null) throw PasswordRequired()
        val salt = data.copyOfRange(0, SALT_SIZE)
        val iv = data.copyOfRange(SALT_SIZE, SALT_SIZE + IV_SIZE)
        return try {
            cipher(Cipher.DECRYPT_MODE, password, salt, iv)
                .doFinal(data, SALT_SIZE + IV_SIZE, data.size - SALT_SIZE - IV_SIZE)
        } catch (_: AEADBadTagException) {
            throw IncorrectPassword()
        }
    }

    private fun cipher(mode: Int, password: CharArray, salt: ByteArray, iv: ByteArray): Cipher {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        val key =
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_SIZE * 8, iv))
            }
        } finally {
            key.fill(0)
        }
    }
}
