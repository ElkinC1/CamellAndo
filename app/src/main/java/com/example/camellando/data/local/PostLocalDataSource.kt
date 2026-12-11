package com.example.camellando.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "camellando_post_prefs")

/**
 * Fuente de datos local (DataStore) estrictamente para preferencias/datos locales del dispositivo
 * (publicaciones guardadas localmente por cuenta, rutas locales de imágenes de borrador/caché y tarifa local).
 * Los likes y comentarios compartidos viven exclusivamente en Supabase.
 */
@Singleton
class PostLocalDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val supabase: SupabaseClient
) {
    private val dataStore = context.dataStore

    companion object {
        private val KEY_SAVED_POST_IDS = stringSetPreferencesKey("saved_post_ids")
        private fun keySavedPostIdsForUser(userId: String) =
            stringSetPreferencesKey("saved_post_ids_$userId")
        private fun keyImages(postId: String) = stringPreferencesKey("images_$postId")
        private fun keyTarifa(postId: String) = stringPreferencesKey("tarifa_$postId")
    }

    private fun currentSavedKey(): Preferences.Key<Set<String>> {
        val userId = supabase.auth.currentUserOrNull()?.id?.takeIf { it.isNotBlank() }
        return if (userId != null) keySavedPostIdsForUser(userId) else KEY_SAVED_POST_IDS
    }

    val savedPostIds: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[currentSavedKey()] ?: emptySet()
    }

    suspend fun isPostSaved(postId: String): Boolean {
        val prefs = dataStore.data.first()
        return (prefs[currentSavedKey()] ?: emptySet()).contains(postId)
    }

    suspend fun toggleSave(postId: String): Boolean {
        var nowSaved = false
        val key = currentSavedKey()
        dataStore.edit { prefs ->
            val currentSaved = prefs[key]?.toMutableSet() ?: mutableSetOf()
            if (currentSaved.contains(postId)) {
                currentSaved.remove(postId)
                nowSaved = false
            } else {
                currentSaved.add(postId)
                nowSaved = true
            }
            prefs[key] = currentSaved
        }
        return nowSaved
    }

    suspend fun savePostImages(postId: String, paths: List<String>) {
        dataStore.edit { prefs ->
            prefs[keyImages(postId)] = paths.joinToString("\n---\n")
        }
    }

    suspend fun getPostImages(postId: String): List<String> {
        val prefs = dataStore.data.first()
        val raw = prefs[keyImages(postId)] ?: ""
        return if (raw.isBlank()) emptyList() else raw.split("\n---\n").filter { it.isNotBlank() }
    }

    suspend fun addPostImages(postId: String, newPaths: List<String>) {
        if (newPaths.isEmpty()) return
        dataStore.edit { prefs ->
            val raw = prefs[keyImages(postId)] ?: ""
            val current = if (raw.isBlank()) mutableListOf() else raw.split("\n---\n").filter { it.isNotBlank() }.toMutableList()
            current.addAll(newPaths)
            prefs[keyImages(postId)] = current.distinct().joinToString("\n---\n")
        }
    }

    suspend fun removePostImage(postId: String, pathToRemove: String) {
        dataStore.edit { prefs ->
            val raw = prefs[keyImages(postId)] ?: ""
            val current = if (raw.isBlank()) emptyList() else raw.split("\n---\n").filter { it.isNotBlank() }
            val updated = current.filter { it != pathToRemove }
            prefs[keyImages(postId)] = updated.joinToString("\n---\n")
        }
    }

    suspend fun savePostTarifa(postId: String, tarifa: String) {
        dataStore.edit { prefs ->
            prefs[keyTarifa(postId)] = tarifa
        }
    }

    suspend fun getPostTarifa(postId: String): String? {
        val prefs = dataStore.data.first()
        return prefs[keyTarifa(postId)]?.ifBlank { null }
    }
}
