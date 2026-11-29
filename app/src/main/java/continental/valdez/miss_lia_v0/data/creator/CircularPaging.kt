package continental.valdez.miss_lia_v0.data.creator

/**
 * Arithmetic for a pager that loops over [size] items forever.
 *
 * The pager works with a huge number of virtual pages; the real index of a page
 * is always `page % size`. [centeredPage] places the first real item in the
 * middle so there is room to scroll in both directions from the start.
 */
internal object CircularPaging {

    /** Virtual pages; large enough to loop in both directions for practical use. */
    const val PAGE_COUNT = Int.MAX_VALUE

    /**
     * Virtual page near the middle of the pager whose real index is [realIndex].
     */
    fun centeredPage(realIndex: Int, size: Int): Int {
        require(size > 0) { "size must be positive" }
        val middle = PAGE_COUNT / 2
        val firstPageOfCycle = middle - middle % size
        return firstPageOfCycle + realIndex.coerceIn(0, size - 1)
    }

    /** Real list index shown by a virtual [page]. */
    fun realIndex(page: Int, size: Int): Int {
        require(size > 0) { "size must be positive" }
        val remainder = page % size
        return if (remainder < 0) remainder + size else remainder
    }

    /**
     * Virtual page closest to [currentPage] whose real index is [targetRealIndex].
     *
     * It moves at most half a cycle, so selecting an item never jumps through
     * the whole list and the circular illusion is preserved.
     */
    fun nearestPage(currentPage: Int, targetRealIndex: Int, size: Int): Int {
        require(size > 0) { "size must be positive" }
        val currentReal = realIndex(currentPage, size)
        var delta = realIndex(targetRealIndex, size) - currentReal
        if (delta > size / 2) delta -= size
        if (delta < -size / 2) delta += size
        return currentPage + delta
    }
}
