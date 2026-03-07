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
import kotlinx.coroutines.launch
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.*
import javax.inject.Inject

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
    private val walletManager: WalletManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(WalletUiState())
    val uiState: StateFlow<WalletUiState> = _uiState.asStateFlow()

    fun connectWallet(sender: ActivityResultSender) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            when (val result = walletManager.connect(sender)) {
                is ConnectionResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        address = result.address,
                        authToken = result.authToken,
                        isLoading = false
                    )
                    fetchBalance(result.address)
                    fetchTransactions(result.address)
                }

                is ConnectionResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        error = result.message,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun disconnectWallet() {
        _uiState.value = WalletUiState()
    }

    fun sendPayment(sender: ActivityResultSender, toAddress: String, amount: Double) {
        val authToken = uiState.value.authToken ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            // Construction logic (simplified for demo)
            val tx = walletManager.createTransferTransaction(
                fromPublicKey = uiState.value.address ?: "",
                toPublicKey = toAddress,
                lamports = (amount * 1_000_000_000).toLong(),
                recentBlockhash = "dummy_blockhash"
            )

            val result = walletManager.signAndSendTransaction(sender, authToken, tx)
            when (result) {
                is com.solana.mobilewalletadapter.clientlib.TransactionResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    // Log success or update UI
                }

                is com.solana.mobilewalletadapter.clientlib.TransactionResult.Failure -> {
                    _uiState.update { it.copy(isLoading = false, error = result.message) }
                }

                else -> {
                    _uiState.update { it.copy(isLoading = false, error = "Transaction cancelled") }
                }
            }
        }
    }

    private fun fetchBalance(address: String) {
        viewModelScope.launch {
            try {
                val client = HttpClient()
                val response = client.post("https://api.mainnet-beta.solana.com") {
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
                val client = HttpClient()
                val response = client.post("https://api.mainnet-beta.solana.com") {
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
}