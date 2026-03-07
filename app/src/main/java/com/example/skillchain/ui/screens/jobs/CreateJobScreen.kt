package com.example.skillchain.ui.screens.jobs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.skillchain.domain.model.Job
import com.example.skillchain.domain.model.OperationMode
import com.example.skillchain.domain.model.ContractType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateJobScreen(
    jobId: String? = null,
    onBackClick: () -> Unit,
    viewModel: JobsViewModel = hiltViewModel()
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var salary by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("USD") }
    var salaryScale by remember { mutableStateOf("per month") }
    var selectedMode by remember { mutableStateOf(OperationMode.REMOTE) }
    var selectedContractType by remember { mutableStateOf(ContractType.FULL_TIME) }
    var durationMonths by remember { mutableStateOf("") }
    var applicationUrl by remember { mutableStateOf("") }

    val currencies = listOf("USD", "EUR", "GBP", "CNY", "NGN")
    val scales = listOf("per month", "per year", "per project", "per week")
    
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState) {
        val state = uiState
        if (state is JobsUiState.Error) {
            snackbarHostState.showSnackbar(state.message)
        }
    }

    LaunchedEffect(jobId, uiState) {
        val state = uiState
        if (jobId != null && state is JobsUiState.Success) {
            val job = state.jobs.find { it.id == jobId }
            job?.let {
                title = it.title
                description = it.description
                salary = it.salary.toString()
                currency = it.currency
                salaryScale = it.salaryScale
                selectedMode = it.operationMode
                selectedContractType = it.contractType
                durationMonths = it.durationMonths?.toString() ?: ""
                applicationUrl = it.applicationUrl ?: ""
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(if (jobId == null) "Post a Job" else "Edit Job") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Job Title") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Job Description") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = salary,
                    onValueChange = { salary = it },
                    label = { Text("Salary") },
                    modifier = Modifier.weight(1f)
                )
                
                var expandedCurrency by remember { mutableStateOf(false) }
                Box(modifier = Modifier.weight(0.6f)) {
                    OutlinedCard(onClick = { expandedCurrency = true }) {
                        ListItem(headlineContent = { Text(currency) })
                    }
                    DropdownMenu(expanded = expandedCurrency, onDismissRequest = { expandedCurrency = false }) {
                        currencies.forEach { curr ->
                            DropdownMenuItem(text = { Text(curr) }, onClick = { currency = curr; expandedCurrency = false })
                        }
                    }
                }
            }

            var expandedScale by remember { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedCard(onClick = { expandedScale = true }) {
                    ListItem(headlineContent = { Text("Salary Scale: $salaryScale") })
                }
                DropdownMenu(expanded = expandedScale, onDismissRequest = { expandedScale = false }) {
                    scales.forEach { scale ->
                        DropdownMenuItem(text = { Text(scale) }, onClick = { salaryScale = scale; expandedScale = false })
                    }
                }
            }

            Text("Operation Mode", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OperationMode.values().forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        label = { Text(mode.name) }
                    )
                }
            }

            Text("Contract Type", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ContractType.values().forEach { type ->
                    FilterChip(
                        selected = selectedContractType == type,
                        onClick = { selectedContractType = type },
                        label = { Text(type.name.replace("_", " ")) }
                    )
                }
            }

            if (selectedContractType == ContractType.CONTRACT) {
                OutlinedTextField(
                    value = durationMonths,
                    onValueChange = { durationMonths = it },
                    label = { Text("Duration (Months)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = applicationUrl,
                onValueChange = { applicationUrl = it },
                label = { Text("Application URL (External link)") },
                placeholder = { Text("https://example.com/apply") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    val job = Job(
                        id = jobId,
                        authorId = viewModel.currentUserId ?: "",
                        title = title,
                        description = description,
                        salary = salary.toDoubleOrNull() ?: 0.0,
                        currency = currency,
                        salaryScale = salaryScale,
                        operationMode = selectedMode,
                        contractType = selectedContractType,
                        durationMonths = durationMonths.toIntOrNull(),
                        applicationUrl = applicationUrl.ifBlank { null }
                    )
                    if (jobId == null) {
                        viewModel.createJob(job) {
                            onBackClick()
                        }
                    } else {
                        viewModel.updateJob(job) {
                            onBackClick()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = title.isNotBlank() && description.isNotBlank() && salary.isNotBlank() && uiState !is JobsUiState.Loading
            ) {
                if (uiState is JobsUiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(if (jobId == null) "Post Job" else "Save Changes")
                }
            }
        }
    }
}
