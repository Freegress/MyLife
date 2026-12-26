package com.mylife.efficiency.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mylife.efficiency.domain.model.Anniversary
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val Context.anniversaryDataStore by preferencesDataStore(name = "anniversaries")

class AnniversaryStore(private val store: DataStore<Preferences>) {
    private val key = stringSetPreferencesKey("entries")
    private val json = Json { ignoreUnknownKeys = true }

    private fun decode(raw: String): Anniversary? = runCatching {
        json.decodeFromString<Anniversary>(raw).also { it.date }
    }.getOrNull()

    val entries = store.data.map { prefs -> prefs[key].orEmpty().mapNotNull(::decode) }

    suspend fun save(item: Anniversary) = replace(item.id, json.encodeToString(item))

    suspend fun delete(id: String) = replace(id, null)

    private suspend fun replace(id: String, value: String?) {
        store.edit { prefs ->
            val records = prefs[key].orEmpty().filterNotTo(mutableSetOf()) { decode(it)?.id == id }
            if (value != null) records.add(value)
            prefs[key] = records
        }
    }
}
