package com.example.skillchain.util

import io.github.jan.supabase.exceptions.RestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.net.ConnectException
import java.net.UnknownHostException

/**
 * Extension function to map technical exceptions to user-friendly messages.
 */
fun Throwable.toUserFriendlyMessage(): String {
    return when {
        this is UnknownHostException || 
        this is ConnectException -> "No internet connection. Please check your network and try again."
        
        this is HttpRequestTimeoutException -> "The request timed out. Please try again later."
        
        this is RestException -> {
            // Handle specific Supabase REST errors if needed
            "Server error: ${this.message ?: "Something went wrong"}"
        }
        
        this.message?.contains("Unable to resolve host", ignoreCase = true) == true -> 
            "No internet connection. Please check your network and try again."
            
        else -> this.message ?: "An unexpected error occurred. Please try again."
    }
}
