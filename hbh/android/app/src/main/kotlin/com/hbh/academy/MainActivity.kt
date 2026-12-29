package com.hbh.academy

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.hbh.academy.common.LearnerStore
import com.hbh.academy.speech.Speaker
import com.hbh.data.PreferencesRepository
import com.hbh.data.ThemeChoice
import com.hbh.design.HbhTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var prefs: PreferencesRepository
    @Inject lateinit var store: LearnerStore
    @Inject lateinit var speaker: Speaker

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        setContent {
            val settings by prefs.settings.collectAsStateWithLifecycle(null)
            val learner by store.state.collectAsStateWithLifecycle()
            val s = settings
            HbhTheme(dark = when (s?.theme) { ThemeChoice.LIGHT -> false; ThemeChoice.DARK -> true; else -> isSystemInDarkTheme() }) {
                if (s != null) AppNavigation(s.onboarded, learner) { speaker.say(it) }
            }
        }
    }

    override fun onStop() { super.onStop(); speaker.stop() }
}
