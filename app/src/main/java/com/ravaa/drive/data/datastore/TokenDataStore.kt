package com.ravaa.drive.data.datastore

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

private val Context.ds by preferencesDataStore("ravaa_prefs")

/**
 * Sesi perangkat: token ApiToken `ravaa_...` hasil POST /api/auth/mobile-login.
 * Tidak ada refresh token — 401 berarti sesi habis/dicabut → login ulang.
 *
 * Token disimpan **terenkripsi** AES-256/GCM dengan kunci di AndroidKeyStore
 * (B8 audit v2) — hanya ciphertext + IV (base64) yang ada di DataStore.
 * Token lama format plaintext (`api_token`) dimigrasikan otomatis saat
 * init dan setiap saveSession, lalu plaintext-nya dihapus.
 */
@Singleton
class TokenDataStore @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val K_TOKEN = stringPreferencesKey("api_token") // legacy plaintext
    private val K_TOKEN_ENC = stringPreferencesKey("api_token_enc")
    private val K_PREFIX = stringPreferencesKey("token_prefix")
    private val K_EMAIL = stringPreferencesKey("user_email")
    private val K_SERVER = stringPreferencesKey("server_url")

    init {
        // Migrasi sekali: token plaintext lama → terenkripsi.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { migrateLegacy() }
    }

    val tokenFlow: Flow<String?> = ctx.ds.data.map { prefs ->
        val enc = prefs[K_TOKEN_ENC]
        when {
            enc != null -> runCatching { decrypt(enc) }.getOrNull()
            else -> prefs[K_TOKEN] // belum termigrasi (sesudah init akan hilang)
        }
    }.flowOn(Dispatchers.IO)

    val prefixFlow: Flow<String?> = ctx.ds.data.map { it[K_PREFIX] }
    val emailFlow: Flow<String?> = ctx.ds.data.map { it[K_EMAIL] }
    val serverFlow: Flow<String?> = ctx.ds.data.map { it[K_SERVER] }

    suspend fun saveSession(token: String, prefix: String?, email: String?) {
        val encrypted = withContext(Dispatchers.IO) { encrypt(token) }
        ctx.ds.edit {
            it[K_TOKEN_ENC] = encrypted
            it.remove(K_TOKEN)
            if (prefix != null) it[K_PREFIX] = prefix
            if (email != null) it[K_EMAIL] = email
        }
    }

    suspend fun saveServer(url: String) {
        ctx.ds.edit { it[K_SERVER] = url.trim().trimEnd('/') + "/" }
    }

    /** Logout: hapus sesi, tapi server URL dipertahankan. */
    suspend fun clear() {
        ctx.ds.edit {
            it.remove(K_TOKEN)
            it.remove(K_TOKEN_ENC)
            it.remove(K_PREFIX)
            it.remove(K_EMAIL)
        }
    }

    private suspend fun migrateLegacy() {
        val prefs = runCatching { ctx.ds.data.first() }.getOrNull() ?: return
        val legacy = prefs[K_TOKEN] ?: return
        if (prefs[K_TOKEN_ENC] != null) {
            ctx.ds.edit { it.remove(K_TOKEN) }
            return
        }
        runCatching {
            val encrypted = withContext(Dispatchers.IO) { encrypt(legacy) }
            ctx.ds.edit {
                it[K_TOKEN_ENC] = encrypted
                it.remove(K_TOKEN)
            }
        }
    }

    // ---------- AndroidKeyStore AES/GCM ----------

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val parts = stored.split(":", limit = 2)
        require(parts.size == 2) { "bad ciphertext" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ct = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private companion object {
        const val KEY_ALIAS = "ravaa_token_aes"
    }
}
