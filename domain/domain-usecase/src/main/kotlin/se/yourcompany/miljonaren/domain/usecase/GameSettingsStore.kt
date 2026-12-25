package se.yourcompany.miljonaren.domain.usecase

interface GameSettingsStore {
    var historyLimit: Int
    var soundEnabled: Boolean
    var musicEnabled: Boolean
    var lastPlayerNames: List<String>
}
