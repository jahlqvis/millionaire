package se.yourcompany.miljonaren.tv

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import se.yourcompany.miljonaren.data.repository.LocalQuestionRepository
import se.yourcompany.miljonaren.data.repository.SharedPreferencesQuestionUsageStore

@HiltAndroidApp
class App : Application() {
    val questionRepository: LocalQuestionRepository by lazy {
        LocalQuestionRepository(usageStore = SharedPreferencesQuestionUsageStore(this))
    }

    override fun onCreate() {
        super.onCreate()
        // Warm up question parsing off the main thread so the home screen does not block on first use.
        Thread({ runCatching { questionRepository } }, "question-preload").start()
    }
}
