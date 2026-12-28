package ai.multica.android

import ai.multica.android.data.SessionManager
import ai.multica.android.data.api.MulticaApiClient
import ai.multica.android.data.storage.EncryptedTokenStorage
import ai.multica.android.data.storage.PreferencesStorage
import ai.multica.android.data.storage.TokenStorage
import ai.multica.android.data.update.AppUpdater
import android.content.Context

class AppContainer(context: Context) {
    val apiClient: MulticaApiClient = MulticaApiClient(BuildConfig.API_URL)
    val tokenStorage: TokenStorage = EncryptedTokenStorage(context)
    val preferencesStorage: PreferencesStorage = PreferencesStorage(context)
    val appUpdater: AppUpdater = AppUpdater(context)
    val sessionManager: SessionManager = SessionManager(
        apiClient = apiClient,
        tokenStorage = tokenStorage,
        preferencesStorage = preferencesStorage,
        defaultApiUrl = BuildConfig.API_URL,
    )
}
