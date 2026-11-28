package xyz.martelle.poincon.account

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.accountDataStore: DataStore<Preferences> by preferencesDataStore(name = "account")

/** The mail account. The address is stored as is; the password only encrypted by [KeystoreCipher]. */
class AccountStore(context: Context) {

    private val dataStore = context.applicationContext.accountDataStore
    private val cipher = KeystoreCipher(KEY_ALIAS)

    /** The address alone, for the screens: the password is only decrypted by [load], for a fetch. */
    val address: Flow<String?> = dataStore.data
        .map { prefs -> prefs[Keys.address]?.takeIf { prefs[Keys.password] != null } }
        .distinctUntilChanged()

    suspend fun load(): MailAccount? {
        val prefs = dataStore.data.first()
        val address = prefs[Keys.address] ?: return null
        val iv = prefs[Keys.iv] ?: return null
        val ciphertext = prefs[Keys.password] ?: return null
        val password = cipher.decrypt(KeystoreCipher.Sealed(iv.decodeBase64(), ciphertext.decodeBase64()))
        return MailAccount(address, password.decodeToString())
    }

    suspend fun save(account: MailAccount) {
        val sealed = cipher.encrypt(account.password.encodeToByteArray())
        dataStore.edit {
            it[Keys.address] = account.address
            it[Keys.iv] = sealed.iv.encodeBase64()
            it[Keys.password] = sealed.ciphertext.encodeBase64()
        }
    }

    suspend fun forget() {
        dataStore.edit { it.clear() }
        cipher.deleteKey()
    }

    private fun ByteArray.encodeBase64(): String = Base64.encodeToString(this, Base64.NO_WRAP)
    private fun String.decodeBase64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

    private object Keys {
        val address = stringPreferencesKey("address")
        val iv = stringPreferencesKey("password_iv")
        val password = stringPreferencesKey("password_ciphertext")
    }

    private companion object {
        const val KEY_ALIAS = "poincon-mail-password"
    }
}
