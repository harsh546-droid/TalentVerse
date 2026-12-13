package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.submission.AudioSubmissionValidator
import kotlinx.coroutines.delay
import java.io.File

@Stable
private class AudioPlaybackState(
    initialDurationMs: Long
) {
    var isPlaying by mutableStateOf(false)
    var isPrepared by mutableStateOf(false)
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(initialDurationMs.coerceAtLeast(0L))
    var playbackError by mutableStateOf<String?>(null)
    var mediaPlayer: MediaPlayer? = null

    fun togglePlayPause(context: Context, audioSource: String) {
        playbackError = null
        val currentPlayer = mediaPlayer
        if (currentPlayer != null && isPrepared) {
            try {
                if (isPlaying) {
                    currentPlayer.pause()
                    isPlaying = false
                } else {
                    if (durationMs > 0L && positionMs >= durationMs) {
                        currentPlayer.seekTo(0)
                        positionMs = 0L
                    }
                    currentPlayer.start()
                    isPlaying = true
                }
                return
            } catch (_: Throwable) {
                release()
            }
        }

        // Prepare lazily when Play is pressed (or re-prepare after error)
        val prepared = preparePlayer(context, audioSource)
        if (prepared) {
            try {
                mediaPlayer?.start()
                isPlaying = true
            } catch (_: Throwable) {
                isPlaying = false
                playbackError = "Unable to start audio playback on this device."
            }
        }
    }

    fun seekTo(targetMs: Long) {
        val clamped = targetMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
        positionMs = clamped
        val player = mediaPlayer
        if (player != null && isPrepared) {
            runCatching { player.seekTo(clamped.toInt()) }
        }
    }

    fun restart(context: Context, audioSource: String) {
        seekTo(0L)
        if (!isPlaying) {
            togglePlayPause(context, audioSource)
        }
    }

    fun preparePlayer(context: Context, audioSource: String): Boolean {
        release()
        if (audioSource.isBlank()) {
            playbackError = "Audio file is unavailable for playback."
            return false
        }
        return try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val parsedUri = Uri.parse(audioSource)
                when {
                    parsedUri.scheme == "content" -> {
                        setDataSource(context, parsedUri)
                    }
                    parsedUri.scheme == "file" -> {
                        val filePath = parsedUri.path
                        if (!filePath.isNullOrBlank()) {
                            setDataSource(filePath)
                        } else {
                            setDataSource(context, parsedUri)
                        }
                    }
                    else -> {
                        val rawFile = File(audioSource)
                        if (rawFile.exists()) {
                            setDataSource(rawFile.absolutePath)
                        } else {
                            setDataSource(context, parsedUri)
                        }
                    }
                }
                setOnCompletionListener {
                    this@AudioPlaybackState.isPlaying = false
                    positionMs = 0L
                }
                setOnErrorListener { _, _, _ ->
                    this@AudioPlaybackState.isPlaying = false
                    playbackError = "Audio preview could not be played. Verify the MP3 or WAV file."
                    true
                }
                prepare()
            }
            mediaPlayer = mp
            isPrepared = true
            val detected = runCatching { mp.duration.toLong() }.getOrDefault(0L)
            if (detected > 0L) {
                durationMs = detected
            }
            playbackError = null
            true
        } catch (_: Throwable) {
            release()
            playbackError = "Audio preview unavailable for this file."
            false
        }
    }

    fun syncPosition() {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        runCatching {
            if (mp.isPlaying) {
                val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                positionMs = if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
            } else {
                isPlaying = false
            }
        }.onFailure {
            isPlaying = false
        }
    }

    fun release() {
        val mp = mediaPlayer
        mediaPlayer = null
        isPrepared = false
        isPlaying = false
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
    }
}

@Composable
private fun rememberAudioPlaybackState(
    audioSource: String,
    knownDurationMillis: Long?
): AudioPlaybackState {
    val state = remember(audioSource) {
        AudioPlaybackState(initialDurationMs = knownDurationMillis ?: 0L)
    }

    LaunchedEffect(knownDurationMillis) {
        if (state.durationMs <= 0L && (knownDurationMillis ?: 0L) > 0L) {
            state.durationMs = knownDurationMillis ?: 0L
        }
    }

    LaunchedEffect(audioSource, state.isPlaying) {
        while (state.isPlaying) {
            state.syncPosition()
            delay(200L)
        }
    }

    DisposableEffect(audioSource) {
        onDispose {
            state.release()
        }
    }

    return state
}

/**
 * Full-featured audio preview & playback card used on the Audio Submission Form,
 * Submission Preview stage, and Confirmation screen for Singing, Storytelling, and Voiceover.
 */
@Composable
fun AudioPreviewPlayerCard(
    audioSource: String,
    fileName: String,
    mimeType: String?,
    fileSizeBytes: Long,
    knownDurationMillis: Long?,
    accent: Color,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "audio_player"
) {
    val context = LocalContext.current
    val playback = rememberAudioPlaybackState(
        audioSource = audioSource,
        knownDurationMillis = knownDurationMillis
    )
    val formatLabel = AudioSubmissionValidator.resolveFormatLabel(fileName, mimeType)
    val sizeLabel = if (fileSizeBytes > 0L) formatAudioFileSize(fileSizeBytes) else null
    val totalDurationMs = playback.durationMs.coerceAtLeast(0L)
    val sliderFraction = if (totalDurationMs > 0L) {
        (playback.positionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // File metadata row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("${testTagPrefix}_filename")
                    )
                    val metaText = buildList {
                        add("$formatLabel Audio")
                        if (sizeLabel != null) add(sizeLabel)
                        if (totalDurationMs > 0L) {
                            add(AudioSubmissionValidator.formatDuration(totalDurationMs))
                        }
                    }.joinToString(" • ")
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = formatLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("${testTagPrefix}_format_badge")
                    )
                }
            }

            // Decorative studio waveform bars highlighting playback progress
            AudioWaveformProgressBar(
                progress = sliderFraction,
                accent = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )

            // Interactive Play / Pause + Scrubber + Replay row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playback.togglePlayPause(context, audioSource) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("${testTagPrefix}_play_pause"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = accent,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback.isPlaying) "Pause audio" else "Play audio",
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Slider(
                        value = sliderFraction,
                        onValueChange = { fraction ->
                            if (totalDurationMs > 0L) {
                                playback.seekTo((fraction * totalDurationMs).toLong())
                            }
                        },
                        enabled = totalDurationMs > 0L,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = AudioSubmissionValidator.formatDuration(playback.positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("${testTagPrefix}_elapsed")
                        )
                        Text(
                            text = if (totalDurationMs > 0L) {
                                AudioSubmissionValidator.formatDuration(totalDurationMs)
                            } else {
                                "--:--"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("${testTagPrefix}_duration")
                        )
                    }
                }

                IconButton(
                    onClick = { playback.restart(context, audioSource) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("${testTagPrefix}_replay")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = "Restart audio playback",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Playback status / error note
            val statusText = playback.playbackError ?: when {
                playback.isPlaying -> "Playing audio preview"
                playback.positionMs > 0L -> "Paused • Tap Play to resume"
                else -> "Tap Play to preview your audio recording"
            }
            val statusColor = if (playback.playbackError != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = statusColor,
                modifier = Modifier.testTag("${testTagPrefix}_status")
            )
        }
    }
}

/**
 * Compact inline audio player embedded directly inside My Submissions cards and
 * already-submitted receipts for Singing, Storytelling, and Voiceover entries.
 */
@Composable
fun CompactSubmissionAudioPlayer(
    audioSource: String,
    fileName: String?,
    mimeType: String?,
    durationMillis: Long?,
    accent: Color,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "my_submission_audio"
) {
    val context = LocalContext.current
    val playback = rememberAudioPlaybackState(
        audioSource = audioSource,
        knownDurationMillis = durationMillis
    )
    val safeName = fileName?.ifBlank { null } ?: "audio_recording.mp3"
    val formatLabel = AudioSubmissionValidator.resolveFormatLabel(safeName, mimeType)
    val totalDurationMs = playback.durationMs.coerceAtLeast(0L)
    val sliderFraction = if (totalDurationMs > 0L) {
        (playback.positionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_container"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = { playback.togglePlayPause(context, audioSource) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("${testTagPrefix}_play_pause"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = accent,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback.isPlaying) "Pause submitted audio" else "Play submitted audio",
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = formatLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = safeName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Slider(
                        value = sliderFraction,
                        onValueChange = { fraction ->
                            if (totalDurationMs > 0L) {
                                playback.seekTo((fraction * totalDurationMs).toLong())
                            }
                        },
                        enabled = totalDurationMs > 0L,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = AudioSubmissionValidator.formatDuration(playback.positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (totalDurationMs > 0L) {
                                AudioSubmissionValidator.formatDuration(totalDurationMs)
                            } else {
                                "Audio"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (playback.playbackError != null) {
                Text(
                    text = playback.playbackError ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun AudioWaveformProgressBar(
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val heights = remember {
        listOf(
            0.35f, 0.65f, 0.45f, 0.90f, 0.55f, 0.80f, 0.40f, 1.00f,
            0.70f, 0.50f, 0.85f, 0.60f, 0.35f, 0.75f, 0.95f, 0.45f,
            0.65f, 0.85f, 0.55f, 0.40f, 0.75f, 0.90f, 0.50f, 0.60f,
            0.35f, 0.80f, 0.65f, 0.45f
        )
    }
    val inactiveColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        heights.forEachIndexed { index, ratio ->
            val barProgress = (index + 1).toFloat() / heights.size.toFloat()
            val isActive = progress > 0f && barProgress <= progress
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((26f * ratio).dp.coerceAtLeast(6.dp))
                    .clip(CircleShape)
                    .background(if (isActive) accent else inactiveColor)
            )
        }
    }
}

private fun formatAudioFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) {
        String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
    } else {
        String.format(java.util.Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
}
