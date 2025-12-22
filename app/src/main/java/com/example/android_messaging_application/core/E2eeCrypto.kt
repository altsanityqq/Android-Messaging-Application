package com.example.android_messaging_application.core

import android.os.Build
import androidx.annotation.RequiresApi
import java.security.PrivateKey
import java.security.PublicKey
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import java.util.Base64

object E2eeCrypto {
    private const val AES_TRANSFORM = "AES/GCM/NoPadding"

    fun deriveAesKey(
        myPrivateKey: PrivateKey,
        otherPublicKey: PublicKey,
        salt: ByteArray
    ): SecretKey {
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(myPrivateKey)
        ka.doPhase(otherPublicKey, true)
        val sharedSecret = ka.generateSecret()

        val keyBytes = hkdfSha256(
            ikm = sharedSecret,
            salt = salt,
            info = "e2ee-chat-v1".toByteArray(),
            size = 32
        )
        return SecretKeySpec(keyBytes, "AES")
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun encrypt(plain: String, key: SecretKey, aad: ByteArray): Pair<String, String> {
        val iv = Random.Default.nextBytes(12)
        val cipher = Cipher.getInstance(AES_TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plain.toByteArray())

        return Base64.getEncoder().encodeToString(ciphertext) to
                Base64.getEncoder().encodeToString(iv)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun decrypt(ciphertextB64: String, ivB64: String, key: SecretKey, aad: ByteArray): String {
        val ciphertext = Base64.getDecoder().decode(ciphertextB64)
        val iv = Base64.getDecoder().decode(ivB64)

        val cipher = Cipher.getInstance(AES_TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        return String(cipher.doFinal(ciphertext))
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, size: Int): ByteArray {
        val prk = hmacSha256(salt, ikm)
        var t = ByteArray(0)
        var okm = ByteArray(0)
        var counter = 1

        while (okm.size < size) {
            val input = t + info + byteArrayOf(counter.toByte())
            t = hmacSha256(prk, input)
            okm += t
            counter++
        }
        return okm.copyOf(size)
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }
}