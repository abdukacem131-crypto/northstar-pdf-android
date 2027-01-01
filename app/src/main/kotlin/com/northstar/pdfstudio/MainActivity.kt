package com.northstar.pdfstudio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northstar.pdfstudio.core.model.AppSettings
import com.northstar.pdfstudio.navigation.NorthstarApp
import com.northstar.pdfstudio.ui.theme.NorthstarTheme

class MainActivity : ComponentActivity() {

    private val container get() = (application as NorthstarApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) collectIncomingUris(intent)
        setContent {
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            NorthstarTheme(settings) {
                NorthstarApp(container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        collectIncomingUris(intent)
    }

    private fun collectIncomingUris(intent: Intent?) {
        if (intent == null) return
        val uris = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let { uris += it }
            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("application/pdf") == true) {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris += it }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                if (intent.type?.startsWith("application/pdf") == true) {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.forEach { uris += it }
                }
            }
        }
        uris.forEach(container::submitIncomingUri)
        if (uris.isNotEmpty()) {
            // Prevent the same URI from being imported again if this intent is re-read.
            intent.data = null
            intent.removeExtra(Intent.EXTRA_STREAM)
        }
    }
}
