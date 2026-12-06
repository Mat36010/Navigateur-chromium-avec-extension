package com.vibebrowser.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vibebrowser.app.ui.browser.BrowserScreen
import com.vibebrowser.app.ui.theme.VibeBrowserTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VibeBrowserTheme {
                BrowserScreen()
            }
        }
    }
}
