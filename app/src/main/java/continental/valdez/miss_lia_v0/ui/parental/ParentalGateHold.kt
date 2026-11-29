package continental.valdez.miss_lia_v0.ui.parental

/**
 * Hold-to-unlock state of the parental gate (HU-11).
 *
 * The screen feeds it the elapsed time of every frame while the finger is
 * down; releasing early calls [release] and the ring starts again from 0. Kept
 * outside Compose so the three-second rule can be tested on the JVM.
 */
class ParentalGateHold(private val holdMillis: Long = DEFAULT_HOLD_MILLIS) {

    var elapsedMillis: Long = 0L
        private set

    /** 0f..1f, ready for the sweep of the progress ring. */
    val progress: Float
        get() = if (holdMillis <= 0L) 1f else (elapsedMillis.toFloat() / holdMillis).coerceIn(0f, 1f)

    val isComplete: Boolean get() = elapsedMillis >= holdMillis

    /** A new press always starts from zero. */
    fun press() {
        elapsedMillis = 0L
    }

    /** Adds a frame; returns true once the hold is complete. */
    fun advance(deltaMillis: Long): Boolean {
        if (deltaMillis > 0L) {
            elapsedMillis = (elapsedMillis + deltaMillis).coerceAtMost(holdMillis)
        }
        return isComplete
    }

    /** Finger lifted before the end: the progress goes back to 0. */
    fun release() {
        elapsedMillis = 0L
    }

    companion object {
        /** HU-11: keep the lock pressed for three seconds. */
        const val DEFAULT_HOLD_MILLIS = 3_000L
    }
}
