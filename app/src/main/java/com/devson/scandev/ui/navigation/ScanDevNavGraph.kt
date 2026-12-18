package com.devson.scandev.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.devson.scandev.ui.history.HistoryScreen
import com.devson.scandev.ui.scanner.CameraPermissionGate
import com.devson.scandev.ui.scanner.ScannerScreen
import com.devson.scandev.ui.settings.AboutScreen
import com.devson.scandev.ui.settings.PrivacyPolicyScreen
import com.devson.scandev.ui.settings.SettingsScreen

object ScanDevRoutes {
    const val SCANNER = "scanner"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val PRIVACY_POLICY = "privacy_policy"
    const val ABOUT = "about"
}

@Composable
fun ScanDevNavGraph(
    modifier: Modifier = Modifier,
    sharedImageUri: Uri? = null,
    onSharedImageHandled: () -> Unit = {},
    navController: NavHostController = rememberNavController()
) {
    LaunchedEffect(sharedImageUri) {
        if (sharedImageUri != null && navController.currentDestination?.route != ScanDevRoutes.SCANNER) {
            navController.popBackStack(ScanDevRoutes.SCANNER, inclusive = false)
        }
    }

    NavHost(
        navController = navController,
        startDestination = ScanDevRoutes.SCANNER,
        modifier = modifier
    ) {
        composable(ScanDevRoutes.SCANNER) {
            CameraPermissionGate {
                ScannerScreen(
                    sharedImageUri = sharedImageUri,
                    onSharedImageHandled = onSharedImageHandled,
                    onNavigateToHistory = {
                        navController.navigate(ScanDevRoutes.HISTORY) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSettings = {
                        navController.navigate(ScanDevRoutes.SETTINGS) {
                            launchSingleTop = true
                        }
                    }
                )
            }
        }

        composable(ScanDevRoutes.HISTORY) {
            HistoryScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(ScanDevRoutes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToPrivacyPolicy = {
                    navController.navigate(ScanDevRoutes.PRIVACY_POLICY) {
                        launchSingleTop = true
                    }
                },
                onNavigateToAbout = {
                    navController.navigate(ScanDevRoutes.ABOUT) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(ScanDevRoutes.PRIVACY_POLICY) {
            PrivacyPolicyScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(ScanDevRoutes.ABOUT) {
            AboutScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
