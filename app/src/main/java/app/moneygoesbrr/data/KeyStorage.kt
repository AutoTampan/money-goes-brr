package app.moneygoesbrr.data

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import app.moneygoesbrr.ai.DEFAULT_MODEL
import java.security.KeyStore
import java.util.Base64
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface Cipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(data: ByteArray): ByteArray
}

/** Keeps the Gemini key encrypted, and the name of the Gemini model. */
class KeyStorage(private val prefs: SharedPreferences, private val cipher: Cipher) {

    /** Null when there is no key, or when the stored one can't be read any more. */
    suspend fun key(): String? = withContext(Dispatchers.IO) {
        val stored = prefs.getString(KEY, null) ?: return@withContext null
        try {
            cipher.decrypt(Base64.getDecoder().decode(stored)).decodeToString().ifEmpty { null }
        } catch (_: Exception) { // The phone's keystore fails in many ways. All of them mean: enter it again.
            null
        }
    }

    /** Removes spaces and line breaks that come along when a key is pasted. */
    suspend fun setKey(value: String?) = withContext(Dispatchers.IO) {
        val clean = value.orEmpty().filterNot(Char::isWhitespace)
        val stored = if (clean.isEmpty()) null
            else Base64.getEncoder().encodeToString(cipher.encrypt(clean.encodeToByteArray()))
        prefs.edit { putString(KEY, stored) }
    }

    suspend fun model(): String = withContext(Dispatchers.IO) {
        prefs.getString(MODEL, null) ?: DEFAULT_MODEL
    }

    suspend fun setModel(value: String) = withContext(Dispatchers.IO) {
        prefs.edit { putString(MODEL, value.trim().ifEmpty { null }) }
    }

    private companion object {
        const val KEY = "gemini_key"
        const val MODEL = "gemini_model"
    }
}

/** AES-GCM with a key that never leaves the phone's keystore. The first 12 bytes are the IV. */
object KeystoreCipher : Cipher {
    private const val STORE = "AndroidKeyStore"
    private const val ALIAS = "gemini-key"
    private const val IV_SIZE = 12

    override fun encrypt(plain: ByteArray): ByteArray =
        aes().run { init(javax.crypto.Cipher.ENCRYPT_MODE, secret()); iv + doFinal(plain) }

    override fun decrypt(data: ByteArray): ByteArray = aes().run {
        init(javax.crypto.Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, data, 0, IV_SIZE))
        doFinal(data, IV_SIZE, data.size - IV_SIZE)
    }

    private fun aes() = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec
            .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
            .apply { init(spec) }.generateKey()
    }
}
