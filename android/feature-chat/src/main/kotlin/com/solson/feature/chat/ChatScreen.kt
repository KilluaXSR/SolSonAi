package com.solson.feature.chat

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.solson.core.localization.LocaleController
import com.solson.core.localization.R
import com.solson.core.model.ChatMessage
import com.solson.core.model.MessageFeedback
import com.solson.core.model.MessageRole
import com.solson.core.model.ModelState
import com.solson.core.model.WebSearchResult
import com.solson.core.settings.AppSettings
import com.solson.core.ui.LocalSolSonPalette
import com.solson.core.ui.MetallicCard
import com.solson.core.ui.SolSonEmblem
import com.solson.core.ui.SolSonIcons
import com.solson.core.ui.SolSonTopBar
import com.solson.inference.api.GenerationPhase
import java.util.Locale

@Composable
fun ChatScreen(
    title: String,
    messages: List<ChatMessage>,
    session: ChatUiSessionState,
    settings: AppSettings,
    activeModelState: ModelState?,
    onOpenMenu: () -> Unit,
    onOpenModels: () -> Unit,
    onNewChatClick: () -> Unit,
    onSend: (prompt: String, useWebSearch: Boolean) -> Unit,
    onStop: () -> Unit,
    onRegenerate: (ChatMessage, Boolean) -> Unit,
    onFeedback: (String, MessageFeedback) -> Unit,
    onDismissNotice: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalSolSonPalette.current
    var draftPrompt by remember { mutableStateOf("") }
    var useWebSearch by remember(settings.webSearchEnabled) {
        mutableStateOf(settings.webSearchEnabled)
    }
    var copiedBanner by remember { mutableStateOf(false) }

    val voiceIntent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        }
    }
    val hasVoiceRecognizer = remember(context) {
        context.packageManager.resolveActivity(voiceIntent, PackageManager.MATCH_DEFAULT_ONLY) != null
    }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                draftPrompt = if (draftPrompt.isBlank()) spoken else "$draftPrompt $spoken"
            }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        containerColor = palette.backgroundCanvas,
        topBar = {
            SolSonTopBar(
                title = title,
                isRootScreen = true,
                onMenuOrBackClick = onOpenMenu,
                actions = {
                    IconButton(onClick = onNewChatClick, enabled = !session.isBusy) {
                        Icon(
                            imageVector = SolSonIcons.NewChat,
                            contentDescription = stringResource(R.string.nav_new_chat),
                            tint = palette.inkPrimary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.backgroundCanvas)
                .padding(innerPadding)
                .imePadding()
        ) {
            if (activeModelState == null || !activeModelState.isReady) {
                MetallicCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.chat_model_missing_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.warningInk
                        )
                        Button(
                            onClick = onOpenModels,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentSilver,
                                contentColor = palette.backgroundCanvas
                            )
                        ) {
                            Text(stringResource(R.string.chat_open_models))
                        }
                    }
                }
            }

            if (!session.transientNotice.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.plateElevated)
                        .clickable { onDismissNotice() }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = session.transientNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.warningInk,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SolSonEmblem()
                        Text(
                            text = stringResource(R.string.chat_welcome_headline),
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = stringResource(R.string.chat_welcome_sub),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                        if (activeModelState != null && activeModelState.isReady) {
                            Text(
                                text = "${activeModelState.spec.shortCode} • ${activeModelState.spec.displayName} (${activeModelState.spec.quantization})",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.chromeHighlight
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        MessageItem(
                            message = msg,
                            webResults = session.latestWebResults[msg.id].orEmpty(),
                            settings = settings,
                            isBusy = session.isBusy,
                            onCopy = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("SolSon", msg.content))
                                copiedBanner = true
                            },
                            onRegenerate = { onRegenerate(msg, useWebSearch) },
                            onFeedback = { fb -> onFeedback(msg.id, fb) },
                            onOpenUrl = { url ->
                                runCatching {
                                    CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
                                }
                            }
                        )
                    }
                }
            }

            if (session.isBusy) {
                val statusLabel = when (val p = session.progress) {
                    ChatProgressPhase.Idle -> ""
                    ChatProgressPhase.SearchingWeb -> stringResource(R.string.chat_phase_searching)
                    ChatProgressPhase.LoadingModel -> stringResource(R.string.chat_phase_loading)
                    is ChatProgressPhase.RunningInference -> when (p.phase) {
                        GenerationPhase.PREPARING_PROMPT -> stringResource(R.string.chat_phase_preparing)
                        GenerationPhase.PREFILLING -> stringResource(R.string.chat_phase_prefilling)
                        GenerationPhase.GENERATING -> stringResource(R.string.chat_phase_generating, p.generatedTokens)
                        GenerationPhase.FINALIZING -> stringResource(R.string.chat_phase_finalizing)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.plateSecondary)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.chromeHighlight
                        )
                        Button(
                            onClick = onStop,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.dangerInk,
                                contentColor = palette.backgroundCanvas
                            )
                        ) {
                            Icon(SolSonIcons.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.chat_stop))
                        }
                    }
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            if (copiedBanner) {
                Text(
                    text = stringResource(R.string.chat_copied),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.successInk,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }

            // Composer bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.platePrimary)
                    .border(width = 0.5.dp, color = palette.hairlineBorder)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (settings.webSearchEnabled) {
                    FilterChip(
                        selected = useWebSearch,
                        onClick = { useWebSearch = !useWebSearch },
                        leadingIcon = { Icon(SolSonIcons.SearchWeb, contentDescription = null) },
                        label = { Text(stringResource(R.string.chat_web_search_toggle)) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftPrompt,
                        onValueChange = {
                            draftPrompt = it
                            copiedBanner = false
                        },
                        placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                        maxLines = 4,
                        modifier = Modifier.weight(1f)
                    )
                    if (hasVoiceRecognizer) {
                        IconButton(
                            onClick = { voiceLauncher.launch(voiceIntent) },
                            enabled = !session.isBusy
                        ) {
                            Icon(
                                imageVector = SolSonIcons.Mic,
                                contentDescription = stringResource(R.string.chat_voice_input),
                                tint = palette.chromeHighlight
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val toSend = draftPrompt.trim()
                            if (toSend.isNotEmpty()) {
                                draftPrompt = ""
                                onSend(toSend, useWebSearch)
                            }
                        },
                        enabled = !session.isBusy && draftPrompt.isNotBlank()
                    ) {
                        Icon(
                            imageVector = SolSonIcons.Send,
                            contentDescription = stringResource(R.string.chat_send),
                            tint = if (!session.isBusy && draftPrompt.isNotBlank()) {
                                palette.inkPrimary
                            } else {
                                palette.inkSecondary
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageItem(
    message: ChatMessage,
    webResults: List<WebSearchResult>,
    settings: AppSettings,
    isBusy: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onFeedback: (MessageFeedback) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val palette = LocalSolSonPalette.current
    val isUser = message.role == MessageRole.USER
    var showThinking by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.userBubbleBackground)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.userBubbleInk
                )
            }
        } else {
            MetallicCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val header = buildString {
                            append("SolSon")
                            if (!message.modelShortCode.isNullOrBlank()) {
                                append(" • ").append(message.modelShortCode)
                            }
                        }
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.chromeHighlight
                        )
                        if (message.tokensPerSecond != null && message.tokensPerSecond!! > 0f) {
                            Text(
                                text = String.format(Locale.US, "%.1f tok/s", message.tokensPerSecond),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkSecondary
                            )
                        }
                    }

                    if (!message.reasoningContent.isNullOrBlank()) {
                        Text(
                            text = if (showThinking) {
                                "${stringResource(R.string.chat_thinking_header)} [-]"
                            } else {
                                "${stringResource(R.string.chat_thinking_header)} [+]"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.chromeHighlight,
                            modifier = Modifier.clickable { showThinking = !showThinking }
                        )
                        if (showThinking) {
                            Text(
                                text = message.reasoningContent!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }
                    }

                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (message.isError) palette.dangerInk else palette.inkPrimary
                    )

                    if (webResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.chat_sources_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.chromeHighlight
                        )
                        webResults.forEach { res ->
                            Text(
                                text = "• ${res.title} (${res.source})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.chromeHighlight,
                                modifier = Modifier.clickable { onOpenUrl(res.url) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = LocaleController.formatTimestamp(message.createdAtMillis, settings.language),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                        Row {
                            IconButton(onClick = onCopy) {
                                Icon(
                                    SolSonIcons.Copy,
                                    contentDescription = stringResource(R.string.chat_action_copy),
                                    tint = palette.inkSecondary
                                )
                            }
                            IconButton(onClick = onRegenerate, enabled = !isBusy) {
                                Icon(
                                    SolSonIcons.Regenerate,
                                    contentDescription = stringResource(
                                        if (message.isError) R.string.chat_action_retry
                                        else R.string.chat_action_regenerate
                                    ),
                                    tint = palette.inkSecondary
                                )
                            }
                            if (!message.isError) {
                                IconButton(
                                    onClick = {
                                        val next = if (message.feedback == MessageFeedback.LIKE) {
                                            MessageFeedback.NONE
                                        } else {
                                            MessageFeedback.LIKE
                                        }
                                        onFeedback(next)
                                    }
                                ) {
                                    Icon(
                                        SolSonIcons.ThumbUp,
                                        contentDescription = stringResource(R.string.chat_action_like),
                                        tint = if (message.feedback == MessageFeedback.LIKE) {
                                            palette.successInk
                                        } else {
                                            palette.inkSecondary
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val next = if (message.feedback == MessageFeedback.DISLIKE) {
                                            MessageFeedback.NONE
                                        } else {
                                            MessageFeedback.DISLIKE
                                        }
                                        onFeedback(next)
                                    }
                                ) {
                                    Icon(
                                        SolSonIcons.ThumbDown,
                                        contentDescription = stringResource(R.string.chat_action_dislike),
                                        tint = if (message.feedback == MessageFeedback.DISLIKE) {
                                            palette.dangerInk
                                        } else {
                                            palette.inkSecondary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
