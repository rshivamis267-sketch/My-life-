package com.mylife.ai

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mylife.ai.ui.navigation.MyLifeApp
import com.mylife.ai.ui.theme.MyLifeTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )

        val appContainer = (application as MyLifeApplication).container

        setContent {
            MyLifeTheme {
                MyLifeApp(container = appContainer)
            }
        }
    }
}
