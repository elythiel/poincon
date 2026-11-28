package xyz.martelle.poincon.account

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.accountDataStore: DataStore<Preferences> by preferencesDataStore(name = "account")

/** What the screens may know of the account: everything but the password, of which only its presence. */
data class AccountInfo(
    val address: String?,
    val host: String?,
    val port: Int,
    val username: String?,
    val hasPassword: Boolean,
    val folder: String?,
) {
    val isComplete: Boolean get() = address != null && host != null && hasPassword
}

/** The mail account. The settings are stored as is; the password only encrypted by [KeystoreCipher]. */
class AccountStore(context: Context) {

    private val dataStore = context.applicationContext.accountDataStore
    private val cipher = KeystoreCipher(KEY_ALIAS)

    /** For the screens: the password is only decrypted by [load], for a fetch. */
    val info: Flow<AccountInfo> = dataStore.data
        .map { prefs ->
            AccountInfo(
                address = prefs[Keys.address],
                host = prefs[Keys.host],
                port = prefs[Keys.port] ?: MailAccount.DEFAULT_PORT,
                username = prefs[Keys.username],
                hasPassword = prefs[Keys.password] != null,
                folder = prefs[Keys.folder],
            )
        }
        .distinctUntilChanged()

    suspend fun load(): MailAccount? {
        val prefs = dataStore.data.first()
        val address = prefs[Keys.address] ?: return null
        val host = prefs[Keys.host] ?: return null
        val iv = prefs[Keys.iv] ?: return null
        val ciphertext = prefs[Keys.password] ?: return null
        val password = cipher.decrypt(KeystoreCipher.Sealed(iv.decodeBase64(), ciphertext.decodeBase64()))
        return MailAccount(
            address = address,
            host = host,
            port = prefs[Keys.port] ?: MailAccount.DEFAULT_PORT,
            username = prefs[Keys.username] ?: address,
            password = password.decodeToString(),
            folder = prefs[Keys.folder],
        )
    }

    /** A null [password] keeps the one already stored. A null [username] logs in with the address. */
    suspend fun save(address: String, host: String, port: Int, username: String?, password: String?) {
        val sealed = password?.let { cipher.encrypt(it.encodeToByteArray()) }
        dataStore.edit {
            it[Keys.address] = address
            it[Keys.host] = host
            it[Keys.port] = port
            if (username == null) it.remove(Keys.username) else it[Keys.username] = username
            if (sealed != null) {
                it[Keys.iv] = sealed.iv.encodeBase64()
                it[Keys.password] = sealed.ciphertext.encodeBase64()
            }
        }
    }

    /** Null searches every folder. */
    suspend fun setFolder(folder: String?) {
        dataStore.edit { if (folder == null) it.remove(Keys.folder) else it[Keys.folder] = folder }
    }

    suspend fun forget() {
        dataStore.edit { it.clear() }
        cipher.deleteKey()
    }

    private fun ByteArray.encodeBase64(): String = Base64.encodeToString(this, Base64.NO_WRAP)
    private fun String.decodeBase64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

    private object Keys {
        val address = stringPreferencesKey("address")
        val host = stringPreferencesKey("host")
        val port = intPreferencesKey("port")
        val username = stringPreferencesKey("username")
        val iv = stringPreferencesKey("password_iv")
        val password = stringPreferencesKey("password_ciphertext")
        val folder = stringPreferencesKey("folder")
    }

    private companion object {
        const val KEY_ALIAS = "poincon-mail-password"
    }
}
