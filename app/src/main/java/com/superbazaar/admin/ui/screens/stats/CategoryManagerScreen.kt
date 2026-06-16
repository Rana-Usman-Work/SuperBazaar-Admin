package com.superbazaar.admin.ui.screens.stats

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.PhotoCamera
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.superbazaar.admin.ui.components.StandardBackHeader
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.viewmodel.CategoryManagerViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun CategoryManagerScreen(
    onBack: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    viewModel: CategoryManagerViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedParent by remember { mutableStateOf("") }

    LaunchedEffect(state.mainCategories) {
        if (selectedParent.isEmpty() && state.mainCategories.isNotEmpty()) {
            selectedParent = state.mainCategories.first()
        }
    }
    
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StandardBackHeader(
                title = "Ecosystem Aesthetics",
                onBack = onBack,
                onNotificationClick = onNavigateToNotifications
            )
        },
        containerColor = Color(0xFFF8F9FE)
    ) { paddingValues ->
        Row(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            // Left Column: Parent Categories
            LazyColumn(
                modifier = Modifier
                    .width(100.dp)
                    .fillMaxHeight()
                    .background(Color.White)
                    .shadow(4.dp)
            ) {
                items(state.mainCategories) { category ->
                    val isSelected = category == selectedParent
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .background(if (isSelected) VibrantPurple.copy(alpha = 0.05f) else Color.Transparent)
                            .clickable { selectedParent = category }
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Box(modifier = Modifier.align(Alignment.CenterStart).width(4.dp).height(24.dp).clip(RoundedCornerShape(2.dp)).background(VibrantPurple))
                        }
                        Text(
                            text = category.replace(" & ", "\n"),
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                            color = if (isSelected) VibrantPurple else Color.Gray,
                            textAlign = TextAlign.Center,
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            // Right Column: Details & Sub-categories
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 16.dp)) {
                // Header for Parent Category Upload
                ParentCategoryHeader(
                    name = selectedParent,
                    imageUrl = state.categoryImages[selectedParent],
                    isUploading = state.uploadingCategory == selectedParent,
                    onImageSelected = { uri -> viewModel.uploadCategoryImage(selectedParent, uri) }
                )

                Spacer(modifier = Modifier.height(24.dp))

                val subCats = remember(selectedParent, state.subCategoryMatrix) {
                    val original = state.subCategoryMatrix[selectedParent] ?: emptyList()
                    // Exclude "All" from "✨ For You"
                    if (selectedParent.contains("For You")) return@remember original

                    if (original.isNotEmpty() && !original.contains("All")) {
                        listOf("All") + original
                    } else if (original.isEmpty() && selectedParent.isNotEmpty()) {
                        listOf("All")
                    } else {
                        original
                    }
                }
                
                if (subCats.isNotEmpty()) {
                    Text(
                        text = "Sub-Categories",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF1A1A1A),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(subCats) { subCat ->
                            // Use a unique key for "All" based on the parent category
                            val imageKey = if (subCat == "All") "${selectedParent}_All" else subCat
                            CategoryImageCard(
                                name = subCat,
                                imageUrl = state.categoryImages[imageKey],
                                isUploading = state.uploadingCategory == imageKey,
                                onImageSelected = { uri -> viewModel.uploadCategoryImage(imageKey, uri) }
                            )
                        }
                    }
                } else {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No sub-categories defined.", color = Color.LightGray)
                    }
                }
            }
        }
    }
}

@Composable
fun ParentCategoryHeader(
    name: String,
    imageUrl: String?,
    isUploading: Boolean,
    onImageSelected: (Uri) -> Unit
) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { it?.let { onImageSelected(it) } }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .heightIn(min = 120.dp)
            .shadow(12.dp, RoundedCornerShape(28.dp), spotColor = Color(0x406A1B9A)),
        shape = RoundedCornerShape(28.dp),
        color = Color.White
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circle Image Preview
            Box(
                modifier = Modifier
                    .size(75.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF5F6F8))
                    .border(2.dp, VibrantPurple.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.Collections, null, tint = Color.LightGray)
                }
                
                if (isUploading) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Primary Category",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = VibrantPurple,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = name,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF1A1A1A),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { if (!isUploading) launcher.launch("image/*") },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A1A1A)),
                    modifier = Modifier.height(34.dp).wrapContentWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Rounded.PhotoCamera, null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (imageUrl.isNullOrBlank()) "Upload" else "Change", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun CategoryImageCard(
    name: String,
    imageUrl: String?,
    isUploading: Boolean,
    onImageSelected: (Uri) -> Unit
) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { it?.let { onImageSelected(it) } }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .shadow(8.dp, RoundedCornerShape(24.dp), spotColor = Color.LightGray),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)))
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xFFF5F6F8)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Collections, null, modifier = Modifier.size(32.dp), tint = Color.LightGray)
                }
            }

            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1
                    )
                }

                Button(
                    onClick = { if (!isUploading) launcher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantPurple),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.PhotoCamera, null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (imageUrl.isNullOrBlank()) "Upload" else "Change", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
