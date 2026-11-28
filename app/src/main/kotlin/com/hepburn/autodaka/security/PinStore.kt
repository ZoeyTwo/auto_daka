package com.hepburn.autodaka.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 锁屏 PIN 的加密存储：AES-GCM，密钥在 Android Keystore 中，不落盘、不可导出。
 */
object PinStore {

  private const val PREFS = "secure"
  private const val KEY_PIN = "pin_blob"
  private const val ALIAS = "autodaka_pin_key"
  private const val ANDROID_KEYSTORE = "AndroidKeyStore"

  fun hasPin(context: Context): Boolean =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).contains(KEY_PIN)

  fun save(context: Context, pin: String) {
    val key = getOrCreateKey()
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key)
    val ciphertext = cipher.doFinal(pin.toByteArray(Charsets.UTF_8))
    val blob = Base64.encodeToString(cipher.iv + ciphertext, Base64.NO_WRAP)
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      .edit().putString(KEY_PIN, blob).apply()
  }

  fun load(context: Context): String? {
    val blob = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      .getString(KEY_PIN, null) ?: return null
    return runCatching {
      val bytes = Base64.decode(blob, Base64.NO_WRAP)
      val iv = bytes.copyOfRange(0, IV_BYTES)
      val ciphertext = bytes.copyOfRange(IV_BYTES, bytes.size)
      val key = (KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) })
        .getKey(ALIAS, null) as SecretKey
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
      String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()
  }

  fun clear(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      .edit().remove(KEY_PIN).apply()
    runCatching {
      KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(ALIAS)
    }
  }

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    generator.init(
      KeyGenParameterSpec.Builder(
        ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    )
    return generator.generateKey()
  }

  private const val IV_BYTES = 12
}