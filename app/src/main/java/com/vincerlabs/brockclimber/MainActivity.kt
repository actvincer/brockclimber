package com.vincerlabs.brockclimber

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vincerlabs.brockclimber.ui.GameScreen
import com.vincerlabs.brockclimber.ui.theme.BrockClimberTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            BrockClimberTheme {
                GameScreen()
            }
        }
    }
}
