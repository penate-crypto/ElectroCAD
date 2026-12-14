package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.pdf.CreatorProfile
import com.example.ui.pdf.PdfStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemeMode(val label: String) {
    SYSTEM("Según el sistema"),
    DARK("Oscuro"),
    LIGHT("Claro");

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class SwitchNotationMode(val title: String, val subtitle: String) {
    COUNT_BASED(
        title = "Número = cantidad de interruptores",
        subtitle = "S, S2, S3, S3V (3 vías), S4V (4 vías)"
    ),
    WAYS_BASED(
        title = "Número = vías",
        subtitle = "S, 2S, 3S, S3 (3 vías), S4 (4 vías)"
    );

    companion object {
        fun fromName(name: String?): SwitchNotationMode =
            entries.firstOrNull { it.name == name } ?: COUNT_BASED
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val switchNotationMode: SwitchNotationMode = SwitchNotationMode.COUNT_BASED,
    val switchWithCircle: Boolean = false,
    val iconSize: Float = 20f,
    val symbolScale: Float = 1.0f,
    val conduitThickness: Float = 1.5f,
    val lineThickness: Float = 1.5f,
    val gridSize: Float = 40f,
    val showMinimap: Boolean = false,
    val creatorProfile: CreatorProfile = CreatorProfile(),
    val defaultPdfStyle: PdfStyle = PdfStyle()
)

private val Context.appSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "electrocad_settings"
)

class AppSettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SWITCH_NOTATION_MODE = stringPreferencesKey("switch_notation_mode")
        val SWITCH_WITH_CIRCLE = booleanPreferencesKey("switch_with_circle")
        val ICON_SIZE = floatPreferencesKey("icon_size")
        val SYMBOL_SCALE = floatPreferencesKey("symbol_scale")
        val CONDUIT_THICKNESS = floatPreferencesKey("conduit_thickness")
        val LINE_THICKNESS = floatPreferencesKey("line_thickness")
        val GRID_SIZE = floatPreferencesKey("grid_size")
        val SHOW_MINIMAP = booleanPreferencesKey("show_minimap")

        // Creator Profile
        val CREATOR_NAME = stringPreferencesKey("creator_name")
        val CREATOR_TITLE = stringPreferencesKey("creator_title")
        val CREATOR_COMPANY = stringPreferencesKey("creator_company")
        val CREATOR_PHONE = stringPreferencesKey("creator_phone")
        val CREATOR_EMAIL = stringPreferencesKey("creator_email")
        val CREATOR_LICENSE = stringPreferencesKey("creator_license")
        val CREATOR_LOGO_PATH = stringPreferencesKey("creator_logo_path")
        val CREATOR_SIGNATURE_PATH = stringPreferencesKey("creator_signature_path")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")

        // Default PDF Style
        val DEFAULT_PDF_STYLE_JSON = stringPreferencesKey("default_pdf_style_json")
    }

    val settingsFlow: Flow<AppSettings> = context.appSettingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val profile = CreatorProfile(
                fullName = prefs[Keys.CREATOR_NAME].orEmpty(),
                title = prefs[Keys.CREATOR_TITLE] ?: "Ing. Electricista",
                company = prefs[Keys.CREATOR_COMPANY].orEmpty(),
                phone = prefs[Keys.CREATOR_PHONE].orEmpty(),
                email = prefs[Keys.CREATOR_EMAIL].orEmpty(),
                licenseNumber = prefs[Keys.CREATOR_LICENSE].orEmpty(),
                logoPath = prefs[Keys.CREATOR_LOGO_PATH].orEmpty(),
                signaturePath = prefs[Keys.CREATOR_SIGNATURE_PATH].orEmpty(),
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
            )
            val defaultPdf = PdfStyle.fromJson(prefs[Keys.DEFAULT_PDF_STYLE_JSON]).withCreatorFallback(profile)
            AppSettings(
                themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name),
                switchNotationMode = SwitchNotationMode.fromName(prefs[Keys.SWITCH_NOTATION_MODE]),
                switchWithCircle = prefs[Keys.SWITCH_WITH_CIRCLE] ?: false,
                iconSize = (prefs[Keys.ICON_SIZE] ?: 20f).coerceIn(14f, 32f),
                symbolScale = (prefs[Keys.SYMBOL_SCALE] ?: 1.0f).coerceIn(0.6f, 2.0f),
                conduitThickness = (prefs[Keys.CONDUIT_THICKNESS] ?: 1.5f).coerceIn(0.8f, 5.0f),
                lineThickness = (prefs[Keys.LINE_THICKNESS] ?: 1.5f).coerceIn(0.8f, 5.0f),
                gridSize = (prefs[Keys.GRID_SIZE] ?: 40f).coerceIn(10f, 100f),
                showMinimap = prefs[Keys.SHOW_MINIMAP] ?: false,
                creatorProfile = profile,
                defaultPdfStyle = defaultPdf
            )
        }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.appSettingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateSwitchNotationMode(mode: SwitchNotationMode) {
        context.appSettingsDataStore.edit { it[Keys.SWITCH_NOTATION_MODE] = mode.name }
    }

    suspend fun updateSwitchWithCircle(withCircle: Boolean) {
        context.appSettingsDataStore.edit { it[Keys.SWITCH_WITH_CIRCLE] = withCircle }
    }

    suspend fun updateIconSize(size: Float) {
        context.appSettingsDataStore.edit { it[Keys.ICON_SIZE] = size.coerceIn(14f, 32f) }
    }

    suspend fun updateSymbolScale(scale: Float) {
        context.appSettingsDataStore.edit { it[Keys.SYMBOL_SCALE] = scale.coerceIn(0.6f, 2.0f) }
    }

    suspend fun updateConduitThickness(thickness: Float) {
        context.appSettingsDataStore.edit { it[Keys.CONDUIT_THICKNESS] = thickness.coerceIn(0.8f, 5.0f) }
    }

    suspend fun updateLineThickness(thickness: Float) {
        context.appSettingsDataStore.edit { it[Keys.LINE_THICKNESS] = thickness.coerceIn(0.8f, 5.0f) }
    }

    suspend fun updateGridSize(size: Float) {
        context.appSettingsDataStore.edit { it[Keys.GRID_SIZE] = size.coerceIn(10f, 100f) }
    }

    suspend fun updateShowMinimap(show: Boolean) {
        context.appSettingsDataStore.edit { it[Keys.SHOW_MINIMAP] = show }
    }

    suspend fun saveCreatorProfile(profile: CreatorProfile, markOnboardingDone: Boolean = true) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[Keys.CREATOR_NAME] = profile.fullName.trim()
            prefs[Keys.CREATOR_TITLE] = profile.title.trim()
            prefs[Keys.CREATOR_COMPANY] = profile.company.trim()
            prefs[Keys.CREATOR_PHONE] = profile.phone.trim()
            prefs[Keys.CREATOR_EMAIL] = profile.email.trim()
            prefs[Keys.CREATOR_LICENSE] = profile.licenseNumber.trim()
            prefs[Keys.CREATOR_LOGO_PATH] = profile.logoPath
            prefs[Keys.CREATOR_SIGNATURE_PATH] = profile.signaturePath
            if (markOnboardingDone) {
                prefs[Keys.ONBOARDING_COMPLETED] = true
            }
        }
    }

    suspend fun updateDefaultPdfStyle(style: PdfStyle) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_PDF_STYLE_JSON] = style.toJson()
        }
    }

    suspend fun resetDefaults() {
        context.appSettingsDataStore.edit { prefs ->
            // Keep onboarding & creator profile when resetting CAD defaults
            val name = prefs[Keys.CREATOR_NAME]
            val title = prefs[Keys.CREATOR_TITLE]
            val company = prefs[Keys.CREATOR_COMPANY]
            val phone = prefs[Keys.CREATOR_PHONE]
            val email = prefs[Keys.CREATOR_EMAIL]
            val license = prefs[Keys.CREATOR_LICENSE]
            val logo = prefs[Keys.CREATOR_LOGO_PATH]
            val sig = prefs[Keys.CREATOR_SIGNATURE_PATH]
            val onboarded = prefs[Keys.ONBOARDING_COMPLETED]
            prefs.clear()
            if (name != null) prefs[Keys.CREATOR_NAME] = name
            if (title != null) prefs[Keys.CREATOR_TITLE] = title
            if (company != null) prefs[Keys.CREATOR_COMPANY] = company
            if (phone != null) prefs[Keys.CREATOR_PHONE] = phone
            if (email != null) prefs[Keys.CREATOR_EMAIL] = email
            if (license != null) prefs[Keys.CREATOR_LICENSE] = license
            if (logo != null) prefs[Keys.CREATOR_LOGO_PATH] = logo
            if (sig != null) prefs[Keys.CREATOR_SIGNATURE_PATH] = sig
            if (onboarded != null) prefs[Keys.ONBOARDING_COMPLETED] = onboarded
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppSettingsRepository? = null

        fun getInstance(context: Context): AppSettingsRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppSettingsRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
