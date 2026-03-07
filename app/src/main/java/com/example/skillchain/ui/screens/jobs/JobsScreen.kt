package com.example.skillchain.ui.screens.jobs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.skillchain.domain.model.Job
import com.example.skillchain.domain.model.OperationMode
import com.example.skillchain.domain.model.ContractType
import com.example.skillchain.ui.components.AuthorAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsScreen(
    onPostJobClick: () -> Unit,
    onJobClick: (Job) -> Unit,
    viewModel: JobsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedMode by viewModel.selectedMode.collectAsState()
    val selectedType by viewModel.selectedType.collectAsState()
    val minSalary by viewModel.minSalary.collectAsState()
    
    val refreshState = rememberPullToRefreshState()
    val isRefreshing = uiState is JobsUiState.Loading

    var showFilterSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()

    Scaffold(
        topBar = {
            Surface(tonalElevation = 2.dp) {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    TopAppBar(
                        title = { Text("Available Jobs") },
                        actions = {
                            IconButton(onClick = { showFilterSheet = true }) {
                                Icon(
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = "Filters",
                                    tint = if (selectedMode != null || selectedType != null || minSalary != null) MaterialTheme.colorScheme.primary else LocalContentColor.current
                                )
                            }
                        }
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.onSearchQueryChange(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        placeholder = { Text("Search by job title...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onPostJobClick) {
                Icon(Icons.Default.Add, contentDescription = "Post Job")
            }
        }
    ) { padding ->
        if (showFilterSheet) {
            ModalBottomSheet(
                onDismissRequest = { showFilterSheet = false },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .padding(bottom = 32.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Filters", style = MaterialTheme.typography.titleLarge)
                    
                    Text("Operation Mode", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OperationMode.values().forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { viewModel.onModeChange(if (selectedMode == mode) null else mode) },
                                label = { Text(mode.name) }
                            )
                        }
                    }

                    Text("Contract Type", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ContractType.values().forEach { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { viewModel.onTypeChange(if (selectedType == type) null else type) },
                                label = { Text(type.name.replace("_", " ")) }
                            )
                        }
                    }

                    Text("Minimum Salary: ${minSalary?.toInt() ?: 0}", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = minSalary?.toFloat() ?: 0f,
                        onValueChange = { viewModel.onMinSalaryChange(it.toDouble()) },
                        valueRange = 0f..50000f,
                        steps = 50
                    )
                    
                    Button(
                        onClick = {
                            viewModel.onModeChange(null)
                            viewModel.onTypeChange(null)
                            viewModel.onMinSalaryChange(null)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text("Reset Filters")
                    }
                }
            }
        }

        PullToRefreshBox(
            state = refreshState,
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadJobs() },
            modifier = Modifier.padding(padding).fillMaxSize()
        ) {
            when (val state = uiState) {
                is JobsUiState.Loading -> { }
                is JobsUiState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                        Button(onClick = { viewModel.loadJobs() }) {
                            Text("Retry")
                        }
                    }
                }
                is JobsUiState.Success -> {
                    if (state.jobs.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Work, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray)
                            Spacer(Modifier.height(16.dp))
                            Text("No jobs match your filters", color = Color.Gray)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.jobs) { job ->
                                JobCard(job, onClick = { onJobClick(job) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun JobCard(job: Job, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AuthorAvatar(name = job.authorName, avatarUrl = null, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(8.dp))
                Text(job.authorName ?: "Recruiter", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.weight(1f))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = job.operationMode.name,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(job.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(job.description, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
            Spacer(Modifier.height(12.dp))
            Divider()
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${job.currency} ${job.salary} ${job.salaryScale}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = job.contractType.name.replace("_", " "),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
