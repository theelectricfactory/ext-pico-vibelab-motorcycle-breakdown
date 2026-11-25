package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.theelectricfactory.vibelab.R
import kotlinx.coroutines.delay

private const val TAG = "AppAudio"

/** `app/src/main/assets/background_music.mp3`. */
private const val MUSIC_FILE = "background_music.mp3"

/** The music's level under the sound effects, from 0 to 1. */
private const val MUSIC_VOLUME = 0.35f

/** How long the music fades out before each loop, and back in after it. */
private const val MUSIC_FADE_MILLIS = 3_000

/** How often the fade is updated. */
private const val MUSIC_FADE_TICK_MILLIS = 50L

/** How long the music takes to fade out, or back in, when it is switched off or on in the settings. */
private const val MUSIC_SWITCH_FADE_MILLIS = 600

/** The sound effects' level, from 0 to 1. */
private const val SFX_VOLUME = 0.8f

/**
 * Plays the background music for as long as the caller is composed, looping forever. Each loop
 * fades out over its last [MUSIC_FADE_MILLIS] and back in over its first, so the seam is a breath
 * rather than a cut. It pauses while the app is stopped and resumes with it.
 *
 * Switched off in the settings ([AppSettings.musicOn]), it fades to silence and keeps its place, and
 * fades back in from there when switched on.
 *
 * The scene can be composed more than once at a time, so the player is one per process
 * ([MusicPlayer]), shared by every caller, and released when the last one leaves.
 */
@Composable
internal fun BackgroundMusic() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val player = remember { MusicPlayer.acquire(context.applicationContext) } ?: return

    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!player.isPlaying) player.start()
                Lifecycle.Event.ON_STOP -> if (player.isPlaying) player.pause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            MusicPlayer.release()
        }
    }

    // MediaPlayer loops on its own; this only shapes the volume from where it is in the track, and
    // from the setting.
    LaunchedEffect(player) {
        val duration = player.duration
        val switchStep = MUSIC_FADE_TICK_MILLIS.toFloat() / MUSIC_SWITCH_FADE_MILLIS
        var level = if (AppSettings.musicOn) 1f else 0f
        while (true) {
            delay(MUSIC_FADE_TICK_MILLIS)
            level = (level + if (AppSettings.musicOn) switchStep else -switchStep).coerceIn(0f, 1f)
            val position = player.currentPosition
            val fade =
                minOf(position, duration - position).toFloat().div(MUSIC_FADE_MILLIS).coerceIn(0f, 1f)
            val volume = MUSIC_VOLUME * fade * level
            player.setVolume(volume, volume)
        }
    }
}

/** The one music player in the process, counted by its users. Main thread only. */
private object MusicPlayer {
    private var player: MediaPlayer? = null
    private var users = 0

    fun acquire(context: Context): MediaPlayer? {
        users++
        if (player == null) {
            player =
                createMusicPlayer(context)?.apply {
                    setVolume(0f, 0f)
                    start()
                }
        }
        return player
    }

    fun release() {
        users--
        if (users <= 0) {
            users = 0
            player?.release()
            player = null
        }
    }
}

private fun createMusicPlayer(context: Context): MediaPlayer? =
    try {
        context.assets.openFd(MUSIC_FILE).use { fd ->
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                isLooping = true
                prepare()
            }
        }
    } catch (e: Exception) {
        Log.w(TAG, "No background music", e)
        null
    }

/** The short sounds that answer the user's actions, in `res/raw/`. */
internal enum class Sfx(val resource: Int) {
    /** The bike explodes in the intro. */
    EXPLODE(R.raw.sfx_explode),
    /** A part is picked and flies up close. */
    SELECT(R.raw.sfx_select),
    /** A held part enters its snap zone: letting go now sends it back. */
    SNAP_READY(R.raw.sfx_snap_ready),
    /** A part is let go in its snap zone and goes back into the bike. */
    SNAP(R.raw.sfx_snap),
    CORRECT(R.raw.sfx_correct),
    INCORRECT(R.raw.sfx_incorrect),
}

/**
 * Plays [Sfx]. Loaded by [SoundEffects] for as long as it is composed; until then, and after, and
 * while the sound effects are switched off in the settings ([AppSettings.soundsOn]), [play] does
 * nothing, so callers never need to check.
 */
internal object SoundPlayer {
    private var pool: SoundPool? = null
    private val ids = mutableMapOf<Sfx, Int>()

    /** How many [SoundEffects] callers are composed; the pool lives while any is. */
    private var users = 0

    fun play(sfx: Sfx) {
        if (!AppSettings.soundsOn) return
        val id = ids[sfx] ?: return
        pool?.play(id, SFX_VOLUME, SFX_VOLUME, 1, 0, 1f)
    }

    fun load(context: Context) {
        if (users++ > 0) return
        val soundPool =
            SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()
        Sfx.entries.forEach { ids[it] = soundPool.load(context, it.resource, 1) }
        pool = soundPool
    }

    fun release() {
        if (--users > 0) return
        users = 0
        pool?.release()
        pool = null
        ids.clear()
    }
}

/** Keeps [SoundPlayer] loaded while the caller is composed. */
@Composable
internal fun SoundEffects() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        SoundPlayer.load(context.applicationContext)
        onDispose { SoundPlayer.release() }
    }
}
