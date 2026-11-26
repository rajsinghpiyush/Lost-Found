package com.android_ca3.lostandfoundv2.ui.screens.post

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android_ca3.lostandfoundv2.data.model.*
import com.android_ca3.lostandfoundv2.data.remote.GroqAiService
import com.android_ca3.lostandfoundv2.ui.components.*
import com.android_ca3.lostandfoundv2.ui.viewmodel.FeedViewModel
import com.android_ca3.lostandfoundv2.util.ImageEncodeResult
import com.android_ca3.lostandfoundv2.util.encodeImageToBase64
import com.android_ca3.lostandfoundv2.util.rememberDecodedImage
import kotlinx.coroutines.launch

// 15. CREATE POST SCREEN (pink status cards + photo)
// ============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostScreen(
    viewModel: FeedViewModel,
    currentUser: UserData?,
    onBackClick: () -> Unit,
    onPostCreated: () -> Unit
) {
    var status by remember { mutableStateOf("Lost") }
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var imageBase64 by remember { mutableStateOf("") }
    var isEncodingImage by remember { mutableStateOf(false) }
    var isAnalyzingWithAi by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var apiKeyInput by remember { mutableStateOf("") }
    val isPosting by viewModel.isPosting.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isEncodingImage = true
            scope.launch {
                when (val result = encodeImageToBase64(context, uri)) {
                    is ImageEncodeResult.Success -> imageBase64 = result.base64
                    is ImageEncodeResult.Failure -> {
                        imageBase64 = ""
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                }
                isEncodingImage = false
            }
        }
    }

    val pickedBitmap = rememberDecodedImage(imageBase64)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Create Post", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Cancel Post")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---- Status selector cards ----
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusSelectorCard("Lost", Icons.Default.SearchOff, statusColor("Lost"), status == "Lost", Modifier.weight(1f)) { status = "Lost" }
                StatusSelectorCard("Found", Icons.Default.CheckCircle, statusColor("Found"), status == "Found", Modifier.weight(1f)) { status = "Found" }
            }

            // ---- Photo picker ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        if (!isEncodingImage) {
                            try {
                                pickImageLauncher.launch("image/*")
                            } catch (e: Exception) {
                                Toast.makeText(context, "Couldn't open photo picker: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (pickedBitmap != null) {
                    Image(
                        bitmap = pickedBitmap.asImageBitmap(),
                        contentDescription = "Selected Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable { imageBase64 = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Remove Photo", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        BrandPinkDeep.copy(alpha = 0.14f),
                                        BrandPinkLight.copy(alpha = 0.14f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (isEncodingImage) {
                                CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Processing photo...", style = MaterialTheme.typography.bodySmall)
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.AddAPhoto,
                                        contentDescription = "Add Photo",
                                        modifier = Modifier.size(24.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    "Tap to add a photo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // ---- Groq Vision AI Auto-Fill Card ----
            AnimatedVisibility(visible = imageBase64.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = BrandPinkDeep.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, BrandPinkDeep.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(BrandPinkDeep),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "AI Vision Assistant",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = {
                                            apiKeyInput = GroqAiService.getApiKey(context)
                                            showApiKeyDialog = true
                                        },
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.VpnKey,
                                            contentDescription = "Configure Key",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    "Auto-generate title & details from photo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = {
                                val currentKey = GroqAiService.getApiKey(context)
                                if (currentKey.isBlank()) {
                                    apiKeyInput = ""
                                    showApiKeyDialog = true
                                } else {
                                    isAnalyzingWithAi = true
                                    scope.launch {
                                        GroqAiService.analyzeLostItemImage(context, imageBase64, status)
                                            .onSuccess { generated ->
                                                title = generated.title
                                                description = generated.description
                                                Toast.makeText(context, "✨ Title & description generated with AI!", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure { err ->
                                                if (err.message == "GROQ_API_KEY_REQUIRED" || err is IllegalArgumentException) {
                                                    apiKeyInput = GroqAiService.getApiKey(context)
                                                    showApiKeyDialog = true
                                                } else {
                                                    Toast.makeText(context, "AI analysis error: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        isAnalyzingWithAi = false
                                    }
                                }
                            },
                            enabled = !isAnalyzingWithAi,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPinkDeep),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            if (isAnalyzingWithAi) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Analyzing...", fontSize = 12.sp)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Auto-Fill", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // ---- Fields ----
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("Item Title") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = location, onValueChange = { location = it },
                label = { Text("Location") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                label = { Text("Description") },
                minLines = 4,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )

            GradientButton(
                text = "Publish Post",
                enabled = title.isNotBlank() && description.isNotBlank() && location.isNotBlank(),
                isLoading = isPosting || isEncodingImage
            ) {
                viewModel.createPost(
                    status, title.trim(), description.trim(),
                    location.trim(), imageBase64, currentUser
                ) { success ->
                    if (success) onPostCreated()
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Configure AI Vision API Key Dialog
    if (showApiKeyDialog) {
        AlertDialog(
            onDismissRequest = { showApiKeyDialog = false },
            icon = { Icon(Icons.Default.VpnKey, contentDescription = null, tint = BrandPinkDeep) },
            title = { Text("AI Vision API Key", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste your Google Gemini API key (starts with AIzaSy..., free) or Groq API key (starts with gsk_...):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        placeholder = { Text("AIzaSy... or gsk_...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "✨ Get free Gemini key: aistudio.google.com/apikey",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val key = apiKeyInput.trim()
                        if (key.isNotBlank()) {
                            GroqAiService.saveApiKey(context, key)
                            showApiKeyDialog = false
                            Toast.makeText(context, "API Key saved! Analyzing photo...", Toast.LENGTH_SHORT).show()
                            if (imageBase64.isNotBlank()) {
                                isAnalyzingWithAi = true
                                scope.launch {
                                    GroqAiService.analyzeLostItemImage(context, imageBase64, status)
                                        .onSuccess { generated ->
                                            title = generated.title
                                            description = generated.description
                                            Toast.makeText(context, "✨ Title & description generated!", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            Toast.makeText(context, "Analysis failed: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
                                        }
                                    isAnalyzingWithAi = false
                                }
                            }
                        } else {
                            Toast.makeText(context, "Please enter a valid key", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandPinkDeep),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save & Analyze")
                }
            },
            dismissButton = {
                TextButton(onClick = { showApiKeyDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun StatusSelectorCard(
    label: String,
    icon: ImageVector,
    color: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) color.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                label,
                fontWeight = FontWeight.Bold,
                color = if (selected) color else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

// ============================================================
