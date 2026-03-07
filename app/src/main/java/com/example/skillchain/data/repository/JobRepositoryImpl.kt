package com.example.skillchain.data.repository

import com.example.skillchain.domain.model.Job
import com.example.skillchain.domain.model.OperationMode
import com.example.skillchain.domain.model.ContractType
import com.example.skillchain.domain.repository.JobRepository
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JobRepositoryImpl @Inject constructor(
    private val postgrest: Postgrest,
    private val auth: Auth
) : JobRepository {

    override fun getJobs(
        query: String?,
        minSalary: Double?,
        mode: OperationMode?,
        type: ContractType?
    ): Flow<List<Job>> = flow {
        val response = postgrest["jobs"].select {
            filter {
                if (!query.isNullOrBlank()) {
                    ilike("title", "%$query%")
                }
                if (minSalary != null) {
                    gte("salary", minSalary)
                }
                if (mode != null) {
                    eq("operation_mode", mode.name)
                }
                if (type != null) {
                    eq("contract_type", type.name)
                }
            }
        }.decodeList<JobDto>()
        
        // Batch fetch profiles to avoid N+1 queries
        val authorIds = response.map { it.author_id }.distinct()
        val profilesMap = if (authorIds.isNotEmpty()) {
            postgrest["profiles"].select {
                filter {
                    isIn("id", authorIds)
                }
            }.decodeList<com.example.skillchain.domain.model.UserProfile>()
                .associateBy { it.id }
        } else {
            emptyMap()
        }

        val enrichedJobs = response.map { dto ->
            val authorProfile = profilesMap[dto.author_id]

            Job(
                id = dto.id,
                authorId = dto.author_id,
                authorName = authorProfile?.name ?: "User",
                title = dto.title,
                description = dto.description,
                salary = dto.salary,
                currency = dto.currency,
                salaryScale = dto.salary_scale,
                operationMode = OperationMode.valueOf(dto.operation_mode),
                contractType = ContractType.valueOf(dto.contract_type),
                durationMonths = dto.duration_months,
                applicationUrl = dto.application_url,
                createdAt = dto.created_at_long
            )
        }
        emit(enrichedJobs.sortedByDescending { it.createdAt })
    }

    override suspend fun createJob(job: Job) {
        val currentUserId = auth.currentSessionOrNull()?.user?.id ?: throw Exception("User not authenticated")
        
        val jobInsert = JobInsertDto(
            author_id = currentUserId,
            title = job.title,
            description = job.description,
            salary = job.salary,
            currency = job.currency,
            salary_scale = job.salaryScale,
            operation_mode = job.operationMode.name,
            contract_type = job.contractType.name,
            duration_months = job.durationMonths,
            application_url = job.applicationUrl
        )

        postgrest["jobs"].insert(jobInsert)
    }

    override suspend fun updateJob(job: Job) {
        val jobId = job.id ?: throw Exception("Job ID is required for update")
        val jobUpdate = JobInsertDto(
            author_id = job.authorId,
            title = job.title,
            description = job.description,
            salary = job.salary,
            currency = job.currency,
            salary_scale = job.salaryScale,
            operation_mode = job.operationMode.name,
            contract_type = job.contractType.name,
            duration_months = job.durationMonths,
            application_url = job.applicationUrl
        )

        postgrest["jobs"].update(jobUpdate) {
            filter {
                eq("id", jobId)
            }
        }
    }

    override suspend fun deleteJob(jobId: String) {
        postgrest["jobs"].delete {
            filter {
                eq("id", jobId)
            }
        }
    }
}

@kotlinx.serialization.Serializable
data class JobInsertDto(
    val author_id: String,
    val title: String,
    val description: String,
    val salary: Double,
    val currency: String,
    val salary_scale: String,
    val operation_mode: String,
    val contract_type: String,
    val duration_months: Int? = null,
    val application_url: String? = null
)

@kotlinx.serialization.Serializable
data class JobDto(
    val id: String,
    val author_id: String,
    val title: String,
    val description: String,
    val salary: Double,
    val currency: String,
    val salary_scale: String,
    val operation_mode: String,
    val contract_type: String,
    val duration_months: Int? = null,
    val application_url: String? = null,
    val created_at: String
) {
    val created_at_long: Long get() = try {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSSSSSSSXXX", java.util.Locale.US)
        format.parse(created_at)?.time ?: System.currentTimeMillis()
    } catch (e: Exception) {
        try {
             val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US)
             format.parse(created_at)?.time ?: System.currentTimeMillis()
        } catch (e2: Exception) {
            System.currentTimeMillis()
        }
    }
}
