package com.example.game.engine

import androidx.lifecycle.ViewModel
import com.example.game.audio.SoundEngine
import com.example.game.model.GamePhase
import com.example.game.model.InputState
import com.example.game.model.PlayerPowerState
import com.example.game.model.WorldRuntimeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GameViewModel : ViewModel() {

    private val soundEngine = SoundEngine()
    private val engine = GameEngine(soundEngine)

    private val _worldState = MutableStateFlow(
        engine.createLevelState(levelIndex = 0, phase = GamePhase.TITLE)
    )
    val worldState: StateFlow<WorldRuntimeState> = _worldState.asStateFlow()

    // Mutable input flags polled at frame rate without triggering unnecessary Compose recompositions
    @Volatile var touchLeft = false
    @Volatile var touchRight = false
    @Volatile var touchJump = false
    @Volatile var touchSprintFire = false

    @Volatile var keyLeft = false
    @Volatile var keyRight = false
    @Volatile var keyJump = false
    @Volatile var keySprintFire = false

    private var prevCombinedJump = false
    private var prevCombinedFire = false

    fun tickFrame(dt: Float, viewportWorldW: Float, viewportWorldH: Float) {
        val jumpHeld = touchJump || keyJump
        val fireHeld = touchSprintFire || keySprintFire
        val input = InputState(
            left = touchLeft || keyLeft,
            right = touchRight || keyRight,
            jumpHeld = jumpHeld,
            jumpJustPressed = jumpHeld && !prevCombinedJump,
            sprintHeld = fireHeld,
            fireJustPressed = fireHeld && !prevCombinedFire
        )
        prevCombinedJump = jumpHeld
        prevCombinedFire = fireHeld

        _worldState.value = engine.step(
            state = _worldState.value,
            input = input,
            dtRaw = dt,
            viewportWorldW = viewportWorldW,
            viewportWorldH = viewportWorldH
        )
    }

    fun startLevel(levelIndex: Int) {
        val cur = _worldState.value
        _worldState.value = engine.createLevelState(
            levelIndex = levelIndex,
            phase = GamePhase.PLAYING,
            carryScore = 0,
            carryCoins = 0,
            carryLives = 3,
            carryPower = PlayerPowerState.SMALL,
            bestScore = cur.bestScore,
            isMuted = cur.isMuted
        )
    }

    fun nextLevel() {
        val cur = _worldState.value
        _worldState.value = engine.createLevelState(
            levelIndex = cur.currentLevelIndex + 1,
            phase = GamePhase.PLAYING,
            carryScore = cur.score,
            carryCoins = cur.coinCount,
            carryLives = cur.lives,
            carryPower = cur.player.powerState,
            bestScore = cur.bestScore,
            isMuted = cur.isMuted
        )
    }

    fun restartCurrentLevel() {
        val cur = _worldState.value
        _worldState.value = engine.createLevelState(
            levelIndex = cur.currentLevelIndex,
            phase = GamePhase.PLAYING,
            carryScore = 0,
            carryCoins = 0,
            carryLives = 3,
            carryPower = PlayerPowerState.SMALL,
            bestScore = cur.bestScore,
            isMuted = cur.isMuted
        )
    }

    fun togglePause() {
        val cur = _worldState.value
        when (cur.phase) {
            GamePhase.PLAYING -> _worldState.value = cur.copy(phase = GamePhase.PAUSED)
            GamePhase.PAUSED -> _worldState.value = cur.copy(phase = GamePhase.PLAYING)
            else -> Unit
        }
    }

    fun returnToTitle() {
        val cur = _worldState.value
        _worldState.value = engine.createLevelState(
            levelIndex = 0,
            phase = GamePhase.TITLE,
            bestScore = cur.bestScore,
            isMuted = cur.isMuted
        )
    }

    fun toggleMute() {
        val cur = _worldState.value
        val nextMute = !cur.isMuted
        soundEngine.isMuted = nextMute
        _worldState.value = cur.copy(isMuted = nextMute)
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }
}
