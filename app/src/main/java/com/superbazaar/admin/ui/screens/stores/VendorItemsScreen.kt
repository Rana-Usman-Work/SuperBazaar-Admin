package com.superbazaar.admin.ui.screens.stores

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.superbazaar.admin.data.model.Product
import com.superbazaar.admin.ui.components.StandardBackHeader
import com.superbazaar.admin.ui.theme.DeepPurple
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.viewmodel.VendorItemsViewModel
import kotlinx.coroutines.flow.collectLatest
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

@Composable
fun VendorItemsScreen(
    vendorId: String,
    vendorName: String,
    viewModel: VendorItemsViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onNavigateToNotifications: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var itemToBlock by remember { mutableStateOf<Product?>(null) }
    var selectedItemForDetail by remember { mutableStateOf<Product?>(null) }
    
    val decodedVendorName = remember(vendorName) {
        try { URLDecoder.decode(vendorName, StandardCharsets.UTF_8.toString()) } catch (e: Exception) { vendorName }
    }

    LaunchedEffect(vendorId) {
        viewModel.loadVendorItems(vendorId, decodedVendorName)
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (itemToBlock != null) {
        ItemBlockConfirmationDialog(
            itemName = itemToBlock!!.getSafeName(),
            isBlocked = itemToBlock!!.isBlocked,
            onConfirm = {
                viewModel.toggleBlockItem(itemToBlock!!, !itemToBlock!!.isBlocked)
                itemToBlock = null
            },
            onDismiss = { itemToBlock = null }
        )
    }

    if (selectedItemForDetail != null) {
        ItemDetailPopup(
            product = selectedItemForDetail!!,
            onDismiss = { selectedItemForDetail = null }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StandardBackHeader(
                title = decodedVendorName,
                onBack = onBack,
                onNotificationClick = onNavigateToNotifications
            )
        },
        containerColor = Color(0xFFF0F2F8)
    ) { paddingValues ->
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VibrantPurple)
            }
        } else if (state.items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Inventory, 
                        contentDescription = null, 
                        modifier = Modifier.size(80.dp), 
                        tint = Color.LightGray.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("No inventory found", color = Color.Gray, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.padding(paddingValues).fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(state.items, key = { it.getProductId() }) { product ->
                    ProductCard(
                        product = product,
                        onClick = { selectedItemForDetail = product },
                        onBlockClick = { itemToBlock = product },
                        isProcessing = state.processingIds.contains(product.getProductId())
                    )
                }
            }
        }
    }
}

@Composable
fun ProductCard(
    product: Product,
    onClick: () -> Unit,
    onBlockClick: () -> Unit,
    isProcessing: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(24.dp), spotColor = Color(0x20000000))
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                AsyncImage(
                    model = product.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                
                // Discount Badge (e.g., -10%)
                if (product.discountPercentage > 0) {
                    Surface(
                        color = Color.Red,
                        shape = RoundedCornerShape(bottomEnd = 12.dp),
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Text(
                            "-${product.discountPercentage}%",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Block/Unblock Overlay
                if (product.isBlocked) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(color = Color.Red, shape = RoundedCornerShape(8.dp)) {
                            Text("BLOCKED", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
                
                // Modern Action Button (Lock/Unlock)
                IconButton(
                    onClick = onBlockClick,
                    enabled = !isProcessing,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Color.White.copy(alpha = 0.9f), CircleShape)
                        .size(32.dp)
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = if (product.isBlocked) Color(0xFF4CAF50) else Color.Red)
                    } else {
                        Icon(
                            if (product.isBlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = "Block status",
                            tint = if (product.isBlocked) Color(0xFF4CAF50) else Color.Red,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    product.getSafeName(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color(0xFF1A1A1A)
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Premium Pricing Layout (Stacked to prevent horizontal wrapping)
                Column(modifier = Modifier.heightIn(min = 44.dp), verticalArrangement = Arrangement.Center) {
                    if (product.originalPrice > product.price) {
                        Text(
                            product.getSafeOriginalPrice(),
                            fontSize = 10.sp,
                            color = Color.Gray.copy(alpha = 0.8f),
                            textDecoration = TextDecoration.LineThrough,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    Text(
                        product.getSafePrice(),
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        color = VibrantPurple,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(12.dp))
                        Text(
                            " ${product.averageRating}",
                            fontSize = 11.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    Surface(
                        color = if (product.isBlocked) Color(0xFFFFEBEE) else Color(0xFFE8F5E9),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            if (product.isBlocked) "HIDDEN" else "ACTIVE",
                            color = if (product.isBlocked) Color.Red else Color(0xFF2E7D32),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ItemBlockConfirmationDialog(
    itemName: String,
    isBlocked: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                if (isBlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (isBlocked) Color(0xFF4CAF50) else Color.Red,
                modifier = Modifier.size(48.dp)
            )
        },
        title = { Text(if (isBlocked) "Restore Item?" else "Hide Item?", fontWeight = FontWeight.Black) },
        text = {
            Text(
                if (isBlocked) "Are you sure you want to unblock '$itemName'? Consumers will be able to buy it again."
                else "Blocking '$itemName' will remove it from the platform. The vendor can still see it, but cannot sell it.",
                textAlign = TextAlign.Center
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = if (isBlocked) Color(0xFF4CAF50) else Color.Red),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (isBlocked) "UNBLOCK NOW" else "BLOCK NOW", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = Color.Gray, fontWeight = FontWeight.Bold) }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun ItemDetailPopup(
    product: Product,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(32.dp)),
            color = Color.White
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxWidth().height(280.dp)) {
                    AsyncImage(
                        model = product.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .background(Color.White.copy(alpha = 0.9f), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Black)
                    }
                    
                    if (product.discountPercentage > 0) {
                        Surface(
                            color = Color.Red,
                            shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
                            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 20.dp)
                        ) {
                            Text(
                                "${product.discountPercentage}% OFF APPLIED",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                product.getSafeName(),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF1A1A1A)
                            )
                            Text(
                                product.category,
                                fontSize = 14.sp,
                                color = Color.Gray,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                product.getSafePrice(),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                color = VibrantPurple
                            )
                            if (product.originalPrice > product.price) {
                                Text(
                                    product.getSafeOriginalPrice(),
                                    fontSize = 14.sp,
                                    color = Color.Gray,
                                    textDecoration = TextDecoration.LineThrough
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(20.dp))
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = Color(0xFFFFF8E1), shape = RoundedCornerShape(10.dp)) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(16.dp))
                                Text(" ${product.averageRating} Rating", fontWeight = FontWeight.Black, fontSize = 13.sp, color = Color(0xFF827717))
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            color = if (product.stock > 5) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                "${product.stock} ITEMS IN STOCK",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                fontSize = 12.sp,
                                color = if (product.stock > 5) Color(0xFF2E7D32) else Color.Red,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Surface(
                        color = if (product.isBlocked) Color(0xFFFFEBEE) else Color(0xFFE8F5E9),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (product.isBlocked) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (product.isBlocked) Color.Red else Color(0xFF2E7D32)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    if (product.isBlocked) "Item Blocked" else "Item Active",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = if (product.isBlocked) Color.Red else Color(0xFF2E7D32)
                                )
                                Text(
                                    if (product.isBlocked) "This item is hidden from the marketplace." else "This item is visible to all consumers.",
                                    fontSize = 12.sp,
                                    color = if (product.isBlocked) Color.Red.copy(alpha = 0.7f) else Color(0xFF2E7D32).copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    Text("Product Description", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color(0xFF1A1A1A))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        product.getSafeDescription(),
                        fontSize = 15.sp,
                        color = Color.DarkGray,
                        lineHeight = 22.sp
                    )
                    
                    Spacer(modifier = Modifier.height(32.dp))
                }
                
                Surface(shadowElevation = 8.dp, color = Color.White) {
                    Box(modifier = Modifier.padding(24.dp)) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A1A1A))
                        ) {
                            Text("DONE", fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        }
                    }
                }
            }
        }
    }
}
