package com.budgettracker.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.budgettracker.app.data.Repository

sealed class Screen(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val navRoute: String = route) {
    object Dashboard : Screen("dashboard", "Home", Icons.Filled.Home)
    object Summary : Screen("summary", "Summary", Icons.Filled.BarChart)
    // Optional query arg so Dashboard can deep-link straight into a single category's
    // transactions; navRoute is the plain path used for an unfiltered tab click.
    object Transactions : Screen("transactions?category={category}", "History", Icons.Filled.List, navRoute = "transactions")
    object AppWise : Screen("appwise", "Apps", Icons.Filled.Apps)
    object Cashback : Screen("cashback", "Cashback", Icons.Filled.CardGiftcard)
    object Budgets : Screen("budgets", "Budget", Icons.Filled.AccountBalanceWallet)
    // Not in the bottom nav — reached via the gear icon in the top bar (or from within
    // Settings/Dashboard), since these are settings/management areas rather than daily-use tabs.
    object Settings : Screen("settings", "Settings", Icons.Filled.Settings)
    object SavingsGoals : Screen("savings_goals", "Savings Goals", Icons.Filled.Settings)
    object CategoryRules : Screen("category_rules", "Categorization Rules", Icons.Filled.Settings)
    object ScamAlerts : Screen("scam_alerts", "Scam Alerts", Icons.Filled.Settings)
    object RecurringPayments : Screen("recurring_payments", "Recurring Payments", Icons.Filled.Settings)
    object VendorAliases : Screen("vendor_aliases", "Renamed Vendors", Icons.Filled.Settings)
    object Bin : Screen("bin", "Bin", Icons.Filled.Delete)
}

/** Cashback lives on the Dashboard as its own tappable section now, not a bottom tab — with
 * only 5 remaining items the bar has room to breathe instead of feeling cramped. */
private val bottomNavItems = listOf(
    Screen.Dashboard, Screen.Summary, Screen.Transactions, Screen.AppWise, Screen.Budgets
)

private val subScreenTitles = mapOf(
    Screen.Settings.route to "Settings",
    Screen.SavingsGoals.route to "Savings Goals",
    Screen.CategoryRules.route to "Categorization Rules",
    Screen.ScamAlerts.route to "Scam Alerts",
    Screen.RecurringPayments.route to "Recurring Payments",
    Screen.VendorAliases.route to "Renamed Vendors",
    Screen.Cashback.route to "Cashback",
    Screen.Bin.route to "Bin"
)

fun transactionsRoute(category: String? = null): String =
    if (category.isNullOrBlank()) "transactions" else "transactions?category=${Uri.encode(category)}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetTrackerNavHost(repo: Repository) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val onSubScreen = currentRoute in subScreenTitles
    val snackbarHostState = remember { SnackbarHostState() }

    CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(subScreenTitles[currentRoute] ?: "Budget Tracker") },
                    navigationIcon = {
                        if (onSubScreen) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        if (!onSubScreen) {
                            IconButton(onClick = { navController.navigate(Screen.Settings.route) }) {
                                Icon(Icons.Filled.Settings, contentDescription = "Settings")
                            }
                        }
                    }
                )
            },
            bottomBar = { BottomNav(navController) },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = Screen.Dashboard.route,
                modifier = androidx.compose.ui.Modifier.padding(padding)
            ) {
                composable(Screen.Dashboard.route) {
                    DashboardScreen(
                        repo,
                        onOpenScamAlerts = { navController.navigate(Screen.ScamAlerts.route) },
                        onOpenTransactions = { navController.navigate(transactionsRoute()) },
                        onOpenCategory = { category -> navController.navigate(transactionsRoute(category)) },
                        onOpenCashback = { navController.navigate(Screen.Cashback.route) }
                    )
                }
                composable(Screen.Summary.route) { SummaryScreen(repo) }
                composable(
                    Screen.Transactions.route,
                    arguments = listOf(navArgument("category") { type = NavType.StringType; nullable = true; defaultValue = null })
                ) { entry ->
                    TransactionsScreen(
                        repo,
                        initialCategoryFilter = entry.arguments?.getString("category"),
                        onOpenBin = { navController.navigate(Screen.Bin.route) }
                    )
                }
                composable(Screen.AppWise.route) { AppWiseScreen(repo) }
                composable(Screen.Cashback.route) { CashbackScreen(repo) }
                composable(Screen.Budgets.route) { BudgetSetupScreen(repo) }
                composable(Screen.Settings.route) { SettingsScreen(repo, navController) }
                composable(Screen.SavingsGoals.route) { SavingsGoalsScreen(repo) }
                composable(Screen.CategoryRules.route) { CategoryRulesScreen() }
                composable(Screen.ScamAlerts.route) { ScamAlertsScreen(repo) }
                composable(Screen.RecurringPayments.route) { RecurringPaymentsScreen(repo) }
                composable(Screen.VendorAliases.route) { VendorAliasesScreen() }
                composable(Screen.Bin.route) { BinScreen(repo) }
            }
        }
    }
}

@Composable
private fun BottomNav(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    NavigationBar {
        bottomNavItems.forEach { screen ->
            NavigationBarItem(
                selected = currentRoute == screen.route,
                onClick = {
                    // Deliberately clears the ENTIRE back stack (inclusive = true) rather than
                    // the usual "popUpTo start destination" tab-switch pattern. That pattern is
                    // what caused the real bug: navigating to a sub-screen like Settings is a
                    // simple push with no saveState bookkeeping, so popping only "up to" the
                    // start destination could leave it stranded on the stack, requiring an
                    // explicit back-press to actually leave. A full clear guarantees tapping
                    // any bottom tab always lands cleanly on that tab, no matter what screen
                    // you're coming from.
                    navController.navigate(screen.navRoute) {
                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                icon = { Icon(screen.icon, contentDescription = screen.label) },
                label = {
                    Text(
                        screen.label,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            )
        }
    }
}
