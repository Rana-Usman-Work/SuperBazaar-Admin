package com.superbazaar.admin.ui.screens.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.superbazaar.admin.ui.theme.DeepPurple
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.viewmodel.OrderMonitorViewModel
import com.superbazaar.admin.ui.components.StandardBackHeader
import com.superbazaar.admin.ui.components.AuraOrderIntelDialog
import com.superbazaar.admin.ui.theme.AuraLogo
import kotlinx.coroutines.flow.collectLatest
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun OrderMonitorScreen(
    viewModel: OrderMonitorViewModel = hiltViewModel(),
    onNavigateToDashboard: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToStats: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToOrderDetail: (String) -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAuraModal by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (showAuraModal) {
        AuraOrderIntelDialog(insight = state.aiInsight) { showAuraModal = false }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color(0xFFF9F9FB),
        topBar = {
            StandardBackHeader(
                title = "Marketplace Feed",
                onBack = onNavigateToDashboard,
                onNotificationClick = onNavigateToNotifications
            )
        },
        bottomBar = {
            BottomNavigationBar(onNavigateToDashboard, onNavigateToStores, onNavigateToStats)
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE0E0E0))
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Search, null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (state.searchQuery.isEmpty()) Text("Track orders or shops", color = Color.LightGray, fontSize = 14.sp)
                                androidx.compose.foundation.text.BasicTextField(
                                    value = state.searchQuery,
                                    onValueChange = { viewModel.onSearchQueryChange(it) },
                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = Color.Black),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    
                    Box {
                        Surface(
                            onClick = { showFilterMenu = true },
                            modifier = Modifier.size(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = VibrantPurple,
                            shadowElevation = 2.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.FilterList, null, tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                        }
                        
                        DropdownMenu(
                            expanded = showFilterMenu,
                            onDismissRequest = { showFilterMenu = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            listOf("All", "Pending", "Processing", "Shipped", "Delivered", "Cancelled", "Refunded").forEach { status ->
                                DropdownMenuItem(
                                    text = { Text(status, fontWeight = FontWeight.Medium) },
                                    onClick = { 
                                        viewModel.setStatusFilter(status)
                                        showFilterMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    onClick = { showAuraModal = true },
                    color = Color(0xFFF6EFFF),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(22.dp)) { AuraLogo() }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Aura: ${state.aiInsight}", 
                            color = DeepPurple, 
                            fontSize = 13.sp, 
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(CircleShape), color = VibrantPurple) }
            } else if (state.filteredOrders.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillParentMaxSize().padding(bottom = 100.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            modifier = Modifier.size(120.dp),
                            shape = CircleShape,
                            color = Color(0xFFF0F0F5)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Inbox, null, modifier = Modifier.size(48.dp), tint = Color.LightGray)
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        Text("Quiet Marketplace", fontWeight = FontWeight.Black, fontSize = 22.sp, color = Color.Black)
                        Text(
                            "No transactions found in this feed. Aura is monitoring for new signals.", 
                            color = Color.Gray, 
                            fontSize = 14.sp, 
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 40.dp)
                        )
                    }
                }
            }

            items(state.filteredOrders) { order ->
                SiliconValleyOrderCard(
                    storeName = order.storeName,
                    orderNumber = order.orderNumber,
                    orderId = order.id,
                    productImageUrl = order.itemImages.firstOrNull(),
                    itemCount = order.itemCount,
                    totalPrice = order.totalPrice,
                    status = order.status,
                    onActionClick = { onNavigateToOrderDetail(order.id) }
                )
            }
            
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

private fun formatOrderTimestamp(ts: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - ts
    return if (diff < 24 * 60 * 60 * 1000) {
        "Today, " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(ts))
    } else if (diff < 48 * 24 * 60 * 60 * 1000) {
        "Yesterday"
    } else {
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(ts))
    }
}

@Composable
fun SiliconValleyOrderCard(
    storeName: String,
    orderNumber: String,
    orderId: String,
    productImageUrl: String?,
    itemCount: Int,
    totalPrice: Double,
    status: String,
    onActionClick: () -> Unit
) {
    val statusColor = when (status.uppercase()) {
        "PROCESSING", "PENDING" -> Color(0xFFEF6C00)
        "SHIPPED" -> Color(0xFF1976D2)
        "DELIVERED" -> Color(0xFF2E7D32)
        "CANCELLED", "REFUNDED" -> Color(0xFFD32F2F)
        else -> Color.Gray
    }

    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onActionClick() },
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.2f)),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Product/Store Thumbnail
            Surface(
                modifier = Modifier.size(64.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF9F9FB)
            ) {
                if (!productImageUrl.isNullOrBlank()) {
                    AsyncImage(model = productImageUrl, contentDescription = null, contentScale = ContentScale.Crop)
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Text(storeName.take(1).uppercase(), fontWeight = FontWeight.ExtraBold, color = VibrantPurple, fontSize = 24.sp)
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${orderNumber.ifEmpty { orderId.takeLast(8).uppercase() }}", 
                        fontWeight = FontWeight.Black, 
                        fontSize = 14.sp, 
                        color = Color.Black
                    )
                    
                    Surface(
                        color = statusColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = status.uppercase(), 
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            color = statusColor, 
                            fontSize = 8.sp, 
                            fontWeight = FontWeight.Black, 
                            letterSpacing = 0.5.sp
                        )
                    }
                }
                
                Text(
                    text = storeName, 
                    fontWeight = FontWeight.Bold, 
                    fontSize = 13.sp, 
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(6.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Rs ${String.format(Locale.US, "%,.0f", totalPrice)}", 
                        color = VibrantPurple, 
                        fontSize = 16.sp, 
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "• $itemCount item${if (itemCount > 1) "s" else ""}", 
                        color = Color.LightGray, 
                        fontSize = 12.sp, 
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.LightGray,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun BottomNavigationBar(onNavigateToDashboard: () -> Unit, onNavigateToStores: () -> Unit, onNavigateToStats: () -> Unit) {
    val items = listOf("Dashboard" to Icons.Default.GridView, "Stores" to Icons.Default.Storefront, "Orders" to Icons.Default.ShoppingCart, "Stats" to Icons.Default.Leaderboard)
    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp, modifier = Modifier.shadow(24.dp, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))) {
        items.forEachIndexed { index, (label, icon) ->
            NavigationBarItem(
                icon = { Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(24.dp)) }, 
                label = { Text(text = label, fontSize = 11.sp, fontWeight = if (index == 2) FontWeight.Bold else FontWeight.Medium) }, 
                selected = index == 2, 
                onClick = { when (index) { 0 -> onNavigateToDashboard(); 1 -> onNavigateToStores(); 3 -> onNavigateToStats() } }, 
                colors = NavigationBarItemDefaults.colors(selectedIconColor = VibrantPurple, selectedTextColor = VibrantPurple, indicatorColor = Color.Transparent, unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray)
            )
        }
    }
}
