package com.cartoniq.magnus.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores the optional AI API key encrypted with a key that never leaves the Android Keystore. */
object Secrets {
    private const val ALIAS = "magnus_ai_key"
    private const val FILE = "magnus_secure"
    private const val ITEM = "ai"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build(),
        )
        return kg.generateKey()
    }

    fun saveKey(ctx: Context, plain: String) {
        val sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (plain.isBlank()) { sp.edit().remove(ITEM).apply(); return }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val enc = c.doFinal(plain.trim().toByteArray(Charsets.UTF_8))
        val blob = Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(enc, Base64.NO_WRAP)
        sp.edit().putString(ITEM, blob).apply()
    }

    fun loadKey(ctx: Context): String? = try {
        val blob = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(ITEM, null)
        if (blob == null) null else {
            val (iv, ct) = blob.split(":")
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(c.doFinal(Base64.decode(ct, Base64.NO_WRAP)), Charsets.UTF_8)
        }
    } catch (e: Exception) { null }

    fun hasKey(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).contains(ITEM)

    fun deleteKey() {
        try { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS) } catch (e: Exception) { }
    }
}
