package com.example.skillchain.util

import android.content.Context
import android.net.Uri
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import com.solana.mobilewalletadapter.clientlib.ConnectionIdentity
import com.solana.mobilewalletadapter.clientlib.TransactionResult
import com.solana.mobilewalletadapter.clientlib.protocol.MobileWalletAdapterClient
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import org.sol4k.Transaction
import org.sol4k.PublicKey
import org.sol4k.instruction.TransferInstruction
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private val IDENTITY = ConnectionIdentity(
            identityUri = Uri.parse("https://skillchain.app/"),
            iconUri = Uri.parse("https://skillchain.app/favicon.ico"),
            identityName = "SkillChain"
        )
    }

    private val walletAdapter = MobileWalletAdapter(IDENTITY)

    suspend fun connect(sender: ActivityResultSender): ConnectionResult = withContext(Dispatchers.IO) {
        try {
            val result = walletAdapter.transact(sender) {
                authorize(
                    identityUri = IDENTITY.identityUri!!,
                    iconUri = IDENTITY.iconUri!!,
                    identityName = IDENTITY.identityName
                )
            }

            when (result) {
                is TransactionResult.Success -> {
                    val authResult = result.payload
                    val account = authResult.accounts.firstOrNull()
                    if (account != null) {
                        ConnectionResult.Success(
                            address = Base58.encode(account.publicKey),
                            authToken = authResult.authToken
                        )
                    } else {
                        ConnectionResult.Error("No accounts returned by wallet")
                    }
                }
                is TransactionResult.Failure -> ConnectionResult.Error(result.message)
                is TransactionResult.NoWalletFound -> ConnectionResult.Error("No wallet found")
            }
        } catch (e: Exception) {
            ConnectionResult.Error("Connection aborted: ${e.message}")
        }
    }

    suspend fun signAndSendTransaction(
        sender: ActivityResultSender,
        authToken: String?,
        transaction: ByteArray
    ): TransactionResult<MobileWalletAdapterClient.SignAndSendTransactionsResult> = withContext(Dispatchers.IO) {
        walletAdapter.transact(sender) {
            if (authToken != null) {
                reauthorize(
                    identityUri = IDENTITY.identityUri!!,
                    iconUri = IDENTITY.iconUri!!,
                    identityName = IDENTITY.identityName,
                    authToken = authToken
                )
            } else {
                authorize(
                    identityUri = IDENTITY.identityUri!!,
                    iconUri = IDENTITY.iconUri!!,
                    identityName = IDENTITY.identityName
                )
            }
            signAndSendTransactions(arrayOf(transaction))
        }
    }

    /**
     * Fetches a recent blockhash from the Solana Devnet RPC.
     */
    suspend fun fetchRecentBlockhash(): String = withContext(Dispatchers.IO) {
        val client = HttpClient(io.ktor.client.engine.okhttp.OkHttp) // OkHttp already used
        try {
            android.util.Log.d("WalletManager", "Fetching recent blockhash...")
            val response = client.post("https://api.devnet.solana.com") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("jsonrpc", "2.0")
                    put("id", 1)
                    put("method", "getLatestBlockhash")
                    putJsonArray("params") {
                        add(buildJsonObject { put("commitment", "confirmed") })
                    }
                }.toString())
            }
            val responseText = response.bodyAsText()
            android.util.Log.d("WalletManager", "Blockhash response: $responseText")
            val json = Json.parseToJsonElement(responseText).jsonObject
            json["result"]?.jsonObject?.get("value")?.jsonObject?.get("blockhash")?.jsonPrimitive?.content
                ?: throw Exception("Invalid blockhash response: $responseText")
        } finally {
            client.close()
        }
    }

    /**
     * Builds a real Solana SOL transfer transaction using sol4k.
     */
    fun createTransferTransaction(
        fromPublicKey: String,
        toPublicKey: String,
        lamports: Long,
        recentBlockhash: String
    ): ByteArray {
        android.util.Log.d("WalletManager", "Building tx with sol4k: from=$fromPublicKey, to=$toPublicKey, lamports=$lamports")
        
        val transaction = Transaction(
            recentBlockhash = recentBlockhash,
            instructions = listOf(
                TransferInstruction(
                    from = PublicKey(fromPublicKey),
                    to = PublicKey(toPublicKey),
                    lamports = lamports
                )
            ),
            feePayer = PublicKey(fromPublicKey)
        )

        // Serialize for MWA: sol4k's serialize() returns the message + empty signature space
        return transaction.serialize()
    }

    suspend fun sendDirectPayment(
        sender: ActivityResultSender,
        authToken: String?,
        toAddress: String,
        amountLamports: Long
    ): TransactionResult<DirectPaymentResult> = withContext(Dispatchers.IO) {
        android.util.Log.d("WalletManager", "Initiating direct payment to $toAddress")
        
        val blockhash = fetchRecentBlockhash()
        
        walletAdapter.transact(sender) {
            android.util.Log.d("WalletManager", "MWA transact block started")
            var finalAuthToken: String? = null
            
            // Helpful for wallets to know we want Devnet
            // Usage depends on library version, but often handled via the request context
            
            val accounts = try {
                if (authToken != null) {
                    android.util.Log.d("WalletManager", "Attempting reauthorize...")
                    val startTime = System.currentTimeMillis()
                    val res = reauthorize(
                        identityUri = IDENTITY.identityUri!!,
                        iconUri = IDENTITY.iconUri!!,
                        identityName = IDENTITY.identityName,
                        authToken = authToken
                    )
                    android.util.Log.d("WalletManager", "Reauthorize took ${System.currentTimeMillis() - startTime}ms")
                    finalAuthToken = res.authToken
                    res.accounts
                } else {
                    android.util.Log.d("WalletManager", "Attempting authorize...")
                    val startTime = System.currentTimeMillis()
                    val res = authorize(
                        identityUri = IDENTITY.identityUri!!,
                        iconUri = IDENTITY.iconUri!!,
                        identityName = IDENTITY.identityName
                    )
                    android.util.Log.d("WalletManager", "Authorize took ${System.currentTimeMillis() - startTime}ms")
                    finalAuthToken = res.authToken
                    res.accounts
                }
            } catch (e: Exception) {
                android.util.Log.e("WalletManager", "Auth/Reauth failed: ${e.message}")
                android.util.Log.d("WalletManager", "Fallback to fresh authorize...")
                val res = authorize(
                    identityUri = IDENTITY.identityUri!!,
                    iconUri = IDENTITY.iconUri!!,
                    identityName = IDENTITY.identityName
                )
                finalAuthToken = res.authToken
                res.accounts
            }

            android.util.Log.d("WalletManager", "Auth successful, building tx...")
            val fromAddress = Base58.encode(accounts.first().publicKey)
            val txBytes = createTransferTransaction(
                fromPublicKey = fromAddress,
                toPublicKey = toAddress,
                lamports = amountLamports,
                recentBlockhash = blockhash
            )

            android.util.Log.d("WalletManager", "Sending signAndSendTransactions request (size: ${txBytes.size})")
            val signRes = signAndSendTransactions(arrayOf(txBytes))
            android.util.Log.d("WalletManager", "Transaction sent successfully!")
            DirectPaymentResult.Success(signRes, finalAuthToken!!, fromAddress)
        }
    }
}

sealed class DirectPaymentResult {
    data class Success(
        val result: MobileWalletAdapterClient.SignAndSendTransactionsResult,
        val authToken: String,
        val address: String
    ) : DirectPaymentResult()
}

sealed class ConnectionResult {
    data class Success(val address: String, val authToken: String) : ConnectionResult()
    data class Error(val message: String) : ConnectionResult()
}
