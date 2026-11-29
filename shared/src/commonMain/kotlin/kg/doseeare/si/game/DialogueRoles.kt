package kg.doseeare.si.game

/** Reject clear role reversals. Ambiguous conversational lines are left to the model's role instructions. */
object DialogueRoles {
    private val addressesCustomer = Regex("\\b(?:you|your)\\b", RegexOption.IGNORE_CASE)
    private val sellerSpeech = listOf(
        "\\b(?:discuss|understand|assess|explore) your (?:unique |specific |insurance |coverage )?needs\\b",
        "\\b(?:what|which) (?:kind|type) of (?:insurance|coverage|policy|protection) (?:are you looking for|are you interested in|do you need|do you want)\\b",
        "\\b(?:i|we) (?:can |will |could |would like to )?(?:offer|sell|provide) (?:\\w+ ){0,4}(?:insurance|coverage|polic(?:y|ies)|protection)\\b",
        "\\bour (?:\\w+ ){0,3}(?:policy|policies|coverage|insurance|plan) (?:offers?|includes?|covers?|provides?|protects?|guarantees?)\\b",
        "\\b(?:tell me|describe) (?:about )?your (?:insurance|coverage|protection) needs\\b",
    ).map { Regex(it, RegexOption.IGNORE_CASE) }
    private val buyerSpeech = listOf(
        "\\b(?:i|we) (?:want|need|would like|agree|am ready|are ready) to (?:buy|purchase|take out|sign up)\\b",
        "\\b(?:i|we) (?:want|need|would like) (?:some |a |an? \\w+ )?(?:insurance|coverage|policy|protection)\\b",
        "\\b(?:i am|i'm|we are|we're) (?:looking for|interested in) (?:a |some |an? \\w+ )?(?:insurance|coverage|policy|protection)\\b",
        "\\b(?:can|could|would|will) you (?:insure|cover|protect) (?:me|my|us|our)\\b",
        "\\b(?:what|how) (?:exactly )?(?:does|will|would) (?:this|your|the) (?:\\w+ ){0,2}(?:policy|coverage|insurance|protection) (?:entail|cover|work|provide|cost|protect)\\b",
        "\\b(?:can|could) you explain (?:what|how) (?:exactly )?(?:this|your|the) (?:policy|coverage|insurance|protection) (?:entails?|works?|covers?)\\b",
        "\\b(?:tell me|i'd like to know|i would like to know) (?:more )?about (?:the |your |this )?(?:coverage|policy|insurance|protection)(?: details)?\\b",
        "\\btell me (?:more )?about how this (?:specifically )?(?:helps?|covers?|protects?|works?|benefits?)\\b",
        "\\b(?:i|we) (?:prefer|would prefer|would rather) (?:to )?(?:handle|manage|cover) (?:my|our) own\\b",
        "\\b(?:i|we) (?:don't|do not|can't|cannot|won't|will not) (?:want|need|buy|purchase) (?:\\w+ ){0,3}(?:policy|insurance|coverage)\\b",
        "\\bwhat (?:\\w+ ){0,3}(?:coverage|protection|insurance|policy) (?:you (?:offer|provide|sell)|do you (?:offer|provide|sell)|are you (?:offering|providing|selling))\\b",
    ).map { Regex(it, RegexOption.IGNORE_CASE) }
    private fun normalized(text: String) = text.replace('’', '\'').trim().replace(Regex("\\s+"), " ")
    fun isCustomer(text: String) = sellerSpeech.none { it.containsMatchIn(normalized(text)) }
    fun isSalesperson(text: String) = addressesCustomer.containsMatchIn(text) && buyerSpeech.none { it.containsMatchIn(normalized(text)) }
    fun validate(content: DialogueContent) {
        require(isCustomer(content.npcText)) { "Role reversal: npcText must be the CUSTOMER considering the salesperson's offer, not offering insurance or asking the player's needs." }
        content.choices.forEach { choice ->
            require(addressesCustomer.containsMatchIn(choice.text)) { "Role reversal in choice ${choice.id}: the PLAYER is SELLING. Address the CUSTOMER as 'you' or 'your', not 'my' for the customer's needs. Rewrite all three choices as salesperson replies." }
            require(isSalesperson(choice.text)) { "Role reversal in choice ${choice.id}: '${choice.text.take(90)}' reads as a BUYER. The PLAYER SELLS and explains the policy; the NPC cannot offer insurance. Rewrite this choice as the salesperson." }
        }
    }
}
