package se.yourcompany.miljonaren.data.local.content

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import se.yourcompany.miljonaren.domain.model.Difficulty

class ThemedQuestionPackQualityTest {
    private val packs = BundledQuestionPacks.load()
    private val allQuestions = packs.flatMap { it.questions }
    private val sverige = packs.first { it.theme.id == "sverige" }
    private val expectedCategories = setOf(
        "Sverige", "Geografi", "Historia", "Kultur", "Litteratur",
        "Musik", "Mat", "Natur", "Vetenskap"
    )
    private val bannedOptionPatterns = listOf(
        "ovanstående", "samtliga", "alla ovan", "inget av", "vet ej", "vet inte"
    )

    @Test
    fun themedPack_hasExpectedThemeSizeAndIds() {
        assertEquals("Sverige", sverige.theme.nameSv)
        assertEquals(150, sverige.questions.size)
        val expectedIds = (1..150).map { String.format(Locale.ROOT, "sverige-%03d", it) }
        assertEquals(expectedIds, sverige.questions.map { it.id })
    }

    @Test
    fun themedPack_hasRequiredCategoriesAndBalance() {
        val questions = sverige.questions
        assertEquals(expectedCategories, questions.map { it.category }.toSet())
        for (category in expectedCategories) {
            val items = questions.filter { it.category == category }
            assertTrue("$category should have at least 12 questions", items.size >= 12)
            val easy = items.count { it.difficulty == Difficulty.EASY }
            val hard = items.count { it.difficulty == Difficulty.HARD }
            assertTrue("$category should have at least 3 EASY questions (was $easy)", easy >= 3)
            assertTrue("$category should have at least 3 HARD questions (was $hard)", hard >= 3)
        }
        val byDifficulty = questions.groupingBy { it.difficulty }.eachCount()
        assertTrue("At most 40% EASY", (byDifficulty[Difficulty.EASY] ?: 0) <= 60)
        assertTrue("At least 20% HARD", (byDifficulty[Difficulty.HARD] ?: 0) >= 30)
        assertTrue("MEDIUM should stay between 30% and 50%", (byDifficulty[Difficulty.MEDIUM] ?: 0) in 45..75)
        val letters = listOf("A", "B", "C", "D")
        val letterCounts = letters.associateWith { letter -> questions.count { it.correctOptionId == letter } }
        for (letter in letters) {
            val count = letterCounts.getValue(letter)
            assertTrue("Correct answer $letter should be 20-30% (was $count)", count in 30..45)
        }
    }

    @Test
    fun themedPack_hasReviewedEditorialContent() {
        val explanations = mutableMapOf<String, String>()
        for (question in sverige.questions) {
            assertTrue("${question.id}: question must end with ?", question.textSv.endsWith("?"))
            assertTrue("${question.id}: question text is too long", question.textSv.length <= 150)
            assertEquals(
                "${question.id}: irregular whitespace in question",
                question.textSv,
                question.textSv.trim().replace(Regex("\\s+"), " ")
            )
            val correct = question.options.first { it.id == question.correctOptionId }.textSv
            for (option in question.options.map { it.textSv }) {
                assertTrue("${question.id}: option text is too long", option.length <= 60)
                assertEquals("${question.id}: irregular whitespace in option", option.trim(), option)
                for (pattern in bannedOptionPatterns) {
                    assertFalse(
                        "${question.id}: filler option pattern '$pattern' in '$option'",
                        option.lowercase(Locale.ROOT).contains(pattern)
                    )
                }
            }
            if (correct.length >= 4) {
                val giveaway = Regex(
                    "(?<![\\p{L}\\p{N}])${Regex.escape(correct)}(?![\\p{L}\\p{N}])",
                    RegexOption.IGNORE_CASE
                )
                assertFalse(
                    "${question.id}: correct answer '$correct' appears in the question '${question.textSv}'",
                    giveaway.containsMatchIn(question.textSv)
                )
            }
            val explanation = question.explanationSv
            assertTrue("${question.id}: explanation is missing", explanation != null)
            explanation!!
            assertEquals(
                "${question.id}: irregular whitespace in explanation",
                explanation,
                explanation.trim().replace(Regex("\\s+"), " ")
            )
            assertTrue("${question.id}: explanation length out of range", explanation.length in 20..160)
            assertTrue(
                "${question.id}: explanation must end with punctuation",
                explanation.endsWith(".") || explanation.endsWith("!") || explanation.endsWith("?")
            )
            val existing = explanations.put(explanation.lowercase(Locale.ROOT), question.id)
            assertTrue("${question.id}: duplicate explanation text (also on $existing)", existing == null)
        }
    }

    @Test
    fun allPacks_haveUniqueQuestionAndExplanationTextsAcrossPacks() {
        assertEquals(
            allQuestions.size,
            allQuestions.map { it.textSv.lowercase(Locale.ROOT) }.distinct().size
        )
        val explanations = allQuestions.mapNotNull { it.explanationSv?.lowercase(Locale.ROOT) }
        assertEquals(allQuestions.size, explanations.size)
        assertEquals(allQuestions.size, explanations.distinct().size)
    }
}
