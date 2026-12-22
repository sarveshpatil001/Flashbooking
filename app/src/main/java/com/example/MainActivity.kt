package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.FlashbookApp
import com.example.ui.theme.FlashbookTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        window.decorView.filterTouchesWhenObscured = true
        enableEdgeToEdge()
        setContent {
            FlashbookTheme {
                FlashbookApp()
            }
        }
    }
}
