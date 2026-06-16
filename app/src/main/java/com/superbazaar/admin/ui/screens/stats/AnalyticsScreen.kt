package com.superbazaar.admin.ui.screens.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.superbazaar.admin.ui.theme.AuraLogo
import com.superbazaar.admin.ui.theme.DeepPurple
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.utils.PdfGenerator
import com.superbazaar.admin.viewmodel.AnalyticsViewModel
import com.superbazaar.admin.viewmodel.GraphType
import com.superbazaar.admin.viewmodel.StorePerformanceData
import com.superbazaar.admin.ui.components.StandardBackHeader
import java.util.Locale
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = hiltViewModel(),
    onNavigateToDashboard: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    
    var showAuraModal by remember { mutableStateOf(false) }
    var showAllStoresModal by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (showAuraModal) {
        AuraIntelDialog(state.aiInsight) { showAuraModal = false }
    }

    if (showAllStoresModal) {
        AllStoresDialog(
            stores = state.topStores,
            aiInsight = state.aiInsight,
            primaryPurple = VibrantPurple,
            onDismiss = { showAllStoresModal = false }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color(0xFFF8F9FE),
        topBar = {
            StandardBackHeader(
                title = "Financial Intelligence",
                onBack = onNavigateToDashboard,
                onNotificationClick = onNavigateToNotifications
            )
        },
        bottomBar = {
            BottomNavigationBar(onNavigateToDashboard, onNavigateToStores, onNavigateToOrders)
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }
            
            item { AnalyticsHeaderControls(viewModel) }

            item {
                Surface(
                    onClick = { showAuraModal = true },
                    color = Color.White,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(20.dp)),
                    border = BorderStroke(1.dp, Color(0xFFF0F0F0))
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(36.dp)) { AuraLogo() }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Aura AI Platform Audit", color = DeepPurple, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            Text(state.aiInsight, color = Color.Gray, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = DeepPurple, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // COMPACT STAT CARDS (NO WRAPPING)
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatCardSmall(
                        title = "KYC REVENUE",
                        value = "PKR ${formatCompact(state.kycRevenue)}",
                        icon = Icons.Default.AssignmentInd,
                        iconBackground = Color(0xFFE8F5E9),
                        iconTint = Color(0xFF2E7D32),
                        modifier = Modifier.weight(1f)
                    )
                    StatCardSmall(
                        title = "COMMISSION",
                        value = "PKR ${formatCompact(state.platformCommission)}",
                        icon = Icons.Default.LocalOffer,
                        iconBackground = Color(0xFFFFF3E0),
                        iconTint = Color(0xFFFF9800),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { RevenueCard(netProfit = state.netAdminProfit, grossRevenue = state.grossRevenue) }
            
            item { OrdersChartSection(VibrantPurple, state.activityData, state.graphType) { viewModel.setGraphType(it) } }
            
            item { StorePerformanceSection(VibrantPurple, state.topStores, onSeeAll = { showAllStoresModal = true }) }
            
            item {
                Button(
                    onClick = { PdfGenerator.generateAndShare(context, state, state.selectedFilter) },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Black)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Download Financial Report", fontWeight = FontWeight.Bold)
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

@Composable
fun AllStoresDialog(stores: List<StorePerformanceData>, aiInsight: String, primaryPurple: Color, onDismiss: () -> Unit) {
    var showAuraInsight by remember { mutableStateOf(false) }

    if (showAuraInsight) {
        AuraIntelDialog(aiInsight) { showAuraInsight = false }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.Black) }
                    Text("Market Performance", fontWeight = FontWeight.Black, fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(48.dp))
                }

                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).clickable { showAuraInsight = true },
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFFF8F9FE)
                ) {
                    Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(40.dp)) { AuraLogo() }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Inventory Intelligence", fontWeight = FontWeight.Black, fontSize = 15.sp)
                            Text(aiInsight, color = Color.Gray, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = DeepPurple)
                    }
                }

                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (stores.isEmpty()) {
                        item { Text("No data available.", color = Color.Gray) }
                    } else {
                        items(stores) { store -> LeaderboardCard(store, primaryPurple) }
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardCard(store: StorePerformanceData, primaryPurple: Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFF0F0F0))
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(36.dp).background(color = getRankColor(store.rank), shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = store.rank, color = getRankTextColor(store.rank), fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
            Spacer(modifier = Modifier.width(16.dp))
            
            AsyncImage(
                model = store.imageUrl,
                contentDescription = null,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF5F6F8)),
                contentScale = ContentScale.Crop,
                error = androidx.compose.ui.graphics.painter.ColorPainter(Color(0xFFF5F6F8))
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(text = store.name, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text = "Top Marketplace Shop", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(text = store.formattedValue, fontWeight = FontWeight.Black, fontSize = 15.sp, color = VibrantPurple)
                Text(text = "VOLUME", fontSize = 8.sp, color = Color.LightGray, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
            }
        }
    }
}

@Composable
fun StorePerformanceSection(primaryPurple: Color, topStores: List<StorePerformanceData>, onSeeAll: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Top Grossing Stores", fontWeight = FontWeight.Black, fontSize = 18.sp)
            Text("Leaderboard", color = VibrantPurple, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onSeeAll() })
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (topStores.isEmpty()) {
            Text("Waiting for transaction data...", color = Color.Gray, fontSize = 14.sp)
        } else {
            topStores.take(3).forEach { store ->
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFF5F5F5))
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = store.imageUrl,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFF8F9FE)),
                            contentScale = ContentScale.Crop,
                            error = androidx.compose.ui.graphics.painter.ColorPainter(Color(0xFFF8F9FE))
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = store.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(text = "Market Rank #${store.rank}", fontSize = 11.sp, color = Color.Gray)
                        }
                        Text(text = "PKR ${store.formattedValue}", fontWeight = FontWeight.Black, fontSize = 14.sp, color = DeepPurple)
                    }
                }
            }
        }
    }
}

@Composable
fun RevenueCard(netProfit: Double, grossRevenue: Double) {
    Card(
        modifier = Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(24.dp), spotColor = VibrantPurple.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(24.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(VibrantPurple, DeepPurple))).padding(24.dp)) {
            Column {
                Text("NET ADMIN PROFIT (COMMISSION + KYC)", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text("PKR ${formatCompact(netProfit)}", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, maxLines = 1)
                
                Spacer(modifier = Modifier.height(18.dp))
                
                Surface(color = Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(14.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("TOTAL GROSS VOLUME:", color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("PKR ${formatCompact(grossRevenue)}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun AuraIntelDialog(insight: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(modifier = Modifier.fillMaxWidth(0.92f).wrapContentHeight(), shape = RoundedCornerShape(32.dp), color = Color.White) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(44.dp)) { AuraLogo() }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Aura Intel", fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Text("Financial Audit Report", color = DeepPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Box(modifier = Modifier.fillMaxWidth().background(Color(0xFFF8F9FE), RoundedCornerShape(20.dp)).padding(20.dp)) {
                    Text(text = insight, fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 24.sp, color = Color.Black)
                }
                Spacer(modifier = Modifier.height(32.dp))
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.Black)) {
                    Text("Acknowledge Strategy", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatCompact(amount: Double): String {
    return when {
        amount >= 1_000_000 -> String.format(Locale.US, "%.2fM", amount / 1_000_000)
        amount >= 100_000 -> String.format(Locale.US, "%.1fL", amount / 100_000)
        amount >= 1_000 -> String.format(Locale.US, "%.1fK", amount / 1_000)
        else -> String.format(Locale.US, "%.0f", amount)
    }
}

private fun getRankColor(rank: String): Color {
    return when(rank) {
        "1" -> Color(0xFFFFD700).copy(alpha = 0.1f)
        "2" -> Color(0xFFC0C0C0).copy(alpha = 0.1f)
        "3" -> Color(0xFFCD7F32).copy(alpha = 0.1f)
        else -> Color(0xFFF5F6F8)
    }
}

private fun getRankTextColor(rank: String): Color {
    return when(rank) {
        "1" -> Color(0xFFD4AF37)
        "2" -> Color(0xFF808080)
        "3" -> Color(0xFF8B4513)
        else -> Color.Black
    }
}

@Composable
fun StatCardSmall(title: String, value: String, icon: ImageVector, iconBackground: Color, iconTint: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.shadow(2.dp, RoundedCornerShape(20.dp), spotColor = Color.LightGray),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(modifier = Modifier.size(36.dp), shape = RoundedCornerShape(12.dp), color = iconBackground) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp)) }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(title, color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFF1A1A1A), maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsHeaderControls(viewModel: AnalyticsViewModel) {
    val state by viewModel.state.collectAsState()
    var showMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { viewModel.setSpecificDate(it) }
                    showDatePicker = false
                }) { Text("OK", color = VibrantPurple) }
            }
        ) { DatePicker(state = datePickerState) }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Box {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFEEEEEE)),
                onClick = { showMenu = true }
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(state.selectedFilter, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A))
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                }
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, modifier = Modifier.background(Color.White)) {
                listOf("Last 7 Days", "Last 14 Days", "Last 1 Month", "Last 6 Months", "Last 1 Year").forEach { filter ->
                    DropdownMenuItem(text = { Text(filter) }, onClick = { viewModel.setTimeFilter(filter); showMenu = false })
                }
            }
        }

        IconButton(
            onClick = { showDatePicker = true },
            modifier = Modifier.background(Color.White, CircleShape).border(1.dp, Color(0xFFEEEEEE), CircleShape)
        ) {
            Icon(Icons.Default.DateRange, contentDescription = "Pick Date", tint = VibrantPurple)
        }
    }
}

@Composable
fun OrdersChartSection(primaryPurple: Color, activityData: List<Float>, graphType: GraphType, onTypeChange: (GraphType) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(24.dp), spotColor = Color.LightGray),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Transaction Flow (Live)", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color(0xFF1A1A1A))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ShowChart, contentDescription = "Line", tint = if (graphType == GraphType.Line) primaryPurple else Color.LightGray, modifier = Modifier.clickable { onTypeChange(GraphType.Line) })
                    Icon(Icons.Default.BarChart, contentDescription = "Bar", tint = if (graphType == GraphType.Bar) primaryPurple else Color.LightGray, modifier = Modifier.clickable { onTypeChange(GraphType.Bar) })
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            if (graphType == GraphType.Line) SmoothOrdersChart(activityData, primaryPurple) else BarOrdersChart(activityData, primaryPurple)
        }
    }
}

@Composable
fun SmoothOrdersChart(activityData: List<Float>, primaryPurple: Color) {
    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
        if (activityData.size < 2) return@Canvas
        val path = Path()
        val fillPath = Path()
        val stepX = size.width / (activityData.size - 1)

        var prevX = 0f
        var prevY = size.height - (activityData[0] * size.height)
        path.moveTo(prevX, prevY)
        fillPath.moveTo(prevX, size.height)
        fillPath.lineTo(prevX, prevY)

        for (i in 1 until activityData.size) {
            val currentX = i * stepX
            val currentY = size.height - (activityData[i] * size.height)
            val cpX1 = (prevX + currentX) / 2f
            path.cubicTo(cpX1, prevY, cpX1, currentY, currentX, currentY)
            fillPath.cubicTo(cpX1, prevY, cpX1, currentY, currentX, currentY)
            prevX = currentX
            prevY = currentY
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(path = fillPath, brush = Brush.verticalGradient(listOf(primaryPurple.copy(alpha = 0.3f), Color.Transparent)))
        drawPath(path = path, color = primaryPurple, style = Stroke(width = 4.dp.toPx()))
    }
}

@Composable
fun BarOrdersChart(activityData: List<Float>, primaryPurple: Color) {
    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
        if (activityData.isEmpty()) return@Canvas
        val barWidth = (size.width / activityData.size) * 0.6f
        val spacing = (size.width / activityData.size)

        for (i in activityData.indices) {
            val barHeight = activityData[i] * size.height
            val left = (i * spacing) + (spacing - barWidth) / 2f
            val top = size.height - barHeight
            drawRoundRect(
                color = primaryPurple.copy(alpha = 0.8f),
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
            )
        }
    }
}

@Composable
fun BottomNavigationBar(onNavigateToDashboard: () -> Unit, onNavigateToStores: () -> Unit, onNavigateToOrders: () -> Unit) {
    val items = listOf("Dashboard" to Icons.Default.GridView, "Stores" to Icons.Default.Storefront, "Orders" to Icons.Default.ShoppingCart, "Analytics" to Icons.Default.Leaderboard)
    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp, modifier = Modifier.shadow(24.dp, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))) {
        items.forEachIndexed { index, (label, icon) ->
            NavigationBarItem(
                icon = { Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(24.dp)) }, 
                label = { Text(text = label, fontSize = 11.sp, fontWeight = if (index == 3) FontWeight.Bold else FontWeight.Medium) }, 
                selected = index == 3, 
                onClick = { when (index) { 0 -> onNavigateToDashboard(); 1 -> onNavigateToStores(); 2 -> onNavigateToOrders() } }, 
                colors = NavigationBarItemDefaults.colors(selectedIconColor = VibrantPurple, selectedTextColor = vibrantProfitTheme(), indicatorColor = Color.Transparent, unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray)
            )
        }
    }
}

private fun vibrantProfitTheme() = VibrantPurple
