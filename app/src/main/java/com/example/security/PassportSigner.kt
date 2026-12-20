package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec

data class PassportSignature(
  val algorithm: String,
  val keyFingerprint: String,
  val signatureBase64: String,
  val publicKeyBase64: String,
  val hardwareBacked: Boolean,
)

/**
 * Signs and verifies canonical Repair Passport payloads using ECDSA P-256.
 * Uses Android Keystore on device and falls back to an ephemeral JVM keypair
 * in non-Keystore environments (e.g. unit tests).
 */
object PassportSigner {

  private const val KEY_ALIAS = "fixflow_passport_ec_p256_v1"
  private const val ANDROID_KEYSTORE = "AndroidKeyStore"
  const val ALGORITHM = "SHA256withECDSA"

  @Volatile
  private var jvmFallbackKeyPair: KeyPair? = null

  fun sign(payload: String): PassportSignature {
    val pairAndSource = loadOrCreateKeyPair()
    val sig = Signature.getInstance(ALGORITHM).apply {
      initSign(pairAndSource.first.private)
      update(payload.toByteArray(Charsets.UTF_8))
    }.sign()

    val pubEncoded = pairAndSource.first.public.encoded
    return PassportSignature(
      algorithm = ALGORITHM,
      keyFingerprint = fingerprint(pubEncoded),
      signatureBase64 = encodeBase64(sig),
      publicKeyBase64 = encodeBase64(pubEncoded),
      hardwareBacked = pairAndSource.second,
    )
  }

  fun verify(payload: String, signature: PassportSignature): Boolean = runCatching {
    val pubBytes = decodeBase64(signature.publicKeyBase64)
    val sigBytes = decodeBase64(signature.signatureBase64)
    val publicKey: PublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
    Signature.getInstance(signature.algorithm).run {
      initVerify(publicKey)
      update(payload.toByteArray(Charsets.UTF_8))
      verify(sigBytes)
    }
  }.getOrDefault(false)

  fun statusFingerprint(): Pair<String, Boolean> {
    val pairAndSource = loadOrCreateKeyPair()
    return fingerprint(pairAndSource.first.public.encoded) to pairAndSource.second
  }

  private fun loadOrCreateKeyPair(): Pair<KeyPair, Boolean> {
    val androidPair = runCatching {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      if (!ks.containsAlias(KEY_ALIAS)) {
        val gen = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
        gen.initialize(
          KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
          )
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .build(),
        )
        gen.generateKeyPair()
      }
      val priv = (ks.getEntry(KEY_ALIAS, null) as KeyStore.PrivateKeyEntry).privateKey
      val pub = ks.getCertificate(KEY_ALIAS).publicKey
      KeyPair(pub, priv) to true
    }.getOrNull()

    if (androidPair != null) return androidPair

    val existing = jvmFallbackKeyPair
    if (existing != null) return existing to false

    return synchronized(this) {
      val doubleChecked = jvmFallbackKeyPair
      if (doubleChecked != null) {
        doubleChecked to false
      } else {
        val generated = KeyPairGenerator.getInstance("EC").run {
          initialize(ECGenParameterSpec("secp256r1"))
          generateKeyPair()
        }
        jvmFallbackKeyPair = generated
        generated to false
      }
    }
  }

  private fun fingerprint(pubKeyEncoded: ByteArray): String =
    MessageDigest.getInstance("SHA-256")
      .digest(pubKeyEncoded)
      .take(8)
      .joinToString(":") { "%02X".format(it) }

  private fun encodeBase64(bytes: ByteArray): String =
    runCatching { Base64.encodeToString(bytes, Base64.NO_WRAP) }
      .getOrElse { encodeBase64Pure(bytes) }

  private fun decodeBase64(value: String): ByteArray =
    runCatching { Base64.decode(value, Base64.NO_WRAP) }
      .getOrElse { decodeBase64Pure(value) }

  private fun encodeBase64Pure(input: ByteArray): String {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    val out = StringBuilder(((input.size + 2) / 3) * 4)
    var i = 0
    while (i < input.size) {
      val b0 = input[i].toInt() and 0xFF
      val b1 = if (i + 1 < input.size) input[i + 1].toInt() and 0xFF else 0
      val b2 = if (i + 2 < input.size) input[i + 2].toInt() and 0xFF else 0
      val triple = (b0 shl 16) or (b1 shl 8) or b2
      out.append(alphabet[(triple ushr 18) and 0x3F])
      out.append(alphabet[(triple ushr 12) and 0x3F])
      out.append(if (i + 1 < input.size) alphabet[(triple ushr 6) and 0x3F] else '=')
      out.append(if (i + 2 < input.size) alphabet[triple and 0x3F] else '=')
      i += 3
    }
    return out.toString()
  }

  private fun decodeBase64Pure(value: String): ByteArray {
    val clean = value.filter { !it.isWhitespace() }
    val inv = IntArray(128) { -1 }
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    for (idx in alphabet.indices) inv[alphabet[idx].code] = idx
    val maxBytes = (clean.length / 4) * 3
    val buf = ByteArray(maxBytes)
    var outIdx = 0
    var i = 0
    while (i + 3 < clean.length) {
      val c0 = inv[clean[i].code.coerceAtMost(127)]
      val c1 = inv[clean[i + 1].code.coerceAtMost(127)]
      val p2 = clean[i + 2] == '='
      val p3 = clean[i + 3] == '='
      val c2 = if (p2) 0 else inv[clean[i + 2].code.coerceAtMost(127)]
      val c3 = if (p3) 0 else inv[clean[i + 3].code.coerceAtMost(127)]
      require(c0 >= 0 && c1 >= 0 && c2 >= 0 && c3 >= 0) { "Invalid Base64 character" }
      val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
      buf[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
      if (!p2) buf[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
      if (!p3) buf[outIdx++] = (triple and 0xFF).toByte()
      i += 4
    }
    return buf.copyOf(outIdx)
  }
}
