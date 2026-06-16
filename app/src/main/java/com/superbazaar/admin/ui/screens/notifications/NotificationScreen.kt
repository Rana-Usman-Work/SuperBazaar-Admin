package com.superbazaar.admin.ui.screens.notifications

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.superbazaar.admin.data.model.Notification
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.viewmodel.NotificationViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun NotificationScreen(
    viewModel: NotificationViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToStats: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val backgroundColor = Color(0xFFF9F9FB)
    
    Scaffold(
        containerColor = backgroundColor,
        bottomBar = {
            BottomNavigationBar(onNavigateToDashboard, onNavigateToStores, onNavigateToOrders, onNavigateToStats)
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            
            // UNIFIED CUSTOM HEADER
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.offset(x = (-12).dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF1A1A1A))
                        }
                        Text(
                            text = "Alerts",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF1A1A1A),
                            modifier = Modifier.offset(x = (-4).dp)
                        )
                    }
                    if (state.hasUnread) {
                        TextButton(onClick = { viewModel.markAllAsRead() }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.DoneAll, contentDescription = null, tint = VibrantPurple, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Clear Dots",
                                    color = VibrantPurple,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChange(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 2.dp, shape = RoundedCornerShape(24.dp), spotColor = Color.LightGray),
                    placeholder = { Text("Search system alerts...", color = Color.LightGray, fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = VibrantPurple, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = VibrantPurple,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    ),
                    singleLine = true
                )
            }

            item {
                FilterTabs(
                    selectedTab = state.selectedTab,
                    onTabSelected = { viewModel.onTabSelected(it) },
                    primaryPurple = VibrantPurple
                )
            }

            if (state.isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = VibrantPurple, strokeWidth = 2.dp)
                    }
                }
            } else if (state.filteredNotifications.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Inbox, null, modifier = Modifier.size(64.dp), tint = Color.LightGray.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (state.searchQuery.isEmpty()) "System inbox is clear." else "No alerts match your search.",
                            color = Color.Gray,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                items(state.filteredNotifications, key = { it.id }) { notification ->
                    val icon = when (notification.type.lowercase()) {
                        "store" -> Icons.Default.Storefront
                        "order" -> Icons.Default.ShoppingBag
                        "system" -> Icons.Default.Settings
                        else -> Icons.Default.Notifications
                    }
                    
                    val iconTint = when (notification.type.lowercase()) {
                        "store" -> VibrantPurple
                        "order" -> Color(0xFF2E7D32)
                        "system" -> Color(0xFFE65100)
                        else -> Color(0xFF1976D2)
                    }
                    
                    val iconBg = iconTint.copy(alpha = 0.08f)

                    NotificationItem(
                        title = notification.title,
                        time = formatTime(notification.timestamp),
                        description = notification.description,
                        icon = icon,
                        iconTint = iconTint,
                        iconBackground = iconBg,
                        isUnread = !notification.isRead,
                        onClick = { viewModel.markAsRead(notification.id) }
                    )
                }
            }
            
            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

fun formatTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60000 -> "Just now"
        diff < 3600000 -> "${diff / 60000}m ago"
        diff < 86400000 -> "${diff / 3600000}h ago"
        else -> SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date(timestamp))
    }
}

@Composable
fun FilterTabs(selectedTab: String, onTabSelected: (String) -> Unit, primaryPurple: Color) {
    val tabs = listOf("All", "Stores", "Orders", "System")
    
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { title ->
            val isSelected = selectedTab == title
            Surface(
                onClick = { onTabSelected(title) },
                color = if (isSelected) primaryPurple else Color.White,
                shape = RoundedCornerShape(12.dp),
                border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF0F0F0)),
                modifier = Modifier.height(36.dp).weight(1f)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.dp)) {
                    Text(
                        text = title,
                        color = if (isSelected) Color.White else Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun NotificationItem(
    title: String,
    time: String,
    description: String,
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    isUnread: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .shadow(
                elevation = if (isUnread) 2.dp else 0.dp,
                shape = RoundedCornerShape(20.dp),
                spotColor = if (isUnread) VibrantPurple.copy(alpha = 0.3f) else Color.Transparent
            ),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = if (!isUnread) androidx.compose.foundation.BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.2f)) else null
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(iconBackground, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title, 
                        fontWeight = FontWeight.ExtraBold, 
                        fontSize = 14.sp, 
                        color = if (isUnread) Color.Black else Color.DarkGray
                    )
                    if (isUnread) {
                        Box(modifier = Modifier.size(8.dp).background(Color.Red, CircleShape))
                    }
                }
                Text(text = time.uppercase(), color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = description,
                    color = if (isUnread) Color.DarkGray else Color.Gray,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun BottomNavigationBar(
    onNavigateToDashboard: () -> Unit,
    onNavigateToStores: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToStats: () -> Unit
) {
    val items = listOf(
        "Home" to Icons.Default.GridView,
        "Stores" to Icons.Default.Storefront,
        "Orders" to Icons.Default.ShoppingCart,
        "Stats" to Icons.Default.Leaderboard
    )

    NavigationBar(
        containerColor = Color.White,
        tonalElevation = 0.dp,
        modifier = Modifier
            .shadow(12.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
    ) {
        items.forEachIndexed { index, (label, icon) ->
            NavigationBarItem(
                icon = { 
                    Icon(
                        imageVector = icon, 
                        contentDescription = label,
                        modifier = Modifier.size(24.dp)
                    ) 
                },
                label = { 
                    Text(
                        text = label, 
                        fontSize = 11.sp, 
                        fontWeight = FontWeight.Medium
                    ) 
                },
                selected = false,
                onClick = { 
                    when (index) {
                        0 -> onNavigateToDashboard()
                        1 -> onNavigateToStores()
                        2 -> onNavigateToOrders()
                        3 -> onNavigateToStats()
                    }
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = VibrantPurple,
                    selectedTextColor = VibrantPurple,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = Color.Gray,
                    unselectedTextColor = Color.Gray
                )
            )
        }
    }
}
