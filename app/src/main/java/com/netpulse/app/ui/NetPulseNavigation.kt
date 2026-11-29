package com.netpulse.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.netpulse.app.ui.home.HomeScreen
import com.netpulse.app.ui.onboarding.OnboardingScreen
import com.netpulse.app.ui.settings.SettingsScreen
import com.netpulse.app.ui.usage.UsageScreen

/**
 * Route constants for the NetPulse navigation graph.
 */
object NetPulseRoute {
    const val Onboarding = "onboarding"
    const val Home       = "home"
    const val Usage      = "usage"
    const val Settings   = "settings"
}

/**
 * Top-level destinations shown in the bottom navigation bar.
 */
enum class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Home(
        route          = NetPulseRoute.Home,
        label          = "Home",
        selectedIcon   = Icons.Rounded.Speed,
        unselectedIcon = Icons.Outlined.Speed,
    ),
    Usage(
        route          = NetPulseRoute.Usage,
        label          = "Usage",
        selectedIcon   = Icons.Rounded.DataUsage,
        unselectedIcon = Icons.Outlined.DataUsage,
    ),
    Settings(
        route          = NetPulseRoute.Settings,
        label          = "Settings",
        selectedIcon   = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
}

private const val TRANSITION_MS = 200

/**
 * Root scaffold hosting the bottom bar and [NavHost].
 *
 * Onboarding is shown as the start destination when [isOnboardingCompleted] is `false`.
 * The bottom navigation bar is hidden on the Onboarding route.
 */
@Composable
fun NetPulseAppScaffold(
    isOnboardingCompleted: Boolean,
    modifier: Modifier = Modifier,
    onOnboardingComplete: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    // Keep the graph's startDestination stable across the onboarding -> home transition
    // so NavHost does not rebuild the NavGraph when onOnboardingComplete() toggles state.
    val startDestination = remember {
        if (isOnboardingCompleted) NetPulseRoute.Home else NetPulseRoute.Onboarding
    }

    Scaffold(
        modifier       = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar      = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter   = fadeIn(animationSpec = tween(TRANSITION_MS)),
                exit    = fadeOut(animationSpec = tween(TRANSITION_MS)),
            ) {
                NetPulseBottomBar(
                    currentRoute = currentDestination?.route,
                    onNavigate   = { destination ->
                        navController.navigate(destination.route) {
                            popUpTo(NetPulseRoute.Home) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController    = navController,
            startDestination = startDestination,
            modifier         = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition  = { fadeIn(animationSpec = tween(TRANSITION_MS)) },
            exitTransition   = { fadeOut(animationSpec = tween(TRANSITION_MS)) },
        ) {
            composable(NetPulseRoute.Onboarding) {
                OnboardingScreen(
                    onComplete = {
                        onOnboardingComplete()
                        navController.navigate(NetPulseRoute.Home) {
                            popUpTo(NetPulseRoute.Onboarding) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(NetPulseRoute.Home) {
                HomeScreen()
            }

            composable(NetPulseRoute.Usage) {
                UsageScreen()
            }

            composable(NetPulseRoute.Settings) {
                SettingsScreen()
            }
        }
    }
}

@Composable
private fun NetPulseBottomBar(
    currentRoute: String?,
    onNavigate: (TopLevelDestination) -> Unit,
) {
    Column {
        HorizontalDivider(
            thickness = 0.5.dp,
            color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentRoute == destination.route
                NavigationBarItem(
                    selected = selected,
                    onClick  = { onNavigate(destination) },
                    icon     = {
                        Icon(
                            imageVector        = if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = destination.label,
                        )
                    },
                    label    = {
                        Text(
                            text  = destination.label,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                )
            }
        }
    }
}
