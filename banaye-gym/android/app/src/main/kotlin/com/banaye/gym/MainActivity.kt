package com.banaye.gym

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.banaye.gym.ui.Root
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow

@AndroidEntryPoint class MainActivity : ComponentActivity() {
    /** Écran demandé par une notification, consommé une seule fois. */
    private val target = MutableStateFlow<String?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT); enableEdgeToEdge(dark, dark)
        if (savedInstanceState == null) read(intent); setContent { Root(target) }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); read(intent) }
    private fun read(i: Intent) { target.value = i.getStringExtra(EXTRA)?.takeIf { it in setOf("accueil", "suivi", "nutrition", "seance") } }
    companion object { const val EXTRA = "ecran" }
}
