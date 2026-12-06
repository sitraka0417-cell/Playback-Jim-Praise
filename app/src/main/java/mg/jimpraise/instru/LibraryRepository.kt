package mg.jimpraise.instru

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class LibraryRepository(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "audio").apply { mkdirs() }
    private val indexFile = File(ctx.filesDir, "library.json")

    fun fileOf(t: Track): File = File(dir, t.file)

    fun load(): List<Track> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(indexFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Track(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    file = o.getString("file"),
                    durationMs = o.optLong("duration"),
                    addedAt = o.optLong("added"),
                    favorite = o.optBoolean("fav"),
                    semitones = o.optInt("semi"),
                    tempo = o.optDouble("tempo", 1.0).toFloat()
                )
            }.filter { fileOf(it).exists() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(list: List<Track>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("file", t.file)
                    .put("duration", t.durationMs)
                    .put("added", t.addedAt)
                    .put("fav", t.favorite)
                    .put("semi", t.semitones)
                    .put("tempo", t.tempo.toDouble())
            )
        }
        val tmp = File(ctx.filesDir, "library.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(indexFile)
    }

    fun deleteFile(t: Track) {
        fileOf(t).delete()
    }

    fun totalBytes(list: List<Track>): Long = list.sumOf { fileOf(it).length() }

    fun toMediaItem(t: Track): MediaItem =
        MediaItem.Builder()
            .setMediaId(t.id)
            .setUri(Uri.fromFile(fileOf(t)))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(t.title)
                    .setArtist("Jim Praise Instru")
                    .build()
            )
            .build()

    /** Copie le fichier choisi dans le stockage privé de l'app. Retourne null si illisible. */
    fun importUri(uri: Uri): Track? {
        val resolver = ctx.contentResolver
        var displayName = "audio"
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.let { displayName = it }
            }
        } catch (e: Exception) {
            // nom par défaut
        }
        val ext = displayName.substringAfterLast('.', "mp3")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .ifEmpty { "mp3" }
            .take(5)
        val id = UUID.randomUUID().toString()
        val out = File(dir, "$id.$ext")
        try {
            val input = resolver.openInputStream(uri) ?: return null
            input.use { i -> out.outputStream().use { o -> i.copyTo(o) } }

            var duration = 0L
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(out.absolutePath)
                duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            } finally {
                mmr.release()
            }
            if (duration <= 0L) {
                out.delete()
                return null
            }
            val title = displayName.substringBeforeLast('.').ifBlank { "Audio" }
            return Track(id, title, out.name, duration, System.currentTimeMillis())
        } catch (e: Exception) {
            out.delete()
            return null
        }
    }
}
