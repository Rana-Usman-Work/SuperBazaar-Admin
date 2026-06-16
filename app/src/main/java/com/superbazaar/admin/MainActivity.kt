package com.superbazaar.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.superbazaar.admin.ui.screens.login.AdminLoginScreen
import com.superbazaar.admin.ui.screens.splash.SplashScreen
import com.superbazaar.admin.ui.screens.dashboard.DashboardScreen
import com.superbazaar.admin.ui.screens.monitor.OrderMonitorScreen
import com.superbazaar.admin.ui.screens.monitor.AdminOrderDetailScreen
import com.superbazaar.admin.ui.screens.stores.StoreManagementScreen
import com.superbazaar.admin.ui.screens.stores.VerifiedStoresScreen
import com.superbazaar.admin.ui.screens.stores.VendorItemsScreen
import com.superbazaar.admin.ui.screens.stats.AnalyticsScreen
import com.superbazaar.admin.ui.screens.stats.CategoryManagerScreen
import com.superbazaar.admin.ui.screens.notifications.NotificationScreen
import com.superbazaar.admin.ui.screens.chat.AdminChatScreen
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()

                    NavHost(navController = navController, startDestination = "splash") {
                        composable("splash") {
                            SplashScreen(
                                onNavigateToHome = {
                                    navController.navigate("dashboard") {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                },
                                onNavigateToLogin = {
                                    navController.navigate("login") {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("login") {
                            AdminLoginScreen(onNavigateToDashboard = {
                                navController.navigate("dashboard") {
                                    popUpTo("login") { inclusive = true }
                                }
                            })
                        }
                        composable("dashboard") {
                            DashboardScreen(
                                onNavigateToOrders = { navController.navigate("monitor") },
                                onNavigateToStores = { navController.navigate("stores") },
                                onNavigateToStats = { navController.navigate("stats") },
                                onNavigateToNotifications = { navController.navigate("notifications") },
                                onNavigateToVerifiedStores = { navController.navigate("verified_stores") },
                                onNavigateToCategoryManager = { navController.navigate("category_manager") },
                                onNavigateToAura = { navController.navigate("aura") },
                                onNavigateToOrderDetail = { orderId -> navController.navigate("order_detail/$orderId") },
                                onLogout = {
                                    navController.navigate("login") {
                                        popUpTo("dashboard") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("category_manager") {
                            CategoryManagerScreen(
                                onBack = { navController.popBackStack() },
                                onNavigateToNotifications = { navController.navigate("notifications") }
                            )
                        }
                        composable("verified_stores") {
                            VerifiedStoresScreen(
                                onBack = { navController.popBackStack() },
                                onNavigateToNotifications = { navController.navigate("notifications") },
                                onNavigateToVendorItems = { vendorId, vendorName ->
                                    navController.navigate("vendor_items/$vendorId/$vendorName")
                                }
                            )
                        }
                        composable("vendor_items/{vendorId}/{vendorName}") { backStackEntry ->
                            val vendorId = backStackEntry.arguments?.getString("vendorId") ?: ""
                            val vendorName = backStackEntry.arguments?.getString("vendorName") ?: ""
                            VendorItemsScreen(
                                vendorId = vendorId,
                                vendorName = vendorName,
                                onBack = { navController.popBackStack() },
                                onNavigateToNotifications = { navController.navigate("notifications") }
                            )
                        }
                        composable("monitor") {
                            OrderMonitorScreen(
                                onNavigateToDashboard = { navController.popBackStack() },
                                onNavigateToStores = { 
                                    navController.navigate("stores") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToStats = { 
                                    navController.navigate("stats") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToNotifications = { navController.navigate("notifications") },
                                onNavigateToOrderDetail = { orderId ->
                                    navController.navigate("order_detail/$orderId")
                                },
                                onLogout = {
                                    navController.navigate("login") {
                                        popUpTo("dashboard") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("order_detail/{orderId}") { backStackEntry ->
                            val orderId = backStackEntry.arguments?.getString("orderId") ?: ""
                            AdminOrderDetailScreen(
                                orderId = orderId,
                                onBack = { navController.popBackStack() },
                                onNavigateToNotifications = { navController.navigate("notifications") }
                            )
                        }
                        composable("stores") {
                            StoreManagementScreen(
                                onNavigateToDashboard = { navController.popBackStack() },
                                onNavigateToOrders = { 
                                    navController.navigate("monitor") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToStats = { 
                                    navController.navigate("stats") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToNotifications = { navController.navigate("notifications") },
                                onLogout = {
                                    navController.navigate("login") {
                                        popUpTo("dashboard") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("stats") {
                            AnalyticsScreen(
                                onNavigateToDashboard = { navController.popBackStack() },
                                onNavigateToStores = { 
                                    navController.navigate("stores") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToOrders = { 
                                    navController.navigate("monitor") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToNotifications = { navController.navigate("notifications") },
                                onLogout = {
                                    navController.navigate("login") {
                                        popUpTo("dashboard") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("notifications") {
                            NotificationScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateToDashboard = { navController.popBackStack("dashboard", inclusive = false) },
                                onNavigateToStores = { navController.navigate("stores") },
                                onNavigateToOrders = { navController.navigate("monitor") },
                                onNavigateToStats = { navController.navigate("stats") },
                                onLogout = {
                                    navController.navigate("login") {
                                        popUpTo("dashboard") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("aura") {
                            AdminChatScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
