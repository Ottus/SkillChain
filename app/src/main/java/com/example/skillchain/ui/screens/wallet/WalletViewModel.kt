package com.example.skillchain.ui.screens.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillchain.util.ConnectionResult
import com.example.skillchain.util.WalletManager
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import com.example.skillchain.util.toUserFriendlyMessage

import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.*
import javax.inject.Inject

data class PaymentSuccess(val signature: String, val amount: Double)

data class WalletUiState(
    val address: String? = null,
    val authToken: String? = null,
    val balance: Double? = null,
    val transactions: List<Transaction> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

@kotlinx.serialization.Serializable
data class Transaction(
    val signature: String,
    val slot: Long,
    val blockTime: Long? = null,
    val err: String? = null
)

@HiltViewModel
class WalletViewModel @Inject constructor(
    private val walletManager: WalletManager,
    private val profileRepository: com.example.skillchain.domain.repository.ProfileRepository,
    private val auth: io.github.jan.supabase.auth.Auth
) : ViewModel() {

    private val _uiState = MutableStateFlow(WalletUiState())
    val uiState: StateFlow<WalletUiState> = _uiState.asStateFlow()

    private val _paymentSuccess = MutableSharedFlow<PaymentSuccess>()
    val paymentSuccess: SharedFlow<PaymentSuccess> = _paymentSuccess.asSharedFlow()

    private var lastAttemptedAmount: Double = 0.0

    fun connectWallet(sender: ActivityResultSender) {
        if (_uiState.value.isLoading) {
            android.util.Log.w("WalletViewModel", "connectWallet called while already loading, ignoring.")
            return
        }

        android.util.Log.d("WalletViewModel", "connectWallet initiated...")
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = walletManager.connect(sender)) {
                is ConnectionResult.Success -> {
                    android.util.Log.d("WalletViewModel", "Connection successful! Capture processing for address: ${result.address}")
                    _uiState.update { it.copy(
                        address = result.address,
                        authToken = result.authToken,
                        isLoading = false,
                        error = null
                    ) }
                    android.util.Log.d("WalletViewModel", "State updated with address. Now fetching balance...")
                    fetchBalance(result.address)
                    fetchTransactions(result.address)
                    syncProfileWallet(result.address)
                }
                is ConnectionResult.Error -> {
                    android.util.Log.e("WalletViewModel", "Connection failed with error: ${result.message}")
                    val displayError = if (result.message.contains("Connection refused", ignoreCase = true) || 
                                     result.message.contains("ECONNREFUSED", ignoreCase = true)) {
                        "Connection refused. Please ensure your wallet app (Phantom/Solflare) is open and unlocked."
                    } else if (result.message.contains("Broken pipe", ignoreCase = true)) {
                        "Connection lost (Broken pipe). Your phone may be freezing the app. Please turn off Power Saving."
                    } else if (result.message.contains("cancelled", ignoreCase = true) && result.message.contains("association", ignoreCase = true)) {
                        "Connection cancelled by wallet (Phantom). Try unlocking Phantom first or check if SkillChain is whitelisted in Phantom's Settings > Connected Apps."
                    } else {
                        result.message
                    }
                    _uiState.update { it.copy(error = displayError, isLoading = false) }
                }
            }
        }
    }

    fun disconnectWallet() {
        _uiState.value = WalletUiState()
    }

    fun sendPayment(sender: ActivityResultSender, toAddress: String, amount: Double) {
        lastAttemptedAmount = amount
        val currentAuthToken = uiState.value.authToken
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            try {
                when (val result = walletManager.sendDirectPayment(
                    sender = sender,
                    authToken = currentAuthToken,
                    toAddress = toAddress,
                    amountLamports = (amount * 1_000_000_000).toLong()
                )) {
                    is com.solana.mobilewalletadapter.clientlib.TransactionResult.Success -> {
                        val payload = result.payload
                        if (payload is com.example.skillchain.util.DirectPaymentResult.Success) {
                            // Update state with potentially new auth data from the payment session
                            _uiState.update { it.copy(
                                address = payload.address,
                                authToken = payload.authToken,
                                isLoading = false 
                            ) }
                            
                            // Refresh balance if we have the address
                            fetchBalance(payload.address)
                            syncProfileWallet(payload.address)

                            // Emit success event with signature and saved amount
                            payload.result.signatures.firstOrNull()?.let { sig ->
                                val sigBase58 = com.example.skillchain.util.Base58.encode(sig)
                                _paymentSuccess.emit(PaymentSuccess(sigBase58, lastAttemptedAmount))
                            }
                        } else {
                             _uiState.update { it.copy(isLoading = false) }
                        }
                    }

                    is com.solana.mobilewalletadapter.clientlib.TransactionResult.Failure -> {
                        _uiState.update { it.copy(isLoading = false, error = result.message) }
                    }

                    is com.solana.mobilewalletadapter.clientlib.TransactionResult.NoWalletFound -> {
                        _uiState.update { it.copy(isLoading = false, error = "No wallet app found") }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("WalletViewModel", "Payment failed: ${e.message}")
                _uiState.update { it.copy(isLoading = false, error = "Payment failed: ${e.toUserFriendlyMessage()}") }
            }
        }
    }

    private fun fetchBalance(address: String) {
        viewModelScope.launch {
            try {
                val client = HttpClient(io.ktor.client.engine.okhttp.OkHttp)
                val response = client.post("https://api.devnet.solana.com") {
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject {
                        put("jsonrpc", "2.0")
                        put("id", 1)
                        put("method", "getBalance")
                        putJsonArray("params") {
                            add(address)
                        }
                    }.toString())
                }
                val responseText = response.bodyAsText()
                val json = Json.parseToJsonElement(responseText).jsonObject
                val balanceLamports =
                    json["result"]?.jsonObject?.get("value")?.jsonPrimitive?.long ?: 0L
                _uiState.update { it.copy(balance = balanceLamports / 1_000_000_000.0) }
            } catch (e: Exception) {
                // Silently fail balance fetch
            }
        }
    }

    private fun fetchTransactions(address: String) {
        viewModelScope.launch {
            try {
                val client = HttpClient(io.ktor.client.engine.okhttp.OkHttp)
                val response = client.post("https://api.devnet.solana.com") {
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject {
                        put("jsonrpc", "2.0")
                        put("id", 1)
                        put("method", "getSignaturesForAddress")
                        putJsonArray("params") {
                            add(address)
                            add(buildJsonObject { put("limit", 10) })
                        }
                    }.toString())
                }
                val responseText = response.bodyAsText()
                val json = Json.parseToJsonElement(responseText).jsonObject
                val resultArr = json["result"]?.jsonArray

                val transactions = resultArr?.map {
                    val obj = it.jsonObject
                    Transaction(
                        signature = obj["signature"]?.jsonPrimitive?.content ?: "",
                        slot = obj["slot"]?.jsonPrimitive?.long ?: 0L,
                        blockTime = obj["blockTime"]?.jsonPrimitive?.longOrNull,
                        err = obj["err"]?.toString()
                    )
                } ?: emptyList()

                _uiState.update { it.copy(transactions = transactions) }
            } catch (e: Exception) {
                // Silently fail transaction fetch
            }
        }
    }

    private fun syncProfileWallet(address: String) {
        val userId = auth.currentSessionOrNull()?.user?.id ?: return
        viewModelScope.launch {
            try {
                val profile = profileRepository.getProfile(userId)
                if (profile != null && profile.walletAddress != address) {
                    profileRepository.updateProfile(profile.copy(walletAddress = address))
                    android.util.Log.d("WalletViewModel", "Synced wallet address to profile")
                }
            } catch (e: Exception) {
                android.util.Log.e("WalletViewModel", "Failed to sync wallet: ${e.message}")
            }
        }
    }
}