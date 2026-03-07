package com.example.skillchain.util

import android.content.Context
import android.net.Uri
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import com.solana.mobilewalletadapter.clientlib.ConnectionIdentity
import com.solana.mobilewalletadapter.clientlib.TransactionResult
import com.solana.mobilewalletadapter.clientlib.protocol.MobileWalletAdapterClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val walletAdapter = MobileWalletAdapter(
        connectionIdentity = ConnectionIdentity(
            identityUri = Uri.parse("https://skillchain.app"),
            iconUri = Uri.parse("favicon.ico"),
            identityName = "SkillChain"
        )
    )

    suspend fun connect(sender: ActivityResultSender): ConnectionResult = withContext(Dispatchers.IO) {
        try {
            val result = walletAdapter.transact(sender) {
                authorize(
                    identityUri = Uri.parse("https://skillchain.app"),
                    iconUri = Uri.parse("favicon.ico"),
                    identityName = "SkillChain"
                )
            }

            when (result) {
                is TransactionResult.Success -> {
                    val authResult = result.payload
                    ConnectionResult.Success(
                        address = Base58.encode(authResult.accounts.first().publicKey),
                        authToken = authResult.authToken
                    )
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
        authToken: String,
        transaction: ByteArray
    ): TransactionResult<MobileWalletAdapterClient.SignAndSendTransactionsResult> = withContext(Dispatchers.IO) {
        walletAdapter.transact(sender) {
            reauthorize(
                identityUri = Uri.parse("https://skillchain.app"),
                iconUri = Uri.parse("favicon.ico"),
                identityName = "SkillChain",
                authToken = authToken
            )
            signAndSendTransactions(arrayOf(transaction))
        }
    }

    // Helper to create a dummy transfer transaction for demonstration
    // In production, use a library like 'solanaj' or 'solanakt' to build the 'ByteArray'
    fun createTransferTransaction(
        fromPublicKey: String,
        toPublicKey: String,
        lamports: Long,
        recentBlockhash: String
    ): ByteArray {
        // This is a placeholder. Real implementation would build the Solana transaction packet.
        return "fake_transaction_payload".toByteArray()
    }
}

sealed class ConnectionResult {
    data class Success(val address: String, val authToken: String) : ConnectionResult()
    data class Error(val message: String) : ConnectionResult()
}
