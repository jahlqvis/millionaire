package se.yourcompany.miljonaren.data.repository

import android.content.Context
import se.yourcompany.miljonaren.domain.model.FlaggedQuestion
import se.yourcompany.miljonaren.domain.usecase.FlaggedQuestionStore

class SharedPreferencesFlaggedQuestionStore(context: Context) : FlaggedQuestionStore {
    private val preferences = context.applicationContext
        .getSharedPreferences("flagged_questions", Context.MODE_PRIVATE)

    override var flaggedQuestions: List<FlaggedQuestion>
        get() {
            val count = preferences.getInt("count", 0).coerceIn(0, MAX_FLAGGED_QUESTIONS)
            return (0 until count).mapNotNull { index ->
                val id = preferences.getString("id_$index", null)?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                FlaggedQuestion(
                    questionId = id,
                    category = preferences.getString("category_$index", null).orEmpty(),
                    textSv = preferences.getString("text_$index", null).orEmpty(),
                    flaggedAtEpochMs = preferences.getLong("flagged_at_$index", 0L)
                )
            }
        }
        set(value) {
            val questions = value
                .distinctBy { it.questionId }
                .take(MAX_FLAGGED_QUESTIONS)
            val editor = preferences.edit()
            editor.putInt("count", questions.size)
            for (index in 0 until MAX_FLAGGED_QUESTIONS) {
                if (index < questions.size) {
                    val question = questions[index]
                    editor.putString("id_$index", question.questionId)
                    editor.putString("category_$index", question.category)
                    editor.putString("text_$index", question.textSv)
                    editor.putLong("flagged_at_$index", question.flaggedAtEpochMs)
                } else {
                    editor.remove("id_$index")
                    editor.remove("category_$index")
                    editor.remove("text_$index")
                    editor.remove("flagged_at_$index")
                }
            }
            editor.apply()
        }

    private companion object {
        const val MAX_FLAGGED_QUESTIONS = 100
    }
}
