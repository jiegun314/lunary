package com.lunary.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lunary.app.data.settings.AppSettings
import com.lunary.app.data.settings.AppLanguage
import com.lunary.app.data.lock.AppLockManager
import com.lunary.app.data.settings.SettingsRepository
import com.lunary.app.data.settings.ThemeMode
import com.lunary.app.data.settings.WeekStart
import com.lunary.app.data.update.GitHubUpdateManager
import com.lunary.app.data.update.ReleaseUpdateInfo
import com.lunary.app.data.update.UpdateCheckResult
import com.lunary.app.domain.model.LeapDayPolicy
import com.lunary.app.domain.repository.LetterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val appLockManager: AppLockManager,
    private val updateManager: GitHubUpdateManager,
    letterRepository: LetterRepository
) : ViewModel() {

    val lockState = appLockManager.state
    val availableUpdate: StateFlow<ReleaseUpdateInfo?> = updateManager.availableUpdate
    val isCheckingUpdate: StateFlow<Boolean> = updateManager.isChecking

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val letterSenders: StateFlow<List<String>> = combine(
        letterRepository.observeLetters(),
        repository.settings
    ) { letters, currentSettings ->
        val fromLetters = letters.map { it.sender.trim() }.filter { it.isNotEmpty() }
        val fromSettings = currentSettings.letterSenderDotColors.keys
        (fromLetters + fromSettings).distinct()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        repository.setThemeMode(mode)
    }

    fun setAppLanguage(language: AppLanguage) = viewModelScope.launch {
        repository.setAppLanguage(language)
    }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch {
        repository.setDynamicColor(enabled)
    }

    fun setWeekStart(start: WeekStart) = viewModelScope.launch {
        repository.setWeekStart(start)
    }

    fun setLeapDayPolicy(policy: LeapDayPolicy) = viewModelScope.launch {
        repository.setLeapDayPolicy(policy)
    }

    fun setShowLunarCalendar(show: Boolean) = viewModelScope.launch {
        repository.setShowLunarCalendar(show)
    }

    fun setShowChineseHolidays(show: Boolean) = viewModelScope.launch {
        repository.setShowChineseHolidays(show)
    }

    fun setShowWesternHolidays(show: Boolean) = viewModelScope.launch {
        repository.setShowWesternHolidays(show)
    }

    fun setLetterSenderDotColor(sender: String, colorArgb: Int?) = viewModelScope.launch {
        repository.setLetterSenderDotColor(sender, colorArgb)
    }

    fun enableLock(pin: String, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        onResult(appLockManager.setPin(pin))
    }

    fun disableLock(pin: String, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        onResult(appLockManager.disableLock(pin))
    }

    fun changePin(current: String, newPin: String, onResult: (Boolean) -> Unit) =
        viewModelScope.launch {
            onResult(appLockManager.changePin(current, newPin))
        }

    fun setLockTimeoutMinutes(minutes: Int) = viewModelScope.launch {
        repository.setLockTimeoutMinutes(minutes)
    }

    fun setBiometricUnlock(enabled: Boolean) = viewModelScope.launch {
        repository.setBiometricUnlock(enabled)
    }

    fun refreshBiometricAvailability() = appLockManager.refreshBiometricAvailability()

    fun setHideNotificationContent(enabled: Boolean) = viewModelScope.launch {
        repository.setHideNotificationContent(enabled)
    }

    fun setAutoCheckUpdates(enabled: Boolean) = viewModelScope.launch {
        repository.setAutoCheckUpdates(enabled)
    }

    fun checkForUpdatesManual(onResult: (UpdateCheckResult) -> Unit) = viewModelScope.launch {
        onResult(updateManager.checkForUpdates(manual = true))
    }

    fun showUpdateDialog(info: ReleaseUpdateInfo?) {
        updateManager.showUpdateDialog(info)
    }
}
