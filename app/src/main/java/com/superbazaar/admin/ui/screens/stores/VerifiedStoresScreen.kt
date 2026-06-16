package com.superbazaar.admin.ui.screens.stores

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.superbazaar.admin.data.model.StoreRequest
import com.superbazaar.admin.ui.components.StandardBackHeader
import com.superbazaar.admin.ui.theme.DeepPurple
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.viewmodel.VerifiedStoresViewModel
import kotlinx.coroutines.flow.collectLatest
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

@Composable
fun VerifiedStoresScreen(
    viewModel: VerifiedStoresViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToVendorItems: (String, String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var storeToBlock by remember { mutableStateOf<StoreRequest?>(null) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (storeToBlock != null) {
        BlockConfirmationDialog(
            storeName = storeToBlock!!.getSafeStoreName(),
            isBlocked = storeToBlock!!.isBlocked,
            onConfirm = {
                viewModel.toggleBlockStore(storeToBlock!!, !storeToBlock!!.isBlocked)
                storeToBlock = null
            },
            onDismiss = { storeToBlock = null }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StandardBackHeader(
                title = "Verified Storefronts",
                onBack = onBack,
                onNotificationClick = onNavigateToNotifications
            )
        },
        containerColor = Color(0xFFF0F2F8)
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                StoreSearchBar(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onSearchQueryChange(it) }
                )
            }

            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VibrantPurple, strokeWidth = 3.dp)
                }
            } else {
                val filteredStores = state.stores.filter {
                    it.getSafeStoreName().contains(state.searchQuery, ignoreCase = true) ||
                            it.getSafeVendorName().contains(state.searchQuery, ignoreCase = true)
                }

                if (filteredStores.isEmpty()) {
                    EmptyStateView()
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(filteredStores, key = { it.firestoreId }) { store ->
                            VerifiedStoreCard(
                                store = store,
                                onClick = { 
                                    try {
                                        val encodedName = URLEncoder.encode(store.getSafeStoreName(), StandardCharsets.UTF_8.toString())
                                        onNavigateToVendorItems(store.userId, encodedName)
                                    } catch (e: Exception) {
                                        onNavigateToVendorItems(store.userId, store.firestoreId)
                                    }
                                },
                                onBlockClick = { storeToBlock = store },
                                isProcessing = state.processingIds.contains(store.firestoreId)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VerifiedStoreCard(
    store: StoreRequest,
    onClick: () -> Unit,
    onBlockClick: () -> Unit,
    isProcessing: Boolean
) {
    Card(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(30.dp), spotColor = Color(0x406A1B9A))
            .clickable { onClick() },
        shape = RoundedCornerShape(30.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF2E4D4D), Color(0xFF1B2E2E))),
                                RoundedCornerShape(20.dp)
                            )
                            .clip(RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (store.logoUrl.isNotEmpty()) {
                            AsyncImage(
                                model = store.logoUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                store.getSafeStoreName().take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 28.sp
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.width(16.dp))
                    
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            store.getSafeStoreName(),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1A1A1A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Gray)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                store.vendorName,
                                color = Color.Gray,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    // Status Badge
                    val (badgeText, badgeBg, badgeContent) = when {
                        store.isBlocked -> Triple("BLOCKED", Color(0xFFFFEBEE), Color.Red)
                        store.isDeactivated -> Triple("DEACTIVE", Color(0xFFFFF3E0), Color(0xFFE65100))
                        else -> Triple("ACTIVE", Color(0xFFE8F5E9), Color(0xFF2E7D32))
                    }
                    VerifiedBadge(
                        text = badgeText,
                        containerColor = badgeBg,
                        contentColor = badgeContent
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Lock Toggle
                    IconButton(
                        onClick = onBlockClick,
                        enabled = !isProcessing,
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                if (store.isBlocked) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                                CircleShape
                            )
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = if (store.isBlocked) Color(0xFF4CAF50) else Color.Red)
                        } else {
                            Icon(
                                if (store.isBlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = "Block status",
                                tint = if (store.isBlocked) Color(0xFF4CAF50) else Color.Red,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            
            HorizontalDivider(color = Color(0xFFF0F0F0))
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PLATFORM DURATION", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    Text(
                        formatStoreTimeAgo(store.getSafeTimestamp()),
                        color = DeepPurple,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                Button(
                    onClick = onClick,
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantPurple),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Text("MANAGE ITEMS", fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
fun VerifiedBadge(text: String, containerColor: Color, contentColor: Color) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStateView() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Rounded.SearchOff,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = Color.LightGray.copy(alpha = 0.5f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "No results match your search",
                color = Color.Gray,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
fun BlockConfirmationDialog(
    storeName: String,
    isBlocked: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(
                            if (isBlocked) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isBlocked) Icons.Rounded.Security else Icons.Rounded.GppMaybe,
                        contentDescription = null,
                        tint = if (isBlocked) Color(0xFF4CAF50) else Color.Red,
                        modifier = Modifier.size(40.dp)
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Text(
                    if (isBlocked) "Restore Access?" else "Revoke Access?",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF1A1A1A)
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Text(
                    if (isBlocked) "Are you sure you want to unblock '$storeName'? All items will be visible to consumers immediately."
                    else "Blocking '$storeName' will hide the store and all associated items from the marketplace. The vendor will lose access.",
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = Color.Gray,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                
                Spacer(modifier = Modifier.height(32.dp))
                
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBlocked) Color(0xFF4CAF50) else Color.Red
                    ),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        if (isBlocked) "YES, UNBLOCK NOW" else "YES, BLOCK STORE",
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel Action", color = Color.Gray, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StoreSearchBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().height(60.dp),
        placeholder = { Text("Search by Store or Vendor Name", color = Color.Gray) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VibrantPurple) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray)
                }
            }
        },
        shape = RoundedCornerShape(20.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VibrantPurple,
            unfocusedBorderColor = Color.Transparent,
            unfocusedContainerColor = Color.White,
            focusedContainerColor = Color.White
        ),
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium)
    )
}

private fun formatStoreTimeAgo(timestamp: Long): String {
    if (timestamp == 0L) return "Recently"
    val diff = System.currentTimeMillis() - timestamp
    val days = diff / (24 * 60 * 60 * 1000)
    return when {
        days < 1 -> "Joined Today"
        days < 30 -> "$days days on platform"
        else -> "${days / 30} months on platform"
    }
}
