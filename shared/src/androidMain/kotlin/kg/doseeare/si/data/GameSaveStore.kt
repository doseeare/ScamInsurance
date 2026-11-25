package kg.doseeare.si.data

import android.content.Context
import androidx.core.content.edit
import kg.doseeare.si.game.GameSessionStore

class GameSaveStore(context: Context) : GameSessionStore by PersistentGameSessionStore(AndroidPreferences(context))

private class AndroidPreferences(context: Context) : KeyValueStore {
    private val preferences = context.getSharedPreferences("first_shift", Context.MODE_PRIVATE)
    override fun get(key: String): String? = preferences.getString(key, null)
    override fun put(key: String, value: String) { preferences.edit { putString(key, value) } }
    override fun remove(key: String) { preferences.edit { remove(key) } }
}
