package io.github.artcraftandroid.procraft.gallery.privatevault

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Versioned encrypted archive stream. Every record, including the end marker, has its own
 * AES-GCM tag; AAD binds the archive ID, record position and length. The caller MUST decrypt
 * into an isolated staging file and publish it only once [decrypt] returns successfully.
 * This codec never deletes, moves or exposes an artwork.
 */
internal object VaultCipher {
    private val magic = byteArrayOf(0x50, 0x43, 0x56, 1)
    private const val CHUNK = 1024 * 1024
    private const val IV = 12
    private const val TAG = 16

    private fun aad(id: ByteArray, index: Long, size: Int): ByteArray =
        ByteBuffer.allocate(magic.size + id.size + 8 + 4).put(magic).put(id).putLong(index).putInt(size).array()

    fun encrypt(input: InputStream, output: OutputStream, key: SecretKey) {
        val out = DataOutputStream(output)
        val id = ByteArray(16).also { SecureRandom().nextBytes(it) }
        out.write(magic)
        out.write(id)
        val buf = ByteArray(CHUNK)
        var index = 0L
        while (true) {
            var size = 0
            while (size < buf.size) {
                val read = input.read(buf, size, buf.size - size)
                if (read < 0) break
                if (read == 0) {
                    val next = input.read()
                    if (next < 0) break
                    buf[size++] = next.toByte()
                } else size += read
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            require(cipher.iv.size == IV)
            cipher.updateAAD(aad(id, index, size))
            val encrypted = cipher.doFinal(buf, 0, size)
            out.writeInt(size)
            out.write(cipher.iv)
            out.write(encrypted)
            if (size == 0) break
            index++
        }
        out.flush()
    }

    fun decrypt(input: InputStream, output: OutputStream, key: SecretKey) {
        val source = DataInputStream(input)
        val header = ByteArray(magic.size).also { source.readFully(it) }
        require(header.contentEquals(magic)) { "Unsupported vault archive" }
        val id = ByteArray(16).also { source.readFully(it) }
        var index = 0L
        while (true) {
            val size = source.readInt()
            require(size in 0..CHUNK) { "Invalid vault record size" }
            val iv = ByteArray(IV).also { source.readFully(it) }
            val encrypted = ByteArray(size + TAG).also { source.readFully(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG * 8, iv))
            cipher.updateAAD(aad(id, index, size))
            val plain = cipher.doFinal(encrypted)
            require(plain.size == size)
            if (size == 0) {
                require(source.read() == -1) { "Unexpected data after vault end marker" }
                break
            }
            output.write(plain)
            index++
        }
        output.flush()
    }
}
