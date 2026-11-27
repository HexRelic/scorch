package io.github.hexrelic.scorch.core

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Produces the bytes for one overwrite pass. Implementations must be cheap per block. */
interface PatternSource {
    fun fill(buffer: ByteArray, length: Int)
}

private class ConstantSource(private val value: Byte) : PatternSource {
    override fun fill(buffer: ByteArray, length: Int) {
        buffer.fill(value, 0, length)
    }
}

private class SecureRandomSource : PatternSource {
    private val rng = SecureRandom()
    private var scratch = ByteArray(0)

    override fun fill(buffer: ByteArray, length: Int) {
        if (length == buffer.size) {
            rng.nextBytes(buffer)
            return
        }
        if (scratch.size != length) scratch = ByteArray(length)
        rng.nextBytes(scratch)
        System.arraycopy(scratch, 0, buffer, 0, length)
    }
}

/**
 * AES-256 in counter mode over a zero plaintext. Indistinguishable from random to anyone
 * without the key, and the key never leaves this object's lifetime.
 */
private class AesCtrSource : PatternSource {
    private val zeros = ByteArray(32 * 1024)
    private val cipher: Cipher = Cipher.getInstance("AES/CTR/NoPadding").also { c ->
        val rng = SecureRandom()
        val key = ByteArray(32).also(rng::nextBytes)
        val iv = ByteArray(16).also(rng::nextBytes)
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        key.fill(0)
    }

    override fun fill(buffer: ByteArray, length: Int) {
        var offset = 0
        while (offset < length) {
            val chunk = minOf(zeros.size, length - offset)
            offset += cipher.update(zeros, 0, chunk, buffer, offset)
        }
    }
}

object PatternSources {
    fun forPass(pass: Pass, kind: RandomSourceKind): PatternSource = when (pass) {
        is Pass.Fixed -> ConstantSource(pass.byte)
        Pass.Random -> when (kind) {
            RandomSourceKind.AES_CTR -> AesCtrSource()
            RandomSourceKind.SECURE_RANDOM -> SecureRandomSource()
        }
    }
}
