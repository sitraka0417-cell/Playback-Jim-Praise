package mg.jimpraise.instru

data class Track(
    val id: String,
    val title: String,
    val file: String,
    val durationMs: Long,
    val addedAt: Long,
    val favorite: Boolean = false,
    val semitones: Int = 0,
    val tempo: Float = 1f
)
