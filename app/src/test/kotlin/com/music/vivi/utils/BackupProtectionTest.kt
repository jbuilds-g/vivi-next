package com.music.vivi.utils

import org.junit.Assert.*
import org.junit.Test

class BackupProtectionTest {
    @Test
    fun encryptRoundTripAndRejectWrongPassword() {
        val password = "example archive password".toCharArray()
        val data = "example credential data".toByteArray()
        val encrypted = BackupProtection.encrypt(data, password)
        assertFalse(data.contentEquals(encrypted))
        assertFalse(encrypted.contentEquals(BackupProtection.encrypt(data, password)))
        assertArrayEquals(data, BackupProtection.decrypt(encrypted, password))
        assertThrows(BackupProtection.PasswordRequired::class.java) {
            BackupProtection.decrypt(encrypted, null)
        }
        assertThrows(BackupProtection.IncorrectPassword::class.java) {
            BackupProtection.decrypt(encrypted, "another archive password".toCharArray())
        }
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        assertThrows(BackupProtection.IncorrectPassword::class.java) {
            BackupProtection.decrypt(encrypted, password)
        }
    }
}
