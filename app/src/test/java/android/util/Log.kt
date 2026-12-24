package android.util

/** Stands in for Android's log, which only throws in tests that run on the computer. */
@Suppress("UNUSED_PARAMETER")
object Log {
    @JvmStatic fun d(tag: String?, message: String): Int = 0
    @JvmStatic fun d(tag: String?, message: String?, error: Throwable?): Int = 0
    @JvmStatic fun i(tag: String?, message: String): Int = 0
    @JvmStatic fun w(tag: String?, message: String): Int = 0
    @JvmStatic fun w(tag: String?, message: String?, error: Throwable?): Int = 0
    @JvmStatic fun e(tag: String?, message: String?, error: Throwable?): Int = 0
}
