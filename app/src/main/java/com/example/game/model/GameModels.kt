package com.example.game.model

/**
 * Core physics tuning constants relative to TILE_SIZE (32 world units).
 * Engineered for snappy, responsive touchscreen platforming.
 */
object PhysicsConfig {
    const val TILE_SIZE = 32f

    // Horizontal motion (world units / sec)
    const val MAX_WALK_SPEED = 185f          // ~5.8 tiles/s
    const val MAX_SPRINT_SPEED = 258f        // ~8.1 tiles/s
    const val GROUND_ACCEL = 1350f
    const val AIR_ACCEL = 940f
    const val GROUND_FRICTION = 1550f
    const val AIR_DRAG = 360f

    // Vertical jump & gravity
    const val GRAVITY = 1280f                // ~40 tiles/s^2
    const val FALL_GRAVITY_MULT = 1.55f      // Crisper descent than ascent
    const val MAX_FALL_SPEED = 560f
    const val JUMP_VELOCITY = -455f          // Reaches ~2.55 tiles peak on full hold
    const val SPRINT_JUMP_BONUS = -28f       // Slight extra arc when sprinting
    const val JUMP_CUT_MULTIPLIER = 0.46f    // Variable jump height on early release
    const val STOMP_BOUNCE_VELOCITY = -345f
    const val HIGH_STOMP_BOUNCE = -435f      // When holding jump during stomp

    // Forgiveness timers (seconds)
    const val COYOTE_TIME_SEC = 0.115f
    const val JUMP_BUFFER_SEC = 0.125f

    // Corner nudge tolerance when head-bonking near block edges
    const val CORNER_CORRECTION_PX = 7f
}

enum class PlayerPowerState {
    SMALL,
    SUPER,
    BLAZE
}

enum class TileType {
    EMPTY,
    GROUND,
    BRICK,
    QUESTION_COIN,
    QUESTION_POWER,
    USED_BLOCK,
    PIPE_TOP_L,
    PIPE_TOP_R,
    PIPE_BODY_L,
    PIPE_BODY_R,
    STONE,
    FLAG_POLE,
    CASTLE;

    val isSolid: Boolean
        get() = when (this) {
            GROUND, BRICK, QUESTION_COIN, QUESTION_POWER, USED_BLOCK,
            PIPE_TOP_L, PIPE_TOP_R, PIPE_BODY_L, PIPE_BODY_R, STONE -> true
            EMPTY, FLAG_POLE, CASTLE -> false
        }
}

enum class EnemyType {
    GOOMBUD,
    SHELLBACK,
    SKYWING
}

enum class EnemyState {
    WALKING,
    SHELL_IDLE,
    SHELL_SLIDING,
    SQUASHED
}

enum class PowerUpType {
    MUSHROOM,
    FIRE_FLOWER
}

enum class LevelTheme {
    MEADOW,
    SUNSET
}

enum class GamePhase {
    TITLE,
    PLAYING,
    PAUSED,
    LEVEL_CLEAR,
    ALL_CLEAR,
    GAME_OVER
}

data class InputState(
    val left: Boolean = false,
    val right: Boolean = false,
    val jumpHeld: Boolean = false,
    val jumpJustPressed: Boolean = false,
    val sprintHeld: Boolean = false,
    val fireJustPressed: Boolean = false
)

data class PlayerState(
    val x: Float = 96f,
    val y: Float = 320f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val width: Float = 22f,
    val height: Float = 26f,
    val facingRight: Boolean = true,
    val onGround: Boolean = false,
    val coyoteTimer: Float = 0f,
    val jumpBufferTimer: Float = 0f,
    val powerState: PlayerPowerState = PlayerPowerState.SMALL,
    val invulnTimer: Float = 0f,
    val walkAnimTime: Float = 0f,
    val isDead: Boolean = false,
    val deathTimer: Float = 0f,
    val fireCooldown: Float = 0f
)

data class TileBump(
    val col: Int,
    val row: Int,
    val offsetY: Float = -6f,
    val vy: Float = -95f
)

data class CoinEntity(
    val id: Int,
    val x: Float,
    val y: Float,
    val collected: Boolean = false,
    val bobPhase: Float = 0f
)

data class PopCoin(
    val x: Float,
    val y: Float,
    val vy: Float = -260f,
    val life: Float = 0.45f
)

data class PowerUpEntity(
    val id: Int,
    val type: PowerUpType,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val emergeProgress: Float = 0f,
    val collected: Boolean = false
)

data class FireballEntity(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val bounces: Int = 0,
    val active: Boolean = true
)

data class EnemyEntity(
    val id: Int,
    val type: EnemyType,
    val state: EnemyState = EnemyState.WALKING,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float = 0f,
    val baseY: Float = y,
    val patrolPhase: Float = 0f,
    val width: Float = 26f,
    val height: Float = 26f,
    val squashedTimer: Float = 0f,
    val alive: Boolean = true,
    val comboCount: Int = 0
)

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val colorArgb: Long,
    val size: Float,
    val life: Float,
    val maxLife: Float,
    val gravity: Float = 680f
)

data class FloatingText(
    val x: Float,
    val y: Float,
    val text: String,
    val life: Float,
    val maxLife: Float,
    val colorArgb: Long = 0xFFFFFFFF
)

data class LevelDefinition(
    val index: Int,
    val worldCode: String,
    val title: String,
    val theme: LevelTheme,
    val widthCols: Int,
    val heightRows: Int,
    val initialTiles: List<List<TileType>>,
    val coins: List<CoinEntity>,
    val enemies: List<EnemyEntity>,
    val spawnCol: Int,
    val spawnRow: Int,
    val checkpointCol: Int,
    val checkpointRow: Int,
    val goalCol: Int
)

data class WorldRuntimeState(
    val phase: GamePhase = GamePhase.TITLE,
    val currentLevelIndex: Int = 0,
    val worldCode: String = "1-1",
    val levelTitle: String = "Sunlit Meadow",
    val theme: LevelTheme = LevelTheme.MEADOW,
    val widthCols: Int = 128,
    val heightRows: Int = 15,
    val tiles: List<MutableList<TileType>> = emptyList(),
    val tileBumps: List<TileBump> = emptyList(),
    val player: PlayerState = PlayerState(),
    val coins: List<CoinEntity> = emptyList(),
    val popCoins: List<PopCoin> = emptyList(),
    val powerUps: List<PowerUpEntity> = emptyList(),
    val fireballs: List<FireballEntity> = emptyList(),
    val enemies: List<EnemyEntity> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val floatingTexts: List<FloatingText> = emptyList(),
    val cameraX: Float = 0f,
    val cameraY: Float = 0f,
    val score: Int = 0,
    val bestScore: Int = 0,
    val coinCount: Int = 0,
    val lives: Int = 3,
    val checkpointReached: Boolean = false,
    val checkpointCol: Int = 0,
    val checkpointRow: Int = 0,
    val spawnCol: Int = 3,
    val spawnRow: Int = 11,
    val goalCol: Int = 118,
    val goalReached: Boolean = false,
    val elapsedTime: Float = 0f,
    val isMuted: Boolean = false,
    val progressFraction: Float = 0f
)
