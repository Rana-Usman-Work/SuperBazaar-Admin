package com.superbazaar.admin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superbazaar.admin.ui.theme.AuraLogo

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.window.Dialog
import com.superbazaar.admin.ui.theme.DeepPurple

@Composable
fun AuraOrderIntelDialog(insight: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(modifier = Modifier.fillMaxWidth(0.92f).wrapContentHeight(), shape = RoundedCornerShape(32.dp), color = Color.White) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(48.dp)) { AuraLogo() }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Aura Intelligence", fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Text("Real-time Supply Chain Audit", color = DeepPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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

@Composable
fun AuraInsightsBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFFF3E5F5).copy(alpha = 0.5f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                AuraLogo(modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = message,
                color = Color(0xFFA020F0),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
