package com.lunary.app

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.lunary.app.data.settings.AppSettings
import com.lunary.app.data.settings.AppLanguage
import com.lunary.app.data.settings.SettingsRepository
import com.lunary.app.data.settings.ThemeMode
import com.lunary.app.data.lock.AppLockManager
import com.lunary.app.ui.LunaryRoot
import com.lunary.app.ui.components.LocalThemeToggle
import com.lunary.app.ui.components.ThemeToggleState
import com.lunary.app.ui.theme.LunaryTheme
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private class LocalizedActivityContext(
    private val activity: Context,
    private val localizedContext: Context
) : ContextWrapper(activity) {
    override fun getResources(): Resources {
        return localizedContext.resources
    }

    override fun createConfigurationContext(overrideConfiguration: Configuration): Context {
        return localizedContext.createConfigurationContext(overrideConfiguration)
    }
}

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var lockManager: AppLockManager

    private val pendingEventId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pendingEventId.value = intent?.getStringExtra(EXTRA_EVENT_ID)

        setContent {
            val settings by settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = AppSettings())

            val currentContext = LocalContext.current
            val currentConfiguration = LocalConfiguration.current
            val targetLocale = remember(settings.appLanguage) {
                when (settings.appLanguage) {
                    AppLanguage.SIMPLIFIED_CHINESE -> Locale.SIMPLIFIED_CHINESE
                    AppLanguage.ENGLISH -> Locale.ENGLISH
                    AppLanguage.SYSTEM -> Locale.getDefault()
                }
            }

            LaunchedEffect(targetLocale) {
                Locale.setDefault(targetLocale)
            }

            val localizedContext = remember(targetLocale, currentContext, currentConfiguration) {
                val config = Configuration(currentConfiguration).apply {
                    setLocale(targetLocale)
                }
                val confCtx = currentContext.createConfigurationContext(config)
                LocalizedActivityContext(currentContext, confCtx)
            }

            val systemDark = isSystemInDarkTheme()
            val darkTheme = remember(settings.themeMode, systemDark) {
                when (settings.themeMode) {
                    ThemeMode.SYSTEM -> systemDark
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            }
            val deepLinkEventId by pendingEventId.collectAsStateWithLifecycle()

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalThemeToggle provides ThemeToggleState(
                    isDark = darkTheme,
                    onToggle = {
                        val nextMode = if (darkTheme) ThemeMode.LIGHT else ThemeMode.DARK
                        lifecycleScope.launch { settingsRepository.setThemeMode(nextMode) }
                    }
                )
            ) {
                LunaryTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                    LunaryRoot(
                        lockManager = lockManager,
                        initialEventId = deepLinkEventId,
                        onInitialEventConsumed = { pendingEventId.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingEventId.value = intent.getStringExtra(EXTRA_EVENT_ID)
    }

    companion object {
        const val EXTRA_EVENT_ID = "event_id"
    }
}
