package com.example.skillchain.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.skillchain.domain.model.Post
import java.text.SimpleDateFormat
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import java.util.Date
import java.util.Locale

@Composable
fun PostCard(
    post: Post,
    onLikeClick: () -> Unit = {},
    onCommentClick: () -> Unit = {},
    onShowLikers: () -> Unit = {},
    onShowComments: () -> Unit = {},
) {
    val context = LocalContext.current
    
    fun sharePost(platform: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            val text = "${post.authorName} on SkillChain: ${post.content}"
            putExtra(Intent.EXTRA_TEXT, text)
            
            when (platform) {
                "whatsapp" -> setPackage("com.whatsapp")
                "twitter" -> setPackage("com.twitter.android")
            }
        }
        
        try {
            context.startActivity(Intent.createChooser(shareIntent, "Share post via"))
        } catch (e: Exception) {
            // Fallback if specific app not found
            context.startActivity(Intent.createChooser(shareIntent, "Share post"))
        }
    }

    var showShareOptions by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Author Row
            Row(verticalAlignment = Alignment.CenterVertically) {
                AuthorAvatar(
                    name = post.authorName,
                    avatarUrl = post.authorAvatarUrl
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(post.timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Content
            Text(
                text = post.content,
                style = MaterialTheme.typography.bodyMedium
            )

            post.imageUrl?.let {
                Spacer(modifier = Modifier.height(12.dp))
                AsyncImage(
                    model = it,
                    contentDescription = "Post Image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            // Interactions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onLikeClick) {
                        Icon(
                            Icons.Default.ThumbUp,
                            contentDescription = "Like",
                            tint = if (post.isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    }
                    TextButton(onClick = onShowLikers) {
                        Text(
                            text = "${post.likesCount} Likes",
                            color = if (post.isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCommentClick) {
                        Icon(Icons.Default.Comment, contentDescription = "Comment")
                    }
                    TextButton(onClick = onShowComments) {
                        Text("${post.commentsCount} Comments")
                    }
                }
                Box {
                    IconButton(onClick = { showShareOptions = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                    DropdownMenu(
                        expanded = showShareOptions,
                        onDismissRequest = { showShareOptions = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("WhatsApp") },
                            onClick = { 
                                sharePost("whatsapp")
                                showShareOptions = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Twitter (X)") },
                            onClick = { 
                                sharePost("twitter")
                                showShareOptions = false
                            }
                        )
                    }
                }
            }
        }
    }
}

