package se.yourcompany.miljonaren.domain.usecase

interface GameSettingsStore {
    var historyLimit: Int
    var soundEnabled: Boolean
    var musicEnabled: Boolean
    var lastPlayerNames: List<String>
    var lastRoundCount: Int
    var lastTimerEnabled: Boolean
    var lastThemeId: String
    var knownPlayerNames: List<String>
}
