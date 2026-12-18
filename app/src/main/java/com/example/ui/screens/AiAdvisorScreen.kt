package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.R
import com.example.i18n.LocalStrings
import com.example.model.CropDiseaseReport
import com.example.model.HarvestAdviceReport
import com.example.model.UserProfile
import com.example.ui.AiTaskState
import com.example.ui.ChatMessage
import com.example.ui.components.KisanCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAdvisorScreen(
    profile: UserProfile,
    initialMode: Int,
    navigationTick: Int,
    prefilledQuestion: String?,
    onConsumePrefilledQuestion: () -> String?,
    diseaseState: AiTaskState<CropDiseaseReport>,
    harvestState: AiTaskState<HarvestAdviceReport>,
    chatMessages: List<ChatMessage>,
    chatStreamingText: String?,
    chatError: String?,
    onAnalyzeDisease: (cropName: String, region: String, symptoms: String, bitmap: Bitmap?) -> Unit,
    onAnalyzeHarvest: (cropName: String, growthStage: String, region: String, weather: String) -> Unit,
    onSendChat: (question: String, region: String, roleLabel: String) -> Unit,
    onRetryChat: () -> Unit,
    onClearChat: () -> Unit
) {
    val s = LocalStrings.current
    var selectedMode by remember { mutableIntStateOf(initialMode) }
    val tabs = listOf(s.tabCropDoctor, s.tabHarvestPrice, s.tabKisanChat)

    LaunchedEffect(initialMode, navigationTick) {
        selectedMode = initialMode
    }

    LaunchedEffect(prefilledQuestion) {
        if (!prefilledQuestion.isNullOrBlank()) {
            selectedMode = 2
            val q = onConsumePrefilledQuestion()
            if (!q.isNullOrBlank()) {
                onSendChat(q, profile.stateRegion, profile.roleEnum().label)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = s.aiTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = s.aiSubtitle(profile.stateRegion),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (selectedMode == 2 && (chatMessages.isNotEmpty() || chatError != null) && chatStreamingText == null) {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("ai_clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = s.clearChatBtn,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            SecondaryTabRow(selectedTabIndex = selectedMode) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedMode == idx,
                        onClick = { selectedMode = idx },
                        text = { Text(label, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }
        }

        when (selectedMode) {
            0 -> CropDoctorPane(
                region = profile.stateRegion,
                diseaseState = diseaseState,
                onAnalyze = onAnalyzeDisease
            )

            1 -> HarvestAdvisorPane(
                region = profile.stateRegion,
                harvestState = harvestState,
                onAnalyze = onAnalyzeHarvest
            )

            2 -> KisanChatPane(
                region = profile.stateRegion,
                roleLabel = profile.roleEnum().label,
                messages = chatMessages,
                streamingText = chatStreamingText,
                error = chatError,
                onSend = { q -> onSendChat(q, profile.stateRegion, profile.roleEnum().label) },
                onRetry = onRetryChat
            )
        }
    }
}

@Composable
private fun CropDoctorPane(
    region: String,
    diseaseState: AiTaskState<CropDiseaseReport>,
    onAnalyze: (cropName: String, region: String, symptoms: String, bitmap: Bitmap?) -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    var cropName by remember { mutableStateOf("") }
    var symptoms by remember { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(diseaseState) {
        if (diseaseState is AiTaskState.Success || diseaseState is AiTaskState.Error) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    val decoded = withContext(Dispatchers.IO) {
                        runCatching {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                val source = ImageDecoder.createSource(context.contentResolver, uri)
                                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                                }
                            } else {
                                @Suppress("DEPRECATION")
                                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                            }
                        }.getOrNull()
                    }
                    if (decoded != null) {
                        selectedBitmap = decoded
                    }
                }
            }
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KisanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Crop Disease & Pest Diagnosis", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(165.dp)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        if (selectedBitmap != null) {
                            Image(
                                bitmap = selectedBitmap!!.asImageBitmap(),
                                contentDescription = "Selected crop leaf photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_crop_advisor),
                                contentDescription = "Upload a crop leaf photo for AI diagnosis",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_crop_photo_button")
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (selectedBitmap == null) s.pickLeafPhotoBtn else s.changeLeafPhotoBtn)
                    }

                    OutlinedTextField(
                        value = cropName,
                        onValueChange = { cropName = it },
                        label = { Text("Crop Name") },
                        placeholder = { Text("e.g. Tomato, Wheat, Rice, Cotton") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = symptoms,
                        onValueChange = { symptoms = it },
                        label = { Text("Describe Leaf Spots, Insects, or Wilting") },
                        placeholder = { Text("e.g. Yellowing lower leaves with brown circular spots") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("disease_symptoms_input")
                    )

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            onAnalyze(cropName, region, symptoms, selectedBitmap)
                        },
                        enabled = diseaseState !is AiTaskState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("diagnose_crop_button")
                    ) {
                        if (diseaseState is AiTaskState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.analyzingCropBtn)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.diagnoseCropBtn)
                        }
                    }
                }
            }

            when (diseaseState) {
                is AiTaskState.Error -> {
                    AiErrorCard(
                        message = diseaseState.message,
                        retryLabel = s.retryBtn,
                        onRetry = { onAnalyze(cropName, region, symptoms, selectedBitmap) }
                    )
                }

                is AiTaskState.Success -> {
                    val r = diseaseState.data
                    KisanCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiOfficerDisclaimerBanner(text = s.aiOfficerAdviceDisclaimer)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = r.diseaseName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "${r.severity} • ${r.confidenceLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (r.urgentAction.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Today's Priority: ${r.urgentAction}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            Text(r.symptomsObserved, style = MaterialTheme.typography.bodyMedium)
                            BulletSection("Organic & Low-Cost Remedies", r.organicTreatment)
                            BulletSection("Targeted Treatment Options", r.chemicalTreatment)
                            BulletSection("Preventive Steps", r.preventiveSteps)
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun HarvestAdvisorPane(
    region: String,
    harvestState: AiTaskState<HarvestAdviceReport>,
    onAnalyze: (cropName: String, growthStage: String, region: String, weather: String) -> Unit
) {
    val s = LocalStrings.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    var cropName by remember { mutableStateOf("") }
    var growthStage by remember { mutableStateOf("") }
    var soilAndWeather by remember { mutableStateOf("") }

    LaunchedEffect(harvestState) {
        if (harvestState is AiTaskState.Success || harvestState is AiTaskState.Error) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KisanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Optimal Harvest & Wholesale Price Planner", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = cropName,
                        onValueChange = { cropName = it },
                        label = { Text("Crop & Variety *") },
                        placeholder = { Text("e.g. Sharbati Wheat, Nashik Red Onion") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("harvest_crop_input")
                    )

                    OutlinedTextField(
                        value = growthStage,
                        onValueChange = { growthStage = it },
                        label = { Text("Days Since Sowing / Current Stage *") },
                        placeholder = { Text("e.g. 110 days, grains turning golden") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("harvest_stage_input")
                    )

                    OutlinedTextField(
                        value = soilAndWeather,
                        onValueChange = { soilAndWeather = it },
                        label = { Text("Local Weather / Moisture Notes") },
                        placeholder = { Text("e.g. Dry sunny week ahead, irrigated last week") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            onAnalyze(cropName, growthStage, region, soilAndWeather)
                        },
                        enabled = harvestState !is AiTaskState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("analyze_harvest_button")
                    ) {
                        if (harvestState is AiTaskState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Calculating Harvest & Market Window...")
                        } else {
                            Icon(Icons.Filled.Storefront, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.suggestHarvestBtn)
                        }
                    }
                }
            }

            when (harvestState) {
                is AiTaskState.Error -> {
                    AiErrorCard(
                        message = harvestState.message,
                        retryLabel = s.retryBtn,
                        onRetry = { onAnalyze(cropName, growthStage, region, soilAndWeather) }
                    )
                }

                is AiTaskState.Success -> {
                    val r = harvestState.data
                    KisanCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiOfficerDisclaimerBanner(text = s.aiOfficerAdviceDisclaimer)
                            Text(
                                text = "${r.cropName} — Harvest Plan",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Optimal Harvest Window", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(r.optimalHarvestWindow, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (r.estimatedFairPriceRange.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("Fair Price Benchmark: ${r.estimatedFairPriceRange}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            BulletSection("Readiness Signs", r.readinessIndicators)
                            BulletSection("Recommended Wholesale Markets", r.recommendedWholesaleMarkets)
                            BulletSection("Post-Harvest Storage & Grading", r.postHarvestStorageTips)
                            if (r.directBuyerPitch.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("Direct Buyer Pitch", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text(r.directBuyerPitch, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun KisanChatPane(
    region: String,
    roleLabel: String,
    messages: List<ChatMessage>,
    streamingText: String?,
    error: String?,
    onSend: (String) -> Unit,
    onRetry: () -> Unit
) {
    val s = LocalStrings.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val suggestions = remember(region) {
        listOf(
            "Which govt subsidies are open for farmers in $region?",
            "How do I sell directly to wholesale APMC buyers without middlemen?",
            "Best organic fertilizer schedule for winter wheat?"
        )
    }

    LaunchedEffect(messages.size, streamingText != null, error != null) {
        val total = messages.size + (if (streamingText != null) 1 else 0) + (if (error != null) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(streamingText?.length) {
        if (!streamingText.isNullOrEmpty()) {
            val total = messages.size + 1 + (if (error != null) 1 else 0)
            if (total > 0) {
                listState.scrollToItem((total - 1).coerceAtLeast(0))
            }
        }
    }

    fun submitInput() {
        val q = inputText.trim()
        if (q.isNotEmpty() && streamingText == null) {
            keyboardController?.hide()
            inputText = ""
            onSend(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && streamingText == null) {
                item {
                    KisanCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Eco, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Ask Kisan Mitra AI Anything", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "Tailored for $roleLabel in $region. Tap a topic below or type your own question:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            suggestions.forEach { suggestion ->
                                OutlinedButton(
                                    onClick = { onSend(suggestion) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(suggestion, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            items(messages) { msg ->
                ChatBubble(isUser = msg.isUser, text = msg.text)
            }

            if (streamingText != null) {
                item {
                    ChatBubble(
                        isUser = false,
                        text = streamingText.ifEmpty { "Thinking..." }
                    )
                }
            }

            if (messages.any { !it.isUser } || streamingText != null) {
                item {
                    AiOfficerDisclaimerBanner(text = s.aiOfficerAdviceDisclaimer)
                }
            }

            if (error != null) {
                item {
                    AiErrorCard(
                        message = error,
                        retryLabel = s.retryBtn,
                        onRetry = onRetry
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text(s.chatPlaceholder) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input"),
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submitInput() }),
                shape = RoundedCornerShape(18.dp)
            )
            IconButton(
                onClick = { submitInput() },
                enabled = inputText.isNotBlank() && streamingText == null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (inputText.isNotBlank() && streamingText == null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        }
                    )
                    .testTag("ai_chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send question",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun AiErrorCard(
    message: String,
    retryLabel: String,
    onRetry: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onRetry) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = retryLabel,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(retryLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ChatBubble(isUser: Boolean, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            tonalElevation = if (isUser) 0.dp else 2.dp,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun AiOfficerDisclaimerBanner(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_officer_disclaimer")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun BulletSection(title: String, items: List<String>) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        items.forEach { item ->
            Text("• $item", style = MaterialTheme.typography.bodySmall)
        }
    }
}
