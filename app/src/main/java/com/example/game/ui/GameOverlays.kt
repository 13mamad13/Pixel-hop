package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.game.model.GamePhase
import com.example.game.model.WorldRuntimeState
import com.example.ui.theme.ArcadeNight
import com.example.ui.theme.ArcadeSurface
import com.example.ui.theme.ArcadeSurfaceVariant
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.HeroGold
import com.example.ui.theme.HeroRed
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.TurfGreenBright

@Composable
fun TitleOverlay(
    bestScore: Int,
    onStartLevel: (Int) -> Unit
) {
    var showBlueprint by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeNight.copy(alpha = 0.62f))
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(ArcadeSurface.copy(alpha = 0.95f))
                .border(3.dp, HeroGold, RoundedCornerShape(24.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.title_tagline),
                style = MaterialTheme.typography.labelSmall,
                color = HeroGold
            )
            Text(
                text = stringResource(R.string.app_name).uppercase(),
                style = MaterialTheme.typography.displayLarge,
                color = CreamWhite,
                textAlign = TextAlign.Center
            )

            if (bestScore > 0) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ArcadeNight)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = HeroGold, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.label_best_score, bestScore),
                        style = MaterialTheme.typography.labelLarge,
                        color = HeroGold
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = { onStartLevel(0) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("play_world_1_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HeroRed, contentColor = CreamWhite)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_play_world_1), style = MaterialTheme.typography.labelLarge)
            }

            Button(
                onClick = { onStartLevel(1) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("play_world_2_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TurfGreenBright, contentColor = ArcadeNight)
            ) {
                Icon(Icons.Filled.Star, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_play_world_2), style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = { showBlueprint = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("design_blueprint_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamWhite)
            ) {
                Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_design_guide), style = MaterialTheme.typography.labelLarge)
            }

            Text(
                text = stringResource(R.string.label_controls_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate,
                textAlign = TextAlign.Center
            )
        }
    }

    if (showBlueprint) {
        GameBlueprintDialog(onDismiss = { showBlueprint = false })
    }
}

@Composable
fun StatusModalOverlay(
    state: WorldRuntimeState,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onNextLevel: () -> Unit,
    onTitle: () -> Unit
) {
    BackHandler {
        if (state.phase == GamePhase.PAUSED) onResume() else onTitle()
    }

    val titleRes = when (state.phase) {
        GamePhase.PAUSED -> R.string.status_paused
        GamePhase.GAME_OVER -> R.string.status_game_over
        GamePhase.LEVEL_CLEAR -> R.string.status_stage_clear
        GamePhase.ALL_CLEAR -> R.string.status_all_clear
        else -> R.string.status_paused
    }

    val accent = when (state.phase) {
        GamePhase.GAME_OVER -> HeroRed
        GamePhase.LEVEL_CLEAR, GamePhase.ALL_CLEAR -> TurfGreenBright
        else -> HeroGold
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeNight.copy(alpha = 0.72f))
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(ArcadeSurface)
                .border(2.5.dp, accent, RoundedCornerShape(22.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.label_final_score, state.score),
                style = MaterialTheme.typography.titleMedium,
                color = CreamWhite
            )
            Text(
                text = stringResource(R.string.label_best_score, state.bestScore),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (state.phase == GamePhase.PAUSED) {
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("resume_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TurfGreenBright, contentColor = ArcadeNight)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
                }
            }

            if (state.phase == GamePhase.LEVEL_CLEAR) {
                Button(
                    onClick = onNextLevel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("next_level_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TurfGreenBright, contentColor = ArcadeNight)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_next_level), style = MaterialTheme.typography.labelLarge)
                }
            }

            Button(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("restart_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HeroGold, contentColor = ArcadeNight)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_restart), style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = onTitle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("title_screen_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamWhite)
            ) {
                Text(stringResource(R.string.action_main_menu), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun GameBlueprintDialog(onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(ArcadeSurface)
                .border(2.dp, HeroGold, RoundedCornerShape(22.dp))
                .padding(20.dp)
        ) {
            Text(
                text = stringResource(R.string.label_blueprint_title),
                style = MaterialTheme.typography.titleMedium,
                color = HeroGold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BlueprintSection(
                    heading = "1. Touch Control & Camera Rules",
                    body = "• Left/Right pad (76×68dp, 6px center deadzone) tracks thumb slides seamlessly.\n" +
                        "• Right pad separates Sprint/Fire (64dp) and oversized Jump (80dp) with independent multi-touch.\n" +
                        "• Camera look-ahead biases +2.3 tiles forward when running right and -1.1 tiles left."
                )
                BlueprintSection(
                    heading = "2. Physics Tuning (Tile = 32u)",
                    body = "• Gravity: 1280 u/s² (40 tiles/s²) | Fall Multiplier: 1.55×\n" +
                        "• Walk / Sprint Speed: 5.8 / 8.1 tiles/s\n" +
                        "• Jump Velocity: -455 u/s (~2.55 tiles) | Cut Multiplier: 0.46×\n" +
                        "• Coyote Time: 115 ms | Jump Buffer: 125 ms"
                )
                BlueprintSection(
                    heading = "3. World 1-1 Blueprint",
                    body = "• Cols 0–15: Safe start & guiding coin arc.\n" +
                        "• Cols 16–31: ? Block cluster teaching bounce & Super Mushroom.\n" +
                        "• Cols 32–49: Goombud teach encounter + stepped pipes.\n" +
                        "• Cols 50–71: Elevated brick bridge over pit.\n" +
                        "• Cols 72–81: Mid-level Checkpoint Flag.\n" +
                        "• Cols 82–106: Shellback shell-bowling + Skywing gaps.\n" +
                        "• Cols 107–127: Stone staircase -> Goal Flagpole & Castle."
                )
                BlueprintSection(
                    heading = "4. Retention Ideas (Non-Intrusive)",
                    body = "• 3 Hidden Star Coins per stage for completionists.\n" +
                        "• Optional ghost-time Speedrun Medal per world.\n" +
                        "• Cosmetic Hero Cap/Outfit unlocks earned strictly via coins."
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("close_blueprint_button"),
                colors = ButtonDefaults.buttonColors(containerColor = HeroGold, contentColor = ArcadeNight)
            ) {
                Text(stringResource(R.string.action_close), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun BlueprintSection(heading: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ArcadeSurfaceVariant)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = heading,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = HeroGold
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = CreamWhite
        )
    }
}
