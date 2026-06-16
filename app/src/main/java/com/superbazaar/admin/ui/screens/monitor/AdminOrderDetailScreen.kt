package com.superbazaar.admin.ui.screens.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.superbazaar.admin.ui.components.StandardBackHeader
import com.superbazaar.admin.ui.theme.AuraLogo
import com.superbazaar.admin.ui.theme.DeepPurple
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.viewmodel.OrderDetailViewModel
import com.superbazaar.admin.viewmodel.OrderItemDetail
import com.superbazaar.admin.ui.components.AuraOrderIntelDialog
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale

@Composable
fun AdminOrderDetailScreen(
    orderId: String,
    onBack: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    viewModel: OrderDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    var showAdminActions by remember { mutableStateOf(false) }
    var showAuraModal by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(orderId) {
        viewModel.fetchOrderDetail(orderId)
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (showAuraModal) {
        AuraOrderIntelDialog(insight = state.order?.aiInsight ?: "Synthesizing transaction data...") { showAuraModal = false }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { 
            StandardBackHeader(
                title = "Order Intelligence", 
                onBack = onBack, 
                onNotificationClick = onNavigateToNotifications
            ) 
        },
        containerColor = Color(0xFFF8F9FE)
    ) { paddingValues ->
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VibrantPurple)
            }
        } else if (state.error != null) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                Text(text = "System Error: ${state.error}", color = Color.Red)
            }
        } else {
            state.order?.let { order ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 20.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(modifier = Modifier.height(20.dp))
                    
                    // 1. Order Status Chip & Transaction ID
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFF0F0F0))
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Transaction ID", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Text("#${order.id.take(8).uppercase()}", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.Black)
                            }
                            StatusBadgeSilicon(status = order.status)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 2. Aura Tactical Intel
                    Surface(
                        onClick = { showAuraModal = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFF3E5F5)),
                        shadowElevation = 2.dp
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(32.dp)) { AuraLogo() }
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Aura Tactical Intelligence", color = DeepPurple, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                Text(order.aiInsight.ifEmpty { "Analyzing logistics strategy..." }, color = Color.Gray, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = DeepPurple)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // 3. Administrative Control
                    Text("CONTROL CENTER", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.Gray, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFF0F0F0))
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Gavel, null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Manage Fulfillment Cycle", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black, modifier = Modifier.weight(1f))
                            
                            Box {
                                TextButton(onClick = { showAdminActions = true }) {
                                    Text("OVERRIDE", color = VibrantPurple, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                                DropdownMenu(expanded = showAdminActions, onDismissRequest = { showAdminActions = false }) {
                                    val transitions = mapOf(
                                        "PENDING" to listOf("PROCESSING", "CANCELLED"),
                                        "PROCESSING" to listOf("SHIPPED", "CANCELLED"),
                                        "SHIPPED" to listOf("DELIVERED", "REFUNDED"),
                                        "DELIVERED" to listOf("REFUNDED")
                                    )
                                    val options = transitions[order.status.uppercase()] ?: listOf("PENDING", "CANCELLED")
                                    options.forEach { status ->
                                        DropdownMenuItem(
                                            text = { Text(status, fontWeight = FontWeight.Bold) },
                                            onClick = { viewModel.overrideStatus(status); showAdminActions = false }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // 4. Logistics Entities
                    Text("MARKETPLACE ENTITIES", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.Gray, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFF0F0F0))
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            EntityInfoRow(icon = Icons.Rounded.Person, label = "Customer Account", name = order.customerName, detail = order.customerEmail)
                            Spacer(Modifier.height(16.dp))
                            HorizontalDivider(color = Color(0xFFF9F9F9))
                            Spacer(Modifier.height(16.dp))
                            // Show resolved primary store name
                            EntityInfoRow(
                                icon = Icons.Rounded.Storefront, 
                                label = "Primary Source", 
                                name = order.storeName, 
                                detail = "Store ID: ${order.vendorId.takeLast(6).uppercase()}"
                            )
                            Spacer(Modifier.height(16.dp))
                            HorizontalDivider(color = Color(0xFFF9F9F9))
                            Spacer(Modifier.height(16.dp))
                            EntityInfoRow(icon = Icons.Rounded.LocalShipping, label = "Destination Point", name = "Shipping Address", detail = order.shippingAddress)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // 5. Itemized Manifest (Grouped by Vendor)
                    Text("CONSIGNMENT MANIFEST", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.Gray, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    order.vendorGroups.forEach { (vendorId, items) ->
                        val storeName = order.vendorNames[vendorId] ?: "Marketplace Shop"
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFF0F0F0))
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Storefront, null, tint = VibrantPurple, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(storeName.uppercase(), fontWeight = FontWeight.Black, fontSize = 12.sp, color = Color.Black)
                                    Spacer(Modifier.weight(1f))
                                    val vendorTotal = items.sumOf { it.price * it.quantity }
                                    Text("PKR ${String.format(Locale.US, "%,.0f", vendorTotal)}", fontWeight = FontWeight.Black, fontSize = 12.sp, color = Color.Gray)
                                }
                                Spacer(Modifier.height(12.dp))
                                items.forEach { item ->
                                    ManifestItemCard(item)
                                    Spacer(Modifier.height(8.dp))
                                }
                                
                                // Commission for this vendor's items
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = Color(0xFFE8F5E9),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.AccountBalanceWallet, null, tint = Color(0xFF2E7D32), modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("3% Commission", color = Color(0xFF1B5E20), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.weight(1f))
                                        val vendorSubtotal = items.sumOf { it.price * it.quantity }
                                        Text("PKR ${String.format(Locale.US, "%,.0f", vendorSubtotal * 0.03)}", fontWeight = FontWeight.Black, fontSize = 10.sp, color = Color(0xFF1B5E20))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // 6. Financial Settlement
                    Text("FINANCIAL AUDIT", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.Gray, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFF0F0F0))
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            FinancialDetailRow("Gross Subtotal", "PKR ${String.format(Locale.US, "%,.0f", order.subtotal)}")
                            FinancialDetailRow("Platform Tax", "PKR 0")
                            
                            Spacer(Modifier.height(16.dp))
                            HorizontalDivider(color = Color(0xFFF9F9F9))
                            Spacer(Modifier.height(16.dp))
                            
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Order Total", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color.Black)
                                Text("PKR ${String.format(Locale.US, "%,.0f", order.subtotal)}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = VibrantPurple)
                            }
                            
                            Spacer(modifier = Modifier.height(20.dp))
                            
                            // Total Admin Commission Summary
                            Surface(
                                color = Color(0xFFF3E5F5),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(36.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.AccountBalanceWallet, null, tint = VibrantPurple, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Total Admin Profit", color = DeepPurple, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                        Text("Aggregate 3.0% Commission", color = DeepPurple.copy(0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text("PKR ${String.format(Locale.US, "%,.0f", order.subtotal * 0.03)}", fontWeight = FontWeight.Black, color = DeepPurple, maxLines = 1)
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
private fun StatusBadgeSilicon(status: String) {
    val (bgColor, textColor) = when (status.uppercase()) {
        "PENDING" -> Color(0xFFFFF3E0) to Color(0xFFEF6C00)
        "PROCESSING" -> Color(0xFFE3F2FD) to Color(0xFF1976D2)
        "SHIPPED" -> Color(0xFFF3E5F5) to Color(0xFF7B1FA2)
        "DELIVERED" -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
        "CANCELLED" -> Color(0xFFFFEBEE) to Color(0xFFC62828)
        "REFUNDED" -> Color(0xFFECEFF1) to Color(0xFF455A64)
        else -> Color(0xFFF5F5F5) to Color(0xFF616161)
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            text = status.uppercase(),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun EntityInfoRow(icon: ImageVector, label: String, name: String, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            color = Color(0xFFF8F9FE),
            shape = CircleShape,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.Gray, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(16.dp))
        Column {
            Text(label, color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            Text(name, fontWeight = FontWeight.Black, fontSize = 14.sp, color = Color.Black)
            Text(detail, color = Color.Gray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ManifestItemCard(item: OrderItemDetail) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFF0F0F0))
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF5F5F5)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.Black, fontSize = 14.sp, color = Color.Black)
                Text("Quantity: ${item.quantity}", color = Color.Gray, fontSize = 12.sp)
            }
            Text("PKR ${String.format(Locale.US, "%,.0f", item.price * item.quantity)}", fontWeight = FontWeight.Black, fontSize = 14.sp, color = Color.Black)
        }
    }
}

@Composable
private fun FinancialDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), 
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.Gray, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            text = value, 
            fontWeight = FontWeight.Bold, 
            fontSize = 14.sp, 
            color = Color.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
