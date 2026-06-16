package com.superbazaar.admin.ui.components

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superbazaar.admin.ui.theme.SuperBazaarAdminLogo

/**
 * DASHBOARD HEADER: Enterprise Branding
 * Used only on the Home screen. Handles its own status bar padding.
 */
@Composable
fun DashboardHeader(
    profileImageUrl: String?,
    isProfileLoading: Boolean,
    onProfileImageSelected: (Uri) -> Unit,
    onLogout: () -> Unit,
    onNotificationClick: () -> Unit
) {
    Surface(
        color = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding() // CRITICAL: Handles the notch/status bar area
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SuperBazaarAdminLogo(fontSize = 22.sp)
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onNotificationClick) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Notifications",
                        tint = Color(0xFF424242)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                EditableProfilePicture(
                    imageUrl = profileImageUrl,
                    isLoading = isProfileLoading,
                    onImageSelected = onProfileImageSelected,
                    onLogout = onLogout,
                    size = 40.dp
                )
            }
        }
    }
}

/**
 * STANDARD HEADER: Clean Navigation
 * Used on all secondary screens for a consistent, professional feel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StandardBackHeader(
    title: String,
    onBack: () -> Unit,
    onNotificationClick: () -> Unit
) {
    TopAppBar(
        modifier = Modifier.statusBarsPadding(),
        title = { 
            Text(
                text = title, 
                fontWeight = FontWeight.Bold, 
                fontSize = 20.sp, 
                color = Color(0xFF1A1A1A)
            ) 
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack, 
                    contentDescription = "Back", 
                    tint = Color(0xFF1A1A1A)
                )
            }
        },
        actions = {
            IconButton(onClick = onNotificationClick) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Notifications", 
                    tint = Color(0xFF424242)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.White,
            scrolledContainerColor = Color.White
        )
    )
}
