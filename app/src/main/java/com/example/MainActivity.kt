package com.example

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.TelecomSitesApp
import com.example.ui.components.AppLockOverlay
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.TelecomSitesTheme
import com.example.util.AppLanguage
import com.example.util.AppPreferences
import com.example.util.AppThemeMode
import com.example.util.BiometricLockHelper
import java.util.Locale

class MainActivity : FragmentActivity() {

    private var lockOnNextStart = false

    override fun attachBaseContext(newBase: Context) {
        val language = AppPreferences.getLanguage(newBase)
        Locale.setDefault(Locale.forLanguageTag(language.code))
        super.attachBaseContext(AppPreferences.createLocalizedContext(newBase, language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialLanguage = AppPreferences.getLanguage(this)
        val skipInitialLock = skipLockOnce
        skipLockOnce = false

        setContent {
            var themeMode by remember { mutableStateOf(AppPreferences.getThemeMode(this)) }
            var uiScale by remember { mutableFloatStateOf(AppPreferences.getUiScale(this)) }
            val currentLanguage = remember { initialLanguage }
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !isDarkTheme
                    isAppearanceLightNavigationBars = !isDarkTheme
                }
            }

            var appLockEnabled by remember { mutableStateOf(BiometricLockHelper.isLockEnabled(this)) }
            var isLocked by remember { mutableStateOf(appLockEnabled && !skipInitialLock) }
            var lockError by remember { mutableStateOf<String?>(null) }

            val triggerUnlock: () -> Unit = {
                if (BiometricLockHelper.canAuthenticate(this)) {
                    lockError = null
                    BiometricLockHelper.showPrompt(
                        activity = this,
                        title = if (currentLanguage.isEnglish) "Unlock Telecom Sites" else "فتح تطبيق مواقع الشبكات",
                        subtitle = if (currentLanguage.isEnglish) {
                            "Use biometrics or device lock to continue"
                        } else {
                            "استخدم البصمة أو رمز قفل الجهاز للمتابعة"
                        },
                        onSuccess = {
                            isLocked = false
                            lockError = null
                        },
                        onError = { err -> lockError = err }
                    )
                }
            }

            // Re-lock automatically on returning from background ONLY if user enabled the lock toggle
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, appLockEnabled) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            if (appLockEnabled && !skipLockOnce) {
                                lockOnNextStart = true
                            }
                        }
                        Lifecycle.Event.ON_START -> {
                            if (appLockEnabled && lockOnNextStart) {
                                lockOnNextStart = false
                                isLocked = true
                                lockError = null
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val layoutDirection = if (currentLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            val baseDensity = LocalDensity.current
            val scaledDensity = remember(baseDensity, uiScale) {
                val densityFactor = 1f + (uiScale - 1f) * 0.50f
                Density(
                    density = (baseDensity.density * densityFactor).coerceAtLeast(1f),
                    fontScale = (baseDensity.fontScale * uiScale).coerceIn(0.75f, 1.80f)
                )
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalAppLanguage provides currentLanguage,
                LocalDensity provides scaledDensity
            ) {
                TelecomSitesTheme(darkTheme = isDarkTheme) {
                    if (appLockEnabled && isLocked) {
                        AppLockOverlay(
                            canAuthenticate = BiometricLockHelper.canAuthenticate(this),
                            errorMessage = lockError,
                            onRequestUnlock = triggerUnlock,
                            onDisableLockWithoutAuth = {
                                BiometricLockHelper.setLockEnabled(this, false)
                                appLockEnabled = false
                                isLocked = false
                                lockError = null
                            }
                        )
                    } else {
                        TelecomSitesApp(
                            themeMode = themeMode,
                            onThemeModeChange = { nextMode ->
                                AppPreferences.setThemeMode(this, nextMode)
                                themeMode = nextMode
                            },
                            uiScale = uiScale,
                            onUiScaleChange = { nextScale ->
                                val clamped = nextScale.coerceIn(
                                    AppPreferences.MIN_UI_SCALE,
                                    AppPreferences.MAX_UI_SCALE
                                )
                                AppPreferences.setUiScale(this, clamped)
                                uiScale = clamped
                            },
                            language = currentLanguage,
                            onLanguageChange = { nextLang ->
                                if (nextLang != currentLanguage) {
                                    AppPreferences.setLanguage(this, nextLang)
                                    skipLockOnce = true
                                    recreate()
                                }
                            },
                            appLockEnabled = appLockEnabled,
                            onToggleAppLock = { enable ->
                                if (enable) {
                                    if (BiometricLockHelper.canAuthenticate(this)) {
                                        BiometricLockHelper.setLockEnabled(this, true)
                                        appLockEnabled = true
                                        Toast.makeText(
                                            this,
                                            if (currentLanguage.isEnglish) "App lock enabled" else "تم تفعيل قفل التطبيق بالبصمة",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            this,
                                            if (currentLanguage.isEnglish) {
                                                "Enable biometrics or screen lock in phone settings first"
                                            } else {
                                                "فعّل بصمة أو رمز قفل في إعدادات الهاتف أولاً"
                                            },
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                } else {
                                    BiometricLockHelper.setLockEnabled(this, false)
                                    appLockEnabled = false
                                    isLocked = false
                                    Toast.makeText(
                                        this,
                                        if (currentLanguage.isEnglish) "App lock disabled" else "تم إيقاف قفل التطبيق",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onLockNow = {
                                if (appLockEnabled) {
                                    isLocked = true
                                    lockError = null
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    companion object {
        private var skipLockOnce = false
    }
}
