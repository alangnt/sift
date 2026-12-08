package com.picsmanagement.swipe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** The app's single screen. Everything visible is built in Compose, starting at [PhotoSwipeApp]. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhotoSwipeTheme {
                PhotoSwipeApp()
            }
        }
    }
}
