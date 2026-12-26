package se.yourcompany.miljonaren.tv

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerOrderShuffleTest {
    @Test
    fun shuffledPlayerOrder_isAPermutationAndDeterministicForSeed() {
        val names = listOf("Anna", "Bengt", "Cilla", "David")
        val first = shuffledPlayerOrder(names, Random(42))
        val second = shuffledPlayerOrder(names, Random(42))

        assertEquals(names.sorted(), first.sorted())
        assertEquals(first, second)
    }

    @Test
    fun shuffledPlayerOrder_keepsSinglePlayerUnchanged() {
        assertEquals(listOf("Anna"), shuffledPlayerOrder(listOf("Anna"), Random(1)))
        assertEquals(emptyList<String>(), shuffledPlayerOrder(emptyList(), Random(1)))
    }

    @Test
    fun shuffledPlayerOrder_canChangeOrderForMultiplePlayers() {
        val names = listOf("Anna", "Bengt", "Cilla", "David")
        val orders = (1..20).map { seed -> shuffledPlayerOrder(names, Random(seed)) }

        assertTrue(orders.any { it != names })
        assertTrue(orders.all { it.sorted() == names.sorted() })
    }
}
