package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.activity.SystemBarStyle
import com.example.di.AppContainer
import com.example.ui.navigation.MsMasihApp
import com.example.ui.theme.MsMasihOttTheme

class MainActivity : ComponentActivity() {
    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appContainer = AppContainer(applicationContext)
        appContainer.start()

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )

        setContent {
            MsMasihOttTheme {
                MsMasihApp(appContainer = appContainer)
            }
        }
    }

    override fun onDestroy() {
        appContainer.stop()
        super.onDestroy()
    }
}
