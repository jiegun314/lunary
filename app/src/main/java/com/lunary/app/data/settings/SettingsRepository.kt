package com.lunary.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lunary.app.domain.model.LeapDayPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "lunary_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    SIMPLIFIED_CHINESE("zh-CN"),
    ENGLISH("en")
}

enum class WeekStart { SYSTEM, MONDAY, SUNDAY }

enum class AutoBackupFrequency { DAILY, WEEKLY, MONTHLY }

data class AutoBackupSettings(
    val enabled: Boolean = false,
    val frequency: AutoBackupFrequency = AutoBackupFrequency.DAILY,
    val hour: Int = 3,
    val minute: Int = 0,
    val treeUri: String? = null,
    val lastRunAt: Long? = null,
    val lastError: String? = null,
    val lastUri: String? = null
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val dynamicColor: Boolean = true,
    val weekStart: WeekStart = WeekStart.SYSTEM,
    val leapDayPolicy: LeapDayPolicy = LeapDayPolicy.FEBRUARY_28,
    val showLunarCalendar: Boolean = true,
    val showChineseHolidays: Boolean = true,
    val showWesternHolidays: Boolean = true,
    val lockEnabled: Boolean = false,
    val lockTimeoutMinutes: Int = 1,
    val biometricUnlock: Boolean = false,
    val hideNotificationContent: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckMillis: Long = 0L,
    val skippedUpdateVersion: String? = null,
    val letterSenderDotColors: Map<String, Int> = emptyMap()
) {
    fun firstDayOfWeek(locale: java.util.Locale = java.util.Locale.SIMPLIFIED_CHINESE): DayOfWeek =
        when (weekStart) {
            WeekStart.MONDAY -> DayOfWeek.MONDAY
            WeekStart.SUNDAY -> DayOfWeek.SUNDAY
            WeekStart.SYSTEM -> java.time.temporal.WeekFields.of(locale).firstDayOfWeek
        }
}

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val appLanguage = stringPreferencesKey("app_language")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val weekStart = stringPreferencesKey("week_start")
        val leapPolicy = stringPreferencesKey("leap_day_policy")
        val showLunarCalendar = booleanPreferencesKey("show_lunar_calendar")
        val showChineseHolidays = booleanPreferencesKey("show_chinese_holidays")
        val showWesternHolidays = booleanPreferencesKey("show_western_holidays")
        val lockEnabled = booleanPreferencesKey("lock_enabled")
        val lockPinBlob = stringPreferencesKey("lock_pin_blob")
        val lockTimeoutMinutes = intPreferencesKey("lock_timeout_minutes")
        val biometricUnlock = booleanPreferencesKey("biometric_unlock")
        val hideNotificationContent = booleanPreferencesKey("hide_notification_content")
        val autoEnabled = booleanPreferencesKey("auto_backup_enabled")
        val autoFrequency = stringPreferencesKey("auto_backup_frequency")
        val autoHour = intPreferencesKey("auto_backup_hour")
        val autoMinute = intPreferencesKey("auto_backup_minute")
        val autoTreeUri = stringPreferencesKey("auto_backup_tree_uri")
        val autoLastRunAt = stringPreferencesKey("auto_backup_last_run_at")
        val autoLastError = stringPreferencesKey("auto_backup_last_error")
        val autoLastUri = stringPreferencesKey("auto_backup_last_uri")
        val autoCheckUpdates = booleanPreferencesKey("auto_check_updates")
        val lastUpdateCheckMillis = longPreferencesKey("last_update_check_millis")
        val skippedUpdateVersion = stringPreferencesKey("skipped_update_version")
        val letterSenderDotColors = stringPreferencesKey("letter_sender_dot_colors")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            appLanguage = prefs[Keys.appLanguage]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.SYSTEM,
            dynamicColor = prefs[Keys.dynamicColor] ?: true,
            weekStart = prefs[Keys.weekStart]?.let { runCatching { WeekStart.valueOf(it) }.getOrNull() }
                ?: WeekStart.SYSTEM,
            leapDayPolicy = prefs[Keys.leapPolicy]
                ?.let { runCatching { LeapDayPolicy.valueOf(it) }.getOrNull() }
                ?: LeapDayPolicy.FEBRUARY_28,
            showLunarCalendar = prefs[Keys.showLunarCalendar] ?: true,
            showChineseHolidays = prefs[Keys.showChineseHolidays] ?: true,
            showWesternHolidays = prefs[Keys.showWesternHolidays] ?: true,
            lockEnabled = prefs[Keys.lockEnabled] ?: false,
            lockTimeoutMinutes = prefs[Keys.lockTimeoutMinutes] ?: 1,
            biometricUnlock = prefs[Keys.biometricUnlock] ?: false,
            hideNotificationContent = prefs[Keys.hideNotificationContent] ?: true,
            autoCheckUpdates = prefs[Keys.autoCheckUpdates] ?: true,
            lastUpdateCheckMillis = prefs[Keys.lastUpdateCheckMillis] ?: 0L,
            skippedUpdateVersion = prefs[Keys.skippedUpdateVersion],
            letterSenderDotColors = decodeSenderDotColors(prefs[Keys.letterSenderDotColors])
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.themeMode] = mode.name }

    suspend fun setShowLunarCalendar(show: Boolean) = edit { it[Keys.showLunarCalendar] = show }

    suspend fun setShowChineseHolidays(show: Boolean) = edit { it[Keys.showChineseHolidays] = show }

    suspend fun setShowWesternHolidays(show: Boolean) = edit { it[Keys.showWesternHolidays] = show }

    suspend fun setAppLanguage(language: AppLanguage) {
        edit { it[Keys.appLanguage] = language.name }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val localeManager = context.getSystemService(android.app.LocaleManager::class.java)
            val locales = if (language.tag.isEmpty()) {
                android.os.LocaleList.getEmptyLocaleList()
            } else {
                android.os.LocaleList.forLanguageTags(language.tag)
            }
            localeManager?.applicationLocales = locales
        }
    }

    val autoBackupSettings: Flow<AutoBackupSettings> = context.settingsDataStore.data.map { prefs ->
        AutoBackupSettings(
            enabled = prefs[Keys.autoEnabled] ?: false,
            frequency = prefs[Keys.autoFrequency]
                ?.let { runCatching { AutoBackupFrequency.valueOf(it) }.getOrNull() }
                ?: AutoBackupFrequency.DAILY,
            hour = prefs[Keys.autoHour] ?: 3,
            minute = prefs[Keys.autoMinute] ?: 0,
            treeUri = prefs[Keys.autoTreeUri],
            lastRunAt = prefs[Keys.autoLastRunAt]?.toLongOrNull(),
            lastError = prefs[Keys.autoLastError],
            lastUri = prefs[Keys.autoLastUri]
        )
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) = edit { it[Keys.autoEnabled] = enabled }

    suspend fun setAutoBackupFrequency(frequency: AutoBackupFrequency) =
        edit { it[Keys.autoFrequency] = frequency.name }

    suspend fun setAutoBackupTime(hour: Int, minute: Int) = edit { prefs ->
        prefs[Keys.autoHour] = hour
        prefs[Keys.autoMinute] = minute
    }

    suspend fun setAutoBackupTreeUri(uri: String?) = edit { prefs ->
        if (uri == null) prefs.remove(Keys.autoTreeUri) else prefs[Keys.autoTreeUri] = uri
    }

    suspend fun setAutoBackupResult(lastRunAt: Long?, lastError: String?, lastUri: String?) = edit { prefs ->
        if (lastRunAt == null) prefs.remove(Keys.autoLastRunAt) else prefs[Keys.autoLastRunAt] = lastRunAt.toString()
        if (lastError == null) prefs.remove(Keys.autoLastError) else prefs[Keys.autoLastError] = lastError
        if (lastUri == null) prefs.remove(Keys.autoLastUri) else prefs[Keys.autoLastUri] = lastUri
    }

    suspend fun setDynamicColor(enabled: Boolean) = edit { it[Keys.dynamicColor] = enabled }

    suspend fun setWeekStart(start: WeekStart) = edit { it[Keys.weekStart] = start.name }

    suspend fun setLeapDayPolicy(policy: LeapDayPolicy) = edit { it[Keys.leapPolicy] = policy.name }

    suspend fun setLockEnabled(enabled: Boolean) = edit { it[Keys.lockEnabled] = enabled }

    suspend fun lockPinBlob(): String? =
        context.settingsDataStore.data.map { it[Keys.lockPinBlob] }.firstOrNull()

    suspend fun setLockPinBlob(blob: String?) = edit { prefs ->
        if (blob == null) prefs.remove(Keys.lockPinBlob) else prefs[Keys.lockPinBlob] = blob
    }

    suspend fun setLockTimeoutMinutes(minutes: Int) =
        edit { it[Keys.lockTimeoutMinutes] = minutes }

    suspend fun setBiometricUnlock(enabled: Boolean) =
        edit { it[Keys.biometricUnlock] = enabled }

    suspend fun setHideNotificationContent(enabled: Boolean) =
        edit { it[Keys.hideNotificationContent] = enabled }

    suspend fun setAutoCheckUpdates(enabled: Boolean) =
        edit { it[Keys.autoCheckUpdates] = enabled }

    suspend fun setLastUpdateCheckMillis(millis: Long) =
        edit { it[Keys.lastUpdateCheckMillis] = millis }

    suspend fun setSkippedUpdateVersion(version: String?) = edit { prefs ->
        if (version.isNullOrBlank()) {
            prefs.remove(Keys.skippedUpdateVersion)
        } else {
            prefs[Keys.skippedUpdateVersion] = version
        }
    }

    suspend fun setLetterSenderDotColor(sender: String, colorArgb: Int?) {
        val normalized = sender.trim()
        if (normalized.isEmpty()) return
        edit { prefs ->
            val updated = decodeSenderDotColors(prefs[Keys.letterSenderDotColors]).toMutableMap()
            if (colorArgb == null) {
                updated.remove(normalized)
            } else {
                updated[normalized] = colorArgb
            }
            if (updated.isEmpty()) {
                prefs.remove(Keys.letterSenderDotColors)
            } else {
                prefs[Keys.letterSenderDotColors] = encodeSenderDotColors(updated)
            }
        }
    }

    private fun decodeSenderDotColors(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = org.json.JSONObject(raw)
            buildMap {
                val keys = json.keys()
                while (keys.hasNext()) {
                    val key = keys.next().trim()
                    if (key.isNotEmpty() && !json.isNull(key)) {
                        put(key, json.getInt(key))
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeSenderDotColors(colors: Map<String, Int>): String {
        val json = org.json.JSONObject()
        colors.forEach { (sender, argb) ->
            json.put(sender, argb)
        }
        return json.toString()
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit { prefs -> block(prefs) }
    }
}
