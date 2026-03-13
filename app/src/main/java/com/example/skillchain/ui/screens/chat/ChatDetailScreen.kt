package com.example.skillchain.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
                        Text(recipientName ?: "Chat with ${userId.take(8)}...")
                        val recipientWallet = viewModel.recipientWalletAddress.collectAsState().value
                        if (recipientWallet != null) {
                            Text(
                                "Address: ${recipientWallet.take(6)}...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                "No wallet linked",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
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
                Surface(tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .padding(8.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Type a message...") },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                        IconButton(onClick = {
                            if (messageText.isNotBlank()) {
                                viewModel.sendMessage(userId, messageText)
                                messageText = ""
                            }
                        }) {
                            Icon(Icons.Default.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages) { message ->
                    MessageBubble(
                        message = message,
                        currentUserId = viewModel.currentUserId
                    )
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
    val containerColor = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val contentColor = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = if (isMe) {
        RoundedCornerShape(16.dp, 16.dp, 0.dp, 16.dp)
    } else {
        RoundedCornerShape(16.dp, 16.dp, 16.dp, 0.dp)
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = alignment) {
        Surface(
            color = containerColor,
            contentColor = contentColor,
            shape = shape,
            tonalElevation = 1.dp
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (message.type == MessageType.OFFER) {
                    Text("Project Offer", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.6f)
                )
            }
        }
    }
}
