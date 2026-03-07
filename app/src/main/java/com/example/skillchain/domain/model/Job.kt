package com.example.skillchain.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Job(
    val id: String? = null,
    val authorId: String,
    val authorName: String? = null,
    val title: String,
    val description: String,
    val salary: Double,
    val currency: String, // USD, EUR, GBP, CNY, NGN
    val salaryScale: String, // e.g., "per month", "per year"
    val operationMode: OperationMode,
    val contractType: ContractType,
    val durationMonths: Int? = null, // Only for CONTRACT
    val applicationUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

enum class OperationMode {
    REMOTE, ONSITE, HYBRID
}

enum class ContractType {
    FULL_TIME, CONTRACT
}
