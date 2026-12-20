package app.sonora.sources

data class BotGuardChallenge(
    val program: String,
    val globalName: String,
    val interpreterUrl: String,
    val visitorData: String? = null,
)
