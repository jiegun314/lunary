package com.lunary.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lunary.app.data.lock.AppLockManager
import com.lunary.app.ui.lock.LockScreen

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import com.lunary.app.ui.components.VerticalBrandLockup

@Composable
fun LunaryRoot(
    lockManager: AppLockManager,
    initialEventId: String?,
    onInitialEventConsumed: () -> Unit
) {
    val lock by lockManager.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    var splashShowing by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(800)
        splashShowing = false
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) { lockManager.onForeground() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        lockManager.onBackground(activity?.isChangingConfigurations == true)
    }

    when {
        lock.initializing || splashShowing -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    VerticalBrandLockup(
                        iconSize = 80.dp,
                        titleSize = 28.sp,
                        iconTextGap = 16.dp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 64.dp)
                            .size(24.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                    )
                }
            }
        }

        lock.locked -> LockScreen(
            lockManager = lockManager,
            biometricEnabled = lock.biometricEnabled,
            biometricAvailable = lock.biometricAvailable
        )

        else -> LunaryApp(
            initialEventId = initialEventId,
            onInitialEventConsumed = onInitialEventConsumed
        )
    }
}
