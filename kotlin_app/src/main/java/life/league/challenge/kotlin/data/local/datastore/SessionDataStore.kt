package life.league.challenge.kotlin.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import javax.inject.Singleton
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import life.league.challenge.kotlin.util.Constants

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = Constants.PREF_DATASTORE)

/**
 * Persists the API key returned by the /login endpoint across app sessions.
 *
 * Without this, the app calls /login on every cold start even though the key
 * doesn't change. By caching it in DataStore we skip that round-trip entirely
 * and can serve Room-cached posts immediately — with no network dependency at
 * all until the key expires or returns a 401.
 */
@Singleton
class SessionDataStore(private val context: Context) {

    private val apiKeyPref = stringPreferencesKey(Constants.PREF_KEY)

    /** Returns the stored API key, or null if none has been saved yet. */
    suspend fun getApiKey(): String? = context.dataStore.data
        .map { prefs -> prefs[apiKeyPref] }
        .firstOrNull()

    /** Persists [apiKey] so the next cold start can skip /login. */
    suspend fun saveApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            prefs[apiKeyPref] = apiKey
        }
    }

    /** Clears the stored key — called when a 401 is received so login is retried. */
    suspend fun clearApiKey() {
        context.dataStore.edit { prefs ->
            prefs.remove(apiKeyPref)
        }
    }
}
