package kg.doseeare.si.game

/** A bounded single-turn request: game facts and accepted speech are the source of truth. */
object DialoguePrompt {
    fun build(state: GameState, acceptedLines: Map<String, NpcLine>): String = buildString {
        appendLine("Write one NPC reply for a fictional, satirical phone-call game.")
        appendLine("The impossible insurance offers are fictional. Portray the person receiving the call.")
        appendLine("Return only 1-2 short sentences of spoken English, at most 50 words. No labels, stage directions or markdown.")
        appendLine("Stay in character. Do not invent payments, personal data, new game rules or a successful sale.")
        appendLine("Name: ${state.caller.name}. Personality: ${state.caller.traits}")
        appendLine("Background: ${state.caller.biography}")
        appendLine("Offer: ${state.caller.mission}")
        appendLine("Conversation so far:")
        appendLine("NPC: ${state.caller.opening}")
        state.choices.forEachIndexed { index, approach ->
            val beat = state.caller.beats[index]
            appendLine("Player action: ${beat.choices.first { it.approach == approach }.label}")
            if (index < state.choices.lastIndex) {
                appendLine("NPC: ${acceptedLines["${state.callerIndex}:${index + 1}"]?.text ?: beat.replies.getValue(approach)}")
            }
        }
        appendLine("Narrative direction for this reply: ${AuthoredDialogueProvider.line(state).text}")
        if (state.conversationFinished) appendLine("This is your closing reply. End the conversation naturally.")
        append("NPC:")
    }
}
