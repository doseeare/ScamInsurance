package kg.doseeare.si.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kg.doseeare.si.game.*
import kg.doseeare.si.presentation.GameUiState

@Composable
internal fun ChatHistory(game: GameState) {
    Column(Modifier.fillMaxWidth().testTag("Chat history"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        game.history.forEachIndexed { index, exchange ->
            ChatBubble(game.caller.name, exchange.npcText, outgoing = false,
                footer = if (exchange.source == "ON_DEVICE") "On-device AI" else "Cloud AI",
                announce = index == game.history.lastIndex)
            exchange.answer?.let { answer ->
                ChatBubble("You · Salesperson", answer.text, outgoing = true, review = answer.review, score = answer.score)
            }
        }
        game.pendingEvaluation?.let { pending ->
            ChatBubble("You · Salesperson", pending.text, outgoing = true, footer = "Awaiting AI evaluation…")
        }
    }
}

@Composable
private fun ChatBubble(name: String, text: String, outgoing: Boolean, footer: String? = null,
    review: ReplyReview? = null, score: Int = 0, announce: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start) {
        Surface(Modifier.fillMaxWidth(.90f), shape = MaterialTheme.shapes.large,
            color = if (outgoing) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, style = MaterialTheme.typography.labelMedium)
                Text(text, style = MaterialTheme.typography.bodyLarge,
                    modifier = if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
                footer?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                review?.let {
                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .15f))
                    Text("AI judge · ${if (score > 0) "+" else ""}$score", style = MaterialTheme.typography.labelLarge)
                    Text(it.feedback, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
internal fun ReplyComposer(ui: GameUiState, choose: (String, String) -> Unit, send: (String, String) -> Unit) {
    val game = ui.game ?: return
    var draft by rememberSaveable(game.callId, game.turn) { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val ready = game.phase == CallPhase.CHOOSING && !ui.generating
    LaunchedEffect(game.pendingEvaluation?.id) {
        if (game.pendingEvaluation != null) { draft = ""; focus.clearFocus() }
    }
    fun submit() { if (ready && draft.isNotBlank()) send(game.choiceTurnId, draft) }
    Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 1100.dp).fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (game.phase == CallPhase.CHOOSING) {
                    Text("Suggested replies", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().testTag("Suggested replies").horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        game.choices.forEach { choice ->
                            OutlinedCard(onClick = { choose(game.choiceTurnId, choice.id) }, enabled = ready,
                                modifier = Modifier.width(240.dp).testTag("Suggested reply")) {
                                // Suggested scores remain hidden until the answer is selected.
                                Text(choice.text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = draft, onValueChange = { if (it.length <= ReplyEvaluationContract.MAX_INPUT_LENGTH) draft = it },
                        modifier = Modifier.weight(1f).testTag("Message input"), enabled = ready, maxLines = 4,
                        label = { Text("Your message") }, placeholder = { Text("Write your own pitch…") },
                        supportingText = { Text(if (ready) "${draft.length}/500 · Cloud AI judge" else if (game.phase == CallPhase.EVALUATING) "AI judge is evaluating…" else "Waiting for the customer…") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { submit() }))
                    FilledTonalButton(onClick = { submit() }, enabled = ready && draft.isNotBlank(), modifier = Modifier.testTag("Send message")) { Text("Send") }
                }
            }
        }
    }
}
