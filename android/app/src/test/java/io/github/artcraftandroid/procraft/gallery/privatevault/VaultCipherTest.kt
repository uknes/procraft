package io.github.artcraftandroid.procraft.gallery.privatevault

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class VaultCipherTest {
    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")

    private fun encrypt(bytes: ByteArray): ByteArray = ByteArrayOutputStream().also {
        VaultCipher.encrypt(ByteArrayInputStream(bytes), it, key)
    }.toByteArray()

    private fun decrypt(bytes: ByteArray): ByteArray = ByteArrayOutputStream().also {
        VaultCipher.decrypt(ByteArrayInputStream(bytes), it, key)
    }.toByteArray()

    @Test
    fun roundTripMultiRecordAndEmpty() {
        for (plain in listOf(ByteArray(0), ByteArray(2 * 1024 * 1024 + 19) { (it % 251).toByte() })) {
            val encrypted = encrypt(plain)
            assertArrayEquals(plain, decrypt(encrypted))
            assertFalse(encrypted.contentEquals(encrypt(plain)))
        }
    }

    @Test
    fun tamperingTruncationAndTrailingBytesFail() {
        val encrypted = encrypt("private artwork".toByteArray())
        val tampered = encrypted.copyOf().apply { this[40] = (this[40].toInt() xor 1).toByte() }
        assertThrows(Exception::class.java) { decrypt(tampered) }
        assertThrows(Exception::class.java) { decrypt(encrypted.copyOf(encrypted.size - 1)) }
        assertThrows(Exception::class.java) { decrypt(encrypted + byteArrayOf(1)) }
    }

    @Test
    fun wrongKeyFails() {
        val encrypted = encrypt("private artwork".toByteArray())
        assertThrows(Exception::class.java) {
            VaultCipher.decrypt(ByteArrayInputStream(encrypted), ByteArrayOutputStream(), SecretKeySpec(ByteArray(32), "AES"))
        }
    }
}
