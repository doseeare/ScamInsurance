package kg.doseeare.si.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import kg.doseeare.si.game.*
import kg.doseeare.si.presentation.GameUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CallContent(
    ui: GameUiState, newCall: () -> Unit, choose: (String, String) -> Unit,
    retry: () -> Unit, cancel: () -> Unit, hangUp: () -> Unit, restart: () -> Unit, openDiagnostics: () -> Unit,
    sendMessage: (String, String) -> Unit,
) {
    val game = ui.game
    var confirmHangUp by remember { mutableStateOf(false) }
    var showCallMenu by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var followLatest by remember(game?.callId) { mutableStateOf(true) }
    var viewportHeight by remember { mutableIntStateOf(0) }
    val dragging by scroll.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragging) { if (dragging) followLatest = false }
    LaunchedEffect(game?.history?.size, game?.pendingEvaluation?.id, game?.turn, followLatest, viewportHeight) {
        if (followLatest) { withFrameNanos { }; scroll.animateScrollTo(scroll.maxValue) }
    }
    var inlineVideoHeight by remember { mutableIntStateOf(0) }
    val videoEdgeInset = with(LocalDensity.current) { 16.dp.roundToPx() }
    Scaffold(modifier = Modifier.imePadding(), bottomBar = {
        if (game != null && game.status == CallStatus.ACTIVE) ReplyComposer(ui,
            choose = { turn, id -> followLatest = true; choose(turn, id) },
            send = { turn, text -> followLatest = true; sendMessage(turn, text) })
    }, topBar = {
        TopAppBar(title = { Column {
            Text(game?.caller?.name ?: "Scam Insurance", maxLines = 1)
            Text(game?.caller?.occupation ?: "An impossible offer. A real conversation.", style = MaterialTheme.typography.labelMedium)
        } }, actions = {
            TextButton(onClick = openDiagnostics, enabled = !ui.generating) { Text("AI status") }
            if (game != null) Box {
                IconButton(onClick = { showCallMenu = true }, modifier = Modifier.semantics { contentDescription = "Call actions" }) {
                    Text("⋮", style = MaterialTheme.typography.titleLarge)
                }
                DropdownMenu(expanded = showCallMenu, onDismissRequest = { showCallMenu = false }) {
                    DropdownMenuItem(text = { Text("Start new call") }, onClick = { showCallMenu = false; restart() })
                    if (game.status == CallStatus.ACTIVE) DropdownMenuItem(text = { Text("End call") }, onClick = { showCallMenu = false; confirmHangUp = true })
                }
            }
        })
    }) { insets ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(insets).onSizeChanged { viewportHeight = it.height }) {
            val wide = maxWidth >= 800.dp
            // Keep the original slot's size unchanged so docking cannot move the scroll threshold.
            val floating by remember(wide, game?.callId, videoEdgeInset) {
                derivedStateOf { !wide && game != null && inlineVideoHeight > 0 && scroll.value >= inlineVideoHeight / 2 + videoEdgeInset }
            }
            val inlineAlpha by animateFloatAsState(if (floating) 0f else 1f, tween(180), label = "Inline caller visibility")
            if (wide && game != null) {
                val portraitSize = minOf(360.dp, (maxHeight - 196.dp).coerceAtLeast(96.dp) * 1.18f)
                Row(Modifier.widthIn(max = 1164.dp).fillMaxSize().align(Alignment.TopCenter).padding(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Top) {
                    // This column is outside the chat's scroll container.
                    Column(Modifier.weight(.9f).testTag("Pinned caller").padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        VideoPanel(game, ui.generating, portraitSize)
                        OfferCard(game)
                    }
                    Column(Modifier.weight(1.1f).fillMaxHeight().testTag("Call scroll").verticalScroll(scroll).padding(top = 16.dp, bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ConversationPanel(ui, retry, cancel, newCall)
                    }
                }
            } else Column(Modifier.fillMaxSize().testTag("Call scroll").verticalScroll(scroll).padding(horizontal = if (wide) 32.dp else 20.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (game == null) {
                    Spacer(Modifier.height(24.dp))
                    ElevatedCard(Modifier.widthIn(max = 540.dp).fillMaxWidth()) {
                        Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            Text("A call worth making?", style = MaterialTheme.typography.headlineLarge)
                            Text("Pitch impossible insurance to an AI character. Choose your words, read their reaction, and see whether trust grows or the call falls apart.", style = MaterialTheme.typography.bodyLarge)
                            Text("Every conversation is generated live. Local AI is preferred, with cloud AI when needed.", style = MaterialTheme.typography.bodyMedium)
                            FilledTonalButton(onClick = newCall, enabled = !ui.incompatibleSave, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Start video call") }
                        }
                    }
                    ui.error?.let { ErrorCard(it, newCall, "Try again") }
                } else {
                    Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        VideoPanel(game, ui.generating, 300.dp, Modifier.testTag("Inline caller")
                            .onSizeChanged { inlineVideoHeight = it.height }.alpha(inlineAlpha))
                        OfferCard(game)
                        ConversationPanel(ui, retry, cancel, newCall)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
            AnimatedVisibility(
                visible = floating,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                enter = fadeIn(tween(180)) + scaleIn(initialScale = .85f, animationSpec = tween(220)) + slideInVertically(tween(220)) { -it / 4 },
                exit = fadeOut(tween(140)) + scaleOut(targetScale = .85f, animationSpec = tween(140)),
            ) {
                game?.let { caller ->
                    ElevatedCard(
                        onClick = { followLatest = false; scope.launch { scroll.animateScrollTo(0) } },
                        modifier = Modifier.width(144.dp).testTag("Floating caller").semantics {
                            contentDescription = "Return to caller"
                        },
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp),
                    ) {
                        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            CallerAvatar(caller.avatar, caller.reaction,
                                Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium))
                            Text(if (ui.generating) "Thinking…" else "Back to caller", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (confirmHangUp) AlertDialog(onDismissRequest = { confirmHangUp = false }, title = { Text("End this call?") },
        text = { Text("The conversation will end without a purchase.") },
        confirmButton = { TextButton(onClick = { confirmHangUp = false; hangUp() }) { Text("End call") } },
        dismissButton = { TextButton(onClick = { confirmHangUp = false }) { Text("Stay on call") } })
}

@Composable
private fun VideoPanel(game: GameState, generating: Boolean, portraitSize: Dp = 360.dp, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(max = portraitSize).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LaptopCaller(game.avatar, game.reaction, Modifier.fillMaxWidth())
        Text(if (generating) "Thinking…" else when (game.reaction) { Reaction.POSITIVE -> "Warming up"; Reaction.NEGATIVE -> "Growing suspicious"; else -> "Listening" },
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable
private fun OfferCard(game: GameState) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("YOUR IMPOSSIBLE OFFER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(game.caller.insurance, style = MaterialTheme.typography.titleMedium)
            Text("${game.turn} of ${GameEngine.MAX_TURNS} replies", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable
private fun ConversationPanel(ui: GameUiState, retry: () -> Unit, cancel: () -> Unit, newCall: () -> Unit) {
    val game = ui.game ?: return
    ChatHistory(game)
    if (game.status != CallStatus.ACTIVE) {
        ResultCard(game, newCall)
    }
    if (ui.generating) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(if (game.phase == CallPhase.EVALUATING) "The independent AI judge is scoring your message…" else if (game.history.isEmpty()) "Connecting to your AI character…" else "Your caller is responding…", style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            TextButton(onClick = cancel) { Text("Cancel request") }
        }
    }
    ui.error?.let { ErrorCard(it, retry, "Retry AI request", enabled = game.pending != null || game.pendingEvaluation != null) }
    if (game.pending != null && !ui.generating && ui.error == null) Button(onClick = retry) { Text("Resume conversation") }
}
@Composable
private fun ResultCard(game: GameState, newCall: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(when (game.status) { CallStatus.SOLD -> "Insurance sold!"; CallStatus.EXPOSED -> "Game over"; CallStatus.EXPIRED -> "Time to say goodbye"; else -> "Call ended" }, style = MaterialTheme.typography.headlineMedium)
            Text(when (game.status) { CallStatus.SOLD -> "The client agreed to your impossible policy."; CallStatus.EXPOSED -> "The client recognised the deception and hung up."; CallStatus.EXPIRED -> "Twelve replies, no deal. The client ended the conversation."; else -> "You ended the conversation without a purchase." })
            Text("Final trust: ${game.balance}   ·   Replies: ${game.turn}", style = MaterialTheme.typography.labelLarge)
            Button(onClick = newCall) { Text("Start new call") }
        }
    }
}
@Composable
private fun ErrorCard(message: String, retry: () -> Unit, label: String, enabled: Boolean = true) {
    Card(Modifier.fillMaxWidth().padding(top = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if (enabled) TextButton(onClick = retry) { Text(label) }
        }
    }
}
