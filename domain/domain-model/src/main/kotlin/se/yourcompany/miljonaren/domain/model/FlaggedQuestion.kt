package se.yourcompany.miljonaren.domain.model

data class FlaggedQuestion(
    val questionId: String,
    val category: String,
    val textSv: String,
    val flaggedAtEpochMs: Long
)
