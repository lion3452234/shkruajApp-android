package com.shkruaj.app

import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Ende-zu-Ende: ECDH (P-256), HKDF-SHA256 und AES-256-GCM. */
object Crypto {
    private const val PREFIX = "sk1"
    // Fester DER-Kopf eines P-256 Public Keys, damit der Freundescode kurz bleibt
    private val HEADER = "3059301306072a8648ce3d020106082a8648ce3d030107034200"
        .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    fun b64(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    fun unb64(text: String): ByteArray = Base64.getUrlDecoder().decode(text)

    fun newKeyPair(): KeyPair = KeyPairGenerator.getInstance("EC")
        .apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    fun code(key: PublicKey): String = PREFIX + b64(key.encoded.copyOfRange(HEADER.size, key.encoded.size))

    /** Wirft eine Exception, wenn der Code ungültig ist. */
    fun publicKey(code: String): PublicKey {
        require(code.startsWith(PREFIX))
        val point = unb64(code.removePrefix(PREFIX))
        require(point.size == 65 && point[0] == 4.toByte())
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(HEADER + point))
    }

    /** Kanal-ID, abgeleitet aus dem Freundescode. */
    fun id(code: String): String = MessageDigest.getInstance("SHA-256").digest(code.toByteArray())
        .take(16).joinToString("") { "%02x".format(it.toInt() and 255) }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray = Mac.getInstance("HmacSHA256")
        .apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(data)

    private fun messageKey(mine: PrivateKey, other: String, sender: String, recipient: String): SecretKeySpec {
        val shared = KeyAgreement.getInstance("ECDH").run {
            init(mine)
            doPhase(publicKey(other), true)
            generateSecret()
        }
        val prk = hmac(ByteArray(32), shared)
        val info = "shkruaj-v1|$sender|$recipient".toByteArray()
        return SecretKeySpec(hmac(prk, info + byteArrayOf(1)), "AES")
    }

    /** Verschlüsselt und gibt (iv, daten) zurück. */
    fun seal(mine: PrivateKey, myCode: String, friend: String, text: String): Pair<String, String> {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, messageKey(mine, friend, myCode, friend), GCMParameterSpec(128, iv))
        return b64(iv) to b64(cipher.doFinal(text.toByteArray(Charsets.UTF_8)))
    }

    /** Wirft eine Exception, wenn die Nachricht verändert wurde oder nicht für uns ist. */
    fun open(mine: PrivateKey, myCode: String, sender: String, iv: String, data: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, messageKey(mine, sender, sender, myCode), GCMParameterSpec(128, unb64(iv)))
        return String(cipher.doFinal(unb64(data)), Charsets.UTF_8)
    }
}
