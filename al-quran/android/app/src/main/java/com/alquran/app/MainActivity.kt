package com.alquran.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.navigation.compose.rememberNavController
import com.alquran.app.audio.AudioController
import com.alquran.app.reminders.ReminderKind
import com.alquran.app.reminders.Reminders
import com.alquran.app.ui.AppNav
import com.alquran.app.ui.DhikrListRoute
import com.alquran.app.ui.HomeRoute
import com.alquran.app.ui.LocalSettings
import com.alquran.app.ui.OnboardingScreen
import com.alquran.app.ui.PrayersRoute
import com.alquran.app.ui.QuranRoute
import com.alquran.data.Settings
import com.alquran.data.SettingsRepository
import com.alquran.data.ThemeMode
import com.alquran.design.AlQuranTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(repo: SettingsRepository) : ViewModel() { val settings = repo.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null as Settings?) }

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var audio: AudioController
    @Inject lateinit var reminders: Reminders
    private val vm: MainViewModel by viewModels()
    private val opened = MutableStateFlow<Any?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) opened.value = target(intent)
        lifecycleScope.launch { reminders.replan() }
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent
            val dark = when (s.theme) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
            LaunchedEffect(dark, s.onboarded) { WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark } }
            AlQuranTheme(dark, LocalConfiguration.current.locales[0].language == "ar") {
                CompositionLocalProvider(LocalSettings provides s) {
                    if (!s.onboarded) OnboardingScreen()
                    else {
                        val nav = rememberNavController(); val open by opened.collectAsStateWithLifecycle()
                        AppNav(nav, audio)
                        LaunchedEffect(open) { open?.let { nav.navigate(it) { launchSingleTop = true; popUpTo<HomeRoute>() }; opened.value = null } }
                    }
                }
            }
        }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); opened.value = target(intent) }
    /** Écran correspondant au rappel touché. */
    private fun target(i: Intent?): Any? = when (i?.getStringExtra("open")) {
        ReminderKind.PRAYER.name, ReminderKind.BEFORE.name -> PrayersRoute
        ReminderKind.READING.name -> QuranRoute
        ReminderKind.MORNING.name -> DhikrListRoute("zikr_matin")
        ReminderKind.EVENING.name -> DhikrListRoute("zikr_soir")
        else -> null
    }
}
