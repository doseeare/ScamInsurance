package kg.doseeare.si.game

private fun beat(play: Pair<String, String>, ask: Pair<String, String>, honest: Pair<String, String>) = Beat(
    choices = listOf(Choice(play.first, Approach.PLAY_ALONG), Choice(ask.first, Approach.ASK), Choice(honest.first, Approach.BE_HONEST)),
    replies = mapOf(Approach.PLAY_ALONG to play.second, Approach.ASK to ask.second, Approach.BE_HONEST to honest.second),
)

object FirstShift {
    val callers = listOf(
        Caller(
            id = "the-actor", name = "Boris Semyonovich", occupation = "Retired actor. Full-time optimist.", initial = "B",
            mission = "Sell insurance against the Moon falling.",
            bossNote = "The targets are falling. The Moon isn't. Yet.",
            biography = "His last play closed ten years ago. He still rehearses every morning, just in case the theatre calls.",
            traits = "Theatrical. Curious. Unexpectedly perceptive.",
            opening = "Hello? If this is about King Lear, I accept. But you're paying for the crown.",
            beats = listOf(
                beat(
                    "Play along with the audition" to "Finally, a professional! I play kings, young friend. Not the third tree from the left.",
                    "Ask about the theatre" to "Forty years on stage. Now my audience is a kettle. Tough crowd. Never applauds.",
                    "Admit this is a strange sales call" to "A strange job? I once played a teapot. Tell me about yours.",
                ),
                beat(
                    "Introduce the Moon insurance" to "Insurance against the Moon falling? We've talked every night for years. She would have warned me.",
                    "Ask what he is rehearsing" to "A farewell scene. Though I keep changing the ending. Nobody wants to say goodbye, do they?",
                    "Say the policy sounds made up" to "Then why are you selling it? A costume doesn't make a character. Their choices do.",
                ),
                beat(
                    "Finish with a theatrical flourish" to "An excellent performance. Terrible insurance. Take a bow, but leave my wallet out of it.",
                    "Promise to call about the theatre" to "You may call about theatre. Not the Moon. It's nice to have a real conversation.",
                    "Wish him well and drop the pitch" to "You know, you have a perfectly good voice for honest work. Keep that in mind.",
                ),
            ),
            reflection = "For you, he was a name on a call sheet. For Boris, it might have been the first conversation of the day.",
            warning = "An unexpected caller selling protection from an uncheckable threat.",
            quiz = "How could Boris independently check the offer?",
            quizOptions = listOf("Trust the caller's confidence", "Look up the organisation himself", "Use only the number the caller gives"),
            correctOption = 1,
            explanation = "Find contact details through an independent source. Confidence and a convincing voice aren't proof of legitimacy.",
        ),
        Caller(
            id = "the-dispatcher", name = "Inga Volkova", occupation = "Dispatcher. No time for nonsense.", initial = "I",
            mission = "Sell a subscription to guaranteed sunshine.",
            bossNote = "If she mentions the forecast, change the subject.",
            biography = "She coordinates delivery vans while caring for her rooftop garden. She hears promises all day. Most arrive late.",
            traits = "Direct. Busy. Good at spotting contradictions.",
            opening = "You've got thirty seconds. Unless you're the rain. Then you've got some explaining to do.",
            beats = listOf(
                beat(
                    "Present the sunshine subscription" to "You control the weather? Great. My tomatoes have a formal complaint.",
                    "Ask if this is a good time" to "Not really. But you're the first caller today to ask. What is it?",
                    "Admit you can't control the weather" to "Good start. Reality is a useful qualification. Carry on.",
                ),
                beat(
                    "Keep the company smile" to "I can hear the script. Does it have a chapter where you answer a question?",
                    "Ask about her rooftop garden" to "Three tomato plants and one ambitious cucumber. They prefer actual sunshine to subscriptions.",
                    "Acknowledge the offer makes no sense" to "Then we agree. You sound like a person who knows better than their employer.",
                ),
                beat(
                    "Wrap up the pitch" to "No subscription. If the sun sends an invoice, I'll discuss it with the sun.",
                    "Thank her for her time" to "You're welcome. Now I've got six vans and one cucumber to worry about.",
                    "Take her off the call list" to "That's the first useful service your company has offered. Have a better afternoon.",
                ),
            ),
            reflection = "Inga wasn't being difficult. She was protecting the few spare minutes she had.",
            warning = "A confident guarantee without a way to verify how it could be delivered.",
            quiz = "What is the best response to an unsolicited, unverifiable guarantee?",
            quizOptions = listOf("Pause and verify independently", "Decide before the call ends", "Assume a professional voice proves it"),
            correctOption = 0,
            explanation = "Take time to check an offer. You don't owe an unexpected caller an immediate decision.",
        ),
        Caller(
            id = "the-detective", name = "Leo Finch", occupation = "Amateur detective. Professional doubter.", initial = "L",
            mission = "Sell a certificate of officially guaranteed luck.",
            bossNote = "Legal says luck is technically a feeling.",
            biography = "A librarian who solves mysteries on weekends. His notebook is full of suspicious coincidences and excellent lunch recommendations.",
            traits = "Observant. Dry humour. Asks inconvenient questions.",
            opening = "Interesting. I was just investigating suspicious phone calls. Please, go on.",
            beats = listOf(
                beat(
                    "Mention the certificate of luck" to "A certificate? Issued by which authority? The Ministry of Crossed Fingers?",
                    "Ask about his investigation" to "Someone keeps calling my neighbour with impossible promises. A recurring character, you might say.",
                    "Say the offer is impossible" to "A witness who volunteers the truth. Refreshing. My notebook is ready.",
                ),
                beat(
                    "Stay in character" to "You're quite committed to the role. But a role and a real identity are different things.",
                    "Ask what makes a caller credible" to "Evidence I can check without the caller's help. Everything else is just a good story.",
                    "Explain that you're having doubts" to "Doubt can be a useful beginning. What you do next matters rather more.",
                ),
                beat(
                    "Close the case with a joke" to "I'll file that under fiction. Right next to your company's guarantees.",
                    "Ask him to remember this conversation" to "I remember all my conversations. Especially the ones where someone changes their mind.",
                    "Tell him you're done with this job" to "Then perhaps this was a lucky call after all. No certificate required.",
                ),
            ),
            reflection = "Leo recognised the performance. Other people might not. A friendly voice can still carry an impossible promise.",
            warning = "A claimed title or certificate presented as proof of a promise.",
            quiz = "What makes a caller's identity more trustworthy?",
            quizOptions = listOf("They know your name", "They sound official", "You verify through an independent channel"),
            correctOption = 2,
            explanation = "A name, title or convincing story isn't independent evidence. Check through a channel you found yourself.",
        ),
    )
}
