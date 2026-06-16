package com.superbazaar.admin.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.superbazaar.admin.data.model.StoreRequest
import com.superbazaar.admin.ui.components.EditableProfilePicture
import com.superbazaar.admin.ui.theme.AuraLogo
import com.superbazaar.admin.ui.theme.DeepPurple
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.viewmodel.DashboardViewModel
import com.superbazaar.admin.viewmodel.DashboardOrderSummary
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = hiltViewModel(),
    onNavigateToOrders: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToStats: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToVerifiedStores: () -> Unit,
    onNavigateToCategoryManager: () -> Unit,
    onNavigateToAura: () -> Unit,
    onNavigateToOrderDetail: (String) -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    
    var showInsightsDialog by remember { mutableStateOf(false) }
    var selectedStoreForDetails by remember { mutableStateOf<StoreRequest?>(null) } 

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (selectedStoreForDetails != null) {
        StoreDetailDialog(
            request = selectedStoreForDetails!!,
            onDismiss = { selectedStoreForDetails = null },
            onApprove = { 
                viewModel.approveStore(selectedStoreForDetails!!)
                selectedStoreForDetails = null
            },
            onReject = { 
                viewModel.rejectStore(selectedStoreForDetails!!)
                selectedStoreForDetails = null
            },
            primaryPurple = VibrantPurple,
            isProcessing = state.processingIds.contains(selectedStoreForDetails!!.firestoreId)
        )
    }

    if (showInsightsDialog) {
        AlertDialog(
            onDismissRequest = { showInsightsDialog = false },
            icon = { AuraLogo(modifier = Modifier.size(48.dp)) },
            title = { Text("Aura Live Insights", fontWeight = FontWeight.Bold, color = DeepPurple) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Top live metrics currently operating in the ecosystem:", fontSize = 13.sp, color = Color.Gray)
                    InsightRow(1, "KYC Queue", "${state.pendingRequestsCount} stores awaiting your approval.")
                    InsightRow(2, "Active Market", "${state.totalStoresCount} verified storefronts actively selling.")
                    InsightRow(3, "Consumer Base", "${state.totalUsersCount} registered users on the platform.")
                    val activeOrders = state.recentOrders.count { it.status.lowercase() in listOf("processing", "confirmed", "shipped", "packed", "placed") }
                    InsightRow(4, "Fulfillment", "$activeOrders orders are currently being processed.")
                    val health = if (state.pendingRequestsCount > 10) "High Load" else "Optimal Performance"
                    InsightRow(5, "System Health", health)
                }
            },
            confirmButton = {
                Button(onClick = { showInsightsDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = VibrantPurple)) { 
                    Text("Close Insights") 
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color(0xFFF8F9FE), 
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToAura,
                containerColor = Color.White,
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
                modifier = Modifier.size(64.dp).padding(4.dp)
            ) {
                AuraLogo(modifier = Modifier.size(36.dp))
            }
        },
        bottomBar = {
            ScreenshotBottomNav(onNavigateToStores, onNavigateToOrders, onNavigateToStats)
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                ScreenshotHeader(
                    profileImageUrl = state.profileImageUrl,
                    isProfileLoading = state.isProfileLoading,
                    hasUnread = state.hasUnreadNotifications,
                    onProfileImageSelected = { viewModel.onProfileImageSelected(it) },
                    onNotificationClick = onNavigateToNotifications,
                    onNavigateToCategoryManager = onNavigateToCategoryManager,
                    onLogout = onLogout
                )
            }

            item {
                Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                    Surface(
                        onClick = { showInsightsDialog = true },
                        color = Color(0xFFF3E5F5),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            AuraLogo(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (state.pendingRequestsCount > 0) "Aura: ${state.pendingRequestsCount} stores await KYC approval. Tap for insights." else "Aura: Ecosystem stable. Tap for insights.",
                                color = DeepPurple, fontSize = 13.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            
            // STATS ROW: Cleaned up to just 2 cards
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item { ScreenshotStatCard("Total Consumers", state.totalUsersCount.toString(), Icons.Default.People, state.usersGrowthPercent, Color(0xFF4CAF50)) }
                    item { 
                        ScreenshotStatCard(
                            title = "Verified Storefronts", 
                            value = state.totalStoresCount.toString(), 
                            icon = Icons.Default.Storefront, 
                            growth = state.storesGrowthPercent, 
                            growthColor = VibrantPurple,
                            onClick = onNavigateToVerifiedStores
                        ) 
                    }
                    item { ScreenshotStatCard("Total Products", state.totalProductsCount.toString(), Icons.Default.Inventory2, null, Color(0xFFFFA000)) }
                }
            }
            
            // RECENT STORE ACTIVITY
            item {
                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    SectionTitleRow("Store Approvals", onSeeAllClick = onNavigateToStores)
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    if (state.isLoading) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = VibrantPurple) }
                    } else if (state.recentStoreActivity.isEmpty()) {
                        EmptyStateCard("No pending or recent store activity.")
                    } else {
                        Surface(
                            shape = RoundedCornerShape(24.dp), color = Color.White,
                            modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(24.dp), spotColor = Color.LightGray)
                        ) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                state.recentStoreActivity.forEachIndexed { index, request ->
                                    DashboardActivityCard(
                                        request = request, 
                                        onCardClick = { selectedStoreForDetails = request },
                                        onApprove = { viewModel.approveStore(request) },
                                        onReject = { viewModel.rejectStore(request) },
                                        primaryPurple = VibrantPurple,
                                        isProcessing = state.processingIds.contains(request.firestoreId)
                                    )
                                    if (index < state.recentStoreActivity.size - 1) {
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = Color(0xFFF5F5F5))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            // RECENT ORDERS
            item {
                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    SectionTitleRow("Recent Orders", onSeeAllClick = onNavigateToOrders)
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    if (state.isLoading) {
                        // Wait for load
                    } else if (state.recentOrders.isEmpty()) {
                        EmptyStateCard("No recent orders placed.")
                    } else {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(24.dp), spotColor = Color.LightGray)
                        ) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                val top5Orders = state.recentOrders.take(5)
                                top5Orders.forEachIndexed { index, order ->
                                    ScreenshotOrderRow(
                                        order = order,
                                        onClick = { onNavigateToOrderDetail(order.id) }
                                    )
                                    if (index < top5Orders.size - 1) {
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = Color(0xFFF5F5F5))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

// ---------------------------------------------------------------------------
// COMPONENTS
// ---------------------------------------------------------------------------

fun formatTimeAgo(timestamp: Long): String {
    if (timestamp == 0L) return "Just now"
    val diff = System.currentTimeMillis() - timestamp
    val minutes = diff / (60 * 1000)
    val hours = diff / (60 * 60 * 1000)
    val days = diff / (24 * 60 * 60 * 1000)
    
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        else -> "${days}d ago"
    }
}

@Composable
fun DashboardActivityCard(
    request: StoreRequest, 
    onCardClick: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    primaryPurple: Color,
    isProcessing: Boolean
) {
    val status = request.getSafeStatus()
    val statusColor = when (status) {
        "approved" -> Color(0xFF4CAF50)
        "rejected" -> Color.Red
        else -> Color(0xFFFF9800)
    }
    val timeAgo = formatTimeAgo(request.getSafeTimestamp())

    Column(modifier = Modifier.fillMaxWidth().clickable { onCardClick() }.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(48.dp).background(Color(0xFF2E4D4D), RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)), 
                contentAlignment = Alignment.Center
            ) {
                if (request.logoUrl.isNotEmpty()) {
                    AsyncImage(model = request.logoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(request.getSafeStoreName().take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(request.getSafeStoreName(), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF1A1A1A), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Submitted $timeAgo • ${request.getSafeCategory()}", color = Color.Gray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            
            // Only show the status pill if it is NOT pending. If it's pending, we show the big buttons instead.
            if (status != "pending") {
                Surface(color = statusColor.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
                    Text(status.uppercase(), color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }
        
        // CONDITIONAL BUTTONS: Only show Approve/Reject buttons if the status is still Pending
        if (status == "pending") {
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onReject, modifier = Modifier.weight(1f).height(44.dp), enabled = !isProcessing,
                    shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEEEEEE)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Gray)
                ) { Text("Reject", fontWeight = FontWeight.Bold) }
                
                Button(
                    onClick = onApprove, modifier = Modifier.weight(1f).height(44.dp), enabled = !isProcessing,
                    shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = primaryPurple)
                ) { Text("Approve", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun EmptyStateCard(message: String) {
    Surface(
        shape = RoundedCornerShape(24.dp), color = Color.White,
        modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(24.dp), spotColor = Color.LightGray)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
            Text(text = message, color = Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun StoreDetailDialog(request: StoreRequest, onDismiss: () -> Unit, onApprove: () -> Unit, onReject: () -> Unit, primaryPurple: Color, isProcessing: Boolean = false) {
    val status = request.getSafeStatus()
    val statusColor = when (status) {
        "approved" -> Color(0xFF4CAF50)
        "rejected" -> Color.Red
        else -> Color(0xFFFF9800)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.85f).clip(RoundedCornerShape(24.dp)), color = Color.White) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxWidth().height(180.dp).background(Color(0xFF2E4D4D))) {
                    if (request.logoUrl.isNotEmpty()) {
                        AsyncImage(model = request.logoUrl, contentDescription = "Store Logo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = Color.White, modifier = Modifier.size(64.dp))
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Title and Colored Status Badge
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(text = request.getSafeStoreName(), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1A1A1A), modifier = Modifier.weight(1f))
                        Surface(color = statusColor.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
                            Text(status.uppercase(), color = statusColor, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }
                    
                    Text(text = request.description.ifEmpty { "No description provided." }, fontSize = 14.sp, color = Color.Gray, lineHeight = 20.sp)
                    HorizontalDivider(color = Color(0xFFEEEEEE))
                    Text("KYC Verification Details", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = DeepPurple)
                    DetailRow("Vendor Name", request.getSafeVendorName())
                    DetailRow("Category", request.getSafeCategory())
                    DetailRow("Email", request.getSafeVendorEmail())
                    DetailRow("Phone", request.phoneNumber.ifEmpty { "Not Provided" })
                    DetailRow("Address", request.businessAddress.ifEmpty { "Not Provided" })
                    DetailRow("NTN Number", request.ntn.ifEmpty { "Not Provided" })
                    
                    Surface(color = Color(0xFFE8F5E9), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Registration Fee", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("PKR ${request.registrationFeePaid} via ${request.paymentGateway.ifEmpty { "N/A" }}", fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E7D32), fontSize = 16.sp)
                        }
                    }
                }

                // Show buttons at the bottom ONLY if pending
                if (status == "pending") {
                    Surface(shadowElevation = 16.dp, color = Color.White) {
                        Row(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            OutlinedButton(
                                onClick = onReject, modifier = Modifier.weight(1f).height(56.dp), enabled = !isProcessing,
                                shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.Red.copy(alpha = 0.5f))
                            ) { Text("Reject Store", color = Color.Red, fontWeight = FontWeight.Bold) }
                            
                            Button(
                                onClick = onApprove, modifier = Modifier.weight(1f).height(56.dp), enabled = !isProcessing,
                                shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = VibrantPurple)
                            ) { Text("Approve KYC", color = Color.White, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Column {
        Text(text = label, fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, fontSize = 14.sp, color = Color(0xFF1A1A1A), fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ScreenshotHeader(
    profileImageUrl: String?,
    isProfileLoading: Boolean,
    hasUnread: Boolean,
    onProfileImageSelected: (android.net.Uri) -> Unit,
    onNotificationClick: () -> Unit,
    onNavigateToCategoryManager: () -> Unit,
    onLogout: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text("Welcome back,", fontSize = 12.sp, color = Color.Gray)
            Text("Admin Dashboard", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1A1A1A))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconButton(onClick = onNotificationClick) {
                    Icon(Icons.Default.Notifications, contentDescription = "Alerts", tint = Color.Gray, modifier = Modifier.size(24.dp))
                }
                if (hasUnread) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = (-8).dp, y = 8.dp)
                            .background(Color.Red, CircleShape)
                            .border(1.5.dp, Color(0xFFF8F9FE), CircleShape)
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            EditableProfilePicture(
                imageUrl = profileImageUrl, isLoading = isProfileLoading,
                onImageSelected = onProfileImageSelected,
                onNavigateToCategoryManager = onNavigateToCategoryManager,
                onLogout = onLogout, size = 44.dp
            )
        }
    }
}

@Composable
fun ScreenshotStatCard(title: String, value: String, icon: ImageVector, growth: String? = null, growthColor: Color? = null, onClick: () -> Unit = {}) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp), color = Color.White,
        modifier = Modifier.width(160.dp).shadow(2.dp, RoundedCornerShape(24.dp), spotColor = Color.LightGray)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = Color(0xFFF3E5F5), modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = VibrantPurple, modifier = Modifier.size(20.dp)) }
                }
                if (growth != null && growthColor != null) {
                    val displayGrowth = if (growth.startsWith("+")) growth else "+$growth"
                    Surface(shape = RoundedCornerShape(12.dp), color = growthColor.copy(alpha = 0.1f)) {
                        Text(displayGrowth, color = growthColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(title, color = Color.Gray, fontSize = 12.sp)
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1A1A1A))
        }
    }
}

@Composable
fun SectionTitleRow(title: String, onSeeAllClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1A1A1A))
        Text("See All", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = VibrantPurple, modifier = Modifier.clickable { onSeeAllClick() })
    }
}

@Composable
fun ScreenshotOrderRow(order: DashboardOrderSummary, onClick: () -> Unit) {
    val status = order.status.lowercase()
    val statusColor = when (status) {
        "delivered" -> Color(0xFF2E7D32)
        "cancelled", "refunded" -> Color(0xFFD32F2F)
        "shipped" -> Color(0xFF1976D2)
        "processing", "pending" -> Color(0xFFEF6C00)
        else -> Color.Gray
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        color = Color.White
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // High-Fidelity Thumbnail
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF9F9FB)
            ) {
                if (!order.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = order.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(24.dp)
                        )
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
                        text = "#${order.id.takeLast(8).uppercase()}",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = Color.Black
                    )
                    
                    Surface(
                        color = statusColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = order.status.uppercase(),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            color = statusColor,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                Text(
                    text = order.customerName,
                    fontSize = 12.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Rs ${String.format(Locale.US, "%,.0f", order.price)}",
                    fontWeight = FontWeight.ExtraBold,
                    color = VibrantPurple,
                    fontSize = 15.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.LightGray,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun InsightRow(number: Int, title: String, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(color = VibrantPurple, shape = CircleShape, modifier = Modifier.size(24.dp)) {
            Box(contentAlignment = Alignment.Center) { Text(number.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black)
            Text(detail, fontSize = 12.sp, color = Color.DarkGray)
        }
    }
}

@Composable
fun ScreenshotBottomNav(onNavigateToStores: () -> Unit, onNavigateToOrders: () -> Unit, onNavigateToStats: () -> Unit) {
    NavigationBar(
        containerColor = Color.White, tonalElevation = 0.dp,
        modifier = Modifier.shadow(16.dp).background(Color.White)
    ) {
        NavigationBarItem(
            icon = { Icon(Icons.Default.GridView, null, modifier = Modifier.size(24.dp)) },
            label = { Text("Home", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
            selected = true, onClick = { },
            colors = NavigationBarItemDefaults.colors(selectedIconColor = VibrantPurple, selectedTextColor = VibrantPurple, indicatorColor = Color.Transparent)
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.Storefront, null, modifier = Modifier.size(24.dp)) },
            label = { Text("Stores", fontSize = 10.sp) },
            selected = false, onClick = onNavigateToStores,
            colors = NavigationBarItemDefaults.colors(unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray)
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.ShoppingCart, null, modifier = Modifier.size(24.dp)) },
            label = { Text("Orders", fontSize = 10.sp) },
            selected = false, onClick = onNavigateToOrders,
            colors = NavigationBarItemDefaults.colors(unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray)
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.Leaderboard, null, modifier = Modifier.size(24.dp)) },
            label = { Text("Stats", fontSize = 10.sp) },
            selected = false, onClick = onNavigateToStats,
            colors = NavigationBarItemDefaults.colors(unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray)
        )
    }
}
