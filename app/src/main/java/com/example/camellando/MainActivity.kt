package com.example.camellando

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.camellando.ui.navigation.AppNavigation
import com.example.camellando.data.auth.AuthDeepLinkCoordinator
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.handleDeeplinks
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var supabaseClient: SupabaseClient

    @Inject
    lateinit var authDeepLinkCoordinator: AuthDeepLinkCoordinator

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        handleAuthIntent(intent)
        setContent {
            MaterialTheme {
                AppNavigation()
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthIntent(intent)
    }

    private fun handleAuthIntent(intent: android.content.Intent) {
        val data = intent.data
        val isRecoveryLink = data?.getQueryParameter("flow") == "recovery" ||
            data?.getQueryParameter("type") == "recovery" ||
            data?.fragment
                ?.split('&')
                ?.any { parameter -> parameter.substringBefore('=') == "type" && parameter.substringAfter('=', "") == "recovery" } == true
        if (isRecoveryLink) authDeepLinkCoordinator.markPasswordRecoveryPending()
        supabaseClient.handleDeeplinks(intent)
    }
}
