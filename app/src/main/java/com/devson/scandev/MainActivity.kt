package com.devson.scandev

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.devson.scandev.ui.scanner.CameraPermissionGate
import com.devson.scandev.ui.scanner.ScannerScreen
import com.devson.scandev.ui.theme.ScanDevTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            ScanDevTheme(darkTheme = true) {
                CameraPermissionGate {
                    ScannerScreen()
                }
            }
        }
    }
}
