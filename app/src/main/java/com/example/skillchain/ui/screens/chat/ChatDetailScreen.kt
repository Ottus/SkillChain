package com.example.skillchain.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.skillchain.domain.model.Message
import com.example.skillchain.domain.model.MessageType
import java.text.SimpleDateFormat
import java.util.*

import androidx.hilt.navigation.compose.hiltViewModel
import com.example.skillchain.ui.screens.wallet.WalletViewModel
import com.example.skillchain.ui.screens.wallet.PaymentSuccess
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import kotlinx.coroutines.launch
import com.example.skillchain.util.DateUtils
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    userId: String,
    intentSender: ActivityResultSender,
    onBackClick: () -> Unit = {},
    viewModel: ChatViewModel = hiltViewModel(),
    walletViewModel: WalletViewModel = hiltViewModel()
) {
    var messageText by remember { mutableStateOf("") }
    val messages by viewModel.messages.collectAsState()
    val recipientName by viewModel.recipientName.collectAsState()
    val walletState by walletViewModel.uiState.collectAsState()
    
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(walletState.error) {
        walletState.error?.let {
            snackbarHostState.showSnackbar(it)
        }
    }
    
    LaunchedEffect(userId) {
        viewModel.loadMessages(userId)
    }

    LaunchedEffect(Unit) {
        walletViewModel.paymentSuccess.collect { success ->
            viewModel.sendMessage(userId, "💸 Payment Successful!\nAmount: ${success.amount} SOL\nSignature: ${success.signature}\nExplorer: https://explorer.solana.com/tx/${success.signature}?cluster=devnet")
        }
    }

    // Typing status logic
    LaunchedEffect(messageText) {
        if (messageText.isNotEmpty()) {
            viewModel.setTypingStatus(userId, true)
            delay(2000) // Reset after 2 seconds of inactivity
            viewModel.setTypingStatus(userId, false)
        } else {
            viewModel.setTypingStatus(userId, false)
        }
    }

    val isOtherTyping by viewModel.isRecipientTyping.collectAsState()
    val scrollState = rememberLazyListState()

    // Auto-scroll to bottom
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            scrollState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { 
                    Column {
                        Text(
                            text = recipientName ?: "Chat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (isOtherTyping) {
                            Text(
                                "typing...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            val recipientWallet = viewModel.recipientWalletAddress.collectAsState().value
                            if (recipientWallet != null) {
                                Text(
                                    "Address: ${recipientWallet.take(6)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                },
                    actions = {
                        val recipientWallet = viewModel.recipientWalletAddress.collectAsState().value
                        var showPaymentConfirm by remember { mutableStateOf(false) }
                        var amountStr by remember { mutableStateOf("") }
                        val coroutineScope = rememberCoroutineScope()

                            IconButton(onClick = { 
                            android.util.Log.d("ChatDetailScreen", "Pay icon clicked. RecipientWallet: $recipientWallet")
                            if (!recipientWallet.isNullOrBlank()) {
                                android.util.Log.d("ChatDetailScreen", "Address found, showing confirm dialog")
                                amountStr = ""
                                showPaymentConfirm = true
                            } else {
                                android.util.Log.w("ChatDetailScreen", "Address IS NULL or blank. Showing snackbar.")
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = "Recipient has not linked a Solana wallet yet.",
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            }
                        }) {
                            Icon(Icons.Default.AttachMoney, contentDescription = "Pay")
                        }

                        if (showPaymentConfirm) {
                            AlertDialog(
                                onDismissRequest = { showPaymentConfirm = false },
                                title = { Text("Send SOL to ${recipientName ?: "User"}") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Enter the amount of SOL you want to send:")
                                        OutlinedTextField(
                                            value = amountStr,
                                            onValueChange = { amountStr = it.filter { c -> c.isDigit() || c == '.' } },
                                            label = { Text("Amount (SOL)") },
                                            placeholder = { Text("e.g. 0.5") },
                                            singleLine = true,
                                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
                                        )
                                    }
                                },
                                confirmButton = {
                                    val amount = amountStr.toDoubleOrNull()
                                    Button(
                                        onClick = {
                                            if (amount != null && amount > 0) {
                                                recipientWallet?.let {
                                                    walletViewModel.sendPayment(intentSender, it, amount)
                                                }
                                                showPaymentConfirm = false
                                            }
                                        },
                                        enabled = (amountStr.toDoubleOrNull() ?: 0.0) > 0
                                    ) {
                                        Text("Send")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showPaymentConfirm = false }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }
                    }
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    modifier = Modifier.navigationBarsPadding().imePadding()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp, max = 120.dp),
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        ) {
                            TextField(
                                value = messageText,
                                onValueChange = { messageText = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Type a message...", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                ),
                                maxLines = 4
                            )
                        }
                        FloatingActionButton(
                            onClick = {
                                if (messageText.isNotBlank()) {
                                    viewModel.sendMessage(userId, messageText)
                                    messageText = ""
                                }
                            },
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            elevation = FloatingActionButtonDefaults.elevation(0.dp)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Send", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                state = scrollState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val groupedMessages = messages.groupBy { DateUtils.formatChatDate(it.timestamp) }
                
                groupedMessages.forEach { (date, messageList) ->
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                Text(
                                    text = date,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    items(messageList) { message ->
                        MessageBubble(
                            message = message,
                            currentUserId = viewModel.currentUserId
                        )
                    }
                }
            }
        }

        if (walletState.isLoading) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Black.copy(alpha = 0.3f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
fun MessageBubble(message: Message, currentUserId: String?) {
    val isMe = message.senderId == currentUserId
    val alignment = if (isMe) Alignment.End else Alignment.Start
    
    // Glassmorphic / Premium Colors
    val containerColor = if (isMe) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    }
    val contentColor = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (isMe) Color.Transparent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)

    val bubbleShape = if (isMe) {
        RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp)
    } else {
        RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            color = containerColor,
            shape = bubbleShape,
            border = if (!isMe) BorderStroke(1.dp, borderColor) else null,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .drawBehind {
                    // Subtle tail drawing if desired, or just rely on shape
                }
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (message.type == MessageType.OFFER) {
                    Text(
                        "PROJECT OFFER", 
                        fontWeight = FontWeight.ExtraBold, 
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                
                Text(
                    text = message.text, 
                    style = MaterialTheme.typography.bodyLarge,
                    color = contentColor
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.5f)
                    )
                    
                    if (isMe) {
                        Icon(
                            imageVector = if (message.isRead) Icons.Default.DoneAll else Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (message.isRead) Color(0xFF4ADE80) else contentColor.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
    }
}
