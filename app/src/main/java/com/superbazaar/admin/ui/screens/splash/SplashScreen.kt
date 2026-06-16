package com.superbazaar.admin.ui.screens.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.superbazaar.admin.R
import com.superbazaar.admin.ui.theme.VibrantPurple
import com.superbazaar.admin.viewmodel.AdminSplashViewModel
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onNavigateToHome: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: AdminSplashViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var animationTrigger by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(targetValue = if (animationTrigger) 1f else 0.8f, animationSpec = tween(1000), label = "scale")

    fun triggerCheck() {
        viewModel.checkSession { isLoggedIn ->
            if (isLoggedIn) onNavigateToHome() else onNavigateToLogin()
        }
    }

    LaunchedEffect(Unit) {
        animationTrigger = true
        delay(1500)
        triggerCheck()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9F9FB)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // THE SPLASH LOGO
            Image(
                painter = painterResource(id = R.drawable.splash_logo), 
                contentDescription = "Admin App Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .aspectRatio(1f)
                    .scale(scale)
            )

            if (uiState.error != null) {
                Spacer(modifier = Modifier.height(40.dp))
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = "No Internet",
                    modifier = Modifier.size(48.dp),
                    tint = Color.Gray.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = uiState.error!!, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color(0xFF1A1A1A))
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "Please check your network and try again.", color = Color.Gray, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { triggerCheck() },
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantPurple),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).padding(horizontal = 32.dp)
                ) {
                    Text("Try Again", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
