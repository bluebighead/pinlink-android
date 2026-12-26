package com.example.pinlink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pinlink.data.DeviceKind
import com.example.pinlink.ui.AppViewModel
import com.example.pinlink.ui.screens.DeviceEditorScreen
import com.example.pinlink.ui.screens.DevicesScreen
import com.example.pinlink.ui.screens.HomeScreen
import com.example.pinlink.ui.screens.WorkspaceScreen
import com.example.pinlink.ui.theme.PinLinkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PinLinkTheme {
                PinLinkApp()
            }
        }
    }
}

@Composable
fun PinLinkApp(viewModel: AppViewModel = viewModel()) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                viewModel = viewModel,
                onStartWiring = {
                    navController.navigate("workspace") { launchSingleTop = true }
                },
                onManageDevices = {
                    navController.navigate("devices") { launchSingleTop = true }
                },
            )
        }
        composable("workspace") {
            WorkspaceScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable("devices") {
            DevicesScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onEditDevice = { kind, deviceId ->
                    navController.navigate("editor/${kind.name.lowercase()}/${deviceId ?: "new"}")
                },
            )
        }
        composable(
            route = "editor/{kind}/{deviceId}",
            arguments = listOf(
                navArgument("kind") { type = NavType.StringType },
                navArgument("deviceId") { type = NavType.StringType },
            ),
        ) { entry ->
            val kindArg = entry.arguments?.getString("kind")
            val kind = if (kindArg == "core") DeviceKind.CORE else DeviceKind.MODULE
            val deviceId = entry.arguments?.getString("deviceId") ?: "new"
            DeviceEditorScreen(
                viewModel = viewModel,
                kind = kind,
                deviceId = deviceId,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
