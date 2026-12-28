package ai.multica.android.data.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

interface TokenStorage {
    fun getToken(): String?
    fun setToken(token: String)
    fun clearToken()
}

class EncryptedTokenStorage(context: Context) : TokenStorage {
    private val prefs: SharedPreferences = createPrefs(context.applicationContext)

    override fun getToken(): String? = prefs.getString(KEY_AUTH_TOKEN, null)

    override fun setToken(token: String) {
        prefs.edit().putString(KEY_AUTH_TOKEN, token).commit()
    }

    override fun clearToken() {
        prefs.edit().remove(KEY_AUTH_TOKEN).commit()
    }

    companion object {
        private const val PREFS_NAME = "multica_secure_prefs"
        private const val FALLBACK_PREFS_NAME = "multica_secure_prefs_fallback"
        private const val KEY_AUTH_TOKEN = "auth_token"

        private fun createPrefs(context: Context): SharedPreferences {
            return try {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )
            } catch (_: Exception) {
                // Keystore is unavailable on some emulators and JVM unit tests.
                context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
            }
        }
    }
}

private val Context.multicaPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "multica_prefs",
)

class PreferencesStorage(context: Context) {
    private val dataStore = context.applicationContext.multicaPreferencesDataStore

    val workspaceSlug: Flow<String?> = dataStore.data.map { it[KEY_WORKSPACE_SLUG] }
    val workspaceId: Flow<String?> = dataStore.data.map { it[KEY_WORKSPACE_ID] }
    val themeMode: Flow<String> = dataStore.data.map { it[KEY_THEME_MODE] ?: THEME_SYSTEM }
    val lastChatSessionId: Flow<String?> = dataStore.data.map { it[KEY_LAST_CHAT_SESSION_ID] }
    val customApiUrl: Flow<String?> = dataStore.data.map { it[KEY_CUSTOM_API_URL] }
    val lastEmail: Flow<String?> = dataStore.data.map { it[KEY_LAST_EMAIL] }
    val cachedUserJson: Flow<String?> = dataStore.data.map { it[KEY_CACHED_USER_JSON] }

    suspend fun getWorkspaceSlug(): String? = workspaceSlug.first()
    suspend fun getWorkspaceId(): String? = workspaceId.first()
    suspend fun getThemeMode(): String = themeMode.first()
    suspend fun getLastChatSessionId(): String? = lastChatSessionId.first()
    suspend fun getCustomApiUrl(): String? = customApiUrl.first()
    suspend fun getLastEmail(): String? = lastEmail.first()
    suspend fun getCachedUserJson(): String? = cachedUserJson.first()

    suspend fun setCustomApiUrl(url: String?) {
        dataStore.edit { prefs ->
            val trimmed = url?.trim()?.trimEnd('/')
            if (trimmed.isNullOrBlank()) prefs.remove(KEY_CUSTOM_API_URL) else prefs[KEY_CUSTOM_API_URL] = trimmed
        }
    }

    suspend fun setLastEmail(email: String?) {
        dataStore.edit { prefs ->
            val trimmed = email?.trim()
            if (trimmed.isNullOrBlank()) prefs.remove(KEY_LAST_EMAIL) else prefs[KEY_LAST_EMAIL] = trimmed
        }
    }

    suspend fun setCachedUserJson(json: String?) {
        dataStore.edit { prefs ->
            if (json.isNullOrBlank()) prefs.remove(KEY_CACHED_USER_JSON) else prefs[KEY_CACHED_USER_JSON] = json
        }
    }

    suspend fun setWorkspace(slug: String?, id: String?) {
        dataStore.edit { prefs ->
            if (slug.isNullOrBlank()) prefs.remove(KEY_WORKSPACE_SLUG) else prefs[KEY_WORKSPACE_SLUG] = slug
            if (id.isNullOrBlank()) prefs.remove(KEY_WORKSPACE_ID) else prefs[KEY_WORKSPACE_ID] = id
        }
    }

    suspend fun setThemeMode(mode: String) {
        val normalized = when (mode) {
            THEME_LIGHT, THEME_DARK, THEME_SYSTEM -> mode
            else -> THEME_SYSTEM
        }
        dataStore.edit { it[KEY_THEME_MODE] = normalized }
    }

    suspend fun setLastChatSessionId(sessionId: String?) {
        dataStore.edit { prefs ->
            if (sessionId.isNullOrBlank()) {
                prefs.remove(KEY_LAST_CHAT_SESSION_ID)
            } else {
                prefs[KEY_LAST_CHAT_SESSION_ID] = sessionId
            }
        }
    }

    suspend fun clearWorkspace() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_WORKSPACE_SLUG)
            prefs.remove(KEY_WORKSPACE_ID)
            prefs.remove(KEY_LAST_CHAT_SESSION_ID)
        }
    }

    companion object {
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        private val KEY_WORKSPACE_SLUG = stringPreferencesKey("workspace_slug")
        private val KEY_WORKSPACE_ID = stringPreferencesKey("workspace_id")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_LAST_CHAT_SESSION_ID = stringPreferencesKey("last_chat_session_id")
        private val KEY_CUSTOM_API_URL = stringPreferencesKey("custom_api_url")
        private val KEY_LAST_EMAIL = stringPreferencesKey("last_email")
        private val KEY_CACHED_USER_JSON = stringPreferencesKey("cached_user_json")
    }
}
