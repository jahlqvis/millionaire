package se.yourcompany.miljonaren.data.repository

import kotlin.random.Random
import se.yourcompany.miljonaren.data.local.content.BundledQuestionPack
import se.yourcompany.miljonaren.data.local.content.BundledQuestionPacks
import se.yourcompany.miljonaren.domain.model.Difficulty
import se.yourcompany.miljonaren.domain.model.GameSession
import se.yourcompany.miljonaren.domain.model.Question
import se.yourcompany.miljonaren.domain.model.QuestionTheme
import se.yourcompany.miljonaren.domain.usecase.QuestionRepository

internal fun difficultyWeights(progress: Float, tieBreak: Boolean): Map<Difficulty, Float> {
    if (tieBreak) {
        return mapOf(
            Difficulty.EASY to 0.1f,
            Difficulty.MEDIUM to 0.3f,
            Difficulty.HARD to 1.0f
        )
    }
    val clamped = progress.coerceIn(0f, 1f)
    return mapOf(
        Difficulty.EASY to (1f - clamped).coerceAtLeast(0.1f),
        Difficulty.MEDIUM to 0.6f,
        Difficulty.HARD to clamped.coerceAtLeast(0.1f)
    )
}

interface QuestionUsageStore {
    /** Completed games, oldest first; each game contains pack-qualified question IDs in use order. */
    fun load(): List<List<String>>
    fun save(games: List<List<String>>)
}

class InMemoryQuestionUsageStore : QuestionUsageStore {
    private var games: List<List<String>> = emptyList()
    override fun load() = games
    override fun save(games: List<List<String>>) { this.games = games.map { it.toList() } }
}

class LocalQuestionRepository(
    allQuestions: List<Question>? = null,
    private val usageStore: QuestionUsageStore = InMemoryQuestionUsageStore(),
    private val random: Random = Random.Default,
    packs: List<BundledQuestionPack>? = null
) : QuestionRepository {
    private val questionPacks = packs ?: allQuestions?.let {
        listOf(BundledQuestionPack(QuestionTheme("general", "Blandat"), it))
    } ?: BundledQuestionPacks.load()
    private var activePack = questionPacks.firstOrNull { it.theme.id == "general" }
        ?: requireNotNull(questionPacks.firstOrNull()) { "At least one question pack is required" }
    private var recentGames: List<List<String>> = emptyList()
    private val currentGame = mutableListOf<String>()
    private val lastUsed = mutableMapOf<String, Long>()
    private val roundDifficulties = mutableMapOf<String, Difficulty>()
    private val askedCategories = mutableSetOf<String>()
    private var lastCategory: String? = null
    private var sequence = 0L

    init {
        require(questionPacks.map { it.theme.id }.distinct().size == questionPacks.size) {
            "Question pack IDs must be unique"
        }
        startGame()
    }

    override fun getQuestionThemes(): List<QuestionTheme> = questionPacks.map { it.theme }

    override fun selectQuestionTheme(themeId: String) {
        activePack = requireNotNull(questionPacks.firstOrNull { it.theme.id == themeId }) {
            "Unknown question theme: $themeId"
        }
    }

    override fun startGame() {
        recentGames = usageStore.load().takeLast(10).map { game ->
            game.map { key -> if ("::" in key) key else "general::$key" }
        }
        currentGame.clear()
        lastUsed.clear()
        roundDifficulties.clear()
        askedCategories.clear()
        lastCategory = null
        sequence = 0L
        recentGames.flatten().forEach { lastUsed[it] = sequence++ }
    }

    override fun recordCompletedGame() {
        if (currentGame.isEmpty()) return
        recentGames = (recentGames + listOf(currentGame.toList())).takeLast(10)
        usageStore.save(recentGames)
        currentGame.clear()
    }

    override fun getNextUnusedQuestion(askedIds: Set<String>): Question? = select(askedIds, null)

    override fun getNextQuestion(session: GameSession): Question? = select(session.askedQuestionIds, session)

    private fun select(askedIds: Set<String>, session: GameSession?): Question? {
        val allQuestions = activePack.questions
        if (allQuestions.isEmpty()) return null
        val notAsked = allQuestions.filter { it.id !in askedIds }
        val recentIds = recentGames.flatten().toSet()
        val fresh = notAsked.filter { usageKey(it.id) !in recentIds }
        val question = if (fresh.isNotEmpty()) {
            val balanced = if (session == null) fresh else balancedPool(fresh, session)
            val preferred = preferCategoryVariety(balanced)
            preferred[random.nextInt(preferred.size)]
        } else {
            val reusable = notAsked.ifEmpty { allQuestions }
            val hardest = reusable.maxOf { it.difficulty.ordinal }
            reusable.filter { it.difficulty.ordinal == hardest }
                .minByOrNull { lastUsed[usageKey(it.id)] ?: Long.MIN_VALUE }!!
        }
        val key = usageKey(question.id)
        lastUsed[key] = sequence++
        currentGame += key
        lastCategory = question.category
        askedCategories += question.category
        return question
    }

    private fun preferCategoryVariety(pool: List<Question>): List<Question> {
        if (pool.size <= 1) return pool
        val unused = pool.filter { it.category !in askedCategories }
        if (unused.isNotEmpty()) return unused
        val differentFromLast = pool.filter { it.category != lastCategory }
        if (differentFromLast.isNotEmpty()) return differentFromLast
        return pool
    }

    private fun balancedPool(fresh: List<Question>, session: GameSession): List<Question> {
        val tie = session.tieBreak
        val key = if (tie == null) "round:${session.currentRound}" else "tie:${tie.round}"
        val difficulty = roundDifficulties.getOrPut(key) {
            val needed = tie?.remainingPlayerIds?.size ?: session.players.size
            val groups = fresh.groupBy { it.difficulty }
            val sufficient = groups.filterValues { it.size >= needed }.keys.toList()
            val candidates = sufficient.ifEmpty {
                val maximum = groups.values.maxOf { it.size }
                groups.filterValues { it.size == maximum }.keys.toList()
            }
            chooseDifficulty(candidates, session)
        }
        return fresh.filter { it.difficulty == difficulty }.ifEmpty { fresh }
    }

    private fun chooseDifficulty(candidates: List<Difficulty>, session: GameSession): Difficulty {
        if (candidates.size == 1) return candidates.first()
        val tieBreak = session.tieBreak != null
        val progress = if (tieBreak) {
            1f
        } else {
            val rounds = (session.maxRounds - 1).coerceAtLeast(1)
            ((session.currentRound - 1).toFloat() / rounds).coerceIn(0f, 1f)
        }
        val weights = difficultyWeights(progress, tieBreak)
        val total = candidates.sumOf { (weights[it] ?: 1f).toDouble() }.toFloat()
        if (total <= 0f) return candidates.first()
        var pick = random.nextFloat() * total
        for (candidate in candidates) {
            pick -= weights[candidate] ?: 1f
            if (pick <= 0f) return candidate
        }
        return candidates.last()
    }

    private fun usageKey(questionId: String): String = "${activePack.theme.id}::$questionId"
}
