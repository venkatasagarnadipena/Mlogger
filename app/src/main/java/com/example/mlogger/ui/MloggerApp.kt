package com.example.mlogger.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.mlogger.MloggerApplication
import com.example.mlogger.ui.theme.MloggerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MloggerApp() {
    MloggerTheme {
        val context = LocalContext.current
        val repository = (context.applicationContext as MloggerApplication).repository
        val viewModel: FinanceViewModel = viewModel(factory = FinanceViewModelFactory(repository))
        
        val navController = rememberNavController()
        val items = listOf("Overview", "Log", "Invest", "Yearly", "Settings")
        val routes = listOf("Dashboard", "Daily Log", "Investments", "Yearly Overview", "Settings")
        var selectedItem by remember { mutableIntStateOf(0) }

        Scaffold(
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    items.forEachIndexed { index, item ->
                        NavigationBarItem(
                            icon = {
                                when (item) {
                                    "Overview" -> Icon(Icons.Filled.Home, contentDescription = item)
                                    "Log" -> Icon(Icons.AutoMirrored.Filled.List, contentDescription = item)
                                    "Invest" -> Icon(Icons.Filled.Star, contentDescription = item)
                                    "Yearly" -> Icon(Icons.Filled.Info, contentDescription = item)
                                    "Settings" -> Icon(Icons.Filled.Settings, contentDescription = item)
                                    else -> Icon(Icons.Filled.Home, contentDescription = item)
                                }
                            },
                            label = { Text(item, style = MaterialTheme.typography.labelSmall) },
                            selected = selectedItem == index,
                            onClick = {
                                selectedItem = index
                                navController.navigate(routes[index]) {
                                    popUpTo(navController.graph.startDestinationId)
                                    launchSingleTop = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            NavHost(navController, startDestination = "Dashboard", Modifier.padding(innerPadding)) {
                composable("Dashboard") { DashboardScreen(viewModel) }
                composable("Daily Log") { DailyLogScreen(viewModel) }
                composable("Investments") { InvestmentScreen(viewModel) }
                composable("Yearly Overview") { YearlyOverviewScreen(viewModel) }
                composable("Settings") { SettingsScreen(viewModel) }
            }
        }
    }
}
