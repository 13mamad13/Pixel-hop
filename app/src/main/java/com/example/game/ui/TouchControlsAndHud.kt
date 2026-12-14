package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.PlayerPowerState
import com.example.game.model.WorldRuntimeState
import com.example.ui.theme.ArcadeNight
import com.example.ui.theme.ArcadeSurface
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.HeroGold
import com.example.ui.theme.HeroRed
import com.example.ui.theme.TurfGreenBright

@Composable
fun GameHudBar(
    state: WorldRuntimeState,
    onToggleMute: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left cluster: Score + Coins
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(ArcadeNight.copy(alpha = 0.78f))
                .border(1.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.hud_score_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = HeroGold
                )
                Text(
                    text = state.score.toString().padStart(6, '0'),
                    style = MaterialTheme.typography.titleMedium,
                    color = CreamWhite
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    drawCircle(Color(0xFFFFD54F))
                    drawCircle(Color(0xFFFFF59D), radius = size.minDimension * 0.25f)
                }
                Text(
                    text = "x${state.coinCount.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.titleMedium,
                    color = CreamWhite
                )
            }
        }

        // Center cluster: World + Progress + Lives
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(ArcadeNight.copy(alpha = 0.78f))
                .border(1.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.hud_world_label)} ${state.worldCode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CreamWhite
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(state.lives.coerceAtMost(5)) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = stringResource(R.string.cd_life_icon),
                            tint = HeroRed,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { state.progressFraction },
                modifier = Modifier
                    .width(96.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = TurfGreenBright,
                trackColor = Color.White.copy(alpha = 0.2f)
            )
        }

        // Right cluster: Mute & Pause (48dp+ touch targets)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledIconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mute_button"),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = ArcadeNight.copy(alpha = 0.80f),
                    contentColor = CreamWhite
                )
            ) {
                Icon(
                    imageVector = if (state.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = stringResource(R.string.cd_mute_toggle)
                )
            }
            FilledIconButton(
                onClick = onPause,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("pause_button"),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = ArcadeNight.copy(alpha = 0.80f),
                    contentColor = CreamWhite
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = stringResource(R.string.cd_pause)
                )
            }
        }
    }
}

/**
 * Ergonomic multi-touch arcade controls.
 * - Left pad: continuous touch tracking across Left & Right buttons so thumb slides switch direction seamlessly.
 * - Right pad: simultaneous Jump + Sprint/Fire detection using multi-pointer tracking.
 */
@Composable
fun ArcadeTouchControls(
    powerState: PlayerPowerState,
    isOverlayMode: Boolean,
    onLeftChange: (Boolean) -> Unit,
    onRightChange: (Boolean) -> Unit,
    onJumpChange: (Boolean) -> Unit,
    onSprintFireChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var leftActive by remember { mutableStateOf(false) }
    var rightActive by remember { mutableStateOf(false) }
    var jumpActive by remember { mutableStateOf(false) }
    var fireActive by remember { mutableStateOf(false) }

    val containerBg = if (isOverlayMode) Color.Transparent else ArcadeNight
    val moveDescLeft = stringResource(R.string.cd_move_left)
    val moveDescRight = stringResource(R.string.cd_move_right)
    val jumpDesc = stringResource(R.string.cd_jump)
    val fireDesc = stringResource(R.string.cd_sprint_fire)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(containerBg)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Bottom-Left: Left / Right D-Pad with thumb-slide multi-touch tracking
        Row(
            modifier = Modifier
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val activePositions = event.changes.filter { it.pressed }.map { it.position }
                            val midX = size.width / 2f
                            // Slight deadzone of 6px around center divider
                            val nextLeft = activePositions.any { it.x < midX - 6f }
                            val nextRight = activePositions.any { it.x > midX + 6f }
                            if (nextLeft != leftActive) {
                                leftActive = nextLeft
                                onLeftChange(nextLeft)
                            }
                            if (nextRight != rightActive) {
                                rightActive = nextRight
                                onRightChange(nextRight)
                            }
                            if (event.type == PointerEventType.Release || event.type == PointerEventType.Exit) {
                                if (activePositions.isEmpty()) {
                                    leftActive = false
                                    rightActive = false
                                    onLeftChange(false)
                                    onRightChange(false)
                                }
                            }
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TouchDirectionButton(
                pressed = leftActive,
                isOverlay = isOverlayMode,
                contentDesc = moveDescLeft,
                tag = "btn_move_left",
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = moveDescLeft,
                        tint = CreamWhite,
                        modifier = Modifier.size(38.dp)
                    )
                }
            )
            TouchDirectionButton(
                pressed = rightActive,
                isOverlay = isOverlayMode,
                contentDesc = moveDescRight,
                tag = "btn_move_right",
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = moveDescRight,
                        tint = CreamWhite,
                        modifier = Modifier.size(38.dp)
                    )
                }
            )
        }

        // Bottom-Right: Sprint/Fire + Oversized Jump button with independent multi-pointer tracking
        Row(
            modifier = Modifier
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val activePositions = event.changes.filter { it.pressed }.map { it.position }
                            val splitX = size.width * 0.44f
                            val nextFire = activePositions.any { it.x < splitX }
                            val nextJump = activePositions.any { it.x >= splitX }
                            if (nextFire != fireActive) {
                                fireActive = nextFire
                                onSprintFireChange(nextFire)
                            }
                            if (nextJump != jumpActive) {
                                jumpActive = nextJump
                                onJumpChange(nextJump)
                            }
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Sprint / Fireball button
            val isBlaze = powerState == PlayerPowerState.BLAZE
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            fireActive -> HeroGold
                            isBlaze -> Color(0xFFE65100).copy(alpha = if (isOverlayMode) 0.78f else 0.95f)
                            else -> ArcadeSurface.copy(alpha = if (isOverlayMode) 0.68f else 0.95f)
                        }
                    )
                    .border(2.dp, if (isBlaze) HeroGold else Color.White.copy(alpha = 0.28f), CircleShape)
                    .semantics { contentDescription = fireDesc }
                    .testTag("btn_sprint_fire"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isBlaze) Icons.Filled.LocalFireDepartment else Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = if (fireActive) ArcadeNight else CreamWhite,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = if (isBlaze) "FIRE" else "RUN",
                        fontSize = 8.sp,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (fireActive) ArcadeNight else CreamWhite
                    )
                }
            }

            // Primary Jump Button (80dp target)
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(
                        if (jumpActive) HeroGold
                        else HeroRed.copy(alpha = if (isOverlayMode) 0.80f else 0.96f)
                    )
                    .border(2.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .semantics { contentDescription = jumpDesc }
                    .testTag("btn_jump"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = null,
                        tint = if (jumpActive) ArcadeNight else CreamWhite,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "JUMP",
                        fontSize = 9.sp,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (jumpActive) ArcadeNight else CreamWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun TouchDirectionButton(
    pressed: Boolean,
    isOverlay: Boolean,
    contentDesc: String,
    tag: String,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 76.dp, height = 68.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (pressed) HeroGold.copy(alpha = 0.88f)
                else ArcadeSurface.copy(alpha = if (isOverlay) 0.68f else 0.96f)
            )
            .border(2.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
            .semantics { contentDescription = contentDesc }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}
