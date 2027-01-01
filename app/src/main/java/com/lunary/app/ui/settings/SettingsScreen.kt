package com.lunary.app.ui.settings

import android.app.AlarmManager
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lunary.app.R
import com.lunary.app.data.lock.AppLockState
import com.lunary.app.data.settings.AppSettings
import com.lunary.app.data.settings.AppLanguage
import com.lunary.app.data.settings.ThemeMode
import com.lunary.app.data.settings.WeekStart
import com.lunary.app.data.update.UpdateCheckResult
import com.lunary.app.domain.model.LeapDayPolicy
import com.lunary.app.ui.calendar.DEFAULT_LETTER_DOT_COLOR_ARGB
import com.lunary.app.ui.components.BrandLockup

private enum class SettingsGroup(@StringRes val titleRes: Int) {
    APPEARANCE(R.string.settings_appearance),
    CALENDAR(R.string.settings_calendar),
    REMINDERS(R.string.settings_reminders),
    PRIVACY(R.string.settings_privacy),
    DATA(R.string.settings_data_backup),
    TAXONOMY(R.string.settings_taxonomy),
    ABOUT(R.string.settings_help_about)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenTrash: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAutoBackup: () -> Unit,
    onManageCategories: () -> Unit,
    onManageTags: () -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val letterSenders by viewModel.letterSenders.collectAsStateWithLifecycle()
    val lock by viewModel.lockState.collectAsStateWithLifecycle()
    var showPinSetup by rememberSaveable { mutableStateOf(false) }
    var showPinDisable by rememberSaveable { mutableStateOf(false) }
    var showPinChange by rememberSaveable { mutableStateOf(false) }
    var showLetterSenderColors by rememberSaveable { mutableStateOf(false) }
    var selectedGroup by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    val versionName = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.1.0"
    }
    val alarmManager = remember(context) { context.getSystemService(AlarmManager::class.java) }
    var exactAlarmAllowed by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 31 || alarmManager?.canScheduleExactAlarms() == true
        )
    }
    LifecycleResumeEffect(Unit) {
        exactAlarmAllowed = Build.VERSION.SDK_INT < 31 ||
            alarmManager?.canScheduleExactAlarms() == true
        viewModel.refreshBiometricAvailability()
        onPauseOrDispose { }
    }
    val onExactAlarmClick = {
        if (Build.VERSION.SDK_INT >= 31) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }.onFailure {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val expanded = maxWidth >= 840.dp && maxHeight >= 480.dp
        val selectedGroupEntry = SettingsGroup.entries[selectedGroup]
        val backAction = onBack
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.settings_title)) },
                    navigationIcon = {
                        if (!expanded && backAction != null) {
                            IconButton(onClick = backAction) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back)
                                )
                            }
                        }
                    }
                )
            }
        ) { padding ->
            if (expanded) {
                Row(Modifier.fillMaxSize().padding(padding)) {
                    SettingsCategoryNav(
                        groups = SettingsGroup.entries,
                        selectedIndex = selectedGroup,
                        onSelect = { selectedGroup = it },
                        modifier = Modifier.width(232.dp).fillMaxHeight()
                    )
                    VerticalDivider()
                    Box(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            state = rememberLazyListState(),
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 720.dp)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)
                        ) {
                            item(key = selectedGroupEntry.name) {
                                SettingsGroupContent(
                                    group = selectedGroupEntry,
                                    showHeader = true,
                                    settings = settings,
                                    lock = lock,
                                    exactAlarmAllowed = exactAlarmAllowed,
                                    versionName = versionName,
                                    viewModel = viewModel,
                                    onExactAlarmClick = onExactAlarmClick,
                                    onOpenBackup = onOpenBackup,
                                    onOpenAutoBackup = onOpenAutoBackup,
                                    onOpenTrash = onOpenTrash,
                                    onManageCategories = onManageCategories,
                                    onManageTags = onManageTags,
                                    onRequestEnableLock = { showPinSetup = true },
                                    onRequestDisableLock = { showPinDisable = true },
                                    onRequestChangePin = { showPinChange = true },
                                    onOpenLetterSenderColors = { showLetterSenderColors = true }
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 32.dp
                        )
                    ) {
                        SettingsGroup.entries.forEach { group ->
                            item(key = group.name) {
                                SettingsGroupContent(
                                    group = group,
                                    showHeader = true,
                                    settings = settings,
                                    lock = lock,
                                    exactAlarmAllowed = exactAlarmAllowed,
                                    versionName = versionName,
                                    viewModel = viewModel,
                                    onExactAlarmClick = onExactAlarmClick,
                                    onOpenBackup = onOpenBackup,
                                    onOpenAutoBackup = onOpenAutoBackup,
                                    onOpenTrash = onOpenTrash,
                                    onManageCategories = onManageCategories,
                                    onManageTags = onManageTags,
                                    onRequestEnableLock = { showPinSetup = true },
                                    onRequestDisableLock = { showPinDisable = true },
                                    onRequestChangePin = { showPinChange = true },
                                    onOpenLetterSenderColors = { showLetterSenderColors = true }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPinSetup) {
        PinSetupDialog(
            onDismiss = { showPinSetup = false },
            onSave = { pin, onResult -> viewModel.enableLock(pin, onResult) }
        )
    }
    if (showPinDisable) {
        VerifyPinDialog(
            title = stringResource(R.string.lock_disable_title),
            onDismiss = { showPinDisable = false },
            onVerify = { pin, onResult -> viewModel.disableLock(pin, onResult) }
        )
    }
    if (showPinChange) {
        ChangePinDialog(
            onDismiss = { showPinChange = false },
            onChange = { current, newPin, onResult ->
                viewModel.changePin(current, newPin, onResult)
            }
        )
    }
    if (showLetterSenderColors) {
        LetterSenderColorsDialog(
            senders = letterSenders,
            configuredColors = settings.letterSenderDotColors,
            onSetColor = viewModel::setLetterSenderDotColor,
            onDismiss = { showLetterSenderColors = false }
        )
    }
}

@Composable
private fun SettingsCategoryNav(
    groups: List<SettingsGroup>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_sections),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 28.dp, end = 16.dp, bottom = 8.dp)
            )
        }
        itemsIndexed(groups, key = { _, group -> group.name }) { index, group ->
            NavigationDrawerItem(
                label = { Text(stringResource(group.titleRes)) },
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SettingsGroupContent(
    group: SettingsGroup,
    showHeader: Boolean,
    settings: AppSettings,
    lock: AppLockState,
    exactAlarmAllowed: Boolean,
    versionName: String,
    viewModel: SettingsViewModel,
    onExactAlarmClick: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAutoBackup: () -> Unit,
    onOpenTrash: () -> Unit,
    onManageCategories: () -> Unit,
    onManageTags: () -> Unit,
    onRequestEnableLock: () -> Unit,
    onRequestDisableLock: () -> Unit,
    onRequestChangePin: () -> Unit,
    onOpenLetterSenderColors: () -> Unit
) {
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    when (group) {
        SettingsGroup.APPEARANCE -> SettingsSection(
            R.string.settings_appearance,
            showHeader = showHeader
        ) {
            SettingsChoiceRow(
                title = stringResource(R.string.theme_mode),
                options = listOf(
                    ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                    ThemeMode.LIGHT to stringResource(R.string.theme_light),
                    ThemeMode.DARK to stringResource(R.string.theme_dark)
                ),
                selected = settings.themeMode,
                onSelect = viewModel::setThemeMode
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(R.string.settings_language),
                options = listOf(
                    AppLanguage.SYSTEM to stringResource(R.string.language_system),
                    AppLanguage.SIMPLIFIED_CHINESE to stringResource(R.string.language_zh),
                    AppLanguage.ENGLISH to stringResource(R.string.language_en)
                ),
                selected = settings.appLanguage,
                onSelect = viewModel::setAppLanguage
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.dynamic_color),
                description = stringResource(R.string.dynamic_color_hint),
                checked = settings.dynamicColor,
                onCheckedChange = viewModel::setDynamicColor
            )
        }

        SettingsGroup.CALENDAR -> SettingsSection(
            R.string.settings_calendar,
            showHeader = showHeader
        ) {
            SettingsChoiceRow(
                title = stringResource(R.string.week_start),
                description = stringResource(R.string.settings_week_start_desc),
                options = listOf(
                    WeekStart.SYSTEM to stringResource(R.string.week_system),
                    WeekStart.MONDAY to stringResource(R.string.week_monday),
                    WeekStart.SUNDAY to stringResource(R.string.week_sunday)
                ),
                selected = settings.weekStart,
                onSelect = viewModel::setWeekStart
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(R.string.leap_day_policy),
                description = stringResource(R.string.settings_leap_day_desc),
                options = listOf(
                    LeapDayPolicy.FEBRUARY_28 to stringResource(R.string.leap_feb28),
                    LeapDayPolicy.MARCH_1 to stringResource(R.string.leap_mar1)
                ),
                selected = settings.leapDayPolicy,
                onSelect = viewModel::setLeapDayPolicy
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_lunar_calendar),
                description = stringResource(R.string.settings_show_lunar_calendar_desc),
                checked = settings.showLunarCalendar,
                onCheckedChange = viewModel::setShowLunarCalendar
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_chinese_holidays),
                description = stringResource(R.string.settings_show_chinese_holidays_desc),
                checked = settings.showChineseHolidays,
                onCheckedChange = viewModel::setShowChineseHolidays
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_western_holidays),
                description = stringResource(R.string.settings_show_western_holidays_desc),
                checked = settings.showWesternHolidays,
                onCheckedChange = viewModel::setShowWesternHolidays
            )
            SettingsDivider()
            val senderColorSummary = if (settings.letterSenderDotColors.isEmpty()) {
                stringResource(R.string.settings_letter_sender_colors_default)
            } else {
                stringResource(
                    R.string.settings_letter_sender_colors_count,
                    settings.letterSenderDotColors.size
                )
            }
            SettingsNavigationRow(
                title = stringResource(R.string.settings_letter_sender_colors),
                description = stringResource(R.string.settings_letter_sender_colors_desc),
                trailingText = senderColorSummary,
                onClick = onOpenLetterSenderColors
            )
        }

        SettingsGroup.REMINDERS -> SettingsSection(
            R.string.settings_reminders,
            showHeader = showHeader
        ) {
            val status = when {
                Build.VERSION.SDK_INT < 31 -> stringResource(R.string.exact_alarm_status_not_required)
                exactAlarmAllowed -> stringResource(R.string.exact_alarm_status_granted)
                else -> stringResource(R.string.exact_alarm_status_denied)
            }
            val description = when {
                Build.VERSION.SDK_INT < 31 -> stringResource(R.string.exact_alarm_desc_not_required)
                exactAlarmAllowed -> stringResource(R.string.exact_alarm_desc_granted)
                else -> stringResource(R.string.exact_alarm_desc_denied)
            }
            SettingsNavigationRow(
                title = stringResource(R.string.settings_exact_alarm),
                description = description,
                trailingText = status,
                onClick = onExactAlarmClick
            )
        }

        SettingsGroup.PRIVACY -> SettingsSection(
            R.string.settings_privacy,
            showHeader = showHeader
        ) {
            SettingsSwitchRow(
                title = stringResource(R.string.app_lock),
                description = stringResource(R.string.app_lock_description),
                checked = lock.enabled,
                onCheckedChange = { enabled ->
                    if (enabled) onRequestEnableLock() else onRequestDisableLock()
                }
            )
            if (lock.enabled) {
                SettingsDivider()
                SettingsNavigationRow(
                    title = stringResource(R.string.lock_change_pin),
                    onClick = onRequestChangePin
                )
                SettingsDivider()
                SettingsChoiceRow(
                    title = stringResource(R.string.auto_lock),
                    options = listOf(
                        0 to stringResource(R.string.auto_lock_immediate),
                        1 to stringResource(R.string.auto_lock_1),
                        5 to stringResource(R.string.auto_lock_5),
                        15 to stringResource(R.string.auto_lock_15)
                    ),
                    selected = lock.timeoutMinutes,
                    onSelect = viewModel::setLockTimeoutMinutes
                )
                SettingsDivider()
                val currentContext = LocalContext.current
                val activity = LocalActivity.current as? FragmentActivity
                val biometricVerifyTitle = stringResource(R.string.biometric_verify_enable)
                val biometricVerifySubtitle = stringResource(R.string.lock_biometric_subtitle)
                if (!lock.biometricAvailable && lock.biometricNoneEnrolled) {
                    SettingsNavigationRow(
                        title = stringResource(R.string.biometric_unlock),
                        description = stringResource(R.string.biometric_not_enrolled),
                        onClick = {
                            val enrollIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                                    putExtra(
                                        Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                                    )
                                }
                            } else {
                                Intent(Settings.ACTION_SECURITY_SETTINGS)
                            }
                            runCatching { currentContext.startActivity(enrollIntent) }
                                .onFailure {
                                    runCatching {
                                        currentContext.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                                    }
                                }
                        }
                    )
                } else {
                    SettingsSwitchRow(
                        title = stringResource(R.string.biometric_unlock),
                        description = if (!lock.biometricAvailable) {
                            stringResource(R.string.biometric_unavailable)
                        } else null,
                        checked = lock.biometricEnabled && lock.biometricAvailable,
                        enabled = lock.biometricAvailable,
                        onCheckedChange = { enable ->
                            if (!enable) {
                                viewModel.setBiometricUnlock(false)
                            } else if (activity == null) {
                                viewModel.setBiometricUnlock(true)
                            } else {
                                val prompt = BiometricPrompt(
                                    activity,
                                    ContextCompat.getMainExecutor(activity),
                                    object : BiometricPrompt.AuthenticationCallback() {
                                        override fun onAuthenticationSucceeded(
                                            result: BiometricPrompt.AuthenticationResult
                                        ) {
                                            viewModel.setBiometricUnlock(true)
                                        }
                                    }
                                )
                                val info = BiometricPrompt.PromptInfo.Builder()
                                    .setTitle(biometricVerifyTitle)
                                    .setSubtitle(biometricVerifySubtitle)
                                    .setAllowedAuthenticators(
                                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                                    )
                                    .build()
                                prompt.authenticate(info)
                            }
                        }
                    )
                }
                SettingsDivider()
                SettingsSwitchRow(
                    title = stringResource(R.string.hide_notification_content),
                    description = stringResource(R.string.hide_notification_content_desc),
                    checked = settings.hideNotificationContent,
                    onCheckedChange = viewModel::setHideNotificationContent
                )
            }
        }

        SettingsGroup.DATA -> SettingsSection(
            R.string.settings_data_backup,
            showHeader = showHeader
        ) {
            SettingsNavigationRow(
                title = stringResource(R.string.settings_backup_restore),
                description = stringResource(R.string.settings_backup_restore_desc),
                onClick = onOpenBackup
            )
            SettingsDivider()
            SettingsNavigationRow(
                title = stringResource(R.string.auto_backup_title),
                description = stringResource(R.string.settings_auto_backup_desc),
                onClick = onOpenAutoBackup
            )
            SettingsDivider()
            SettingsNavigationRow(
                title = stringResource(R.string.settings_trash),
                description = stringResource(R.string.settings_trash_desc),
                onClick = onOpenTrash
            )
        }

        SettingsGroup.TAXONOMY -> SettingsSection(
            R.string.settings_taxonomy,
            showHeader = showHeader
        ) {
            SettingsNavigationRow(
                title = stringResource(R.string.manage_categories),
                description = stringResource(R.string.settings_categories_desc),
                onClick = onManageCategories
            )
            SettingsDivider()
            SettingsNavigationRow(
                title = stringResource(R.string.manage_tags),
                description = stringResource(R.string.settings_tags_desc),
                onClick = onManageTags
            )
        }

        SettingsGroup.ABOUT -> {
            val context = LocalContext.current
            val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
            val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
            val checkUpdateDesc = when {
                isCheckingUpdate -> stringResource(R.string.update_checking)
                availableUpdate != null -> stringResource(
                    R.string.update_new_version_available,
                    availableUpdate!!.versionName
                )
                else -> stringResource(R.string.update_current_version_desc, versionName)
            }

            SettingsSection(
                R.string.settings_help_about,
                showHeader = showHeader
            ) {
                SettingsNavigationRow(
                    title = stringResource(R.string.settings_check_updates),
                    description = checkUpdateDesc,
                    onClick = {
                        if (isCheckingUpdate) return@SettingsNavigationRow
                        if (availableUpdate != null) {
                            viewModel.showUpdateDialog(availableUpdate)
                        } else {
                            viewModel.checkForUpdatesManual { result ->
                                when (result) {
                                    is UpdateCheckResult.UpdateAvailable -> Unit
                                    is UpdateCheckResult.UpToDate -> {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.update_already_latest),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    is UpdateCheckResult.Error -> {
                                        Toast.makeText(
                                            context,
                                            context.getString(
                                                R.string.update_check_failed_with_reason,
                                                result.message
                                            ),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                    }
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_auto_check_updates),
                    description = stringResource(R.string.settings_auto_check_updates_desc),
                    checked = settings.autoCheckUpdates,
                    onCheckedChange = viewModel::setAutoCheckUpdates
                )
                SettingsDivider()
                SettingsNavigationRow(
                    title = stringResource(R.string.settings_help),
                    description = stringResource(R.string.settings_help_desc),
                    onClick = { showHelp = true }
                )
                SettingsDivider()
                SettingsNavigationRow(
                    title = stringResource(R.string.settings_privacy_policy),
                    description = stringResource(R.string.settings_privacy_desc),
                    onClick = { showPrivacy = true }
                )
                SettingsDivider()
                var logoTapCount by remember { mutableIntStateOf(0) }
                var lastLogoTapMs by remember { mutableLongStateOf(0L) }
                var showEasterEgg by remember { mutableStateOf(false) }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    Box(
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            val now = System.currentTimeMillis()
                            logoTapCount = if (now - lastLogoTapMs > 1500L) 1 else logoTapCount + 1
                            lastLogoTapMs = now
                            if (logoTapCount >= 8) {
                                logoTapCount = 0
                                showEasterEgg = true
                            }
                        }
                    ) {
                        BrandLockup()
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.version_label, versionName),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.offline_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_copyright),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showEasterEgg) {
                    EasterEggDialog(onDismiss = { showEasterEgg = false })
                }
            }
            if (showHelp) {
                AlertDialog(
                    onDismissRequest = { showHelp = false },
                    title = { Text(stringResource(R.string.settings_help)) },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Text(stringResource(R.string.settings_help_content))
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showHelp = false }) {
                            Text(stringResource(R.string.confirm))
                        }
                    }
                )
            }
            if (showPrivacy) {
                AlertDialog(
                    onDismissRequest = { showPrivacy = false },
                    title = { Text(stringResource(R.string.settings_privacy_policy)) },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Text(stringResource(R.string.settings_privacy_content))
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showPrivacy = false }) {
                            Text(stringResource(R.string.confirm))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun EasterEggDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .fillMaxWidth(0.75f)
                        .aspectRatio(360f / 640f)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                scaleType = ImageView.ScaleType.FIT_XY
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                    val source = ImageDecoder.createSource(
                                        ctx.resources,
                                        R.raw.easter_egg
                                    )
                                    val drawable = ImageDecoder.decodeDrawable(source)
                                    setImageDrawable(drawable)
                                    val anim = drawable as? AnimatedImageDrawable
                                    if (anim != null) {
                                        anim.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                                        addOnAttachStateChangeListener(
                                            object : View.OnAttachStateChangeListener {
                                                override fun onViewAttachedToWindow(v: View) {
                                                    anim.start()
                                                }

                                                override fun onViewDetachedFromWindow(v: View) {
                                                    anim.stop()
                                                }
                                            }
                                        )
                                        if (isAttachedToWindow) {
                                            anim.start()
                                        } else {
                                            post { anim.start() }
                                        }
                                    }
                                } else {
                                    ctx.resources.openRawResource(R.raw.easter_egg).use { input ->
                                        setImageBitmap(BitmapFactory.decodeStream(input))
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                FilledTonalIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.close)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    @StringRes titleRes: Int,
    showHeader: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        if (showHeader) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
                    .semantics { heading() }
            )
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun <T> SettingsChoiceRow(
    title: String,
    description: String? = null,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selected }?.second.orEmpty()

    ListItem(
        headlineContent = { Text(title) },
        supportingContent = description?.let { text -> { Text(text) } },
        trailingContent = {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    options.forEach { (value, label) ->
                        val isSelected = value == selected
                        DropdownMenuItem(
                            text = { Text(label) },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else null,
                            onClick = {
                                onSelect(value)
                                expanded = false
                            }
                        )
                    }
                }
            }
        },
        colors = settingsItemColors(),
        modifier = Modifier.clickable(role = Role.Button) { expanded = true }
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = description?.let { text -> { Text(text) } },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                modifier = Modifier.clearAndSetSemantics { }
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .semantics(mergeDescendants = true) { },
        colors = settingsItemColors()
    )
}

@Composable
private fun SettingsNavigationRow(
    title: String,
    description: String? = null,
    trailingText: String? = null,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = description?.let { text -> { Text(text) } },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (trailingText != null) {
                    Text(
                        text = trailingText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { },
        colors = settingsItemColors()
    )
}

@Composable
private fun settingsItemColors() = ListItemDefaults.colors(
    containerColor = MaterialTheme.colorScheme.surfaceContainer
)

@Composable
private fun PinSetupDialog(
    onDismiss: () -> Unit,
    onSave: (String, (Boolean) -> Unit) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lock_setup_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PinField(stringResource(R.string.pin), pin) { pin = it.filter(Char::isDigit).take(6) }
                Spacer(Modifier.height(8.dp))
                PinField(stringResource(R.string.lock_confirm_pin), confirm) {
                    confirm = it.filter(Char::isDigit).take(6)
                }
                if (error) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.pin_mismatch),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pin.length != 6 || confirm.length != 6) {
                    error = true
                } else if (pin != confirm) {
                    error = true
                } else {
                    onSave(pin) { ok -> if (ok) onDismiss() else error = true }
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun VerifyPinDialog(
    title: String,
    onDismiss: () -> Unit,
    onVerify: (String, (Boolean) -> Unit) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PinField(stringResource(R.string.lock_verify_pin), pin) {
                    pin = it.filter(Char::isDigit).take(6)
                }
                if (error) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.pin_wrong),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onVerify(pin) { ok -> if (ok) onDismiss() else error = true }
            }) { Text(stringResource(R.string.confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun ChangePinDialog(
    onDismiss: () -> Unit,
    onChange: (String, String, (Boolean) -> Unit) -> Unit
) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lock_change_pin)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PinField(stringResource(R.string.lock_verify_pin), current) {
                    current = it.filter(Char::isDigit).take(6)
                }
                Spacer(Modifier.height(8.dp))
                PinField(stringResource(R.string.pin), newPin) {
                    newPin = it.filter(Char::isDigit).take(6)
                }
                Spacer(Modifier.height(8.dp))
                PinField(stringResource(R.string.lock_confirm_pin), confirm) {
                    confirm = it.filter(Char::isDigit).take(6)
                }
                if (error) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.pin_mismatch),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (newPin.length != 6 || newPin != confirm) {
                    error = true
                } else {
                    onChange(current, newPin) { ok -> if (ok) onDismiss() else error = true }
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun PinField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
}

private val letterDotColorPalette = listOf(
    DEFAULT_LETTER_DOT_COLOR_ARGB,
    0xFFE91E63.toInt(),
    0xFFE53935.toInt(),
    0xFFFF9800.toInt(),
    0xFF4CAF50.toInt(),
    0xFF00BCD4.toInt(),
    0xFF2196F3.toInt(),
    0xFF9C27B0.toInt(),
    0xFF795548.toInt(),
    0xFF607D8B.toInt()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LetterSenderColorsDialog(
    senders: List<String>,
    configuredColors: Map<String, Int>,
    onSetColor: (String, Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSender by remember { mutableStateOf(senders.firstOrNull()) }
    var newSenderName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_letter_sender_colors)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (senders.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_letter_sender_colors_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        senders.forEach { sender ->
                            val customColor = configuredColors[sender]
                            val displayColor = Color(customColor ?: DEFAULT_LETTER_DOT_COLOR_ARGB)
                            val isSelected = selectedSender == sender
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedSender = if (isSelected) null else sender
                                    }
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(displayColor)
                                        )
                                        Text(
                                            text = sender,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (customColor == null) {
                                            Text(
                                                text = stringResource(R.string.settings_letter_sender_colors_default),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Spacer(Modifier.height(10.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            letterDotColorPalette.forEach { option ->
                                                val isChosen = (customColor ?: DEFAULT_LETTER_DOT_COLOR_ARGB) == option
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(option))
                                                        .then(
                                                            if (isChosen) {
                                                                Modifier.border(
                                                                    2.dp,
                                                                    MaterialTheme.colorScheme.onSurface,
                                                                    CircleShape
                                                                )
                                                            } else {
                                                                Modifier
                                                            }
                                                        )
                                                        .clickable {
                                                            onSetColor(
                                                                sender,
                                                                if (option == DEFAULT_LETTER_DOT_COLOR_ARGB) null else option
                                                            )
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isChosen) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(10.dp)
                                                                .clip(CircleShape)
                                                                .background(Color.White)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (customColor != null) {
                                            TextButton(
                                                onClick = { onSetColor(sender, null) },
                                                contentPadding = PaddingValues(horizontal = 4.dp),
                                                modifier = Modifier.padding(top = 4.dp)
                                            ) {
                                                Text(stringResource(R.string.settings_letter_sender_reset_default))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newSenderName,
                        onValueChange = { newSenderName = it },
                        placeholder = { Text(stringResource(R.string.settings_letter_sender_add_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val trimmed = newSenderName.trim()
                            if (trimmed.isNotEmpty()) {
                                val nextColor = letterDotColorPalette.firstOrNull { it != DEFAULT_LETTER_DOT_COLOR_ARGB }
                                    ?: DEFAULT_LETTER_DOT_COLOR_ARGB
                                onSetColor(trimmed, configuredColors[trimmed] ?: nextColor)
                                selectedSender = trimmed
                                newSenderName = ""
                            }
                        },
                        enabled = newSenderName.isNotBlank()
                    ) {
                        Text(stringResource(R.string.settings_letter_sender_add_action))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}
