package mg.jimpraise.instru

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.roundToInt

enum class Screen { Library, Player, Settings }

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx: Context = app.applicationContext
    private val prefs = Prefs(ctx)
    private val repo = LibraryRepository(ctx)
    private val ioSingle = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()
    fun toast(msg: String) {
        _events.tryEmit(msg)
    }

    // ------------------------------------------------------------ Navigation
    var screen by mutableStateOf(Screen.Library)
    var showSleepDialog by mutableStateOf(false)

    // ------------------------------------------------------------ Sécurité / réglages
    var hasPin by mutableStateOf(prefs.pinHash != null)
        private set
    var locked by mutableStateOf(true)
        private set
    var biometricEnabled by mutableStateOf(prefs.biometric)
        private set
    var autoLockSeconds by mutableStateOf(prefs.autoLockSeconds)
        private set
    var blockScreenshots by mutableStateOf(prefs.blockScreenshots)
        private set
    var keepScreenOn by mutableStateOf(prefs.keepScreenOn)
        private set
    var themeMode by mutableStateOf(prefs.themeMode)
        private set

    /** Mis à true avant d'ouvrir le sélecteur de fichiers pour ne pas reverrouiller au retour. */
    var skipNextLock = false
    var autoPrompted = false

    fun setBiometric(v: Boolean) {
        prefs.biometric = v
        biometricEnabled = v
    }

    fun setAutoLock(seconds: Int) {
        prefs.autoLockSeconds = seconds
        autoLockSeconds = seconds
    }

    fun updateBlockScreenshots(v: Boolean) {
        prefs.blockScreenshots = v
        blockScreenshots = v
    }

    fun updateKeepScreenOn(v: Boolean) {
        prefs.keepScreenOn = v
        keepScreenOn = v
    }

    fun updateThemeMode(v: Int) {
        prefs.themeMode = v
        themeMode = v
    }

    private fun storePin(pin: String) {
        val salt = PinHasher.newSalt()
        prefs.pinSalt = Base64.encodeToString(salt, Base64.NO_WRAP)
        prefs.pinHash = Base64.encodeToString(PinHasher.hash(pin, salt), Base64.NO_WRAP)
        prefs.failedAttempts = 0
        prefs.lockUntil = 0L
    }

    private fun checkPin(pin: String): Boolean {
        val h = prefs.pinHash ?: return false
        val s = prefs.pinSalt ?: return false
        val expected = Base64.decode(h, Base64.NO_WRAP)
        val actual = PinHasher.hash(pin, Base64.decode(s, Base64.NO_WRAP))
        return MessageDigest.isEqual(expected, actual)
    }

    fun setupPin(pin: String) {
        storePin(pin)
        val bio = Biometrics.canUse(ctx)
        prefs.biometric = bio
        biometricEnabled = bio
        hasPin = true
        locked = false
    }

    fun lockRemainingSeconds(): Long {
        val left = prefs.lockUntil - System.currentTimeMillis()
        return if (left <= 0) 0L else (left + 999) / 1000
    }

    fun verifyPin(pin: String): Boolean {
        if (lockRemainingSeconds() > 0) return false
        val ok = checkPin(pin)
        if (ok) {
            prefs.failedAttempts = 0
            unlock()
        } else {
            val n = prefs.failedAttempts + 1
            prefs.failedAttempts = n
            if (n % 5 == 0) {
                val exp = (n / 5 - 1).coerceAtMost(5)
                val wait = min(30L * (1L shl exp), 900L)
                prefs.lockUntil = System.currentTimeMillis() + wait * 1000
            }
        }
        return ok
    }

    fun changePin(old: String, new: String): Boolean {
        if (!checkPin(old)) return false
        storePin(new)
        return true
    }

    fun unlock() {
        locked = false
        autoPrompted = false
    }

    fun lockNow() {
        locked = true
        autoPrompted = false
    }

    // ------------------------------------------------------------ Bibliothèque
    var tracks by mutableStateOf<List<Track>>(emptyList())
        private set
    var importing by mutableStateOf(false)
        private set
    var query by mutableStateOf("")
    var favoritesOnly by mutableStateOf(false)

    val visibleTracks: List<Track>
        get() {
            val q = query.trim().lowercase()
            return tracks
                .filter { (!favoritesOnly || it.favorite) && (q.isEmpty() || it.title.lowercase().contains(q)) }
                .sortedBy { it.title.lowercase() }
        }

    val currentTrack: Track?
        get() = tracks.firstOrNull { it.id == currentId }

    fun storageBytes(): Long = repo.totalBytes(tracks)

    private fun commit(newList: List<Track>) {
        tracks = newList
        viewModelScope.launch(ioSingle) { repo.save(newList) }
    }

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty() || importing) return
        importing = true
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) { uris.mapNotNull { repo.importUri(it) } }
            importing = false
            if (added.isNotEmpty()) commit(tracks + added)
            val failed = uris.size - added.size
            toast(
                buildString {
                    append("${added.size} audio importé(s)")
                    if (failed > 0) append(" · $failed échec(s)")
                }
            )
        }
    }

    fun rename(t: Track, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        commit(tracks.map { if (it.id == t.id) it.copy(title = clean) else it })
    }

    fun toggleFavorite(t: Track) {
        commit(tracks.map { if (it.id == t.id) it.copy(favorite = !it.favorite) else it })
    }

    fun delete(t: Track) {
        removeFromQueue(t.id)
        viewModelScope.launch(ioSingle) { repo.deleteFile(t) }
        commit(tracks.filter { it.id != t.id })
    }

    private fun removeFromQueue(id: String) {
        val c = controller ?: return
        for (i in c.mediaItemCount - 1 downTo 0) {
            if (c.getMediaItemAt(i).mediaId == id) c.removeMediaItem(i)
        }
    }

    // ------------------------------------------------------------ Lecteur
    private var controller: MediaController? = null

    var currentId by mutableStateOf<String?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableStateOf(0L)
        private set
    var durationMs by mutableStateOf(0L)
        private set
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var semitones by mutableStateOf(0)
        private set
    var tempo by mutableStateOf(1f)
        private set
    var loopA by mutableStateOf<Long?>(null)
        private set
    var loopB by mutableStateOf<Long?>(null)
        private set
    var sleepRemainingMs by mutableStateOf(0L)
        private set

    private var sleepJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@AppViewModel.isPlaying = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            currentId = mediaItem?.mediaId?.takeIf { it.isNotEmpty() }
            loopA = null
            loopB = null
            val t = tracks.firstOrNull { it.id == currentId }
            semitones = t?.semitones ?: 0
            tempo = t?.tempo ?: 1f
            pushParams()
            positionMs = 0L
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            this@AppViewModel.repeatMode = repeatMode
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            shuffle = shuffleModeEnabled
        }

        override fun onPlayerError(error: PlaybackException) {
            toast("Lecture impossible : fichier illisible")
        }
    }

    init {
        viewModelScope.launch {
            tracks = withContext(Dispatchers.IO) { repo.load() }
        }
        connectController()
        startPolling()
    }

    private fun connectController() {
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            try {
                attach(future.get())
            } catch (e: Exception) {
                toast("Lecteur indisponible")
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    private fun attach(c: MediaController) {
        controller = c
        c.addListener(listener)
        isPlaying = c.isPlaying
        repeatMode = c.repeatMode
        shuffle = c.shuffleModeEnabled
        currentId = c.currentMediaItem?.mediaId?.takeIf { it.isNotEmpty() }
        val p = c.playbackParameters
        tempo = p.speed
        semitones = (12.0 * log2(p.pitch.toDouble())).roundToInt()
    }

    private fun startPolling() {
        viewModelScope.launch {
            while (true) {
                delay(if (loopB != null) 80L else 250L)
                val c = controller ?: continue
                positionMs = c.currentPosition.coerceAtLeast(0L)
                val d = c.duration
                durationMs = if (d != C.TIME_UNSET && d > 0) d else (currentTrack?.durationMs ?: 0L)
                val a = loopA
                val b = loopB
                if (a != null && b != null && c.isPlaying && positionMs >= b) {
                    c.seekTo(a)
                }
            }
        }
    }

    fun playFrom(list: List<Track>, index: Int) {
        val c = controller
        if (c == null) {
            toast("Lecteur en cours de démarrage…")
            return
        }
        if (index !in list.indices) return
        c.setMediaItems(list.map { repo.toMediaItem(it) }, index, 0L)
        c.prepare()
        c.play()
    }

    fun onTrackClicked(t: Track) {
        if (t.id == currentId) {
            togglePlay()
        } else {
            val l = visibleTracks
            playFrom(l, l.indexOfFirst { it.id == t.id })
        }
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0L)
            c.play()
        }
    }

    fun next() {
        controller?.seekToNext()
    }

    fun previous() {
        controller?.seekToPrevious()
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        positionMs = ms
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    // --- Tonalité / tempo (mémorisés par morceau)
    private fun pushParams() {
        controller?.setPlaybackParameters(PlaybackParameters(tempo, pitchFor(semitones)))
    }

    fun persistParams() {
        val id = currentId ?: return
        val s = semitones
        val t = tempo
        commit(tracks.map { if (it.id == id) it.copy(semitones = s, tempo = t) else it })
    }

    fun updateSemitones(v: Int) {
        semitones = v.coerceIn(-6, 6)
        pushParams()
        persistParams()
    }

    fun updateTempo(v: Float) {
        tempo = v.coerceIn(0.5f, 1.5f)
        pushParams()
    }

    fun resetTempo() {
        tempo = 1f
        pushParams()
        persistParams()
    }

    // --- Boucle A-B
    fun markA() {
        loopA = positionMs
        val b = loopB
        if (b != null && b <= positionMs) loopB = null
    }

    fun markB() {
        val a = loopA
        if (a == null) {
            toast("Placez d'abord le point A")
            return
        }
        if (positionMs <= a + 500) {
            toast("Le point B doit être après le point A")
            return
        }
        loopB = positionMs
    }

    fun clearLoop() {
        loopA = null
        loopB = null
    }

    // --- Minuterie de sommeil
    fun startSleep(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            sleepRemainingMs = 0L
            return
        }
        sleepJob = viewModelScope.launch {
            var remaining = minutes * 60_000L
            while (remaining > 0) {
                sleepRemainingMs = remaining
                delay(1000L)
                remaining -= 1000L
            }
            sleepRemainingMs = 0L
            controller?.pause()
            toast("Minuterie terminée : lecture en pause")
        }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        ioSingle.close()
        super.onCleared()
    }
}
