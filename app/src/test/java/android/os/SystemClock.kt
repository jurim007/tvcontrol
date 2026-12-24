package android.os

/** Stands in for Android's clock, which only throws in tests that run on the computer. */
object SystemClock {
    @JvmStatic
    fun elapsedRealtime(): Long = System.nanoTime() / 1_000_000
}
