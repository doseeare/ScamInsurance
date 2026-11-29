package kg.doseeare.si.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import kg.doseeare.si.game.*
import kg.doseeare.si.presentation.GameUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CallContent(
    ui: GameUiState, newCall: () -> Unit, choose: (String, String) -> Unit,
    retry: () -> Unit, cancel: () -> Unit, hangUp: () -> Unit, restart: () -> Unit, openDiagnostics: () -> Unit,
) {
    val game = ui.game
    var confirmHangUp by remember { mutableStateOf(false) }
    var showCallMenu by remember { mutableStateOf(false) }
    Scaffold(topBar = {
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
        BoxWithConstraints(Modifier.fillMaxSize().padding(insets)) {
            val wide = maxWidth >= 800.dp
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (wide) 32.dp else 20.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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
                    if (wide) Row(Modifier.widthIn(max = 1100.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(.9f), verticalArrangement = Arrangement.spacedBy(16.dp)) { VideoPanel(game, ui.generating); OfferCard(game) }
                        Column(Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { ConversationPanel(ui, choose, retry, cancel, newCall, hangUp = { confirmHangUp = true }, restart) }
                    } else Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        VideoPanel(game, ui.generating, 220.dp)
                        OfferCard(game)
                        ConversationPanel(ui, choose, retry, cancel, newCall, hangUp = { confirmHangUp = true }, restart)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (confirmHangUp) AlertDialog(onDismissRequest = { confirmHangUp = false }, title = { Text("End this call?") },
        text = { Text("The conversation will end without a purchase.") },
        confirmButton = { TextButton(onClick = { confirmHangUp = false; hangUp() }) { Text("End call") } },
        dismissButton = { TextButton(onClick = { confirmHangUp = false }) { Text("Stay on call") } })
}

@Composable
private fun VideoPanel(game: GameState, generating: Boolean, portraitSize: Dp = 320.dp) {
    Card(Modifier.widthIn(max = portraitSize).fillMaxWidth().aspectRatio(1f)) {
        Box(Modifier.fillMaxSize()) {
            CallerAvatar(game.avatar, game.reaction, Modifier.fillMaxSize())
            Surface(Modifier.align(Alignment.TopStart).padding(12.dp), shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
                Text("AI character", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
            }
            Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
                Text(if (generating) "Thinking…" else when (game.reaction) { Reaction.POSITIVE -> "Warming up"; Reaction.NEGATIVE -> "Growing suspicious"; else -> "Listening" },
                    Modifier.padding(12.dp), style = MaterialTheme.typography.labelLarge)
            }
        }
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
private fun ConversationPanel(ui: GameUiState, choose: (String, String) -> Unit, retry: () -> Unit, cancel: () -> Unit, newCall: () -> Unit, hangUp: () -> Unit, restart: () -> Unit) {
    val game = ui.game ?: return
    val last = game.history.lastOrNull()
    last?.let {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(game.caller.name, style = MaterialTheme.typography.labelLarge)
                Text(it.npcText, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Text(if (it.source == "ON_DEVICE") "On-device AI" else "Cloud AI", style = MaterialTheme.typography.labelSmall)
            }
        }
        it.answer?.let { answer ->
            OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("You", style = MaterialTheme.typography.labelMedium)
                Text(answer.text, style = MaterialTheme.typography.bodyMedium)
            } }
        }
    }
    if (game.status != CallStatus.ACTIVE) {
        ResultCard(game, newCall)
    }
    if (ui.generating) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(if (game.history.isEmpty()) "Connecting to your AI character…" else "Your caller is responding…", style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            TextButton(onClick = cancel) { Text("Cancel request") }
        }
    }
    ui.error?.let { ErrorCard(it, retry, "Retry AI request", enabled = game.pending != null) }
    if (game.pending != null && !ui.generating && ui.error == null) Button(onClick = retry) { Text("Resume conversation") }
    if (game.phase == CallPhase.CHOOSING) {
        Text("What will you say?", style = MaterialTheme.typography.titleLarge)
        game.choices.forEach { choice ->
            OutlinedCard(onClick = { choose(game.choiceTurnId, choice.id) }, enabled = !ui.generating, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                // The score is deliberately absent from text, semantics, colours and ordering.
                Text(choice.text, Modifier.padding(20.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    if (game.status == CallStatus.ACTIVE) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = hangUp) { Text("End call") }
        TextButton(onClick = restart) { Text("New call") }
    }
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
