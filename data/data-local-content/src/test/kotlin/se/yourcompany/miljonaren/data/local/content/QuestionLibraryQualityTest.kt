package se.yourcompany.miljonaren.data.local.content

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import se.yourcompany.miljonaren.domain.model.Difficulty

class QuestionLibraryQualityTest {
    private val questions = SwedishQuestionSeed.questions

    private val expectedCategories = setOf(
        "Allmänt", "Biologi", "Ekonomi", "Geografi", "Historia",
        "Konst", "Kultur", "Litteratur", "Mat", "Matematik",
        "Musik", "Natur", "Rymden", "Sverige", "Vetenskap"
    )
    private val bannedOptionPatterns = listOf(
        "ovanstående", "samtliga", "alla ovan", "inget av", "vet ej", "vet inte"
    )

    @Test
    fun library_hasExpectedSizeAndSequentialIds() {
        assertEquals(600, questions.size)
        val expectedIds = (1..600).map { String.format(Locale.ROOT, "q%03d", it) }
        assertEquals(expectedIds, questions.map { it.id })
    }

    @Test
    fun library_hasBalancedCategoriesAndDifficulty() {
        assertEquals(expectedCategories, questions.map { it.category }.toSet())
        val byCategory = questions.groupBy { it.category }.mapValues { (_, items) ->
            items.groupingBy { it.difficulty }.eachCount()
        }
        for (category in expectedCategories) {
            val items = questions.filter { it.category == category }
            assertTrue("$category should have at least 35 questions", items.size >= 35)
            val easy = byCategory.getValue(category)[Difficulty.EASY] ?: 0
            val hard = byCategory.getValue(category)[Difficulty.HARD] ?: 0
            assertTrue("$category should have at least 6 EASY questions (was $easy)", easy >= 6)
            assertTrue("$category should have at least 10 HARD questions (was $hard)", hard >= 10)
        }
        val byDifficulty = questions.groupingBy { it.difficulty }.eachCount()
        val easy = byDifficulty[Difficulty.EASY] ?: 0
        val medium = byDifficulty[Difficulty.MEDIUM] ?: 0
        val hard = byDifficulty[Difficulty.HARD] ?: 0
        assertEquals(600, easy + medium + hard)
        assertTrue("At most 40% EASY (was $easy)", easy <= 240)
        assertTrue("At least 20% HARD (was $hard)", hard >= 120)
        assertTrue("MEDIUM should stay between 30% and 50% (was $medium)", medium in 180..300)
    }

    @Test
    fun library_balancesCorrectAnswerPositions() {
        val counts = "ABCD".map { it.toString() }.associateWith { letter ->
            questions.count { it.correctOptionId == letter }
        }
        for (letter in "ABCD".map { it.toString() }) {
            val count = counts.getValue(letter)
            assertTrue(
                "Correct answer $letter should be 22-28% (was $count of ${questions.size})",
                count in 132..168
            )
        }
    }

    @Test
    fun library_hasReviewedExplanations() {
        val explanations = mutableMapOf<String, String>()
        for (question in questions) {
            val explanation = question.explanationSv
            assertTrue("${question.id}: explanation is missing", explanation != null)
            explanation!!
            assertEquals(
                "${question.id}: irregular whitespace in explanation",
                explanation,
                explanation.trim().replace(Regex("\\s+"), " ")
            )
            assertTrue(
                "${question.id}: explanation is too short (was ${explanation.length})",
                explanation.length in 20..160
            )
            assertTrue(
                "${question.id}: explanation is too long (was ${explanation.length})",
                explanation.length <= 160
            )
            assertTrue(
                "${question.id}: explanation must end with punctuation",
                explanation.endsWith(".") || explanation.endsWith("!") || explanation.endsWith("?")
            )
            val normalized = explanation.lowercase(Locale.ROOT)
            val existing = explanations.put(normalized, question.id)
            assertTrue(
                "${question.id}: duplicate explanation text (also on $existing)",
                existing == null
            )
        }
    }

    @Test
    fun library_hasNoEditorialSmells() {
        for (question in questions) {
            assertTrue("${question.id}: question must end with ?", question.textSv.endsWith("?"))
            assertEquals(
                "${question.id}: irregular whitespace",
                question.textSv,
                question.textSv.trim().replace(Regex("\\s+"), " ")
            )
            assertTrue("${question.id}: question text is too long", question.textSv.length <= 150)
            val correct = question.options.first { it.id == question.correctOptionId }.textSv
            val options = question.options.map { it.textSv }
            for (option in options) {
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
        }
    }
}
