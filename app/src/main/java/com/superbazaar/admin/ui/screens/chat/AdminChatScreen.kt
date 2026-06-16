package com.superbazaar.admin.ui.screens.chat

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.superbazaar.admin.ui.theme.AuraLogo
import com.superbazaar.admin.viewmodel.AdminChatViewModel

// ── PREMIUM DARK MODE TOKENS ───────────────────────────────────────────────────
private val BgDark = Color(0xFF0D0D1A)
private val BgCard = Color(0xFF161628)
private val BgInput = Color(0xFF1E1E35)
private val AccentPurple = Color(0xFF7C3AED)
private val AccentPink = Color(0xFFEC4899)
private val AccentCyan = Color(0xFF06B6D4)
private val TextPrimary = Color(0xFFF1F5F9)
private val TextSecondary = Color(0xFF94A3B8)
private val AiBubbleColor = Color(0xFF1A1A35)
private val OnlineGreen = Color(0xFF10B981)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminChatScreen(
    onNavigateBack: () -> Unit,
    viewModel: AdminChatViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isAiTyping) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(
                if (uiState.isAiTyping) uiState.messages.size else uiState.messages.size - 1
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        // Subtle gradient orb background
        Box(
            modifier = Modifier
                .size(400.dp)
                .offset(x = (-80).dp, y = (-60).dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(AccentPurple.copy(alpha = 0.12f), Color.Transparent)
                    ),
                    shape = CircleShape
                )
        )

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                AuraTopBar(
                    onNavigateBack = onNavigateBack,
                    onClearChat = { viewModel.clearChatHistory() }
                )
            },
            bottomBar = {
                ChatBottomBar(
                    inputText = uiState.inputText,
                    onInputChanged = { viewModel.onInputChanged(it) },
                    onSend = { viewModel.sendMessage() }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(uiState.messages) { message ->
                        if (message.isUser) UserBubble(message.text)
                        else AiBubble(message.text)
                    }
                    if (uiState.isAiTyping) {
                        item { TypingIndicator() }
                    }
                }

                // Quick-action chips
                QuickActionChips { viewModel.sendMessage(it) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuraTopBar(onNavigateBack: () -> Unit, onClearChat: () -> Unit) {
    Surface(
        color = BgCard,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextSecondary
                )
            }

            // Avatar
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(
                        brush = Brush.linearGradient(
                            listOf(AccentPurple, AccentPink)
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                AuraLogo(modifier = Modifier.size(24.dp))
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Aura AI Co-Pilot",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = TextPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(OnlineGreen, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Live • Executive Assistant",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            IconButton(onClick = onClearChat) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Clear Chat",
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            AccentPurple.copy(alpha = 0.5f),
                            AccentPink.copy(alpha = 0.3f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
fun UserBubble(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.80f)
                .shadow(8.dp, RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp))
                .background(
                    brush = Brush.linearGradient(listOf(Color(0xFF6D28D9), Color(0xFF4C1D95))),
                    shape = RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp)
                )
                .padding(14.dp)
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
fun AiBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(
                    brush = Brush.linearGradient(listOf(AccentPurple, AccentPink)),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            AuraLogo(modifier = Modifier.size(16.dp))
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .shadow(4.dp, RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp))
                .background(AiBubbleColor, RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp))
        ) {
            FormattedMessageText(text = text)
        }
    }
}

@Composable
fun FormattedMessageText(text: String) {
    val lines = text.split("\n")
    Column(modifier = Modifier.padding(14.dp)) {
        for (line in lines) {
            when {
                line.startsWith("### ") -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = line.removePrefix("### "),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = AccentCyan,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(AccentCyan.copy(0.5f), Color.Transparent)
                                )
                            )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                line.startsWith("## ") -> {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = line.removePrefix("## "),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = AccentPurple,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    Row(
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            "▸ ",
                            color = AccentPurple,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        InlineMarkdownText(
                            text = line.substring(2),
                            baseColor = TextPrimary
                        )
                    }
                }
                line.isNotBlank() -> {
                    InlineMarkdownText(
                        text = line,
                        baseColor = TextPrimary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                else -> Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
fun InlineMarkdownText(
    text: String,
    baseColor: Color,
    modifier: Modifier = Modifier
) {
    val annotatedString = buildAnnotatedString {
        val parts = text.split("**")
        for (i in parts.indices) {
            if (i % 2 == 1 && i < parts.size - 1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                    append(parts[i])
                }
            } else {
                append(parts[i])
            }
        }
    }

    Text(
        text = annotatedString,
        color = baseColor,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        modifier = modifier
    )
}

@Composable
fun QuickActionChips(onSend: (String) -> Unit) {
    val chips = listOf(
        "💰 Today's revenue breakdown",
        "📋 Review pending KYC requests",
        "📊 Generate full platform report",
        "🚨 Detect suspicious orders"
    )

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(chips) { chip ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(BgCard)
                    .border(1.dp, AccentPurple.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .clickable { onSend(chip) }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(
                    text = chip,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun TypingIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "typing")
    val dotAlpha1 by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "d1"
    )
    val dotAlpha2 by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600, delayMillis = 200), RepeatMode.Reverse), label = "d2"
    )
    val dotAlpha3 by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600, delayMillis = 400), RepeatMode.Reverse), label = "d3"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(
                    Brush.linearGradient(listOf(AccentPurple, AccentPink)),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            AuraLogo(modifier = Modifier.size(16.dp))
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .shadow(4.dp, RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                .background(AiBubbleColor, RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { i ->
                    val alpha = when (i) { 0 -> dotAlpha1; 1 -> dotAlpha2; else -> dotAlpha3 }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(AccentPurple.copy(alpha = alpha), CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun ChatBottomBar(
    inputText: String,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit
) {
    Surface(
        color = BgCard,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChanged,
                placeholder = {
                    Text("Command Aura...", color = TextSecondary, fontSize = 14.sp)
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = BgInput,
                    unfocusedContainerColor = BgInput,
                    focusedBorderColor = AccentPurple.copy(alpha = 0.6f),
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = AccentPurple
                ),
                maxLines = 4
            )

            Spacer(modifier = Modifier.width(10.dp))

            val canSend = inputText.isNotBlank()
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        brush = if (canSend)
                            Brush.linearGradient(listOf(AccentPurple, AccentPink))
                        else
                            Brush.linearGradient(listOf(Color(0xFF374151), Color(0xFF374151))),
                        shape = CircleShape
                    )
                    .clickable(enabled = canSend) { onSend() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = if (canSend) Color.White else Color(0xFF6B7280),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
