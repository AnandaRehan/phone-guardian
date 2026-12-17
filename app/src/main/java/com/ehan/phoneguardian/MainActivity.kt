package com.ehan.phoneguardian

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ehan.phoneguardian.ui.MainScreen
import com.ehan.phoneguardian.ui.theme.PhoneGuardianTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhoneGuardianTheme {
                MainScreen()
            }
        }
    }
}
