package com.jarvis.assistant.ui

import com.jarvis.assistant.ChatMessage
import androidx.compose.ui.platform.LocalUriHandler

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF09080D)
private val Panel = Color(0xFF151018)
private val Cyan = Color(0xFFE35B70)
private val Muted = Color(0xFF91828D)
private val CrimsonGlow = Color(0xFF8F233D)
private val CrimsonPanel = Color(0xFF24111A)

@Composable
private fun QuickLaunchTile(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp),
        color = Color(0xCC17121A), border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonGlow.copy(alpha = 0.38f))) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Color(0xFFF08A9B), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text(subtitle, color = Muted, fontSize = 10.sp)
        }
    }
}


@Composable
private fun NavigationDockItem(label: String, glyph: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        color = if (selected) CrimsonGlow.copy(alpha = 0.30f) else Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Cyan.copy(alpha = 0.42f) else Color.Transparent)
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(glyph, color = if (selected) Color(0xFFFFA0AF) else Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(label, color = if (selected) Color(0xFFFFA0AF) else Muted, fontSize = 7.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.35.sp)
        }
    }
}

@Composable
fun JarvisHome(
    appVersion: String,
    onNeetKnowledgeClick: () -> Unit,
    onImportStudyArchiveClick: () -> Unit,
    transcript: String,
    reply: String,
    brainStatus: String,
    listening: Boolean,
    backgroundListening: Boolean,
    onToggleBackgroundListening: () -> Unit,
    sending: Boolean,
    speaking: Boolean,
    voiceConversationActive: Boolean,
    webSearchEnabled: Boolean,
    languageMode: String,
    conversationMode: String,
    onLanguageModeChange: (String) -> Unit,
    onConversationModeChange: (String) -> Unit,
    onToggleWebSearch: () -> Unit,
    autoSpeakEnabled: Boolean,
    onToggleAutoSpeak: () -> Unit,
    classicJarvisVoice: Boolean,
    onToggleClassicJarvisVoice: () -> Unit,
    keepScreenAwake: Boolean,
    onToggleKeepScreenAwake: () -> Unit,
    reducedMotion: Boolean,
    onToggleReducedMotion: () -> Unit,
    intelligenceNotificationsEnabled: Boolean,
    onToggleIntelligenceNotifications: () -> Unit,
    messages: List<ChatMessage>,
    conversationSessions: List<com.jarvis.assistant.LocalConversationStore.SavedSession>,
    activeConversationId: String,
    onNewConversation: () -> Unit,
    onOpenConversation: (String) -> Unit,
    personalMemoryCount: Int,
    onShowMemories: () -> Unit,
    notes: List<String>,
    onAddNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onTextChanged: (String) -> Unit,
    onSend: (String) -> Unit,
    onResearchClick: () -> Unit,
    onToggleVoiceConversation: () -> Unit,
    onSpeakClick: () -> Unit,
    onClearHistory: () -> Unit,
    onExportConversation: () -> Unit,
    backendUrl: String,
    backendTokenConfigured: Boolean,
    onSaveBackendConfig: (String, String) -> Unit,
    onClearBackendConfig: () -> Unit,
    backendTestStatus: String,
    backendTesting: Boolean,
    onTestBackendConnection: (String, String) -> Unit
) {
    var showClearDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showBackendDialog by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var showNeetCalculator by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }
    var showBrainDialog by remember { mutableStateOf(false) }
    var selectedDock by remember { mutableStateOf("HOME") }
    var noteDraft by remember { mutableStateOf("") }
    var backendUrlDraft by remember { mutableStateOf(backendUrl) }
    var backendTokenDraft by remember { mutableStateOf("") }
    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink,
        surface = Panel,
        primary = Cyan,
        onBackground = Color(0xFFEAF4FA),
        onSurface = Color(0xFFEAF4FA)
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val compactLayout = maxHeight < 700.dp
                // A quiet, full-screen reactor sits behind every interactive layer.
                BackgroundReactor(active = listening || sending || speaking)
                Column(
                modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = if (compactLayout) 16.dp else 24.dp, vertical = if (compactLayout) 12.dp else 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val voiceState = when {
                    speaking -> "SPEAKING"
                    sending -> "THINKING"
                    listening || backgroundListening -> "LISTENING"
                    else -> "STANDBY"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("J.A.R.V.I.S.", color = Color(0xFFF4E9EC), fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text("PERSONAL SYSTEM  /  " + appVersion, color = Muted, fontSize = 8.sp, letterSpacing = 1.4.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Surface(onClick = onNewConversation, shape = CircleShape, color = Panel) {
                            Text("+", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Color(0xFFFFA0AF), fontSize = 16.sp)
                        }
                        Surface(onClick = { showHistoryDialog = true }, shape = CircleShape, color = Panel) {
                            Text("☷", modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), color = Muted, fontSize = 14.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        VoiceReactor(
                            state = voiceState,
                            activeSession = voiceConversationActive,
                            compact = true,
                            onClick = { if (speaking) onSpeakClick() else onToggleVoiceConversation() }
                        )
                        Surface(onClick = { selectedDock = "SETTINGS"; showControls = true }, shape = CircleShape, color = Panel) {
                            Text("⚙", modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp), color = Muted, fontSize = 15.sp)
                        }
                        if (messages.isNotEmpty() && !sending) {
                            Surface(
                                onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) searchQuery = "" },
                                shape = CircleShape,
                                color = if (showSearchBar) CrimsonGlow.copy(alpha = 0.35f) else Panel
                            ) {
                                Text("⌕", modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = if (showSearchBar) Cyan else Muted, fontSize = 17.sp)
                            }
                            Surface(onClick = onExportConversation, shape = CircleShape, color = Panel) {
                                Text("↥", modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = Muted, fontSize = 16.sp)
                            }
                            Surface(onClick = { showClearDialog = true }, shape = CircleShape, color = Panel) {
                                Text("×", modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = Muted, fontSize = 17.sp)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                if (messages.isEmpty()) {
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.height(if (compactLayout) 8.dp else 14.dp))
                    Text("PERSONAL ASSISTANT", color = Muted, fontSize = 8.sp, letterSpacing = 2.0.sp)
                    Spacer(Modifier.height(5.dp))
                    Text(if (sending) "Processing…" else "Ready when you are.", color = Color(0xFFF4E9EC), fontSize = if (compactLayout) 21.sp else 24.sp, fontWeight = FontWeight.Light, letterSpacing = 0.1.sp)
                    Spacer(Modifier.height(7.dp))
                    Text(reply, color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(12.dp))
                    Spacer(Modifier.weight(1f))
                } else {
                    val visibleMessages = if (searchQuery.isBlank()) messages else messages.filter {
                        it.text.contains(searchQuery.trim(), ignoreCase = true)
                    }
                    if (showSearchBar) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Search this conversation") },
                            placeholder = { Text("Find a word or phrase") }
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    if (visibleMessages.isEmpty()) {
                        Text("No matching messages.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                    } else {
                    val chatListState = rememberLazyListState()
                    LaunchedEffect(visibleMessages.size, visibleMessages.lastOrNull()?.text) {
                        if (visibleMessages.isNotEmpty()) {
                            chatListState.animateScrollToItem(visibleMessages.lastIndex)
                        }
                    }
                    LazyColumn(
                        state = chatListState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        items(visibleMessages) { message ->
                            AnimatedVisibility(
                                visible = true,
                                enter = if (reducedMotion) androidx.compose.animation.EnterTransition.None else
                                    fadeIn(animationSpec = tween(260)) + slideInVertically(
                                        initialOffsetY = { fullHeight -> fullHeight / 7 },
                                        animationSpec = tween(280, easing = FastOutSlowInEasing)
                                    )
                            ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
                            ) {
                                Surface(
                                    modifier = Modifier.animateContentSize(animationSpec = tween(220)),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (message.fromUser) Color(0xD92A1420) else Panel.copy(alpha = 0.88f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                        Text(
                                            message.text,
                                            color = Color(0xFFEAF4FA),
                                            fontSize = 14.sp,
                                            lineHeight = 21.sp
                                        )
                                        if (message.sources.isNotEmpty()) {
                                            val uriHandler = LocalUriHandler.current
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                "SOURCES · ${message.sources.size}",
                                                color = Muted,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.sp
                                            )
                                            message.sources.forEach { source ->
                                                Text(
                                                    "↗ ${source.title}",
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { runCatching { uriHandler.openUri(source.url) } }
                                                        .padding(vertical = 4.dp),
                                                    color = Cyan,
                                                    fontSize = 11.sp,
                                                    lineHeight = 15.sp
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
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(Panel.copy(alpha = 0.94f), RoundedCornerShape(20.dp)).padding(if (compactLayout) 10.dp else 14.dp)
                ) {
                    BasicTextField(
                        value = transcript,
                        onValueChange = onTextChanged,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp, max = 112.dp),
                        textStyle = TextStyle(color = Color(0xFFEAF4FA), fontSize = 15.sp, lineHeight = 22.sp),
                        singleLine = false,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (!sending) onSend(transcript) }),
                        decorationBox = { inner ->
                            Box {
                                if (transcript.isEmpty()) Text("Message JARVIS…", color = Muted, fontSize = 15.sp)
                                inner()
                            }
                        }
                    )
                    Spacer(Modifier.height(if (compactLayout) 8.dp else 12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = onSpeakClick,
                                enabled = !sending,
                                shape = CircleShape,
                                color = if (sending) Color(0xFF38232B) else CrimsonGlow.copy(alpha = 0.42f)
                            ) {
                                Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                                    Text(if (speaking) "STOP" else "SAY", color = if (speaking) Color(0xFFFFA8A8) else Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                onClick = { if (!sending) onSend(transcript) },
                                enabled = !sending,
                                shape = RoundedCornerShape(14.dp),
                                color = if (sending) Color(0xFF62404A) else Color(0xFFE35B70)
                            ) {
                                Box(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), contentAlignment = Alignment.Center) {
                                    Text(if (sending) "WAIT" else "SEND", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().background(Color(0x99130D13), RoundedCornerShape(18.dp)).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    NavigationDockItem("HOME", "⌂", selectedDock == "HOME", Modifier.weight(1f)) { selectedDock = "HOME"; showControls = false }
                    NavigationDockItem("BRAIN", "◉", selectedDock == "BRAIN", Modifier.weight(1f)) { selectedDock = "BRAIN"; showBrainDialog = true }
                    NavigationDockItem("TOOLS", "✦", selectedDock == "TOOLS", Modifier.weight(1f)) { selectedDock = "TOOLS"; showToolsDialog = true }
                    NavigationDockItem("MEMORY", "▤", selectedDock == "MEMORY", Modifier.weight(1f)) { selectedDock = "MEMORY"; showNotes = true }
                    NavigationDockItem("SETTINGS", "⚙", selectedDock == "SETTINGS", Modifier.weight(1f)) { selectedDock = "SETTINGS"; showControls = true }
                }
                Spacer(Modifier.height(4.dp))
                }
            }

            if (showControls) {
                AlertDialog(
                    onDismissRequest = { showControls = false },
                    title = { Text("SETTINGS") },
                    text = {
                        Column(
                            modifier = Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("LANGUAGE", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("AUTO", "HINDI", "ENGLISH", "HINGLISH").forEach { option ->
                                    Surface(onClick = { onLanguageModeChange(option) }, shape = RoundedCornerShape(8.dp),
                                        color = if (languageMode == option) CrimsonGlow.copy(alpha = 0.34f) else Color(0xFF21151D)) {
                                        Text(option, modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                                            color = if (languageMode == option) Cyan else Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text("RESPONSE STYLE", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("NORMAL", "FRIENDLY", "PRO", "TUTOR", "RESEARCH").forEach { option ->
                                    Surface(onClick = { onConversationModeChange(option) }, shape = RoundedCornerShape(8.dp),
                                        color = if (conversationMode == option) CrimsonGlow.copy(alpha = 0.34f) else Color(0xFF21151D)) {
                                        Text(option, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                                            color = if (conversationMode == option) Color(0xFFFFA0AF) else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Surface(onClick = onToggleWebSearch, shape = RoundedCornerShape(10.dp),
                                color = if (webSearchEnabled) CrimsonGlow.copy(alpha = 0.34f) else Color(0xFF21151D)) {
                                Text(if (webSearchEnabled) "WEB SEARCH · ON" else "WEB SEARCH · OFF",
                                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                                    color = if (webSearchEnabled) Cyan else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Surface(onClick = onToggleAutoSpeak, shape = RoundedCornerShape(10.dp),
                                color = if (autoSpeakEnabled) CrimsonGlow.copy(alpha = 0.34f) else Color(0xFF21151D)) {
                                Text(if (autoSpeakEnabled) "VOICE REPLY · ON" else "VOICE REPLY · OFF",
                                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                                    color = if (autoSpeakEnabled) Cyan else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Surface(onClick = onToggleClassicJarvisVoice, shape = RoundedCornerShape(10.dp),
                                color = if (classicJarvisVoice) CrimsonGlow.copy(alpha = 0.34f) else Color(0xFF21151D)) {
                                Text(if (classicJarvisVoice) "CLASSIC JARVIS VOICE · ON" else "CLASSIC JARVIS VOICE · OFF",
                                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                                    color = if (classicJarvisVoice) Cyan else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("British English voice, measured pace and a deeper tone. Uses an installed Android voice; Hindi speech stays Hindi.", color = Muted, fontSize = 10.sp)
                            Surface(onClick = onToggleKeepScreenAwake, shape = RoundedCornerShape(10.dp),
                                color = if (keepScreenAwake) CrimsonGlow.copy(alpha = 0.34f) else Color(0xFF21151D)) {
                                Text(if (keepScreenAwake) "KEEP SCREEN AWAKE · ON" else "KEEP SCREEN AWAKE · OFF",
                                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                                    color = if (keepScreenAwake) Cyan else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("Prevents the display from sleeping while JARVIS is open.", color = Muted, fontSize = 10.sp)
                            Surface(onClick = onToggleReducedMotion, shape = RoundedCornerShape(10.dp),
                                color = if (reducedMotion) CrimsonGlow.copy(alpha = 0.34f) else Color(0xFF21151D)) {
                                Text(if (reducedMotion) "REDUCED MOTION · ON" else "REDUCED MOTION · OFF",
                                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                                    color = if (reducedMotion) Cyan else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("Reduces chat message entrance animations.", color = Muted, fontSize = 10.sp)
                            Surface(onClick = onToggleIntelligenceNotifications, shape = RoundedCornerShape(10.dp),
                                color = if (intelligenceNotificationsEnabled) CrimsonGlow.copy(alpha = 0.34f) else Color(0xFF21151D)) {
                                Text(if (intelligenceNotificationsEnabled) "DAILY BRIEFINGS · ON" else "DAILY BRIEFINGS · OFF",
                                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                                    color = if (intelligenceNotificationsEnabled) Cyan else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("Optional 8 AM study briefing and 8 PM recall reminder. Android may deliver them later than scheduled.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                            Surface(onClick = onToggleBackgroundListening, shape = RoundedCornerShape(10.dp),
                                color = if (backgroundListening) CrimsonGlow.copy(alpha = 0.34f) else Color(0xFF21151D)) {
                                Text(if (backgroundListening) "BACKGROUND VOICE · STOP" else "BACKGROUND VOICE · START",
                                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                                    color = if (backgroundListening) Cyan else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("Tap the reactor or STOP to interrupt speech. Automatic voice replies are kept short; SAY reads the full answer. The microphone pauses during speech to prevent hearing its own speaker output.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                            Text("SYSTEM", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                            Text("STATUS · $brainStatus", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            TextButton(onClick = {
                                backendUrlDraft = backendUrl
                                backendTokenDraft = ""
                                showControls = false
                                showBackendDialog = true
                            }) {
                                Text("BACKEND CONNECTION", color = Cyan)
                            }
                            TextButton(onClick = {
                                showControls = false
                                showPrivacyDialog = true
                            }) { Text("PRIVACY", color = Muted) }
                            if (messages.isNotEmpty() && !sending) {
                                TextButton(onClick = { showControls = false; showClearDialog = true }) { Text("CLEAR CONVERSATION", color = Muted) }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showControls = false }) { Text("DONE", color = Cyan) } },
                    containerColor = Panel, titleContentColor = Color(0xFFEAF4FA), textContentColor = Muted
                )
            }
            if (showToolsDialog) {
                AlertDialog(
                    onDismissRequest = { showToolsDialog = false },
                    title = { Text("TOOLS HUB") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Choose a built-in JARVIS tool.", color = Muted, fontSize = 11.sp)
                            TextButton(onClick = { showToolsDialog = false; showNeetCalculator = true }) { Text("SCIENTIFIC CALCULATOR", color = Cyan) }
                            TextButton(onClick = { showToolsDialog = false; onNeetKnowledgeClick() }) { Text("NEET KNOWLEDGE LIBRARY", color = Cyan) }
                            TextButton(onClick = { showToolsDialog = false; onImportStudyArchiveClick() }) { Text("IMPORT NCERT ZIP · OFFLINE", color = Cyan) }
                            TextButton(onClick = { showToolsDialog = false; onResearchClick() }) { Text("RESEARCH", color = Cyan) }
                            TextButton(onClick = { showToolsDialog = false; showNotes = true }) { Text("QUICK NOTES", color = Cyan) }
                            TextButton(onClick = { showToolsDialog = false; onSend("quiz me") }) { Text("OFFLINE QUICK QUIZ", color = Cyan) }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showToolsDialog = false }) { Text("CLOSE", color = Muted) } },
                    containerColor = Panel, titleContentColor = Color(0xFFEAF4FA), textContentColor = Muted
                )
            }
            if (showBrainDialog) {
                AlertDialog(
                    onDismissRequest = { showBrainDialog = false },
                    title = { Text("JARVIS BRAIN") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                            Text("TESSERACT · FIVE CORE SYSTEM", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("SYSTEM STATUS · $brainStatus", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("Five capability cores. ACTIVE means the supporting feature exists—not that every core is an autonomous AI model.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                            com.jarvis.assistant.TesseractCore.cores.forEach { core ->
                                Surface(shape = RoundedCornerShape(12.dp), color = CrimsonPanel, border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonGlow.copy(alpha = 0.28f))) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(core.glyph, color = Color(0xFFFFA0AF), fontSize = 16.sp)
                                            Text(core.title, color = Color(0xFFF4E9EC), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                            Spacer(Modifier.weight(1f))
                                            Text(if (core.state == com.jarvis.assistant.CoreState.ACTIVE) "ACTIVE" else "BUILDING", color = if (core.state == com.jarvis.assistant.CoreState.ACTIVE) Cyan else Color(0xFFFFC078), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(core.purpose, color = Muted, fontSize = 10.sp)
                                        Text(core.currentCapability, color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
                                    }
                                }
                            }
                            Text(if (backendTokenConfigured) "A backend is configured." else "No backend connection is configured.", color = Muted, fontSize = 10.sp)
                            TextButton(onClick = { showBrainDialog = false; backendUrlDraft = backendUrl; backendTokenDraft = ""; showBackendDialog = true }) { Text("BACKEND CONNECTION", color = Cyan) }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showBrainDialog = false }) { Text("DONE", color = Muted) } },
                    containerColor = Panel, titleContentColor = Color(0xFFEAF4FA), textContentColor = Muted
                )
            }
            if (showNeetCalculator) NeetScientificCalculatorDialog(onDismiss = { showNeetCalculator = false })
            if (showNotes) {
                AlertDialog(
                    onDismissRequest = { showNotes = false; noteDraft = "" },
                    title = { Text("Quick notes") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Saved on this device. Works offline.", color = Muted, fontSize = 11.sp)
                            OutlinedTextField(
                                value = noteDraft,
                                onValueChange = { if (it.length <= 500) noteDraft = it },
                                label = { Text("Write a note") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4
                            )
                            if (notes.isEmpty()) Text("No notes yet.", color = Muted, fontSize = 12.sp)
                            else Column(modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                notes.forEach { note ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(note, modifier = Modifier.weight(1f), color = Color(0xFFEAF4FA), fontSize = 12.sp)
                                        TextButton(onClick = { onDeleteNote(note) }) { Text("DELETE", color = Muted, fontSize = 9.sp) }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(enabled = noteDraft.isNotBlank() && notes.size < 50, onClick = { onAddNote(noteDraft); noteDraft = "" }) {
                            Text("Save note", color = Cyan)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNotes = false; noteDraft = "" }) { Text("Close", color = Muted) }
                    },
                    containerColor = Panel,
                    titleContentColor = Color(0xFFEAF4FA),
                    textContentColor = Muted
                )
            }
            if (showBackendDialog) {
                AlertDialog(
                    onDismissRequest = { showBackendDialog = false },
                    title = { Text("Backend connection") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Connect your own trusted HTTPS JARVIS server. Provider keys stay on the server.", color = Muted)
                            OutlinedTextField(
                                value = backendUrlDraft,
                                onValueChange = { backendUrlDraft = it },
                                label = { Text("HTTPS server URL") },
                                placeholder = { Text("https://your-server.example") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = backendTokenDraft,
                                onValueChange = { backendTokenDraft = it },
                                label = { Text(if (backendTokenConfigured) "Access token (leave blank to keep)" else "Access token") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("The access token is encrypted on this device using Android Keystore.", color = Muted, fontSize = 11.sp)
                            TextButton(
                                enabled = !backendTesting && backendUrlDraft.isNotBlank() &&
                                    (backendTokenDraft.isNotBlank() || backendTokenConfigured),
                                onClick = { onTestBackendConnection(backendUrlDraft.trim(), backendTokenDraft.trim()) }
                            ) { Text(if (backendTesting) "Testing…" else "Test connection", color = Cyan) }
                            if (backendTestStatus.isNotBlank()) {
                                Text(backendTestStatus, color = if (backendTestStatus.startsWith("Secure connection")) Cyan else Muted, fontSize = 11.sp)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = backendUrlDraft.trim().startsWith("https://") &&
                                (backendTokenDraft.isNotBlank() || backendTokenConfigured),
                            onClick = {
                                onSaveBackendConfig(backendUrlDraft.trim(), backendTokenDraft.trim())
                                showBackendDialog = false
                            }
                        ) { Text("Save", color = Cyan) }
                    },
                    dismissButton = {
                        Row {
                            if (backendTokenConfigured) {
                                TextButton(onClick = {
                                    onClearBackendConfig()
                                    backendUrlDraft = ""
                                    backendTokenDraft = ""
                                    showBackendDialog = false
                                }) { Text("Remove", color = Muted) }
                            }
                            TextButton(onClick = { showBackendDialog = false }) { Text("Cancel", color = Muted) }
                        }
                    },
                    containerColor = Panel,
                    titleContentColor = Color(0xFFEAF4FA),
                    textContentColor = Muted
                )
            }
            if (showPrivacyDialog) {
                AlertDialog(
                    onDismissRequest = { showPrivacyDialog = false },
                    title = { Text("Your privacy") },
                    text = {
                        Text(
                            "Chat history and the backend access token are encrypted in app-private storage using keys held by Android Keystore. Existing plain local history is encrypted the next time it is loaded. The backend URL is stored locally as configuration. When a trusted backend is configured, JARVIS sends your latest message and up to 20 recent conversation messages to that server for context. Only connect a server you trust.\n\nVoice input starts only after you tap MIC and grant permission. Optional background listening uses an Android microphone foreground service with a persistent notification and a Stop action; Android's configured speech recognition service processes speech. Voice replies use your installed text-to-speech engine.\n\nUse CLEAR to delete the conversation saved on this device. Clearing local history does not delete copies already sent to a backend.",
                            color = Muted
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { showPrivacyDialog = false }) { Text("Got it", color = Cyan) }
                    },
                    containerColor = Panel,
                    titleContentColor = Color(0xFFEAF4FA),
                    textContentColor = Muted
                )
            }
            if (showHistoryDialog) {
                AlertDialog(
                    onDismissRequest = { showHistoryDialog = false },
                    title = { Text("CHAT HISTORY", color = Color(0xFFFFA0AF), fontSize = 16.sp, letterSpacing = 1.2.sp) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                            Text("Saved privately on this device · ${conversationSessions.size}/30 chats", color = Muted, fontSize = 10.sp)
                            Text("PERSONAL MEMORY · ${personalMemoryCount} saved", color = Color(0xFFFFA0AF), fontSize = 10.sp,
                                modifier = Modifier.clickable { showHistoryDialog = false; onShowMemories() }.padding(vertical = 6.dp))
                            Text("＋ NEW CHAT", color = Color(0xFFFFA0AF), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth().clickable { showHistoryDialog = false; onNewConversation() }.padding(vertical = 8.dp))
                            conversationSessions.sortedByDescending { it.updatedAt }.forEach { session ->
                                Surface(
                                    onClick = { showHistoryDialog = false; onOpenConversation(session.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (session.id == activeConversationId) CrimsonPanel else Panel,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, if (session.id == activeConversationId) CrimsonGlow else Color.Transparent)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(session.title, color = Color(0xFFEAF4FA), fontSize = 12.sp, maxLines = 2)
                                        Text("${session.messages.size} messages · " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(session.updatedAt)),
                                            color = Muted, fontSize = 9.sp)
                                    }
                                }
                            }
                            if (conversationSessions.isEmpty()) Text("Your chats will appear here as you talk to JARVIS.", color = Muted, fontSize = 11.sp)
                        }
                    },
                    confirmButton = { TextButton(onClick = { showHistoryDialog = false }) { Text("Close") } },
                    containerColor = Panel,
                    titleContentColor = Color(0xFFEAF4FA),
                    textContentColor = Muted
                )
            }
            if (showClearDialog) {
                AlertDialog(
                    onDismissRequest = { showClearDialog = false },
                    title = { Text("Clear conversation?") },
                    text = { Text("This permanently clears the chat history saved on this device. This cannot be undone.") },
                    confirmButton = {
                        TextButton(onClick = {
                            showClearDialog = false
                            onClearHistory()
                        }) { Text("Clear chat", color = Cyan) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
                    },
                    containerColor = Panel,
                    titleContentColor = Color(0xFFEAF4FA),
                    textContentColor = Muted
                )
            }
        }
    }
}


@Composable
private fun BackgroundReactor(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "jarvis-background-reactor")
    val outerRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 26000 else 52000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer-ring-rotation"
    )
    val innerRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 19000 else 39000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner-ring-rotation"
    )
    val breathe by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (active) 1.015f else 0.985f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 1800 else 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reactor-breathe"
    )

    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(size.width * 0.5f, size.height * 0.47f)
        val radius = minOf(size.width * 0.47f, size.height * 0.285f)
        val glowRadius = radius * 1.35f

        // Diffused light is deliberately restrained so text and controls stay dominant.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x188F233D),
                    Color(0x108F233D),
                    Color(0x078F233D),
                    Color.Transparent
                ),
                center = center,
                radius = glowRadius
            ),
            radius = glowRadius,
            center = center
        )

        drawCircle(Color(0x188F233D), radius * 0.98f, center, style = Stroke(1.0.dp.toPx()))
        drawCircle(Color(0x228F233D), radius * 0.83f, center, style = Stroke(0.85.dp.toPx()))
        drawCircle(Color(0x1FDF6078), radius * 0.68f, center, style = Stroke(1.0.dp.toPx()))
        drawCircle(Color(0x183D9BB0), radius * 0.48f * breathe, center, style = Stroke(0.8.dp.toPx()))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x188F233D), Color(0x0B8F233D), Color.Transparent),
                center = center,
                radius = radius * 0.52f
            ),
            radius = radius * 0.52f,
            center = center
        )

        drawArc(
            color = Color(0x44F08096),
            startAngle = outerRotation,
            sweepAngle = 76f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.98f, center.y - radius * 0.98f),
            size = androidx.compose.ui.geometry.Size(radius * 1.96f, radius * 1.96f),
            style = Stroke(1.25.dp.toPx())
        )
        drawArc(
            color = Color(0x38D85A73),
            startAngle = outerRotation + 155f,
            sweepAngle = 42f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.83f, center.y - radius * 0.83f),
            size = androidx.compose.ui.geometry.Size(radius * 1.66f, radius * 1.66f),
            style = Stroke(1.0.dp.toPx())
        )
        drawArc(
            color = Color(0x3AF08096),
            startAngle = innerRotation,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.68f, center.y - radius * 0.68f),
            size = androidx.compose.ui.geometry.Size(radius * 1.36f, radius * 1.36f),
            style = Stroke(1.0.dp.toPx())
        )

        // Fine precision marks: sparse and low contrast, not a dense HUD.
        for (i in 0 until 48) {
            val angle = Math.toRadians((i * 7.5 + outerRotation).toDouble())
            val inner = radius * 0.91f
            val outer = if (i % 6 == 0) radius * 0.975f else radius * 0.935f
            drawLine(
                color = if (i % 6 == 0) Color(0x44F08096) else Color(0x22B84B63),
                start = Offset(center.x + kotlin.math.cos(angle).toFloat() * inner, center.y + kotlin.math.sin(angle).toFloat() * inner),
                end = Offset(center.x + kotlin.math.cos(angle).toFloat() * outer, center.y + kotlin.math.sin(angle).toFloat() * outer),
                strokeWidth = if (i % 6 == 0) 1.0.dp.toPx() else 0.65.dp.toPx()
            )
        }

        drawCircle(Color(0x1CF08096), radius * 0.12f * breathe, center, style = Stroke(0.9.dp.toPx()))
        drawCircle(Color(0x14F08096), radius * 0.035f, center)
    }
}


@Composable
private fun VoiceReactor(
    state: String,
    activeSession: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "jarvis-voice-reactor")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    "LISTENING" -> 720
                    "SPEAKING" -> 420
                    "THINKING" -> 1050
                    else -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reactor-pulse"
    )
    val accent = when (state) {
        "LISTENING" -> Color(0xFFFF718A)
        "THINKING" -> Color(0xFFFFA0AF)
        "SPEAKING" -> Color(0xFFFF557D)
        else -> Color(0xFF9A8992)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color.Transparent
        ) {
            Box(
                modifier = Modifier.size(if (compact) 42.dp else 112.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val base = size.minDimension * 0.31f
                    drawCircle(accent.copy(alpha = 0.10f), radius = base * 1.72f * pulse, center = center)
                    drawCircle(accent.copy(alpha = 0.20f), radius = base * 1.40f, center = center, style = Stroke(width = 1.2.dp.toPx()))
                    drawCircle(accent.copy(alpha = 0.55f), radius = base * 1.12f * pulse, center = center, style = Stroke(width = 1.4.dp.toPx()))
                    drawCircle(Color(0xFF1A1017), radius = base, center = center)
                    drawCircle(accent.copy(alpha = 0.82f), radius = base * 0.72f, center = center, style = Stroke(width = 2.dp.toPx()))
                    drawCircle(accent.copy(alpha = 0.18f), radius = base * 0.48f, center = center)
                    val bars = 9
                    for (i in 0 until bars) {
                        val x = center.x + (i - (bars - 1) / 2f) * 4.2.dp.toPx()
                        val strength = when (state) {
                            "LISTENING" -> 0.45f + ((i * 7 % 5) / 5f) * pulse
                            "SPEAKING" -> 0.3f + ((i * 3 % 7) / 7f) * pulse
                            "THINKING" -> 0.35f + ((i % 3) * 0.12f)
                            else -> 0.28f
                        }
                        val half = size.minDimension * 0.12f * strength
                        drawLine(accent, Offset(x, center.y - half), Offset(x, center.y + half), strokeWidth = 1.7.dp.toPx())
                    }
                }
                Text(
                    when (state) {
                        "LISTENING" -> "LIVE"
                        "THINKING" -> "..."
                        "SPEAKING" -> "VOICE"
                        else -> "J"
                    },
                    color = accent,
                    fontSize = if (compact) 8.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
        }
        Text(
            when (state) {
                "LISTENING" -> "TAP TO END SESSION"
                "THINKING" -> "UNDERSTANDING"
                "SPEAKING" -> "JARVIS SPEAKING"
                else -> if (activeSession) "VOICE SESSION READY" else "TAP TO TALK WITH JARVIS"
            },
            color = Muted,
            fontSize = if (compact) 6.sp else 8.sp,
            letterSpacing = if (compact) 0.5.sp else 1.3.sp
        )
    }
}

