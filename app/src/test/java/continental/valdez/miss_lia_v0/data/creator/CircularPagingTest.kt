package continental.valdez.miss_lia_v0.data.creator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CircularPagingTest {

    @Test
    fun centeredPageKeepsTheRequestedRealIndexInTheMiddle() {
        val sizes = listOf(1, 2, 3, 5, 8, 9)

        for (size in sizes) {
            for (realIndex in 0 until size) {
                val page = CircularPaging.centeredPage(realIndex, size)

                assertEquals(realIndex, CircularPaging.realIndex(page, size))
                assertTrue(page - size >= 0)
                assertTrue(page + size < CircularPaging.PAGE_COUNT)
            }
        }
    }

    @Test
    fun realIndexWrapsRepeatedCycles() {
        val size = 5

        assertEquals(0, CircularPaging.realIndex(0, size))
        assertEquals(4, CircularPaging.realIndex(4, size))
        assertEquals(0, CircularPaging.realIndex(5, size))
        assertEquals(2, CircularPaging.realIndex(12, size))
        assertEquals(4, CircularPaging.realIndex(-1, size))
    }

    @Test
    fun nearestPageWrapsForwardsAndBackwardsWithoutCrossingTheList() {
        val size = 5
        val center = CircularPaging.centeredPage(0, size)

        assertEquals(center + 1, CircularPaging.nearestPage(center, 1, size))
        assertEquals(center + 2, CircularPaging.nearestPage(center, 2, size))
        assertEquals(center - 2, CircularPaging.nearestPage(center, 3, size))
        assertEquals(center - 1, CircularPaging.nearestPage(center, 4, size))
    }

    @Test
    fun nearestPageWorksWithASingleItem() {
        val size = 1
        val center = CircularPaging.centeredPage(0, size)

        assertEquals(center, CircularPaging.nearestPage(center, 0, size))
    }
}
