package com.example.skillchain.ui.screens.jobs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillchain.domain.model.Job
import com.example.skillchain.domain.repository.JobRepository
import io.github.jan.supabase.auth.Auth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.example.skillchain.util.toUserFriendlyMessage
import javax.inject.Inject

@HiltViewModel
class JobsViewModel @Inject constructor(
    private val jobRepository: JobRepository,
    private val auth: Auth
) : ViewModel() {

    private val _uiState = MutableStateFlow<JobsUiState>(JobsUiState.Loading)
    val uiState: StateFlow<JobsUiState> = _uiState.asStateFlow()

    val currentUserId: String? = auth.currentSessionOrNull()?.user?.id

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedMode = MutableStateFlow<com.example.skillchain.domain.model.OperationMode?>(null)
    val selectedMode: StateFlow<com.example.skillchain.domain.model.OperationMode?> = _selectedMode.asStateFlow()

    private val _selectedType = MutableStateFlow<com.example.skillchain.domain.model.ContractType?>(null)
    val selectedType: StateFlow<com.example.skillchain.domain.model.ContractType?> = _selectedType.asStateFlow()

    private val _minSalary = MutableStateFlow<Double?>(null)
    val minSalary: StateFlow<Double?> = _minSalary.asStateFlow()

    init {
        loadJobs()
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        loadJobs()
    }

    fun onMinSalaryChange(salary: Double?) {
        _minSalary.value = salary
        loadJobs()
    }

    fun onModeChange(mode: com.example.skillchain.domain.model.OperationMode?) {
        _selectedMode.value = mode
        loadJobs()
    }

    fun onTypeChange(type: com.example.skillchain.domain.model.ContractType?) {
        _selectedType.value = type
        loadJobs()
    }

    fun loadJobs() {
        viewModelScope.launch {
            _uiState.value = JobsUiState.Loading
            try {
                jobRepository.getJobs(
                    query = _searchQuery.value.takeIf { it.isNotBlank() },
                    minSalary = _minSalary.value,
                    mode = _selectedMode.value,
                    type = _selectedType.value
                ).collect { jobs ->
                    _uiState.value = JobsUiState.Success(jobs)
                }
            } catch (e: Exception) {
                _uiState.value = JobsUiState.Error(e.toUserFriendlyMessage())
            }
        }
    }

    fun createJob(job: Job, onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                jobRepository.createJob(job)
                onSuccess()
                loadJobs()
            } catch (e: Exception) {
                _uiState.value = JobsUiState.Error("Failed to post job: ${e.toUserFriendlyMessage()}")
            }
        }
    }

    fun updateJob(job: Job, onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                jobRepository.updateJob(job)
                onSuccess()
                loadJobs()
            } catch (e: Exception) {
                _uiState.value = JobsUiState.Error("Failed to update job: ${e.toUserFriendlyMessage()}")
            }
        }
    }

    fun deleteJob(jobId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                jobRepository.deleteJob(jobId)
                onSuccess()
                loadJobs()
            } catch (e: Exception) {
                _uiState.value = JobsUiState.Error("Failed to delete job: ${e.toUserFriendlyMessage()}")
            }
        }
    }
}

sealed interface JobsUiState {
    data object Loading : JobsUiState
    data class Success(val jobs: List<Job>) : JobsUiState
    data class Error(val message: String) : JobsUiState
}
