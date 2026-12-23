package com.meucuidado.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gerencia a senha do banco cifrado (SQLCipher).
 *
 * A senha é aleatória (32 bytes) e fica no aparelho cifrada com AES-GCM por uma chave do
 * Android Keystore, que não sai do hardware de segurança.
 */
@Singleton
class DatabaseKeyManager @Inject constructor(
    private val context: Context
) {

    @Synchronized
    fun getOrCreateKey(): CharArray {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_WRAPPED, null)?.let { return unwrap(it).toCharArray() }

        val passphrase = legacyPassphrase() ?: newPassphrase()
        // commit: a senha precisa estar gravada ANTES de o banco ser criado com ela
        check(prefs.edit().putString(KEY_WRAPPED, wrap(passphrase)).commit()) { "Falha ao gravar a chave do banco" }
        return passphrase.toCharArray()
    }

    private fun newPassphrase(): String =
        Base64.getEncoder().encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) })

    // MIGRAÇÃO: instalações de teste guardavam a senha com a biblioteca security-crypto (descontinuada).
    // Depois que todas tiverem aberto uma vez, remova este método e a dependência.
    // Se o arquivo antigo existe e não puder ser lido, a falha sobe: gerar outra senha perderia o banco.
    private fun legacyPassphrase(): String? {
        if (!File(context.applicationInfo.dataDir, "shared_prefs/$LEGACY_PREFS.xml").exists()) return null
        val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences.create(
            context,
            LEGACY_PREFS,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        ).getString("db_passphrase", null)
    }

    private fun wrapperKey(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as SecretKey?)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }.generateKey()
    }

    // Formato guardado: Base64(iv de 12 bytes + texto cifrado)
    private fun wrap(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, wrapperKey()) }
        return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()))
    }

    private fun unwrap(stored: String): String {
        val bytes = Base64.getDecoder().decode(stored)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, wrapperKey(), GCMParameterSpec(128, bytes, 0, 12))
        }
        return String(cipher.doFinal(bytes, 12, bytes.size - 12))
    }

    private companion object {
        const val PREFS = "MeuCuidado_db_key"
        const val LEGACY_PREFS = "MeuCuidado_secure_prefs"
        const val KEY_WRAPPED = "wrapped_passphrase"
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "meucuidado_db_wrapper"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
