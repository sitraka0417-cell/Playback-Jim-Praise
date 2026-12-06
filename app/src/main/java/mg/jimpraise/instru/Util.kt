package mg.jimpraise.instru

import kotlin.math.pow

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun pitchFor(semitones: Int): Float = 2.0.pow(semitones / 12.0).toFloat()
