package com.example.printer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.printerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "xprinter_settings"
)

class PrinterSettingsRepository(private val context: Context) {

    private object Keys {
        val WEB_URL = stringPreferencesKey("web_url")
        val UI_STYLE = stringPreferencesKey("ui_style")
        val TRANSPORT_MODE = stringPreferencesKey("transport_mode")
        val BT_ADDRESS = stringPreferencesKey("bt_address")
        val BT_NAME = stringPreferencesKey("bt_name")
        val PROTOCOL = stringPreferencesKey("protocol")
        val LABEL_PRESET = stringPreferencesKey("label_preset")
        val DENSITY = intPreferencesKey("density")
        val SPEED = intPreferencesKey("speed")
        val THRESHOLD = intPreferencesKey("threshold")
        val DITHER_MODE = stringPreferencesKey("dither_mode")
        val AUTO_TRIM = booleanPreferencesKey("auto_trim")
        val INVERT_TSPL = booleanPreferencesKey("invert_tspl")
        val AUTO_CUT = booleanPreferencesKey("auto_cut")
        val DEFAULT_COPIES = intPreferencesKey("default_copies")
        val INSTANT_PRINT = booleanPreferencesKey("instant_print_no_preview")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val SUMS_DEFAULT_APPLIED = booleanPreferencesKey("sums_default_applied_v1")
    }

    val settings: Flow<PrinterSettings> = context.printerDataStore.data.map { prefs ->
        fromPreferences(prefs)
    }

    suspend fun ensureDefaultSumsThemeApplied() {
        context.printerDataStore.edit { prefs ->
            if (prefs[Keys.SUMS_DEFAULT_APPLIED] != true) {
                prefs[Keys.UI_STYLE] = AppUiStyle.SUMS_LABS.name
                prefs[Keys.SUMS_DEFAULT_APPLIED] = true
            }
        }
    }

    suspend fun updateSettings(transform: (PrinterSettings) -> PrinterSettings) {
        context.printerDataStore.edit { prefs ->
            val current = fromPreferences(prefs)
            val updated = transform(current)
            prefs[Keys.WEB_URL] = updated.webUrl
            prefs[Keys.UI_STYLE] = updated.uiStyle.name
            prefs[Keys.SUMS_DEFAULT_APPLIED] = true
            prefs[Keys.TRANSPORT_MODE] = updated.transportMode.name
            prefs[Keys.BT_ADDRESS] = updated.savedBluetoothAddress
            prefs[Keys.BT_NAME] = updated.savedBluetoothName
            prefs[Keys.PROTOCOL] = updated.protocol.name
            prefs[Keys.LABEL_PRESET] = updated.labelPreset.name
            prefs[Keys.DENSITY] = updated.density
            prefs[Keys.SPEED] = updated.speed
            prefs[Keys.THRESHOLD] = updated.threshold
            prefs[Keys.DITHER_MODE] = updated.ditherMode.name
            prefs[Keys.AUTO_TRIM] = updated.autoTrimWhitespace
            prefs[Keys.INVERT_TSPL] = updated.invertTsplBits
            prefs[Keys.AUTO_CUT] = updated.autoCutEscPos
            prefs[Keys.DEFAULT_COPIES] = updated.defaultCopies
            prefs[Keys.INSTANT_PRINT] = updated.instantPrintNoPreview
            prefs[Keys.GITHUB_REPO] = updated.githubRepo
            prefs[Keys.AUTO_CHECK_UPDATES] = updated.autoCheckUpdates
        }
    }

    private fun fromPreferences(prefs: Preferences): PrinterSettings {
        val migrated = prefs[Keys.SUMS_DEFAULT_APPLIED] == true
        return PrinterSettings(
            webUrl = prefs[Keys.WEB_URL] ?: PrinterSettings.DEFAULT_WEB_URL,
            uiStyle = if (!migrated) {
                AppUiStyle.SUMS_LABS
            } else {
                prefs[Keys.UI_STYLE]?.let { name ->
                    AppUiStyle.entries.firstOrNull { it.name == name }
                } ?: AppUiStyle.SUMS_LABS
            },
            transportMode = prefs[Keys.TRANSPORT_MODE]?.let { name ->
                TransportMode.entries.firstOrNull { it.name == name }
            } ?: TransportMode.AUTO,
            savedBluetoothAddress = prefs[Keys.BT_ADDRESS] ?: "",
            savedBluetoothName = prefs[Keys.BT_NAME] ?: "",
            protocol = prefs[Keys.PROTOCOL]?.let { name ->
                PrinterProtocol.entries.firstOrNull { it.name == name }
            } ?: PrinterProtocol.TSPL,
            labelPreset = prefs[Keys.LABEL_PRESET]?.let { name ->
                LabelPreset.entries.firstOrNull { it.name == name }
            } ?: LabelPreset.LABEL_100x50,
            density = prefs[Keys.DENSITY] ?: 8,
            speed = prefs[Keys.SPEED] ?: 5,
            threshold = prefs[Keys.THRESHOLD] ?: 150,
            ditherMode = prefs[Keys.DITHER_MODE]?.let { name ->
                DitherMode.entries.firstOrNull { it.name == name }
            } ?: DitherMode.THRESHOLD,
            autoTrimWhitespace = prefs[Keys.AUTO_TRIM] ?: true,
            invertTsplBits = prefs[Keys.INVERT_TSPL] ?: false,
            autoCutEscPos = prefs[Keys.AUTO_CUT] ?: true,
            defaultCopies = prefs[Keys.DEFAULT_COPIES] ?: 1,
            instantPrintNoPreview = prefs[Keys.INSTANT_PRINT] ?: false,
            githubRepo = prefs[Keys.GITHUB_REPO]?.ifBlank { null } ?: PrinterSettings.DEFAULT_GITHUB_REPO,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true
        )
    }
}
