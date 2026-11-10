package ua.com.radiokot.photoprism.util

import android.content.SharedPreferences
import android.os.Build
import androidx.annotation.RequiresApi
import ua.com.radiokot.photoprism.extension.kLogger

/**
 * [SharedPreferences] that store string values and string sets encrypted with the [cipher].
 * Keys and other value types are stored as is.
 *
 * Plain values written before the encryption was introduced are still read;
 * [encryptPlainValues] encrypts them in place.
 * A value that can't be decrypted is read as missing.
 */
@RequiresApi(Build.VERSION_CODES.M)
class EncryptedValuesSharedPreferences(
    private val delegate: SharedPreferences,
    private val cipher: KeystoreStringCipher,
) : SharedPreferences by delegate {
    private val log = kLogger("EncryptedValuesSharedPreferences")

    override fun getString(key: String?, defValue: String?): String? =
        delegate.getString(key, null)
            ?.let(::decode)
            ?: defValue

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        delegate.getStringSet(key, null)
            ?.mapNotNullTo(mutableSetOf(), ::decode)
            ?: defValues

    override fun getAll(): MutableMap<String, *> =
        delegate.all.mapValuesTo(mutableMapOf<String, Any?>()) { (_, value) ->
            when (value) {
                is String ->
                    decode(value)

                is Set<*> ->
                    value
                        .filterIsInstance<String>()
                        .mapNotNullTo(mutableSetOf(), ::decode)

                else ->
                    value
            }
        }

    override fun edit(): SharedPreferences.Editor =
        EncryptingEditor(delegate.edit())

    /**
     * Encrypts the string values stored in plain.
     * If it fails, the values stay in plain and can still be read.
     */
    fun encryptPlainValues() {
        val plainValues = delegate.all
            .mapNotNull { (key, value) ->
                (value as? String)
                    ?.takeUnless(cipher::isEncrypted)
                    ?.let { key to it }
            }

        if (plainValues.isEmpty()) {
            return
        }

        try {
            // Encrypt everything before writing anything.
            val encryptedValues = plainValues.map { (key, value) ->
                key to cipher.encrypt(value)
            }

            val editor = delegate.edit()
            encryptedValues.forEach { (key, value) ->
                editor.putString(key, value)
            }
            editor.commit()

            log.debug {
                "encryptPlainValues(): encrypted:" +
                        "\ncount=${plainValues.size}"
            }
        } catch (e: Exception) {
            log.error(e) {
                "encryptPlainValues(): failed_keeping_plain"
            }
        }
    }

    private fun decode(stored: String): String? =
        if (cipher.isEncrypted(stored))
            cipher.decryptOrNull(stored)
        else
            stored

    private inner class EncryptingEditor(
        private val delegateEditor: SharedPreferences.Editor,
    ) : SharedPreferences.Editor {

        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            delegateEditor.putString(key, value?.let(cipher::encrypt))
            return this
        }

        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
            delegateEditor.putStringSet(key, values?.mapTo(mutableSetOf(), cipher::encrypt))
            return this
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
            delegateEditor.putInt(key, value)
            return this
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
            delegateEditor.putLong(key, value)
            return this
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
            delegateEditor.putFloat(key, value)
            return this
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
            delegateEditor.putBoolean(key, value)
            return this
        }

        override fun remove(key: String?): SharedPreferences.Editor {
            delegateEditor.remove(key)
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            delegateEditor.clear()
            return this
        }

        override fun commit(): Boolean =
            delegateEditor.commit()

        override fun apply() =
            delegateEditor.apply()
    }
}
