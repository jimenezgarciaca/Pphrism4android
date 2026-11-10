package ua.com.radiokot.photoprism.util

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.RequiresApi
import ua.com.radiokot.photoprism.extension.kLogger
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts strings with AES-GCM using a key kept in the Android keystore,
 * so the key never leaves the keystore and can't be read from the app files.
 *
 * Encrypted values are Base64 of the IV followed by the ciphertext,
 * prefixed with [PREFIX] to tell them from plain values.
 */
@RequiresApi(Build.VERSION_CODES.M)
class KeystoreStringCipher(
    private val keyAlias: String,
) {
    private val log = kLogger("KeystoreStringCipher")

    @Volatile
    private var cachedKey: SecretKey? = null

    fun isEncrypted(value: String): Boolean =
        value.startsWith(PREFIX)

    /**
     * Encrypts the value. If the current key can't be used,
     * it is replaced by a new one, making older values unreadable.
     *
     * @throws Exception if the keystore doesn't work at all
     */
    fun encrypt(plainText: String): String =
        try {
            doEncrypt(plainText)
        } catch (e: Exception) {
            log.warn(e) {
                "encrypt(): failed_with_current_key_recreating"
            }

            deleteKey()
            doEncrypt(plainText)
        }

    /**
     * @return the decrypted value, or null if it can't be decrypted,
     * for example if the key was replaced.
     */
    fun decryptOrNull(value: String): String? =
        try {
            require(isEncrypted(value)) {
                "The value is not encrypted"
            }

            val bytes = Base64.decode(value.substring(PREFIX.length), Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(TAG_LENGTH_BITS, bytes, 0, IV_LENGTH_BYTES),
            )
            String(
                cipher.doFinal(bytes, IV_LENGTH_BYTES, bytes.size - IV_LENGTH_BYTES),
                Charsets.UTF_8,
            )
        } catch (e: Exception) {
            log.warn(e) {
                "decryptOrNull(): failed_decrypting"
            }

            null
        }

    /**
     * @return true if the keystore can encrypt and decrypt on this device.
     */
    fun isWorking(): Boolean =
        try {
            decryptOrNull(encrypt(SELF_CHECK_VALUE)) == SELF_CHECK_VALUE
        } catch (e: Exception) {
            log.error(e) {
                "isWorking(): keystore_not_working"
            }

            false
        }

    private fun doEncrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        // The keystore generates a random IV.
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        check(iv.size == IV_LENGTH_BYTES) {
            "Unexpected IV length ${iv.size}"
        }
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
    }

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        cachedKey?.also { return it }

        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val key = keyStore.getKey(keyAlias, null) as? SecretKey
            ?: KeyGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                .run {
                    init(
                        KeyGenParameterSpec
                            .Builder(
                                keyAlias,
                                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                            )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .setKeySize(KEY_SIZE_BITS)
                            .build()
                    )
                    generateKey()
                }
                .also {
                    log.debug {
                        "getOrCreateKey(): key_created"
                    }
                }

        cachedKey = key
        return key
    }

    @Synchronized
    private fun deleteKey() {
        cachedKey = null
        KeyStore.getInstance(ANDROID_KEYSTORE)
            .apply { load(null) }
            .deleteEntry(keyAlias)
    }

    private companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BITS = 256
        private const val IV_LENGTH_BYTES = 12
        private const val TAG_LENGTH_BITS = 128
        private const val PREFIX = "enc1:"
        private const val SELF_CHECK_VALUE = "check"
    }
}
