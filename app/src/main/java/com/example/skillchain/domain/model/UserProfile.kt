package com.example.skillchain.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class UserProfile(
    val id: String,
    val email: String? = null,
    @SerialName("wallet_address")
    val walletAddress: String? = null,
    val name: String? = "User",
    val bio: String? = null,
    val skills: List<String> = emptyList(),
    @SerialName("hourly_rate")
    val hourlyRate: Double? = null,
    @SerialName("portfolio_links")
    val portfolioLinks: List<String> = emptyList(),
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    val experience: List<Experience> = emptyList(),
    val education: List<Education> = emptyList(),
    val certificates: List<Certificate> = emptyList()
)

@Serializable
data class Experience(
    val title: String,
    val company: String,
    @SerialName("employment_type")
    val employmentType: String? = null,
    val location: String? = null,
    @SerialName("start_date")
    val startDate: String? = null,
    @SerialName("end_date")
    val endDate: String? = null,
    val description: String? = null,
    @SerialName("currently_working")
    val currentlyWorking: Boolean = false
)

@Serializable
data class Education(
    val school: String,
    val degree: String? = null,
    @SerialName("field_of_study")
    val fieldOfStudy: String? = null,
    @SerialName("start_date")
    val startDate: String? = null,
    @SerialName("end_date")
    val endDate: String? = null,
    val description: String? = null
)

@Serializable
data class Certificate(
    val name: String,
    @SerialName("issuing_organization")
    val issuingOrganization: String,
    @SerialName("issue_date")
    val issueDate: String? = null,
    @SerialName("credential_url")
    val credentialUrl: String? = null
)
