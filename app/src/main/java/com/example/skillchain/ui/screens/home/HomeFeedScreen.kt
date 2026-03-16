package com.example.skillchain.ui.screens.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.skillchain.ui.screens.notifications.NotificationViewModel
import com.example.skillchain.domain.model.Post
import com.example.skillchain.ui.components.PostCard
import com.example.skillchain.ui.components.AuthorAvatar
import android.net.Uri

import androidx.compose.runtime.*
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    initialPostId: String? = null,
    onNotificationsClick: () -> Unit,
    viewModel: HomeFeedViewModel = hiltViewModel(),
    notificationViewModel: NotificationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val unreadCount by notificationViewModel.unreadCount.collectAsState()
    
    var showCreatePost by remember { mutableStateOf(false) }
    var commentingPostId by remember { mutableStateOf<String?>(null) }
    var showLikersPostId by remember { mutableStateOf<String?>(null) }
    var showCommentsPostId by remember { mutableStateOf(initialPostId) }
    
    // If showCommentsPostId is set initially, fetch comments
    LaunchedEffect(initialPostId) {
        if (initialPostId != null) {
            viewModel.fetchComments(initialPostId)
        }
    }
    
    val likers by viewModel.likers.collectAsState()
    val comments by viewModel.postComments.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SkillChain", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onNotificationsClick) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge {
                                        Text(unreadCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreatePost = true }) {
                Icon(Icons.Default.Add, contentDescription = "Create Post")
            }
        }
    ) { padding ->
        when (val state = uiState) {
            is HomeFeedUiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is HomeFeedUiState.Success -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.posts) { post ->
                        PostCard(
                            post = post,
                            onLikeClick = { viewModel.toggleLike(post.id) },
                            onCommentClick = { commentingPostId = post.id },
                            onShowLikers = { 
                                showLikersPostId = post.id
                                viewModel.fetchLikers(post.id)
                            },
                            onShowComments = { 
                                showCommentsPostId = post.id
                                viewModel.fetchComments(post.id)
                            }
                        )
                    }
                }
            }
            is HomeFeedUiState.Error -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Error: ${state.message}")
                }
            }
        }
    }

    // Likers Bottom Sheet
    if (showLikersPostId != null) {
        ModalBottomSheet(
            onDismissRequest = { showLikersPostId = null }
        ) {
            Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
                Text("Liked by", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(16.dp))
                if (likers.isEmpty()) {
                    Text("No likes yet", color = Color.Gray, modifier = Modifier.padding(16.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                        items(likers) { user ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AuthorAvatar(name = user.name ?: "User", avatarUrl = user.avatarUrl, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(user.name ?: "Anonymous", style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    // Comments Bottom Sheet
    if (showCommentsPostId != null) {
        ModalBottomSheet(
            onDismissRequest = { showCommentsPostId = null }
        ) {
            Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
                Text("Comments", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(16.dp))
                if (comments.isEmpty()) {
                    Text("No comments yet", color = Color.Gray, modifier = Modifier.padding(16.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                        items(comments) { comment ->
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AuthorAvatar(name = comment.userName, avatarUrl = comment.userAvatarUrl, modifier = Modifier.size(32.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(comment.userName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                                Text(comment.content, modifier = Modifier.padding(start = 40.dp))
                            }
                        }
                    }
                }
                
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { 
                        commentingPostId = showCommentsPostId
                        showCommentsPostId = null // Swap sheets or just overlap? Let's overlap.
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Add a comment")
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (showCreatePost) {
        CreatePostDialog(
            onDismiss = { showCreatePost = false },
            onPostCreated = { content, image ->
                viewModel.createPost(content, image)
                showCreatePost = false
            }
        )
    }

    if (commentingPostId != null) {
        AddCommentDialog(
            viewModel = viewModel,
            onDismiss = { commentingPostId = null },
            onCommentAdded = { content ->
                viewModel.addComment(commentingPostId!!, content)
                commentingPostId = null
            }
        )
    }
}

@Composable
fun AddCommentDialog(
    viewModel: HomeFeedViewModel,
    onDismiss: () -> Unit,
    onCommentAdded: (String) -> Unit
) {
    var content by remember { mutableStateOf("") }
    val mentionResults by viewModel.mentionSearchResults.collectAsState()

    LaunchedEffect(content) {
        val lastWordIdx = content.lastIndexOfAny(charArrayOf(' ', '\n'))
        val lastWord = if (lastWordIdx == -1) content else content.substring(lastWordIdx + 1)
        
        if (lastWord.startsWith("@") && lastWord.length > 1) {
            val query = lastWord.substring(1)
            viewModel.searchUsersForMention(query)
        } else {
            viewModel.clearMentionSearch()
        }
    }

    AlertDialog(
        onDismissRequest = {
            viewModel.clearMentionSearch()
            onDismiss()
        },
        title = { Text("Add Comment") },
        text = {
            Column {
                TextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = { Text("Write a comment...") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                if (mentionResults.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = 4.dp
                    ) {
                        LazyColumn(modifier = Modifier.heightIn(max = 150.dp).fillMaxWidth()) {
                            items(mentionResults) { user ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val lastWordIdx = content.lastIndexOfAny(charArrayOf(' ', '\n'))
                                            val prefix = if (lastWordIdx == -1) "" else content.substring(0, lastWordIdx + 1)
                                            content = prefix + "@${user.name?.replace(" ", "")} "
                                            viewModel.clearMentionSearch()
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AuthorAvatar(name = user.name ?: "User", avatarUrl = user.avatarUrl, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = user.name ?: "User", 
                                        style = MaterialTheme.typography.bodyMedium, 
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (content.isNotBlank()) onCommentAdded(content) }) {
                Text("Comment")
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
fun CreatePostDialog(
    onDismiss: () -> Unit,
    onPostCreated: (String, ByteArray?) -> Unit
) {
    var content by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    val context = LocalContext.current
    
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedImageUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Post") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = { Text("What's on your mind?") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                selectedImageUri?.let { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected Image",
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        contentScale = ContentScale.Crop
                    )
                }
                
                OutlinedButton(
                    onClick = { launcher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (selectedImageUri == null) "Add Image" else "Change Image")
                }
            }
        },
        confirmButton = {
            Button(onClick = { 
                val imageBytes = selectedImageUri?.let { uri ->
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
                onPostCreated(content, imageBytes) 
            }) {
                Text("Post")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
