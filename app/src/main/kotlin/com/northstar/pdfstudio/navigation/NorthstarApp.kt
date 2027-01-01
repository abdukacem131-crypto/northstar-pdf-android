package com.northstar.pdfstudio.navigation

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.northstar.pdfstudio.di.AppContainer
import com.northstar.pdfstudio.ui.AppEvent
import com.northstar.pdfstudio.ui.MainViewModel
import com.northstar.pdfstudio.ui.donate.DonateScreen
import com.northstar.pdfstudio.ui.library.LibraryRoute
import com.northstar.pdfstudio.ui.settings.SettingsRoute
import com.northstar.pdfstudio.ui.theme.motionMillis
import com.northstar.pdfstudio.ui.timer.TimerSheet

object Routes {
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val DONATE = "donate"
    const val READER_ROUTE = "reader/{docId}"

    fun reader(docId: String): String = "reader/${Uri.encode(docId)}"
}

@Composable
fun NorthstarApp(container: AppContainer) {
    val navController = rememberNavController()
    val context = LocalContext.current
    var timerOpen by rememberSaveable { mutableStateOf(false) }
    val mainViewModel: MainViewModel = viewModel(
        factory = viewModelFactory {
            initializer { MainViewModel(container.documentRepository, container.incomingUris) }
        },
    )

    LaunchedEffect(Unit) {
        mainViewModel.events.collect { event ->
            when (event) {
                is AppEvent.OpenDocument -> navController.navigateToReader(event.documentId)
                is AppEvent.ShowMessage -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val enterMs = motionMillis(220)
    val exitMs = motionMillis(160)
    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
        enterTransition = { fadeIn(tween(enterMs)) + slideInHorizontally(tween(enterMs)) { it / 12 } },
        exitTransition = { fadeOut(tween(exitMs)) },
        popEnterTransition = { fadeIn(tween(enterMs)) },
        popExitTransition = { fadeOut(tween(exitMs)) + slideOutHorizontally(tween(exitMs)) { it / 12 } },
    ) {
        composable(Routes.LIBRARY) {
            LibraryRoute(
                container = container,
                onOpenDocument = { navController.navigateToReader(it) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenDonate = { navController.navigate(Routes.DONATE) },
                onOpenTimer = { timerOpen = true },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsRoute(container = container, onBack = { navController.popBackStack() })
        }
        composable(Routes.DONATE) {
            DonateScreen(onBack = { navController.popBackStack() })
        }
        composable(
            route = Routes.READER_ROUTE,
            arguments = listOf(navArgument("docId") { type = NavType.StringType }),
        ) { entry ->
            val docId = entry.arguments?.getString("docId").orEmpty()
            com.northstar.pdfstudio.ui.reader.ReaderRoute(
                container = container,
                documentId = docId,
                onBack = { navController.popBackStack() },
                onOpenDocument = { navController.navigateToReader(it) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenTimer = { timerOpen = true },
            )
        }
    }
    if (timerOpen) {
        TimerSheet(controller = container.timerController, onDismiss = { timerOpen = false })
    }
}

private fun NavHostController.navigateToReader(documentId: String) {
    navigate(Routes.reader(documentId)) {
        launchSingleTop = true
    }
}
