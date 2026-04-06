package com.example.skillchain.util

import android.content.Context
import android.net.Uri
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import com.solana.mobilewalletadapter.clientlib.ConnectionIdentity
import com.solana.mobilewalletadapter.clientlib.TransactionResult
import com.solana.mobilewalletadapter.clientlib.protocol.MobileWalletAdapterClient
import com.solana.mobilewalletadapter.clientlib.RpcCluster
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
import org.sol4k.PublicKey
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private val IDENTITY = ConnectionIdentity(
            identityUri = Uri.parse("https://skillchain.app"),
            iconUri = Uri.parse("favicon.ico"),
            identityName = "SkillChain"
        )
    }

    private val walletAdapter = MobileWalletAdapter(IDENTITY)

    suspend fun connect(sender: ActivityResultSender): ConnectionResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        android.util.Log.d("WalletManager", "Starting connect process at $startTime ms")
        try {
            android.util.Log.d("WalletManager", "Calling walletAdapter.transact (intent trigger)...")
            val result = walletAdapter.transact(sender) {
                authorize(
                    identityUri = IDENTITY.identityUri!!,
                    iconUri = IDENTITY.iconUri!!,
                    identityName = IDENTITY.identityName,
                    rpcCluster = RpcCluster.Devnet
                )
            }

            android.util.Log.d("WalletManager", "Transact result received: ${result}")
            when (result) {
                is TransactionResult.Success -> {
                    val authResult = result.payload
                    android.util.Log.d("WalletManager", "TransactionResult.Success payload: $authResult")
                    val account = authResult.accounts.firstOrNull()
                    if (account != null) {
                        val address = org.sol4k.PublicKey(account.publicKey).toBase58()
                        android.util.Log.d("WalletManager", "Capture successful for address: $address")
                        ConnectionResult.Success(
                            address = address,
                            authToken = authResult.authToken
                        )
                    } else {
                        android.util.Log.e("WalletManager", "Success but no accounts returned")
                        ConnectionResult.Error("No accounts returned by wallet")
                    }
                }
                is TransactionResult.Failure -> {
                    android.util.Log.e("WalletManager", "TransactionResult.Failure: ${result.message}")
                    ConnectionResult.Error(result.message)
                }
                is TransactionResult.NoWalletFound -> {
                    android.util.Log.e("WalletManager", "TransactionResult.NoWalletFound")
                    ConnectionResult.Error("No wallet found")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("WalletManager", "CRITICAL: Connect process thrown exception: ${e.message}", e)
            ConnectionResult.Error("Connection aborted: ${e.message}")
        } finally {
            android.util.Log.d("WalletManager", "Connect process finished.")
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
                    identityName = IDENTITY.identityName,
                    rpcCluster = RpcCluster.Devnet
                )
            }
            signAndSendTransactions(arrayOf(transaction))
        }
    }

    /**
     * Fetches a recent blockhash from the Solana Devnet RPC.
     */
    suspend fun fetchRecentBlockhash(): String = withContext(Dispatchers.IO) {
        val client = HttpClient(io.ktor.client.engine.okhttp.OkHttp) {
            engine {
                config {
                    connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    writeTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                }
            }
        }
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
        android.util.Log.d("WalletManager", "Building tx: from=$fromPublicKey to=$toPublicKey lamports=$lamports blockhash=$recentBlockhash")

        // Decode keys and blockhash from Base58
        val fromKeyBytes  = Base58.decode(fromPublicKey)
        val toKeyBytes    = Base58.decode(toPublicKey)
        val blockhashBytes = Base58.decode(recentBlockhash)
        // SystemProgram address = 11111111111111111111111111111111
        val systemProgramBytes = ByteArray(32) // 32 zero bytes

        // ─── Build the Solana transaction message ───────────────────────────
        // Spec: https://docs.solana.com/developing/programming-model/transactions
        //
        // Message layout:
        //   [3 bytes] header: numRequiredSigners=1, numReadonlySigned=0, numReadonlyUnsigned=1
        //   [compact-u16 + accounts] account keys: feePayer, to, SystemProgram
        //   [32 bytes] recent blockhash
        //   [compact-u16 + instructions] instructions

        // Header (3 bytes)
        val header = byteArrayOf(
            0x01,  // numRequiredSignatures = 1 (feePayer)
            0x00,  // numReadonlySignedAccounts = 0
            0x01   // numReadonlyUnsignedAccounts = 1 (SystemProgram is readonly)
        )

        // Account keys: [from, to, SystemProgram] — 3 accounts
        val numAccounts = compactU16(3)
        val accountKeys = numAccounts + fromKeyBytes + toKeyBytes + systemProgramBytes

        // Recent blockhash (32 bytes)

        // SystemProgram Transfer instruction:
        //   programIdIndex = 2 (SystemProgram = 3rd account)
        //   accounts = [0, 1] (from=index0, to=index1)
        //   data = [2, 0, 0, 0] (instruction index 2 = Transfer) + lamports as little-endian u64
        val instructionData = byteArrayOf(2, 0, 0, 0) + lamports.toLittleEndianBytes()

        val instruction =
            byteArrayOf(0x02) +              // programIdIndex = 2
            compactU16(2) +                  // num accounts in instruction
            byteArrayOf(0x00, 0x01) +        // account indices: from=0, to=1
            compactU16(instructionData.size) + // data length
            instructionData

        val numInstructions = compactU16(1)
        val message = header + accountKeys + blockhashBytes + numInstructions + instruction

        // ─── Build full wire-format transaction ─────────────────────────────
        // Wire format: [compact-u16 sig count=1][64 zero bytes sig slot][message]
        val sigCount = compactU16(1)          // 1 signature slot
        val emptySig = ByteArray(64)           // 64 zero bytes
        val wireFormat = sigCount + emptySig + message

        android.util.Log.d("WalletManager", "Built wire-format tx: ${wireFormat.size} bytes (msg=${message.size})")
        return wireFormat
    }

    /** Encode an unsigned integer as Solana compact-u16 */
    private fun compactU16(value: Int): ByteArray {
        if (value < 0x80) return byteArrayOf(value.toByte())
        if (value < 0x4000) return byteArrayOf(
            ((value and 0x7F) or 0x80).toByte(),
            (value shr 7).toByte()
        )
        return byteArrayOf(
            ((value and 0x7F) or 0x80).toByte(),
            (((value shr 7) and 0x7F) or 0x80).toByte(),
            (value shr 14).toByte()
        )
    }

    /** Encode a Long as 8-byte little-endian */
    private fun Long.toLittleEndianBytes(): ByteArray {
        val buf = ByteArray(8)
        var v = this
        for (i in 0 until 8) { buf[i] = (v and 0xFF).toByte(); v = v shr 8 }
        return buf
    }

    suspend fun sendDirectPayment(
        sender: ActivityResultSender,
        authToken: String?,
        toAddress: String,
        amountLamports: Long
    ): TransactionResult<DirectPaymentResult> = withContext(Dispatchers.IO) {
        android.util.Log.d("WalletManager", "Initiating direct payment to $toAddress for $amountLamports lamports")

        // Fetch blockhash BEFORE opening the MWA session.
        // Fetching it inside the transact block caused the devnet RPC timeout (~87s)
        // to kill the wallet WebSocket session before the transaction could be sent.
        // Auth is fast (<2s in practice), so a fresh blockhash is safe to use.
        android.util.Log.d("WalletManager", "Fetching blockhash before MWA session...")
        val blockhash = fetchRecentBlockhash()
        android.util.Log.d("WalletManager", "Blockhash obtained: $blockhash")

        walletAdapter.transact(sender) {
            android.util.Log.d("WalletManager", "MWA transact block started — authenticating...")
            var finalAuthToken: String? = null

            val accounts = try {
                if (authToken != null) {
                    android.util.Log.d("WalletManager", "Attempting reauthorize...")
                    val res = reauthorize(
                        identityUri = IDENTITY.identityUri!!,
                        iconUri = IDENTITY.iconUri!!,
                        identityName = IDENTITY.identityName,
                        authToken = authToken
                    )
                    finalAuthToken = res.authToken
                    res.accounts
                } else {
                    android.util.Log.d("WalletManager", "Attempting authorize...")
                    val res = authorize(
                        identityUri = IDENTITY.identityUri!!,
                        iconUri = IDENTITY.iconUri!!,
                        identityName = IDENTITY.identityName,
                        rpcCluster = RpcCluster.Devnet
                    )
                    finalAuthToken = res.authToken
                    res.accounts
                }
            } catch (e: Exception) {
                android.util.Log.e("WalletManager", "Auth/Reauth failed: ${e.message} — falling back to fresh authorize")
                val res = authorize(
                    identityUri = IDENTITY.identityUri!!,
                    iconUri = IDENTITY.iconUri!!,
                    identityName = IDENTITY.identityName,
                    rpcCluster = RpcCluster.Devnet
                )
                finalAuthToken = res.authToken
                res.accounts
            }

            val fromAddress = org.sol4k.PublicKey(accounts.first().publicKey).toBase58()
            android.util.Log.d("WalletManager", "Auth successful. Sender: $fromAddress")

            val txBytes = createTransferTransaction(
                fromPublicKey = fromAddress,
                toPublicKey = toAddress,
                lamports = amountLamports,
                recentBlockhash = blockhash
            )
            android.util.Log.d("WalletManager", "Transaction built (${txBytes.size} bytes). Requesting wallet to sign & send...")

            val signRes = signAndSendTransactions(arrayOf(txBytes))
            val sigCount = signRes.signatures.size
            android.util.Log.d("WalletManager", "signAndSendTransactions returned $sigCount signature(s)")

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
