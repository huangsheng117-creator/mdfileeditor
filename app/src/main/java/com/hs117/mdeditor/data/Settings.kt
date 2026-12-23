package com.hs117.mdeditor.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

val Context.dataStore by preferencesDataStore(name = "settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class SortMode { NAME_ASC, NAME_DESC, TIME_DESC, TIME_ASC }

data class Prefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val editorFontSize: Int = 15,
    val previewFontSize: Int = 16,
    val autoSave: Boolean = true,
    val wordWrap: Boolean = true,
    val sortMode: SortMode = SortMode.NAME_ASC,
    val recent: List<String> = emptyList(),
    val favorites: List<String> = emptyList(),
)

class SettingsState(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val EDITOR_FONT = intPreferencesKey("editor_font_size")
        val PREVIEW_FONT = intPreferencesKey("preview_font_size")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val SORT = stringPreferencesKey("sort_mode")
        val RECENT = stringSetPreferencesKey("recent_files")
        val FAVORITES = stringSetPreferencesKey("favorite_files")
    }

    // Compose 可观察：设置变化会自动触发界面重组
    var prefs by mutableStateOf(Prefs())
        private set

    fun load() {
        runBlocking {
            val p = context.dataStore.data.first()
            prefs = Prefs(
                themeMode = p[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: Prefs().themeMode,
                editorFontSize = p[Keys.EDITOR_FONT] ?: 15,
                previewFontSize = p[Keys.PREVIEW_FONT] ?: 16,
                autoSave = p[Keys.AUTO_SAVE] ?: true,
                wordWrap = p[Keys.WORD_WRAP] ?: true,
                sortMode = p[Keys.SORT]?.let { runCatching { SortMode.valueOf(it) }.getOrNull() }
                    ?: Prefs().sortMode,
                recent = (p[Keys.RECENT] ?: emptySet()).toList(),
                favorites = (p[Keys.FAVORITES] ?: emptySet()).toList(),
            )
        }
    }

    fun update(transform: (Prefs) -> Prefs) {
        prefs = transform(prefs)
        val snapshot = prefs
        scope.launch {
            context.dataStore.edit { p ->
                p[Keys.THEME] = snapshot.themeMode.name
                p[Keys.EDITOR_FONT] = snapshot.editorFontSize
                p[Keys.PREVIEW_FONT] = snapshot.previewFontSize
                p[Keys.AUTO_SAVE] = snapshot.autoSave
                p[Keys.WORD_WRAP] = snapshot.wordWrap
                p[Keys.SORT] = snapshot.sortMode.name
                p[Keys.RECENT] = snapshot.recent.toSet()
                p[Keys.FAVORITES] = snapshot.favorites.toSet()
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }
    fun setEditorFontSize(sp: Int) = update { it.copy(editorFontSize = sp) }
    fun setPreviewFontSize(sp: Int) = update { it.copy(previewFontSize = sp) }
    fun setAutoSave(on: Boolean) = update { it.copy(autoSave = on) }
    fun setWordWrap(on: Boolean) = update { it.copy(wordWrap = on) }
    fun setSortMode(mode: SortMode) = update { it.copy(sortMode = mode) }

    fun addRecent(path: String) = update { p ->
        p.copy(recent = (listOf(path) + p.recent.filter { it != path }).take(50))
    }

    fun toggleFavorite(path: String) = update { p ->
        p.copy(favorites = if (path in p.favorites) p.favorites - path else p.favorites + path)
    }

    fun removeRecent(path: String) = update { p -> p.copy(recent = p.recent - path) }

    fun clearRecent() = update { it.copy(recent = emptyList()) }
}
