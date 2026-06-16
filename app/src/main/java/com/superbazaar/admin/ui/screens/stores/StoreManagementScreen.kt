package com.superbazaar.admin.ui.screens.stores

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.superbazaar.admin.ui.components.StandardBackHeader
import com.superbazaar.admin.data.model.StoreRequest
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.ui.theme.DeepPurple
import com.superbazaar.admin.ui.theme.AuraLogo
import com.superbazaar.admin.viewmodel.StoreManagementViewModel
import kotlinx.coroutines.flow.collectLatest

enum class StoreFilter { All, Pending, Approved, Rejected }

@Composable
fun StoreManagementScreen(
    viewModel: StoreManagementViewModel = hiltViewModel(),
    onNavigateToDashboard: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToStats: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val backgroundColor = Color(0xFFFBFBFB)
    val lightPurple = Color(0xFFF3E5F5)
    
    var selectedFilter by remember { mutableStateOf(StoreFilter.Pending) }
    var selectedStoreForDetails by remember { mutableStateOf<StoreRequest?>(null) }
    var showAuraInsight by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (showAuraInsight) {
        AlertDialog(
            onDismissRequest = { showAuraInsight = false },
            icon = { AuraLogo(modifier = Modifier.size(48.dp)) },
            title = { Text("Aura KYC Insight", fontWeight = FontWeight.Bold, color = DeepPurple) },
            text = {
                Text(
                    "You have ${state.pendingRequests.size} store(s) waiting for verification.\n\n" +
                    "Always check the NTN number and ensure the Business Address matches local records before approving to prevent fraud.",
                    fontSize = 14.sp, color = Color.DarkGray
                )
            },
            confirmButton = {
                Button(onClick = { showAuraInsight = false }, colors = ButtonDefaults.buttonColors(containerColor = VibrantPurple)) { 
                    Text("Got it") 
                }
            }
        )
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = backgroundColor,
        topBar = {
            StandardBackHeader(
                title = "Store Management",
                onBack = onNavigateToDashboard,
                onNotificationClick = onNavigateToNotifications
            )
        },
        bottomBar = {
            BottomNavigationBar(onNavigateToDashboard, onNavigateToOrders, onNavigateToStats)
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                CompactAuraBanner(
                    pendingCount = state.pendingRequests.size,
                    onClick = { showAuraInsight = true }
                )
            }
            
            item {
                SearchBar(query = state.searchQuery, onQueryChange = { viewModel.onSearchQueryChange(it) }) 
            }
            
            item {
                FilterTabs(
                    selectedFilter = selectedFilter,
                    onFilterSelected = { selectedFilter = it },
                    primaryPurple = VibrantPurple,
                    lightPurple = lightPurple,
                    allCount = state.pendingRequests.size + state.approvedStores.size + state.rejectedStores.size,
                    pendingCount = state.pendingRequests.size,
                    approvedCount = state.approvedStores.size,
                    rejectedCount = state.rejectedStores.size
                )
            }

            if (state.isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = VibrantPurple)
                    }
                }
            }

            val listToShow = when (selectedFilter) {
                StoreFilter.All -> (state.pendingRequests + state.approvedStores + state.rejectedStores).sortedByDescending { it.getSafeTimestamp() }
                StoreFilter.Pending -> state.pendingRequests
                StoreFilter.Approved -> state.approvedStores
                StoreFilter.Rejected -> state.rejectedStores
            }

            if (listToShow.isEmpty() && !state.isLoading) {
                item { EmptyStateMessage("No stores found in this category.") }
            } else {
                items(listToShow) { request ->
                    StoreManagementCard(
                        request = request,
                        onCardClick = { selectedStoreForDetails = request },
                        onApprove = { viewModel.approveStore(request) },
                        onReject = { viewModel.rejectStore(request) },
                        primaryPurple = VibrantPurple,
                        isProcessing = state.processingIds.contains(request.firestoreId)
                    )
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
fun CompactAuraBanner(pendingCount: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = Color(0xFFF3E5F5),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AuraLogo(modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Aura: $pendingCount store(s) await KYC. Tap for insight.",
                color = DeepPurple,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun StoreManagementCard(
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

    Card(
        modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(20.dp), spotColor = Color.LightGray).clickable { onCardClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(56.dp).background(Color(0xFF2E4D4D), RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (request.logoUrl.isNotEmpty()) {
                        AsyncImage(model = request.logoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Text(request.getSafeStoreName().take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(request.getSafeStoreName(), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color(0xFF1A1A1A))
                    Text("Submitted ${formatTimeAgo(request.getSafeTimestamp())} • ${request.getSafeCategory()}", color = Color.Gray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                
                if (status != "pending") {
                    Surface(color = statusColor.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
                        Text(status.uppercase(), color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }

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
            } else {
                Spacer(modifier = Modifier.height(12.dp))
                Text("Tap to review KYC details", color = primaryPurple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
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

                if (status == "pending") {
                    Surface(shadowElevation = 16.dp, color = Color.White) {
                        Row(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            OutlinedButton(
                                onClick = onReject, modifier = Modifier.weight(1f).height(56.dp), enabled = !isProcessing,
                                shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.Red.copy(alpha = 0.5f))
                            ) { Text("Reject Store", color = Color.Red, fontWeight = FontWeight.Bold) }
                            
                            Button(
                                onClick = onApprove, modifier = Modifier.weight(1f).height(56.dp), enabled = !isProcessing,
                                shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = primaryPurple)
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
fun EmptyStateMessage(message: String) {
    Surface(shape = RoundedCornerShape(24.dp), color = Color.White, modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(24.dp), spotColor = Color.LightGray)) {
        Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
            Text(text = message, color = Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        placeholder = { Text("Search stores, vendors, categories or IDs...", color = Color.LightGray, fontSize = 14.sp) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.LightGray) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Default.Close, contentDescription = "Clear search", tint = Color.Gray) }
            }
        },
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color(0xFFF0F0F0),
            focusedBorderColor = VibrantPurple,
            unfocusedContainerColor = Color.White,
            focusedContainerColor = Color.White
        ),
        singleLine = true
    )
}

@Composable
fun FilterTabs(selectedFilter: StoreFilter, onFilterSelected: (StoreFilter) -> Unit, primaryPurple: Color, lightPurple: Color, allCount: Int, pendingCount: Int, approvedCount: Int, rejectedCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), 
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterTabItem(label = "All ($allCount)", isSelected = selectedFilter == StoreFilter.All, onClick = { onFilterSelected(StoreFilter.All) }, primaryPurple = primaryPurple, lightPurple = lightPurple)
        FilterTabItem(label = "Pending ($pendingCount)", isSelected = selectedFilter == StoreFilter.Pending, onClick = { onFilterSelected(StoreFilter.Pending) }, primaryPurple = primaryPurple, lightPurple = lightPurple)
        FilterTabItem(label = "Approved ($approvedCount)", isSelected = selectedFilter == StoreFilter.Approved, onClick = { onFilterSelected(StoreFilter.Approved) }, primaryPurple = primaryPurple, lightPurple = lightPurple)
        FilterTabItem(label = "Rejected ($rejectedCount)", isSelected = selectedFilter == StoreFilter.Rejected, onClick = { onFilterSelected(StoreFilter.Rejected) }, primaryPurple = Color.Red, lightPurple = Color(0xFFFFEBEE))
    }
}

@Composable
fun FilterTabItem(label: String, isSelected: Boolean, onClick: () -> Unit, primaryPurple: Color, lightPurple: Color, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick, color = if (isSelected) lightPurple else Color.White, shape = RoundedCornerShape(12.dp), 
        modifier = modifier.height(40.dp).border(width = 1.dp, color = if (isSelected) Color.Transparent else Color(0xFFF0F0F0), shape = RoundedCornerShape(12.dp))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(text = label, color = if (isSelected) primaryPurple else Color.Gray, fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
fun BottomNavigationBar(onNavigateToDashboard: () -> Unit, onNavigateToOrders: () -> Unit, onNavigateToStats: () -> Unit) {
    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp, modifier = Modifier.shadow(16.dp).background(Color.White)) {
        NavigationBarItem(
            icon = { Icon(Icons.Default.GridView, null, modifier = Modifier.size(24.dp)) },
            label = { Text("Home", fontSize = 10.sp) }, selected = false, onClick = onNavigateToDashboard,
            colors = NavigationBarItemDefaults.colors(unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray)
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.Storefront, null, modifier = Modifier.size(24.dp)) },
            label = { Text("Stores", fontSize = 10.sp, fontWeight = FontWeight.Bold) }, selected = true, onClick = { },
            colors = NavigationBarItemDefaults.colors(selectedIconColor = VibrantPurple, selectedTextColor = VibrantPurple, indicatorColor = Color.Transparent)
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.ShoppingCart, null, modifier = Modifier.size(24.dp)) },
            label = { Text("Orders", fontSize = 10.sp) }, selected = false, onClick = onNavigateToOrders,
            colors = NavigationBarItemDefaults.colors(unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray)
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.Leaderboard, null, modifier = Modifier.size(24.dp)) },
            label = { Text("Stats", fontSize = 10.sp) }, selected = false, onClick = onNavigateToStats,
            colors = NavigationBarItemDefaults.colors(unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray)
        )
    }
}

