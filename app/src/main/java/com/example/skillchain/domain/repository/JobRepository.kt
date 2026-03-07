package com.example.skillchain.domain.repository

import com.example.skillchain.domain.model.Job
import kotlinx.coroutines.flow.Flow

interface JobRepository {
    fun getJobs(
        query: String? = null,
        minSalary: Double? = null,
        mode: com.example.skillchain.domain.model.OperationMode? = null,
        type: com.example.skillchain.domain.model.ContractType? = null
    ): Flow<List<Job>>
    suspend fun createJob(job: Job)
    suspend fun updateJob(job: Job)
    suspend fun deleteJob(jobId: String)
}
