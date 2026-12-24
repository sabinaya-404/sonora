package app.sonora.account

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stores the account session encrypted with an Android Keystore AES-GCM key.
 * The backing preferences file is excluded from backup and device transfer.
 */
class AccountSessionStore(context: Context) : AccountSessionPersistence {
    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun save(session: AccountSession) =
        withContext(Dispatchers.IO) {
            val encrypted = encrypt(AccountSessionCodec.encode(session).toByteArray(Charsets.UTF_8))
            check(
                prefs
                    .edit()
                    .putString(KEY_SESSION, Base64.getEncoder().encodeToString(encrypted))
                    .commit(),
            ) { "Could not persist account session" }
        }

    override suspend fun load(): AccountSession? =
        withContext(Dispatchers.IO) {
            val encoded = prefs.getString(KEY_SESSION, null) ?: return@withContext null
            val encrypted =
                try {
                    Base64.getDecoder().decode(encoded)
                } catch (_: IllegalArgumentException) {
                    clearBlocking()
                    return@withContext null
                }
            val plaintext =
                try {
                    decrypt(encrypted)
                } catch (_: Exception) {
                    clearBlocking()
                    return@withContext null
                }
            AccountSessionCodec.decode(plaintext.toString(Charsets.UTF_8))?.also {
                if (it.cookie.isBlank()) {
                    clearBlocking()
                    return@withContext null
                }
            }
        }

    override suspend fun clear() =
        withContext(Dispatchers.IO) {
            clearBlocking()
        }

    private fun clearBlocking() {
        prefs.edit().remove(KEY_SESSION).commit()
    }

    private fun encrypt(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        return iv + ciphertext
    }

    private fun decrypt(encrypted: ByteArray): ByteArray {
        require(encrypted.size > IV_SIZE) { "Encrypted session is too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(TAG_BITS, encrypted, 0, IV_SIZE),
        )
        return cipher.doFinal(encrypted, IV_SIZE, encrypted.size - IV_SIZE)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS_NAME = "account_session"
        const val KEY_SESSION = "encrypted_session"
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "sonora.account.session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}
