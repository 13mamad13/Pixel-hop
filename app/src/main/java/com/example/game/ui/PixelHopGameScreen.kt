package com.example.game.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.engine.GameViewModel
import com.example.game.model.GamePhase
import com.example.ui.theme.ArcadeNight

@Composable
fun PixelHopGameScreen(
    viewModel: GameViewModel = viewModel()
) {
    val state by viewModel.worldState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }

    var viewportWorldW by remember { mutableFloatStateOf(460f) }
    var viewportWorldH by remember { mutableFloatStateOf(460f) }

    // Request focus so desktop/emulator hardware keyboards work immediately
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // 60+ fps frame-accurate delta loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = (frameNanos - lastNanos) / 1_000_000_000f
                    viewModel.tickFrame(dt, viewportWorldW, viewportWorldH)
                }
                lastNanos = frameNanos
            }
        }
    }

    BackHandler(enabled = state.phase == GamePhase.PLAYING) {
        viewModel.togglePause()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeNight)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                val isDown = event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                val isUp = event.nativeKeyEvent.action == KeyEvent.ACTION_UP
                if (!isDown && !isUp) return@onPreviewKeyEvent false
                val pressed = isDown

                when (event.key) {
                    Key.DirectionLeft, Key.A -> {
                        viewModel.keyLeft = pressed; true
                    }
                    Key.DirectionRight, Key.D -> {
                        viewModel.keyRight = pressed; true
                    }
                    Key.Spacebar, Key.DirectionUp, Key.W -> {
                        viewModel.keyJump = pressed; true
                    }
                    Key.ShiftLeft, Key.ShiftRight, Key.X, Key.J -> {
                        viewModel.keySprintFire = pressed; true
                    }
                    Key.P, Key.Escape -> {
                        if (isDown && (state.phase == GamePhase.PLAYING || state.phase == GamePhase.PAUSED)) {
                            viewModel.togglePause()
                        }
                        true
                    }
                    Key.M -> {
                        if (isDown) viewModel.toggleMute()
                        true
                    }
                    else -> false
                }
            }
    ) {
        val isLandscape = maxWidth > maxHeight

        if (isLandscape) {
            // Landscape: full-screen world with HUD at top and translucent controls anchored at bottom corners
            Box(modifier = Modifier.fillMaxSize()) {
                GameWorldCanvas(
                    state = state,
                    onViewportMeasured = { w, h ->
                        viewportWorldW = w
                        viewportWorldH = h
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (state.phase != GamePhase.TITLE) {
                    GameHudBar(
                        state = state,
                        onToggleMute = viewModel::toggleMute,
                        onPause = viewModel::togglePause,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }

                if (state.phase == GamePhase.PLAYING) {
                    ArcadeTouchControls(
                        powerState = state.player.powerState,
                        isOverlayMode = true,
                        onLeftChange = { viewModel.touchLeft = it },
                        onRightChange = { viewModel.touchRight = it },
                        onJumpChange = { viewModel.touchJump = it },
                        onSprintFireChange = { viewModel.touchSprintFire = it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        } else {
            // Portrait: clean split where HUD sits at top, full action viewport in middle,
            // and dedicated arcade touch deck sits below—never overlapping gameplay!
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    GameWorldCanvas(
                        state = state,
                        onViewportMeasured = { w, h ->
                            viewportWorldW = w
                            viewportWorldH = h
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (state.phase != GamePhase.TITLE) {
                        GameHudBar(
                            state = state,
                            onToggleMute = viewModel::toggleMute,
                            onPause = viewModel::togglePause,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }
                }

                if (state.phase == GamePhase.PLAYING) {
                    ArcadeTouchControls(
                        powerState = state.player.powerState,
                        isOverlayMode = false,
                        onLeftChange = { viewModel.touchLeft = it },
                        onRightChange = { viewModel.touchRight = it },
                        onJumpChange = { viewModel.touchJump = it },
                        onSprintFireChange = { viewModel.touchSprintFire = it }
                    )
                }
            }
        }

        // Overlays (Title, Pause, Game Over, Stage Clear, All Clear)
        when (state.phase) {
            GamePhase.TITLE -> {
                TitleOverlay(
                    bestScore = state.bestScore,
                    onStartLevel = viewModel::startLevel
                )
            }
            GamePhase.PAUSED,
            GamePhase.GAME_OVER,
            GamePhase.LEVEL_CLEAR,
            GamePhase.ALL_CLEAR -> {
                StatusModalOverlay(
                    state = state,
                    onResume = viewModel::togglePause,
                    onRestart = viewModel::restartCurrentLevel,
                    onNextLevel = viewModel::nextLevel,
                    onTitle = viewModel::returnToTitle
                )
            }
            GamePhase.PLAYING -> Unit
        }
    }
}
