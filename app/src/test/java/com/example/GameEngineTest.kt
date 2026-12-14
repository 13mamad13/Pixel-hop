package com.example

import com.example.game.audio.SoundEngine
import com.example.game.engine.GameEngine
import com.example.game.model.EnemyState
import com.example.game.model.EnemyType
import com.example.game.model.GamePhase
import com.example.game.model.InputState
import com.example.game.model.PhysicsConfig.TILE_SIZE
import com.example.game.model.TileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    private fun createTestEngine(): GameEngine {
        val sound = SoundEngine().apply { isMuted = true }
        return GameEngine(sound)
    }

    @Test
    fun coyoteTime_allowsJumpShortlyAfterLeavingLedge() {
        val engine = createTestEngine()
        var state = engine.createLevelState(0, GamePhase.PLAYING, isMuted = true)
        // Place player just off ground with coyoteTimer active
        state = state.copy(
            player = state.player.copy(onGround = false, coyoteTimer = 0.08f, vy = 20f)
        )
        val next = engine.step(
            state,
            InputState(jumpHeld = true, jumpJustPressed = true),
            dtRaw = 0.016f,
            viewportWorldW = 480f,
            viewportWorldH = 460f
        )
        assertTrue("Expected upward jump velocity during coyote window, got ${next.player.vy}", next.player.vy < -300f)
    }

    @Test
    fun variableJumpHeight_cutsVelocityOnEarlyRelease() {
        val engine = createTestEngine()
        var state = engine.createLevelState(0, GamePhase.PLAYING, isMuted = true)
        state = state.copy(
            player = state.player.copy(onGround = true, coyoteTimer = 0.1f)
        )
        // Frame 1: press & hold jump
        state = engine.step(
            state,
            InputState(jumpHeld = true, jumpJustPressed = true),
            dtRaw = 0.016f,
            viewportWorldW = 480f,
            viewportWorldH = 460f
        )
        val peakStartVy = state.player.vy
        // Frame 2: release jump while ascending
        state = engine.step(
            state,
            InputState(jumpHeld = false, jumpJustPressed = false),
            dtRaw = 0.016f,
            viewportWorldW = 480f,
            viewportWorldH = 460f
        )
        assertTrue(
            "Releasing jump early should sharply reduce upward speed: before=$peakStartVy after=${state.player.vy}",
            state.player.vy > peakStartVy * 0.65f
        )
    }

    @Test
    fun hittingQuestionBlockFromBelow_awardsCoinAndMarksUsed() {
        val engine = createTestEngine()
        var state = engine.createLevelState(0, GamePhase.PLAYING, isMuted = true)
        // Find first QUESTION_COIN block in row 8
        val qCol = state.tiles[8].indexOf(TileType.QUESTION_COIN)
        assertTrue(qCol >= 0)
        // Place player directly beneath it moving upward
        state = state.copy(
            player = state.player.copy(
                x = qCol * TILE_SIZE + 4f,
                y = 9 * TILE_SIZE + 2f,
                vy = -300f,
                onGround = false
            )
        )
        val next = engine.step(
            state,
            InputState(jumpHeld = true),
            dtRaw = 0.016f,
            viewportWorldW = 480f,
            viewportWorldH = 460f
        )
        assertEquals(TileType.USED_BLOCK, next.tiles[8][qCol])
        assertEquals(1, next.coinCount)
        assertTrue(next.score >= 100)
    }

    @Test
    fun stompingGoombud_squashesEnemyAndBouncesPlayer() {
        val engine = createTestEngine()
        var state = engine.createLevelState(0, GamePhase.PLAYING, isMuted = true)
        val goombud = state.enemies.first { it.type == EnemyType.GOOMBUD }
        state = state.copy(
            player = state.player.copy(
                x = goombud.x,
                y = goombud.y - state.player.height + 3f,
                vy = 180f,
                onGround = false
            )
        )
        val next = engine.step(
            state,
            InputState(),
            dtRaw = 0.016f,
            viewportWorldW = 480f,
            viewportWorldH = 460f
        )
        val updatedGoombud = next.enemies.first { it.id == goombud.id }
        assertEquals(EnemyState.SQUASHED, updatedGoombud.state)
        assertTrue("Player should bounce upward after stomp", next.player.vy < -250f)
        assertTrue(next.score >= 100)
    }

    @Test
    fun reachingGoalFlagpole_triggersLevelClear() {
        val engine = createTestEngine()
        var state = engine.createLevelState(0, GamePhase.PLAYING, isMuted = true)
        state = state.copy(
            player = state.player.copy(
                x = state.goalCol * TILE_SIZE,
                y = 10 * TILE_SIZE
            )
        )
        val next = engine.step(
            state,
            InputState(),
            dtRaw = 0.016f,
            viewportWorldW = 480f,
            viewportWorldH = 460f
        )
        assertEquals(GamePhase.LEVEL_CLEAR, next.phase)
    }
}
