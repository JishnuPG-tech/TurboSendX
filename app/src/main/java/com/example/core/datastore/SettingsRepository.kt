package com.example.core.datastore

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "turbosend_settings"
)

enum class TransferMode {
    HOTSPOT_5GHZ,
    WIFI_DIRECT_5GHZ
}

@Immutable
data class UserSettings(
    val customName: String = "",
    val deviceModel: String = Build.MODEL.ifBlank { "Android" },
    val themeMode: ThemeMode = ThemeMode.System,
    val transferMode: TransferMode = TransferMode.WIFI_DIRECT_5GHZ,
    val onboarded: Boolean = false,
    val askBeforeAccept: Boolean = true,
    val fastLink: Boolean = true,
    val saveTreeUri: String? = null,
    val saveFolderLabel: String = "Downloads/TurboSend",
    val grantedFolderUris: Set<String> = emptySet(),
    val deviceId: String = ""
) {
    val displayName: String get() = customName.trim().ifEmpty { deviceModel }
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val NAME = stringPreferencesKey("device_name")
        val THEME = stringPreferencesKey("theme_mode")
        val TRANSFER_MODE = stringPreferencesKey("transfer_mode")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val ASK_BEFORE_ACCEPT = booleanPreferencesKey("ask_before_accept")
        val FAST_LINK = booleanPreferencesKey("fast_link")
        val SAVE_TREE_URI = stringPreferencesKey("save_tree_uri")
        val SAVE_FOLDER_LABEL = stringPreferencesKey("save_folder_label")
        val GRANTED_FOLDERS = stringSetPreferencesKey("granted_folders")
        val DEVICE_ID = stringPreferencesKey("device_id")
    }

    private val defaultModel: String = Build.MODEL.ifBlank { "Android" }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            customName = prefs[Keys.NAME].orEmpty(),
            deviceModel = defaultModel,
            themeMode = prefs[Keys.THEME]?.let { raw ->
                runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.System)
            } ?: ThemeMode.System,
            transferMode = prefs[Keys.TRANSFER_MODE]?.let { raw ->
                runCatching { TransferMode.valueOf(raw) }.getOrDefault(TransferMode.WIFI_DIRECT_5GHZ)
            } ?: TransferMode.WIFI_DIRECT_5GHZ,
            onboarded = prefs[Keys.ONBOARDED] ?: false,
            askBeforeAccept = prefs[Keys.ASK_BEFORE_ACCEPT] ?: true,
            fastLink = prefs[Keys.FAST_LINK] ?: true,
            saveTreeUri = prefs[Keys.SAVE_TREE_URI],
            saveFolderLabel = prefs[Keys.SAVE_FOLDER_LABEL] ?: "Downloads/TurboSend",
            grantedFolderUris = prefs[Keys.GRANTED_FOLDERS] ?: emptySet(),
            deviceId = prefs[Keys.DEVICE_ID].orEmpty()
        )
    }

    suspend fun ensureDeviceId(): String {
        val current = settingsFlow.first().deviceId
        if (current.isNotBlank()) return current
        val generated = UUID.randomUUID().toString()
        context.settingsDataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun setName(name: String) {
        val clean = name.replace("\n", "").take(24)
        context.settingsDataStore.edit { it[Keys.NAME] = clean }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setTransferMode(mode: TransferMode) {
        context.settingsDataStore.edit { it[Keys.TRANSFER_MODE] = mode.name }
    }

    suspend fun setOnboarded(value: Boolean) {
        context.settingsDataStore.edit { it[Keys.ONBOARDED] = value }
    }

    suspend fun setAskBeforeAccept(value: Boolean) {
        context.settingsDataStore.edit { it[Keys.ASK_BEFORE_ACCEPT] = value }
    }

    suspend fun setFastLink(value: Boolean) {
        context.settingsDataStore.edit { it[Keys.FAST_LINK] = value }
    }

    suspend fun setSaveFolder(treeUri: String, label: String) {
        context.settingsDataStore.edit {
            it[Keys.SAVE_TREE_URI] = treeUri
            it[Keys.SAVE_FOLDER_LABEL] = label
            val existing = it[Keys.GRANTED_FOLDERS] ?: emptySet()
            it[Keys.GRANTED_FOLDERS] = existing + treeUri
        }
    }

    suspend fun addGrantedFolder(treeUri: String) {
        context.settingsDataStore.edit {
            val existing = it[Keys.GRANTED_FOLDERS] ?: emptySet()
            it[Keys.GRANTED_FOLDERS] = existing + treeUri
        }
    }
}
