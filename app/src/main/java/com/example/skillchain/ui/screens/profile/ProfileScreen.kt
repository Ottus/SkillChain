package com.example.skillchain.ui.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.skillchain.ui.components.AuthorAvatar
import com.example.skillchain.domain.model.UserProfile
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    userId: String? = null,
    onNavigateToWalletSettings: () -> Unit,
    onNavigateToChat: (String) -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isOwnProfile = userId == null || userId == viewModel.currentUserId
    var showEditDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(userId) {
        viewModel.loadProfile(userId)
    }

    when (val state = uiState) {
        is ProfileUiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is ProfileUiState.Success -> {
            val profile = state.profile
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(if (isOwnProfile) "My Profile" else "User Profile") },
                        actions = {
                            if (isOwnProfile) {
                                IconButton(onClick = { viewModel.signOut() }) {
                                    Icon(
                                        imageVector = Icons.Default.ExitToApp,
                                        contentDescription = "Logout"
                                    )
                                }
                                IconButton(onClick = { showEditDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit")
                                }
                            }
                        }
                    )
                },
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { padding ->
                BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(padding)) {
                    val isLandscape = maxWidth > 600.dp
                    
                    if (isLandscape) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            // Left Column: Header, Bio, Skills
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(24.dp)
                            ) {
                                ProfileHeaderCard(
                                    profile = profile,
                                    onCopyAddress = { address ->
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        val clip = android.content.ClipData.newPlainText("Wallet Address", address)
                                        clipboard.setPrimaryClip(clip)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Address copied to clipboard")
                                        }
                                    }
                                )
                                
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(text = "Bio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text(text = profile.bio ?: "No bio provided.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }

                                profile.hourlyRate?.let {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(text = "Hourly Rate", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(text = "$$it / hr", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(text = "Skills", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        profile.skills.forEach { skill ->
                                            SkillChip(skill)
                                        }
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(16.dp))
                                ActionButtons(profile, isOwnProfile, onNavigateToWalletSettings, onNavigateToChat)
                            }

                            // Right Column: Professional Experience, Education
                            Column(
                                modifier = Modifier
                                    .weight(1.2f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(24.dp)
                            ) {
                                ProfessionalSection(
                                    title = "Work Experience",
                                    items = profile.experience,
                                    isOwnProfile = isOwnProfile,
                                    onAddClick = { showEditDialog = true },
                                    itemContent = { ExperienceItem(it) }
                                )

                                ProfessionalSection(
                                    title = "Education",
                                    items = profile.education,
                                    isOwnProfile = isOwnProfile,
                                    onAddClick = { showEditDialog = true },
                                    itemContent = { EducationItem(it) }
                                )

                                ProfessionalSection(
                                    title = "Certifications",
                                    items = profile.certificates,
                                    isOwnProfile = isOwnProfile,
                                    onAddClick = { showEditDialog = true },
                                    itemContent = { CertificateItem(it) }
                                )
                                Spacer(modifier = Modifier.height(80.dp))
                            }
                        }
                    } else {
                        // Portrait Layout (Original but refined)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                                ProfileHeaderCard(
                                    profile = profile,
                                    onCopyAddress = { address ->
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        val clip = android.content.ClipData.newPlainText("Wallet Address", address)
                                        clipboard.setPrimaryClip(clip)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Address copied to clipboard")
                                        }
                                    }
                                )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(text = "Bio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(text = profile.bio ?: "No bio provided.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            profile.hourlyRate?.let {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(text = "Hourly Rate", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(text = "$$it / hr", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(text = "Skills", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    profile.skills.forEach { skill ->
                                        SkillChip(skill)
                                    }
                                }
                            }

                            ProfessionalSection(
                                title = "Work Experience",
                                items = profile.experience,
                                isOwnProfile = isOwnProfile,
                                onAddClick = { showEditDialog = true },
                                itemContent = { ExperienceItem(it) }
                            )

                            ProfessionalSection(
                                title = "Education",
                                items = profile.education,
                                isOwnProfile = isOwnProfile,
                                onAddClick = { showEditDialog = true },
                                itemContent = { EducationItem(it) }
                            )

                            ProfessionalSection(
                                title = "Certifications",
                                items = profile.certificates,
                                isOwnProfile = isOwnProfile,
                                onAddClick = { showEditDialog = true },
                                itemContent = { CertificateItem(it) }
                            )

                            Spacer(modifier = Modifier.height(16.dp))
                            ActionButtons(profile, isOwnProfile, onNavigateToWalletSettings, onNavigateToChat)
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }

        if (showEditDialog) {
            EditProfileDialog(
                profile = profile,
                onDismiss = { showEditDialog = false },
                onSave = { updatedProfile, newAvatarBytes ->
                    if (updatedProfile.name != profile.name && updatedProfile.name != null) {
                        viewModel.updateName(updatedProfile.name)
                    }
                    if (updatedProfile.email != profile.email && updatedProfile.email != null) {
                        viewModel.updateEmail(updatedProfile.email)
                    }
                    viewModel.updateProfile(updatedProfile)
                    newAvatarBytes?.let { viewModel.updateAvatar(it) }
                    showEditDialog = false
                }
            )
        }
        }
        is ProfileUiState.Error -> {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Error: ${state.message}", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { viewModel.loadProfile(userId) }) {
                    Text("Retry")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserProfile, ByteArray?) -> Unit
) {
    var name by remember { mutableStateOf(profile.name ?: "") }
    var email by remember { mutableStateOf(profile.email ?: "") }
    var bio by remember { mutableStateOf(profile.bio ?: "") }
    var hourlyRate by remember { mutableStateOf(profile.hourlyRate?.toString() ?: "") }
    var skillsStr by remember { mutableStateOf(profile.skills.joinToString(", ")) }
    var experience by remember { mutableStateOf(profile.experience) }
    var education by remember { mutableStateOf(profile.education) }
    var certificates by remember { mutableStateOf(profile.certificates) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    val context = LocalContext.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedImageUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Avatar Preview
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (selectedImageUri != null) {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier.size(80.dp)
                        ) {
                            AsyncImage(
                                model = selectedImageUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop
                            )
                        }
                    } else {
                        AuthorAvatar(
                            name = profile.name ?: "User",
                            avatarUrl = profile.avatarUrl,
                            modifier = Modifier.size(80.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = { launcher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Change Photo")
                }



                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email (Requires verification if changed)") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = hourlyRate,
                    onValueChange = { hourlyRate = it },
                    label = { Text("Hourly Rate ($)") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = skillsStr,
                    onValueChange = { skillsStr = it },
                    label = { Text("Skills (comma separated)") },
                    modifier = Modifier.fillMaxWidth()
                )
                // Sub-editors for lists
                Text("Professional Details", style = MaterialTheme.typography.titleMedium)
                
                ListEditor(
                    title = "Experience",
                    items = experience,
                    onItemsChange = { experience = it },
                    addLabel = "Add Experience",
                    onAdd = { 
                        experience = experience + com.example.skillchain.domain.model.Experience(title = "", company = "") 
                    },
                    itemEditor = { item, onValueChange ->
                        ExperienceEditor(item, onValueChange)
                    }
                )

                ListEditor(
                    title = "Education",
                    items = education,
                    onItemsChange = { education = it },
                    addLabel = "Add Education",
                    onAdd = { 
                        education = education + com.example.skillchain.domain.model.Education(school = "") 
                    },
                    itemEditor = { item, onValueChange ->
                        EducationEditor(item, onValueChange)
                    }
                )

                ListEditor(
                    title = "Certifications",
                    items = certificates,
                    onItemsChange = { certificates = it },
                    addLabel = "Add Certification",
                    onAdd = { 
                        certificates = certificates + com.example.skillchain.domain.model.Certificate(name = "", issuingOrganization = "") 
                    },
                    itemEditor = { item, onValueChange ->
                        CertificateEditor(item, onValueChange)
                    }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val imageBytes = selectedImageUri?.let { uri ->
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
                val updatedProfile = profile.copy(
                    name = name,
                    email = email,
                    bio = bio,
                    hourlyRate = hourlyRate.toDoubleOrNull(),
                    skills = skillsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    experience = experience,
                    education = education,
                    certificates = certificates
                )
                onSave(updatedProfile, imageBytes)
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

 @Composable
fun ProfileHeaderCard(
    profile: UserProfile,
    onCopyAddress: (String) -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = MaterialTheme.shapes.large
    ) {
        Row(modifier = Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            AuthorAvatar(
                name = profile.name ?: "User",
                avatarUrl = profile.avatarUrl,
                modifier = Modifier.size(100.dp)
            )
            Spacer(modifier = Modifier.width(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name ?: "User",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Text(
                    text = profile.email ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    onClick = { profile.walletAddress?.let { onCopyAddress(it) } },
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    shape = CircleShape,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = (profile.walletAddress ?: "").let { 
                            if (it.length > 10) "${it.take(6)}...${it.takeLast(4)}" else it
                        },
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun SkillChip(skill: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = skill.uppercase(),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun ActionButtons(
    profile: UserProfile,
    isOwnProfile: Boolean,
    onNavigateToWalletSettings: () -> Unit,
    onNavigateToChat: (String) -> Unit
) {
    if (isOwnProfile) {
        Button(
            onClick = onNavigateToWalletSettings,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Wallet Settings", style = MaterialTheme.typography.titleMedium)
        }
    } else {
        Button(
            onClick = { onNavigateToChat(profile.id) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Message ${profile.name ?: "User"}", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun <T> ProfessionalSection(
    title: String,
    items: List<T>,
    isOwnProfile: Boolean,
    onAddClick: () -> Unit,
    itemContent: @Composable (T) -> Unit
) {
    if (items.isNotEmpty() || isOwnProfile) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (isOwnProfile) {
                    FilledTonalIconButton(onClick = onAddClick, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Add $title", modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (items.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "No details added yet.",
                        modifier = Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items.forEach { item ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(modifier = Modifier.padding(20.dp)) {
                                itemContent(item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExperienceItem(exp: com.example.skillchain.domain.model.Experience) {
    Column {
        Text(text = exp.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(text = exp.company, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        if (!exp.startDate.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${exp.startDate} - ${if (exp.currentlyWorking) "Present" else exp.endDate ?: ""}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        exp.description?.let {
            Spacer(Modifier.height(12.dp))
            Text(text = it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun EducationItem(edu: com.example.skillchain.domain.model.Education) {
    Column {
        Text(text = edu.school, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        edu.degree?.let { Text(text = it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (!edu.startDate.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${edu.startDate} - ${edu.endDate ?: ""}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun CertificateItem(cert: com.example.skillchain.domain.model.Certificate) {
    Column {
        Text(text = cert.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(text = cert.issuingOrganization, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        cert.issueDate?.let {
            Spacer(Modifier.height(4.dp))
            Text(text = "Issued $it", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun <T> ListEditor(
    title: String,
    items: List<T>,
    onItemsChange: (List<T>) -> Unit,
    addLabel: String,
    onAdd: () -> Unit,
    itemEditor: @Composable (T, (T) -> Unit) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(addLabel)
            }
        }
        items.forEachIndexed { index, item ->
            Box(Modifier.fillMaxWidth()) {
                itemEditor(item) { newItem ->
                    val newList = items.toMutableList()
                    newList[index] = newItem
                    onItemsChange(newList)
                }
                IconButton(
                    onClick = {
                        val newList = items.toMutableList()
                        newList.removeAt(index)
                        onItemsChange(newList)
                    },
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun ExperienceEditor(
    item: com.example.skillchain.domain.model.Experience,
    onValueChange: (com.example.skillchain.domain.model.Experience) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(value = item.title, onValueChange = { onValueChange(item.copy(title = it)) }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
            TextField(value = item.company, onValueChange = { onValueChange(item.copy(company = it)) }, label = { Text("Company") }, modifier = Modifier.fillMaxWidth())
            TextField(value = item.startDate ?: "", onValueChange = { onValueChange(item.copy(startDate = it)) }, label = { Text("Start Date (e.g. Jan 2022)") }, modifier = Modifier.fillMaxWidth())
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = item.currentlyWorking,
                    onCheckedChange = { onValueChange(item.copy(currentlyWorking = it)) }
                )
                Text("I currently work here", style = MaterialTheme.typography.bodyMedium)
            }

            if (!item.currentlyWorking) {
                TextField(
                    value = item.endDate ?: "",
                    onValueChange = { onValueChange(item.copy(endDate = it)) },
                    label = { Text("End Date") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun EducationEditor(
    item: com.example.skillchain.domain.model.Education,
    onValueChange: (com.example.skillchain.domain.model.Education) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(value = item.school, onValueChange = { onValueChange(item.copy(school = it)) }, label = { Text("School") }, modifier = Modifier.fillMaxWidth())
            TextField(value = item.degree ?: "", onValueChange = { onValueChange(item.copy(degree = it)) }, label = { Text("Degree") }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun CertificateEditor(
    item: com.example.skillchain.domain.model.Certificate,
    onValueChange: (com.example.skillchain.domain.model.Certificate) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(value = item.name, onValueChange = { onValueChange(item.copy(name = it)) }, label = { Text("Certificate Name") }, modifier = Modifier.fillMaxWidth())
            TextField(value = item.issuingOrganization, onValueChange = { onValueChange(item.copy(issuingOrganization = it)) }, label = { Text("Issuing Organization") }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = verticalArrangement
    ) {
        content()
    }
}
