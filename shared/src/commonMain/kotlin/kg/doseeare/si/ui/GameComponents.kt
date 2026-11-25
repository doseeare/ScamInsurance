package kg.doseeare.si.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kg.doseeare.si.game.Approach
import kg.doseeare.si.game.AuthoredDialogueProvider
import kg.doseeare.si.game.CallRecord
import kg.doseeare.si.game.Caller
import kg.doseeare.si.game.FirstShift
import kg.doseeare.si.game.GameEngine
import kg.doseeare.si.game.GameState
import kg.doseeare.si.game.Phase
import kg.doseeare.si.game.NpcLine
import kg.doseeare.si.ui.theme.*

internal enum class DeskTab(val label: String) { LINE("01  LINE"), DOSSIER("02  DOSSIER"), REPORT("03  REPORT") }

@Composable
internal fun GameDesk(
    state: GameState, tab: DeskTab, onTab: (DeskTab) -> Unit, send: (String) -> Unit, restart: () -> Unit,
    lines: Map<String, NpcLine> = emptyMap(), generating: Boolean = false, openOffline: (() -> Unit)? = null,
    content: @Composable () -> Unit = { GameSectionContent(state, tab, onTab, send, restart, lines, generating) },
) {
    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(Amber, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Label("DEPARTMENT OF IMPOSSIBLE PROMISES", Modifier.weight(1f), color = Muted)
                    Label("014", color = Amber)
                }
                HorizontalDivider(color = Rule)
                Row(Modifier.padding(horizontal = 24.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Scam Insurance.", style = MaterialTheme.typography.headlineMedium, color = Paper)
                        Spacer(Modifier.height(4.dp))
                        Label("A QUESTIONABLE JOB. A HUMAN STORY.", color = Muted)
                    }
                    Box(Modifier.size(44.dp).border(1.dp, Rule, CircleShape), contentAlignment = Alignment.Center) {
                        Text("SI", fontFamily = FontFamily.Serif, fontSize = 20.sp, color = Amber)
                    }
                }
                ShiftProgress(state)
                if (state.phase != Phase.SHIFT_END) Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    DeskTab.entries.forEach { item ->
                        Column(
                            Modifier.weight(1f).semantics { selected = tab == item }
                                .clickable(role = Role.Tab, onClick = { onTab(item) }),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Label(item.label, Modifier.padding(vertical = 15.dp), color = if (tab == item) Amber else Muted)
                            Box(Modifier.fillMaxWidth().height(2.dp).background(if (tab == item) Amber else Rule))
                        }
                    }
                }
                val scroll = rememberScrollState()
                LaunchedEffect(tab, state.turn, state.callerIndex, state.phase) { scroll.scrollTo(0) }
                Column(
                    Modifier.weight(1f).verticalScroll(scroll).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    content()
                    Spacer(Modifier.height(4.dp))
                }
                HorizontalDivider(color = Rule)
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Label(if (generating) "AI IS ANSWERING…" else lines[state.lineKey]?.source ?: "AUTHORED OPENING", Modifier.weight(1f), color = Muted)
                    if (openOffline != null) {
                        TextButton(onClick = openOffline) { Label("OFFLINE ↗", color = Amber) }
                    } else Label("SHIFT / 01", color = Amber)
                }
            }
        }
    }
}

@Composable
internal fun GameSectionContent(
    state: GameState, tab: DeskTab, onTab: (DeskTab) -> Unit, send: (String) -> Unit,
    restart: () -> Unit, lines: Map<String, NpcLine>, generating: Boolean,
) {
    when {
        state.phase == Phase.SHIFT_END -> ShiftEnd(state, restart)
        tab == DeskTab.DOSSIER -> Dossier(state, lines)
        tab == DeskTab.REPORT -> {
            if (state.phase == Phase.REVIEW) Review(state, send, lines)
            else CallLog(state)
        }
        state.phase == Phase.REVIEW -> {
            Eyebrow("LINE CLOSED")
            Text("Every call has another side.", style = MaterialTheme.typography.headlineMedium)
            Text("Your call with ${state.caller.name} has been filed. Read the report before the next call.", color = Muted)
            PrimaryAction("Read the call report  →", onClick = { onTab(DeskTab.REPORT) })
        }
        else -> CallScreen(state, send, lines[state.lineKey], generating)
    }
}

@Composable
private fun ShiftProgress(state: GameState) {
    Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        FirstShift.callers.indices.forEach { index ->
            val complete = state.records.any { it.callerIndex == index }
            val active = state.callerIndex == index
            val color = if (complete) Sage else if (active) Amber else Muted
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).border(1.dp, if (active || complete) color else Rule, CircleShape), contentAlignment = Alignment.Center) {
                    Text(if (complete) "✓" else "${index + 1}", style = MaterialTheme.typography.labelSmall, color = color)
                }
                if (active) Label(if (state.phase == Phase.SHIFT_END) "  COMPLETE" else "  CALL ${index + 1}", color = color)
            }
            if (index < FirstShift.callers.lastIndex) HorizontalDivider(Modifier.weight(1f).padding(horizontal = 12.dp), color = Rule)
        }
    }
}

@Composable
private fun CallScreen(state: GameState, send: (String) -> Unit, acceptedLine: NpcLine?, generating: Boolean) {
    val caller = state.caller
    val line = acceptedLine ?: AuthoredDialogueProvider.line(state)
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(4.dp)).padding(16.dp)) {
        Eyebrow("TODAY'S IMPOSSIBLE OFFER")
        Spacer(Modifier.height(8.dp))
        Text(caller.mission, style = MaterialTheme.typography.titleMedium, color = Paper)
        Spacer(Modifier.height(8.dp))
        Text("“${caller.bossNote}” — Management", style = MaterialTheme.typography.bodySmall, color = Muted, fontStyle = FontStyle.Italic)
    }
    CallerHeader(caller)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label(if (state.conversationFinished) "LAST WORDS" else GameEngine.mood(state).uppercase(), color = Sage)
            Label("EXCHANGE ${state.turn + 1} / ${caller.beats.size + 1}", color = Muted)
        }
        Column(Modifier.fillMaxWidth().border(1.dp, Rule, RoundedCornerShape(8.dp)).padding(20.dp)) {
            Label("ON THE OTHER END", color = Muted)
            Spacer(Modifier.height(12.dp))
            Text(
                if (generating) "A pause on the other end of the line…" else line.text,
                style = MaterialTheme.typography.bodyLarge,
                color = Paper,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Spacer(Modifier.height(18.dp))
            Waveform(state.turn)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (generating) {
            Text("Waiting for an AI reply. The story continues automatically if the connection fails.", color = Muted, style = MaterialTheme.typography.bodySmall)
        } else if (state.conversationFinished) {
            Text("The line goes quiet. What stays with you?", style = MaterialTheme.typography.bodySmall, color = Muted)
            PrimaryAction("File the call report  →", onClick = { send("hangup") })
        } else {
            Eyebrow("CHOOSE YOUR WORDS")
            caller.beats[state.turn].choices.forEachIndexed { index, choice ->
                ChoiceButton(index + 1, choice.label, onClick = { send("choose:${choice.approach.name}") })
            }
            TextButton(onClick = { send("hangup") }, modifier = Modifier.align(Alignment.End)) {
                Text("End call", color = Muted, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CallerHeader(caller: Caller) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(56.dp).background(Sage, CircleShape), contentAlignment = Alignment.Center) {
            Text(caller.initial, fontFamily = FontFamily.Serif, fontSize = 32.sp, color = Ink)
        }
        Column(Modifier.weight(1f)) {
            Text(caller.name, style = MaterialTheme.typography.titleMedium, color = Paper)
            Text(caller.occupation, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

@Composable
private fun Dossier(state: GameState, lines: Map<String, NpcLine>) {
    Eyebrow("PERSONNEL FILE / 00${state.callerIndex + 1}")
    CallerHeader(state.caller)
    Text(state.caller.biography, style = MaterialTheme.typography.bodyLarge)
    HorizontalDivider(color = Rule)
    Field("PERSONALITY", state.caller.traits)
    Field("WHAT THEY REMEMBER", if (state.choices.isEmpty()) "A new voice. You haven't spoken before." else "You have spoken ${state.turn} time${if (state.turn == 1) "" else "s"}. Your words are recorded below.")
    if (state.choices.isNotEmpty()) Transcript(state.callerIndex, state.caller, state.choices, lines)
    Note("A NOTE LEFT ON YOUR DESK", "People are not numbers on a call sheet.")
}

@Composable
private fun Review(state: GameState, send: (String) -> Unit, lines: Map<String, NpcLine>) {
    val caller = state.caller
    val answer = state.records.last().quizAnswer
    Eyebrow("CALL ${state.callerIndex + 1} / THE OTHER SIDE")
    Text("A person,\nnot a prospect.", style = MaterialTheme.typography.displaySmall, color = Paper)
    Text(caller.reflection, style = MaterialTheme.typography.bodyLarge, color = Muted)
    Note("THE RED FLAG", caller.warning)
    Text(caller.quiz, style = MaterialTheme.typography.titleMedium)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        caller.quizOptions.forEachIndexed { index, option ->
            ChoiceButton(
                index + 1, option,
                chosen = answer == index,
                enabled = answer == null,
                onClick = { send("quiz:$index") },
            )
        }
    }
    if (answer != null) {
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Eyebrow(if (answer == caller.correctOption) "✓  GOOD INSTINCT" else "SOMETHING TO TAKE WITH YOU")
            Text(caller.explanation, color = Muted)
        }
        PrimaryAction(if (state.callerIndex == FirstShift.callers.lastIndex) "Clock out  →" else "Next caller  →", onClick = { send("next") })
    }
    var transcript by rememberSaveable(state.callerIndex) { mutableStateOf(false) }
    TextButton(onClick = { transcript = !transcript }) { Text(if (transcript) "Hide transcript −" else "Read transcript +", color = Muted) }
    if (transcript) Transcript(state.callerIndex, caller, state.choices, lines)
}

@Composable
private fun CallLog(state: GameState) {
    Eyebrow("SHIFT / 01 — CALL LOG")
    Text("The things\nyou leave behind.", style = MaterialTheme.typography.displaySmall)
    if (state.records.isEmpty()) {
        Text("Your first call is still on the line. Finish a conversation to see its report here.", color = Muted)
    }
    state.records.forEach { record ->
        RecordSummary(record)
        HorizontalDivider(color = Rule)
    }
}

@Composable
private fun RecordSummary(record: CallRecord) {
    val caller = FirstShift.callers[record.callerIndex]
    CallerHeader(caller)
    Text(caller.reflection, color = Muted)
    Label("${record.choices.size} EXCHANGES · ${if (record.quizAnswer == caller.correctOption) "CHECK PASSED" else "CHECK REVIEWED"}", color = Sage)
}

@Composable
private fun ShiftEnd(state: GameState, restart: () -> Unit) {
    val honestEnding = state.honestChoices >= 4
    Eyebrow("END OF SHIFT / 01")
    Text(if (honestEnding) "A terrible employee.\nA decent person." else "You made it\nthrough the shift.", style = MaterialTheme.typography.displaySmall)
    Text(
        if (honestEnding) "Management isn't impressed. Boris, Inga and Leo might be. You leave your headset on the desk. Tomorrow could be different."
        else "Three strangers. Three impossible offers. Somewhere between the script and the silence, you found your own voice.",
        style = MaterialTheme.typography.bodyLarge, color = Muted,
    )
    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(8.dp)).padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Column { Label("PEOPLE MET"); Text("${state.records.size} / 3", style = MaterialTheme.typography.headlineMedium, color = Sage) }
        Column { Label("CHECKS PASSED"); Text("${state.checksPassed} / 3", style = MaterialTheme.typography.headlineMedium, color = Amber) }
    }
    state.records.forEach { record ->
        RecordSummary(record)
        HorizontalDivider(color = Rule)
    }
    Note("TAKE THIS WITH YOU", "A convincing voice is not proof. Pause, verify independently, and give yourself permission to hang up.")
    PrimaryAction("Start another shift  ↗", onClick = restart)
}

@Composable
private fun Transcript(callerIndex: Int, caller: Caller, choices: List<Approach>, lines: Map<String, NpcLine>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Field(caller.name.uppercase(), caller.opening)
        choices.forEachIndexed { index, approach ->
            Field("YOU", caller.beats[index].choices.first { it.approach == approach }.label)
            Field(caller.name.uppercase(), lines["$callerIndex:${index + 1}"]?.text ?: caller.beats[index].replies.getValue(approach))
        }
    }
}

@Composable
private fun Field(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Eyebrow(label)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Paper)
    }
}

@Composable
private fun Note(label: String, text: String) {
    Row(Modifier.fillMaxWidth().background(Panel).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(Amber))
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(label, color = Amber)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Paper)
        }
    }
}

@Composable
private fun ChoiceButton(number: Int, text: String, chosen: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (chosen) PanelRaised else Color.Transparent)
            .border(1.dp, if (chosen) Amber else Rule, shape)
            .semantics { selected = chosen }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Text(if (chosen) "✓" else "0$number", style = MaterialTheme.typography.labelMedium, color = if (chosen) Amber else Muted)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (chosen) Amber else Paper)
        if (enabled) Text("↗", color = Muted)
    }
}

@Composable
private fun PrimaryAction(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(6.dp), colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink)) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Eyebrow(text: String) { Label(text, color = Muted) }

@Composable
private fun Label(text: String, modifier: Modifier = Modifier, color: Color = Muted) {
    Text(text, modifier, style = MaterialTheme.typography.labelSmall, color = color)
}

@Composable
private fun Waveform(turn: Int) {
    Canvas(Modifier.fillMaxWidth().height(22.dp).semantics { contentDescription = "Telephone waveform, decorative" }) {
        val bars = listOf(4, 9, 15, 7, 20, 11, 5, 16, 9, 19, 6, 12, 4, 17, 9, 13, 6, 21, 11, 4, 15, 8, 18, 6)
        bars.forEachIndexed { index, _ ->
            val h = bars[(index + turn * 3) % bars.size].toFloat() / 22f * size.height
            val x = index * 6.dp.toPx() + 1.dp.toPx()
            if (x < size.width) drawLine(Amber.copy(alpha = .75f), Offset(x, (size.height - h) / 2), Offset(x, (size.height + h) / 2), strokeWidth = 2.dp.toPx())
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun FirstCallPreview() {
    ScamInsuranceTheme { GameDesk(GameState(), DeskTab.LINE, {}, {}, {}) }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.3f)
@Composable
private fun CompactCallPreview() {
    ScamInsuranceTheme { GameDesk(GameState(), DeskTab.LINE, {}, {}, {}) }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun CallReportPreview() {
    val state = GameEngine.hangUp(GameEngine.choose(GameState(), Approach.ASK))
    ScamInsuranceTheme { GameDesk(state, DeskTab.REPORT, {}, {}, {}) }
}
