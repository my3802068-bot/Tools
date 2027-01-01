package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.MusicPlayerService
import com.example.service.MusicPlayerState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import androidx.compose.ui.text.TextStyle
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.BrandFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.SoftVioletBright
import com.example.ui.theme.TextBrandCyan
import com.example.ui.theme.TextSubLavender
import com.example.ui.theme.TextTitleEmerald
import com.example.ui.theme.TextTitlePink
import com.example.ui.theme.TextTitleViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlayerSheet(
    musicState: MusicPlayerState,
    onPlayTrack: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleLoopSingle: () -> Unit,
    onStopMusic: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pulseAlpha = if (musicState.isPlaying) {
        val inf = rememberInfiniteTransition(label = "music_sheet_pulse")
        val a by inf.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(750),
                repeatMode = RepeatMode.Reverse
            ),
            label = "music_pulse"
        )
        a
    } else {
        1f
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightBg,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ElectricBlueBright, RoyalIndigo, SoftViolet)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (musicState.isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                            contentDescription = "Music Player",
                            tint = PureWhite,
                            modifier = Modifier
                                .size(23.dp)
                                .alpha(pulseAlpha)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "E lite Background Music",
                            style = TextStyle(
                                brush = Brush.horizontalGradient(listOf(TextTitlePink, TextTitleViolet, TextBrandCyan)),
                                fontFamily = BrandFontFamily,
                                fontSize = 18.sp,
                                letterSpacing = 0.2.sp
                            )
                        )
                        Text(
                            text = when {
                                musicState.isPlaying -> "Playing • Keeps running when exiting app"
                                musicState.isActive -> "Paused • Tap Play or switch song"
                                else -> "2 songs ready • Plays until you turn OFF"
                            },
                            color = if (musicState.isPlaying) TextTitleEmerald else TextSubLavender,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (musicState.isActive) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (musicState.isPlaying) EmeraldSuccess.copy(alpha = 0.16f) else AmberGold.copy(alpha = 0.16f),
                        border = BorderStroke(
                            1.dp,
                            if (musicState.isPlaying) EmeraldSuccess.copy(alpha = 0.5f) else AmberGold.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            text = if (musicState.isPlaying) "ON" else "PAUSED",
                            color = if (musicState.isPlaying) EmeraldBright else AmberSoft,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 2 Track Cards
            MusicPlayerService.TRACKS.forEach { track ->
                val isSelected = musicState.isActive && musicState.currentTrackIndex == track.index
                val isTrackPlaying = isSelected && musicState.isPlaying
                Surface(
                    onClick = { onPlayTrack(track.index) },
                    shape = RoundedCornerShape(15.dp),
                    color = if (isSelected) SlateElevated else ObsidianSurface,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isTrackPlaying -> EmeraldSuccess.copy(alpha = 0.75f)
                            isSelected -> ElectricBlueBright.copy(alpha = 0.7f)
                            else -> HairlineBorder
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("music_track_${track.index}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        if (isTrackPlaying) EmeraldSuccess.copy(alpha = 0.2f)
                                        else SoftViolet.copy(alpha = 0.16f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isTrackPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                                    contentDescription = track.title,
                                    tint = if (isTrackPlaying) EmeraldBright else SoftVioletBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(11.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = PureWhite,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.subtitle,
                                    color = if (isTrackPlaying) EmeraldBright else SoftGray,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Surface(
                            shape = CircleShape,
                            color = if (isTrackPlaying) EmeraldSuccess else ElectricBlue,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isTrackPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                                    contentDescription = if (isTrackPlaying) "Playing" else "Play",
                                    tint = PureWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Playback Controls Row: Play/Pause, Next, Loop-1, Turn OFF
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onTogglePlayPause,
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, ElectricBlueSoft.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(ElectricBlue, RoyalIndigo)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .testTag("music_play_pause_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (musicState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (musicState.isPlaying) "Pause" else "Play",
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (musicState.isPlaying) "Pause" else "Play",
                            color = PureWhite,
                            fontFamily = DisplayFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    onClick = onNextTrack,
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFFEC4899), Color(0xFF9333EA))),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .testTag("music_next_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next Song",
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Switch",
                            color = PureWhite,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    onClick = onToggleLoopSingle,
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (musicState.loopSingle) AmberSoft else PureWhite.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            Brush.horizontalGradient(
                                if (musicState.loopSingle) listOf(Color(0xFFFBBF24), Color(0xFFEA580C))
                                else listOf(Color(0xFF475569), Color(0xFF334155))
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .testTag("music_repeat_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.RepeatOne,
                            contentDescription = if (musicState.loopSingle) "Repeat One ON" else "Playlist Loop",
                            tint = PureWhite,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Explicit Turn OFF button
            Surface(
                onClick = onStopMusic,
                enabled = musicState.isActive,
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    if (musicState.isActive) RoseSoft.copy(alpha = 0.8f) else HairlineBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            if (musicState.isActive) listOf(Color(0xFFEF4444), Color(0xFFDC2626))
                            else listOf(SlateCard, SlateElevated)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .testTag("music_stop_off_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "Turn Off Music",
                        tint = if (musicState.isActive) PureWhite else SoftGray,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (musicState.isActive) "Turn OFF Music" else "Music is OFF",
                        color = if (musicState.isActive) PureWhite else SoftGray,
                        fontFamily = DisplayFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
