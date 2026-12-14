package com.example.game.engine

import com.example.game.audio.SoundEngine
import com.example.game.level.LevelCatalog
import com.example.game.model.*
import com.example.game.model.PhysicsConfig.AIR_ACCEL
import com.example.game.model.PhysicsConfig.AIR_DRAG
import com.example.game.model.PhysicsConfig.CORNER_CORRECTION_PX
import com.example.game.model.PhysicsConfig.COYOTE_TIME_SEC
import com.example.game.model.PhysicsConfig.FALL_GRAVITY_MULT
import com.example.game.model.PhysicsConfig.GRAVITY
import com.example.game.model.PhysicsConfig.GROUND_ACCEL
import com.example.game.model.PhysicsConfig.GROUND_FRICTION
import com.example.game.model.PhysicsConfig.HIGH_STOMP_BOUNCE
import com.example.game.model.PhysicsConfig.JUMP_BUFFER_SEC
import com.example.game.model.PhysicsConfig.JUMP_CUT_MULTIPLIER
import com.example.game.model.PhysicsConfig.JUMP_VELOCITY
import com.example.game.model.PhysicsConfig.MAX_FALL_SPEED
import com.example.game.model.PhysicsConfig.MAX_SPRINT_SPEED
import com.example.game.model.PhysicsConfig.MAX_WALK_SPEED
import com.example.game.model.PhysicsConfig.SPRINT_JUMP_BONUS
import com.example.game.model.PhysicsConfig.STOMP_BOUNCE_VELOCITY
import com.example.game.model.PhysicsConfig.TILE_SIZE
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class GameEngine(private val sound: SoundEngine) {

    private var nextPowerUpId = 100
    private var prevJumpHeld = false

    fun createLevelState(
        levelIndex: Int,
        phase: GamePhase,
        carryScore: Int = 0,
        carryCoins: Int = 0,
        carryLives: Int = 3,
        carryPower: PlayerPowerState = PlayerPowerState.SMALL,
        bestScore: Int = 0,
        isMuted: Boolean = false
    ): WorldRuntimeState {
        val def = LevelCatalog.levels[levelIndex.coerceIn(0, LevelCatalog.levels.lastIndex)]
        val tilesCopy = def.initialTiles.map { it.toMutableList() }
        val isTall = carryPower != PlayerPowerState.SMALL
        val pHeight = if (isTall) 38f else 26f
        val pWidth = if (isTall) 24f else 22f
        val spawnX = def.spawnCol * TILE_SIZE + 4f
        val spawnY = (def.spawnRow + 1) * TILE_SIZE - pHeight

        return WorldRuntimeState(
            phase = phase,
            currentLevelIndex = def.index,
            worldCode = def.worldCode,
            levelTitle = def.title,
            theme = def.theme,
            widthCols = def.widthCols,
            heightRows = def.heightRows,
            tiles = tilesCopy,
            player = PlayerState(
                x = spawnX,
                y = spawnY,
                width = pWidth,
                height = pHeight,
                powerState = carryPower
            ),
            coins = def.coins.map { it.copy() },
            enemies = def.enemies.map { it.copy() },
            spawnCol = def.spawnCol,
            spawnRow = def.spawnRow,
            checkpointCol = def.checkpointCol,
            checkpointRow = def.checkpointRow,
            goalCol = def.goalCol,
            score = carryScore,
            bestScore = max(bestScore, carryScore),
            coinCount = carryCoins,
            lives = carryLives,
            isMuted = isMuted
        )
    }

    fun step(
        state: WorldRuntimeState,
        input: InputState,
        dtRaw: Float,
        viewportWorldW: Float,
        viewportWorldH: Float
    ): WorldRuntimeState {
        val dt = dtRaw.coerceIn(0.001f, 0.035f)
        if (state.phase != GamePhase.PLAYING) {
            // Keep background coins bobbing subtly on Title/Overlay
            val updatedCoins = state.coins.map { it.copy(bobPhase = it.bobPhase + dt * 4f) }
            return state.copy(coins = updatedCoins, elapsedTime = state.elapsedTime + dt)
        }

        val tiles = state.tiles
        val bumps = state.tileBumps.toMutableList()
        val coins = state.coins.toMutableList()
        val popCoins = state.popCoins.toMutableList()
        val powerUps = state.powerUps.toMutableList()
        val fireballs = state.fireballs.toMutableList()
        val enemies = state.enemies.toMutableList()
        val particles = state.particles.toMutableList()
        val texts = state.floatingTexts.toMutableList()

        var score = state.score
        var bestScore = state.bestScore
        var coinCount = state.coinCount
        var lives = state.lives
        var checkpointReached = state.checkpointReached
        var goalReached = state.goalReached
        var phase = state.phase
        var p = state.player

        fun addScore(pts: Int, x: Float, y: Float, label: String? = null, color: Long = 0xFFFFE066) {
            score += pts
            if (score > bestScore) bestScore = score
            texts += FloatingText(
                x = x,
                y = y,
                text = label ?: "+$pts",
                life = 0.75f,
                maxLife = 0.75f,
                colorArgb = color
            )
        }

        fun collectCoinReward(x: Float, y: Float) {
            coinCount += 1
            if (coinCount >= 100) {
                coinCount -= 100
                lives += 1
                sound.playPowerUpCollect()
                addScore(1000, x, y - 16f, "1UP!", 0xFF66BB6A)
            } else {
                sound.playCoin()
                addScore(100, x, y - 10f)
            }
        }

        // Handle player death animation & respawn
        if (p.isDead) {
            val newTimer = p.deathTimer - dt
            val newVy = p.vy + GRAVITY * dt
            p = p.copy(y = p.y + newVy * dt, vy = newVy, deathTimer = newTimer)
            if (newTimer <= 0f) {
                lives -= 1
                if (lives <= 0) {
                    sound.playGameOver()
                    return state.copy(
                        phase = GamePhase.GAME_OVER,
                        lives = 0,
                        score = score,
                        bestScore = bestScore,
                        coinCount = coinCount
                    )
                }
                // Respawn at checkpoint or start
                val rCol = if (checkpointReached) state.checkpointCol else state.spawnCol
                val rRow = if (checkpointReached) state.checkpointRow else state.spawnRow
                val respawnPlayer = PlayerState(
                    x = rCol * TILE_SIZE + 4f,
                    y = (rRow + 1) * TILE_SIZE - 26f,
                    invulnTimer = 1.4f,
                    powerState = PlayerPowerState.SMALL
                )
                return state.copy(
                    player = respawnPlayer,
                    lives = lives,
                    score = score,
                    bestScore = bestScore,
                    coinCount = coinCount,
                    cameraX = max(0f, respawnPlayer.x - viewportWorldW * 0.35f)
                )
            }
            return state.copy(player = p, elapsedTime = state.elapsedTime + dt)
        }

        // Update timers
        val invuln = max(0f, p.invulnTimer - dt)
        val fireCd = max(0f, p.fireCooldown - dt)
        var coyote = if (p.onGround) COYOTE_TIME_SEC else max(0f, p.coyoteTimer - dt)
        var jumpBuf = if (input.jumpJustPressed) JUMP_BUFFER_SEC else max(0f, p.jumpBufferTimer - dt)

        // Horizontal movement
        val moveDir = (if (input.right) 1f else 0f) - (if (input.left) 1f else 0f)
        val maxSpeed = if (input.sprintHeld) MAX_SPRINT_SPEED else MAX_WALK_SPEED
        val accel = if (p.onGround) GROUND_ACCEL else AIR_ACCEL
        val friction = if (p.onGround) GROUND_FRICTION else AIR_DRAG

        var vx = p.vx
        var facingRight = p.facingRight
        if (moveDir != 0f) {
            facingRight = moveDir > 0f
            // Extra turnaround snap when reversing on ground
            val turnBoost = if (p.onGround && (vx * moveDir < 0f)) 1.85f else 1f
            vx += moveDir * accel * turnBoost * dt
            vx = vx.coerceIn(-maxSpeed, maxSpeed)
        } else {
            if (abs(vx) <= friction * dt) {
                vx = 0f
            } else {
                vx -= kotlin.math.sign(vx) * friction * dt
            }
        }

        // Jump execution (coyote + buffer)
        var vy = p.vy
        var onGround = p.onGround
        if (jumpBuf > 0f && coyote > 0f) {
            val sprintBonus = if (abs(vx) > MAX_WALK_SPEED * 0.9f) SPRINT_JUMP_BONUS else 0f
            vy = JUMP_VELOCITY + sprintBonus
            onGround = false
            coyote = 0f
            jumpBuf = 0f
            sound.playJump(p.powerState != PlayerPowerState.SMALL)
            // Dust burst on takeoff
            repeat(4) { i ->
                particles += Particle(
                    x = p.x + p.width * 0.5f + (i - 1.5f) * 4f,
                    y = p.y + p.height,
                    vx = (i - 1.5f) * 28f,
                    vy = -25f - (i % 2) * 18f,
                    colorArgb = 0xFFEAEAEA,
                    size = 4f,
                    life = 0.25f,
                    maxLife = 0.25f,
                    gravity = 120f
                )
            }
        }

        // Variable jump height (released jump while ascending)
        if (!input.jumpHeld && prevJumpHeld && vy < -80f) {
            vy *= JUMP_CUT_MULTIPLIER
        }
        prevJumpHeld = input.jumpHeld

        // Apply asymmetric gravity
        val gravMult = if (vy > 0f) FALL_GRAVITY_MULT else 1f
        vy = min(MAX_FALL_SPEED, vy + GRAVITY * gravMult * dt)

        // Fireball shooting if Blaze state
        if (p.powerState == PlayerPowerState.BLAZE && input.fireJustPressed && fireCd <= 0f && fireballs.count { it.active } < 3) {
            val dir = if (facingRight) 1f else -1f
            fireballs += FireballEntity(
                x = if (facingRight) p.x + p.width else p.x - 10f,
                y = p.y + p.height * 0.42f,
                vx = dir * 320f,
                vy = 60f
            )
            sound.playFireball()
        }

        // Move & collide horizontally
        var px = p.x + vx * dt
        var py = p.y
        val worldWidthPx = state.widthCols * TILE_SIZE
        val worldHeightPx = state.heightRows * TILE_SIZE

        if (px < 0f) {
            px = 0f
            vx = 0f
        } else if (px + p.width > worldWidthPx) {
            px = worldWidthPx - p.width
            vx = 0f
        }

        val topRowX = floor((py + 2f) / TILE_SIZE).toInt()
        val botRowX = floor((py + p.height - 2f) / TILE_SIZE).toInt()
        if (vx > 0f) {
            val rightCol = floor((px + p.width) / TILE_SIZE).toInt()
            if (isAnySolid(tiles, rightCol, topRowX, botRowX)) {
                px = rightCol * TILE_SIZE - p.width - 0.01f
                vx = 0f
            }
        } else if (vx < 0f) {
            val leftCol = floor(px / TILE_SIZE).toInt()
            if (isAnySolid(tiles, leftCol, topRowX, botRowX)) {
                px = (leftCol + 1) * TILE_SIZE + 0.01f
                vx = 0f
            }
        }

        // Move & collide vertically
        py += vy * dt
        onGround = false
        val leftColY = floor((px + 2f) / TILE_SIZE).toInt()
        val rightColY = floor((px + p.width - 2f) / TILE_SIZE).toInt()

        if (vy >= 0f) {
            val footRow = floor((py + p.height) / TILE_SIZE).toInt()
            if (isAnySolidRow(tiles, footRow, leftColY, rightColY)) {
                py = footRow * TILE_SIZE - p.height - 0.01f
                vy = 0f
                onGround = true
            }
        } else {
            val headRow = floor(py / TILE_SIZE).toInt()
            val hitCols = (leftColY..rightColY).filter { col ->
                isSolidAt(tiles, col, headRow)
            }
            if (hitCols.isNotEmpty()) {
                // Corner correction if clipping just the edge of a single block
                var nudged = false
                if (hitCols.size == 1) {
                    val col = hitCols.first()
                    val tileLeft = col * TILE_SIZE
                    val tileRight = tileLeft + TILE_SIZE
                    val rightEdgeOverlap = (px + p.width) - tileLeft
                    val leftEdgeOverlap = tileRight - px
                    if (rightEdgeOverlap in 0f..CORNER_CORRECTION_PX && !isSolidAt(tiles, col - 1, headRow)) {
                        px = tileLeft - p.width - 0.5f
                        nudged = true
                    } else if (leftEdgeOverlap in 0f..CORNER_CORRECTION_PX && !isSolidAt(tiles, col + 1, headRow)) {
                        px = tileRight + 0.5f
                        nudged = true
                    }
                }
                if (!nudged) {
                    py = (headRow + 1) * TILE_SIZE + 0.01f
                    vy = 15f
                    // Trigger block hit on closest center tile
                    val centerCol = floor((px + p.width * 0.5f) / TILE_SIZE).toInt()
                    val hitCol = if (isSolidAt(tiles, centerCol, headRow)) centerCol else hitCols.first()
                    handleBlockHit(
                        col = hitCol,
                        row = headRow,
                        tiles = tiles,
                        powerState = p.powerState,
                        bumps = bumps,
                        popCoins = popCoins,
                        powerUps = powerUps,
                        particles = particles,
                        onCoinReward = { cx, cy -> collectCoinReward(cx, cy) },
                        onBrickBreak = { bx, by ->
                            addScore(50, bx, by)
                            sound.playBrickBreak()
                        },
                        onBump = { sound.playBump() },
                        onPowerUpSpawn = { sound.playPowerUpAppear() }
                    )
                }
            }
        }

        // Pit fall check
        if (py > worldHeightPx + TILE_SIZE) {
            sound.playHurt()
            p = p.copy(
                x = px,
                y = py,
                vx = 0f,
                vy = -340f,
                isDead = true,
                deathTimer = 0.9f
            )
            return state.copy(player = p, score = score, bestScore = bestScore, coinCount = coinCount)
        }

        val walkAnim = if (onGround && abs(vx) > 12f) p.walkAnimTime + dt * (abs(vx) / 160f) * 8f else 0f
        p = p.copy(
            x = px,
            y = py,
            vx = vx,
            vy = vy,
            facingRight = facingRight,
            onGround = onGround,
            coyoteTimer = coyote,
            jumpBufferTimer = jumpBuf,
            invulnTimer = invuln,
            walkAnimTime = walkAnim,
            fireCooldown = if (p.powerState == PlayerPowerState.BLAZE && input.fireJustPressed && fireCd <= 0f) 0.28f else fireCd
        )

        // Update tile bumps
        for (i in bumps.indices.reversed()) {
            val b = bumps[i]
            val nVy = b.vy + 680f * dt
            val nOff = b.offsetY + nVy * dt
            if (nOff >= 0f) {
                bumps.removeAt(i)
            } else {
                bumps[i] = b.copy(offsetY = nOff, vy = nVy)
            }
        }

        // Update floating coins & check pickup
        for (i in coins.indices) {
            val c = coins[i]
            if (c.collected) continue
            val bobY = c.y + sin(c.bobPhase) * 2.5f
            if (aabbOverlap(p.x, p.y, p.width, p.height, c.x, bobY, 20f, 22f)) {
                coins[i] = c.copy(collected = true)
                collectCoinReward(c.x + 10f, c.y)
                repeat(5) { k ->
                    particles += Particle(
                        x = c.x + 10f,
                        y = c.y + 10f,
                        vx = (k - 2) * 38f,
                        vy = -90f - (k % 2) * 40f,
                        colorArgb = 0xFFFFE066,
                        size = 4f,
                        life = 0.35f,
                        maxLife = 0.35f,
                        gravity = 320f
                    )
                }
            } else {
                coins[i] = c.copy(bobPhase = c.bobPhase + dt * 5f)
            }
        }

        // Update pop coins from ? blocks
        for (i in popCoins.indices.reversed()) {
            val pc = popCoins[i]
            val nLife = pc.life - dt
            if (nLife <= 0f) {
                popCoins.removeAt(i)
            } else {
                popCoins[i] = pc.copy(
                    y = pc.y + pc.vy * dt,
                    vy = pc.vy + 760f * dt,
                    life = nLife
                )
            }
        }

        // Update PowerUps
        for (i in powerUps.indices) {
            var pu = powerUps[i]
            if (pu.collected) continue
            if (pu.emergeProgress < 1f) {
                val prog = min(1f, pu.emergeProgress + dt * 3.2f)
                pu = pu.copy(
                    y = pu.y - (dt * 3.2f) * TILE_SIZE,
                    emergeProgress = prog
                )
            } else if (pu.type == PowerUpType.MUSHROOM) {
                var pVx = pu.vx
                var pVy = min(MAX_FALL_SPEED, pu.vy + GRAVITY * dt)
                var nX = pu.x + pVx * dt
                var nY = pu.y

                val rTop = floor((nY + 2f) / TILE_SIZE).toInt()
                val rBot = floor((nY + 26f) / TILE_SIZE).toInt()
                if (pVx > 0f && isAnySolid(tiles, floor((nX + 26f) / TILE_SIZE).toInt(), rTop, rBot)) {
                    pVx = -pVx
                    nX = pu.x
                } else if (pVx < 0f && isAnySolid(tiles, floor(nX / TILE_SIZE).toInt(), rTop, rBot)) {
                    pVx = -pVx
                    nX = pu.x
                }

                nY += pVy * dt
                val cL = floor((nX + 2f) / TILE_SIZE).toInt()
                val cR = floor((nX + 24f) / TILE_SIZE).toInt()
                val footR = floor((nY + 26f) / TILE_SIZE).toInt()
                if (pVy >= 0f && isAnySolidRow(tiles, footR, cL, cR)) {
                    nY = footR * TILE_SIZE - 26f - 0.01f
                    pVy = 0f
                }
                pu = pu.copy(x = nX, y = nY, vx = pVx, vy = pVy)
            }

            if (aabbOverlap(p.x, p.y, p.width, p.height, pu.x, pu.y, 26f, 26f)) {
                pu = pu.copy(collected = true)
                sound.playPowerUpCollect()
                addScore(1000, pu.x + 13f, pu.y - 8f, if (pu.type == PowerUpType.MUSHROOM) "SUPER!" else "BLAZE!", 0xFFFF8C5A)
                when (pu.type) {
                    PowerUpType.MUSHROOM -> {
                        if (p.powerState == PlayerPowerState.SMALL) {
                            p = p.copy(
                                y = p.y - 12f,
                                width = 24f,
                                height = 38f,
                                powerState = PlayerPowerState.SUPER
                            )
                        }
                    }
                    PowerUpType.FIRE_FLOWER -> {
                        val heightDelta = if (p.powerState == PlayerPowerState.SMALL) 12f else 0f
                        p = p.copy(
                            y = p.y - heightDelta,
                            width = 24f,
                            height = 38f,
                            powerState = PlayerPowerState.BLAZE
                        )
                    }
                }
            }
            powerUps[i] = pu
        }

        // Update Fireballs
        for (i in fireballs.indices.reversed()) {
            val fb = fireballs[i]
            if (!fb.active) {
                fireballs.removeAt(i)
                continue
            }
            var nVy = min(460f, fb.vy + GRAVITY * 0.9f * dt)
            var nX = fb.x + fb.vx * dt
            var nY = fb.y + nVy * dt
            var bounces = fb.bounces
            var active = true

            // Wall collision
            val colX = floor((nX + 6f) / TILE_SIZE).toInt()
            val rowY = floor((nY + 6f) / TILE_SIZE).toInt()
            if (isSolidAt(tiles, colX, rowY)) {
                active = false
            } else {
                val footRow = floor((nY + 12f) / TILE_SIZE).toInt()
                if (nVy > 0f && isSolidAt(tiles, colX, footRow)) {
                    nY = footRow * TILE_SIZE - 12f - 0.1f
                    nVy = -260f
                    bounces += 1
                    if (bounces > 5) active = false
                }
            }
            if (nY > worldHeightPx || nX < state.cameraX - 64f || nX > state.cameraX + viewportWorldW + 96f) {
                active = false
            }

            // Fireball vs enemies
            if (active) {
                for (ei in enemies.indices) {
                    val en = enemies[ei]
                    if (!en.alive || en.state == EnemyState.SQUASHED) continue
                    if (aabbOverlap(nX, nY, 12f, 12f, en.x, en.y, en.width, en.height)) {
                        enemies[ei] = en.copy(alive = false)
                        active = false
                        sound.playStomp()
                        addScore(200, en.x + en.width * 0.5f, en.y)
                        repeat(6) { k ->
                            particles += Particle(
                                x = en.x + en.width * 0.5f,
                                y = en.y + en.height * 0.5f,
                                vx = (k - 2.5f) * 45f,
                                vy = -120f - (k % 3) * 35f,
                                colorArgb = 0xFFFF6D00,
                                size = 5f,
                                life = 0.35f,
                                maxLife = 0.35f
                            )
                        }
                        break
                    }
                }
            }

            if (!active) {
                fireballs.removeAt(i)
            } else {
                fireballs[i] = fb.copy(x = nX, y = nY, vy = nVy, bounces = bounces, active = true)
            }
        }

        // Update Enemies & Player vs Enemy collisions
        for (i in enemies.indices) {
            var en = enemies[i]
            if (!en.alive) continue

            if (en.state == EnemyState.SQUASHED) {
                val t = en.squashedTimer - dt
                enemies[i] = if (t <= 0f) en.copy(alive = false) else en.copy(squashedTimer = t)
                continue
            }

            // Activate AI only near camera so enemies don't wander off pits early
            if (abs((en.x - p.x)) < viewportWorldW * 1.4f || en.state == EnemyState.SHELL_SLIDING) {
                when (en.type) {
                    EnemyType.SKYWING -> {
                        val phaseAngle = en.patrolPhase + dt * 2.6f
                        var eVx = en.vx
                        var eX = en.x + eVx * dt
                        val eY = en.baseY + sin(phaseAngle) * 26f
                        val checkCol = if (eVx > 0f) floor((eX + en.width) / TILE_SIZE).toInt() else floor(eX / TILE_SIZE).toInt()
                        val checkRow = floor((eY + en.height * 0.5f) / TILE_SIZE).toInt()
                        if (eX < 0f || eX + en.width > worldWidthPx || isSolidAt(tiles, checkCol, checkRow)) {
                            eVx = -eVx
                            eX = en.x
                        }
                        en = en.copy(x = eX, y = eY, vx = eVx, patrolPhase = phaseAngle)
                    }
                    EnemyType.GOOMBUD, EnemyType.SHELLBACK -> {
                        var eVx = if (en.state == EnemyState.SHELL_IDLE) 0f else en.vx
                        var eVy = min(MAX_FALL_SPEED, en.vy + GRAVITY * dt)
                        var eX = en.x + eVx * dt
                        var eY = en.y

                        val rTop = floor((eY + 3f) / TILE_SIZE).toInt()
                        val rBot = floor((eY + en.height - 3f) / TILE_SIZE).toInt()
                        if (eVx > 0f) {
                            val rCol = floor((eX + en.width) / TILE_SIZE).toInt()
                            if (isAnySolid(tiles, rCol, rTop, rBot) || eX + en.width > worldWidthPx) {
                                eX = en.x
                                eVx = -abs(eVx)
                            }
                        } else if (eVx < 0f) {
                            val lCol = floor(eX / TILE_SIZE).toInt()
                            if (isAnySolid(tiles, lCol, rTop, rBot) || eX < 0f) {
                                eX = en.x
                                eVx = abs(eVx)
                            }
                        }

                        // Ledge detection for walking enemies (not sliding shells!)
                        if (en.state == EnemyState.WALKING) {
                            val aheadCol = if (eVx > 0f) floor((eX + en.width + 2f) / TILE_SIZE).toInt() else floor((eX - 2f) / TILE_SIZE).toInt()
                            val belowRow = floor((eY + en.height + 4f) / TILE_SIZE).toInt()
                            val standingRow = floor((eY + en.height) / TILE_SIZE).toInt()
                            val standingCol = floor((en.x + en.width * 0.5f) / TILE_SIZE).toInt()
                            if (isSolidAt(tiles, standingCol, standingRow) && !isSolidAt(tiles, aheadCol, belowRow)) {
                                eVx = -eVx
                            }
                        }

                        eY += eVy * dt
                        val cL = floor((eX + 2f) / TILE_SIZE).toInt()
                        val cR = floor((eX + en.width - 2f) / TILE_SIZE).toInt()
                        val footR = floor((eY + en.height) / TILE_SIZE).toInt()
                        if (eVy >= 0f && isAnySolidRow(tiles, footR, cL, cR)) {
                            eY = footR * TILE_SIZE - en.height - 0.01f
                            eVy = 0f
                        }

                        if (eY > worldHeightPx + TILE_SIZE) {
                            en = en.copy(alive = false)
                        } else {
                            en = en.copy(x = eX, y = eY, vx = eVx, vy = eVy)
                        }
                    }
                }
            }

            // Sliding shell knocks out other enemies!
            if (en.alive && en.state == EnemyState.SHELL_SLIDING) {
                for (j in enemies.indices) {
                    if (i == j) continue
                    val other = enemies[j]
                    if (!other.alive || other.state == EnemyState.SQUASHED) continue
                    if (aabbOverlap(en.x, en.y, en.width, en.height, other.x, other.y, other.width, other.height)) {
                        enemies[j] = other.copy(alive = false)
                        val combo = (en.comboCount + 1).coerceAtMost(4)
                        val pts = 200 * (1 shl (combo - 1))
                        en = en.copy(comboCount = combo)
                        sound.playStomp()
                        addScore(pts, other.x, other.y)
                    }
                }
            }

            // Player vs Enemy check
            if (en.alive && aabbOverlap(p.x, p.y, p.width, p.height, en.x, en.y, en.width, en.height)) {
                val playerBottom = p.y + p.height
                val isStomp = p.vy > 0f && (playerBottom - p.vy * dt) <= (en.y + en.height * 0.58f)

                if (isStomp) {
                    val bounce = if (input.jumpHeld) HIGH_STOMP_BOUNCE else STOMP_BOUNCE_VELOCITY
                    p = p.copy(vy = bounce, y = en.y - p.height - 1f, onGround = false)
                    sound.playStomp()

                    when (en.type) {
                        EnemyType.GOOMBUD -> {
                            en = en.copy(state = EnemyState.SQUASHED, squashedTimer = 0.35f, vx = 0f)
                            addScore(100, en.x + 12f, en.y)
                        }
                        EnemyType.SKYWING -> {
                            en = en.copy(alive = false)
                            addScore(200, en.x + 12f, en.y)
                            repeat(6) { k ->
                                particles += Particle(
                                    x = en.x + 14f,
                                    y = en.y + 12f,
                                    vx = (k - 2.5f) * 42f,
                                    vy = -80f,
                                    colorArgb = 0xFFFFFFFF,
                                    size = 5f,
                                    life = 0.32f,
                                    maxLife = 0.32f,
                                    gravity = 240f
                                )
                            }
                        }
                        EnemyType.SHELLBACK -> {
                            en = when (en.state) {
                                EnemyState.WALKING -> {
                                    addScore(100, en.x + 12f, en.y)
                                    en.copy(
                                        state = EnemyState.SHELL_IDLE,
                                        vx = 0f,
                                        height = 20f,
                                        y = en.y + 8f
                                    )
                                }
                                EnemyState.SHELL_IDLE -> {
                                    val kickDir = if (p.x + p.width * 0.5f < en.x + en.width * 0.5f) 1f else -1f
                                    addScore(200, en.x + 12f, en.y)
                                    en.copy(state = EnemyState.SHELL_SLIDING, vx = kickDir * 285f, comboCount = 0)
                                }
                                EnemyState.SHELL_SLIDING -> {
                                    en.copy(state = EnemyState.SHELL_IDLE, vx = 0f, comboCount = 0)
                                }
                                EnemyState.SQUASHED -> en
                            }
                        }
                    }
                } else if (en.type == EnemyType.SHELLBACK && en.state == EnemyState.SHELL_IDLE) {
                    // Kicking idle shell from the side launches it harmlessly!
                    val kickDir = if (p.x + p.width * 0.5f < en.x + en.width * 0.5f) 1f else -1f
                    en = en.copy(
                        state = EnemyState.SHELL_SLIDING,
                        vx = kickDir * 285f,
                        x = if (kickDir > 0f) p.x + p.width + 2f else p.x - en.width - 2f,
                        comboCount = 0
                    )
                    sound.playBump()
                    addScore(100, en.x, en.y)
                } else if (p.invulnTimer <= 0f) {
                    // Player takes damage!
                    if (p.powerState != PlayerPowerState.SMALL) {
                        sound.playHurt()
                        p = p.copy(
                            powerState = PlayerPowerState.SMALL,
                            width = 22f,
                            height = 26f,
                            y = p.y + 12f,
                            invulnTimer = 1.8f,
                            vy = -180f
                        )
                    } else {
                        sound.playHurt()
                        p = p.copy(
                            vx = 0f,
                            vy = -340f,
                            isDead = true,
                            deathTimer = 0.9f
                        )
                    }
                }
            }

            enemies[i] = en
        }

        // Checkpoint check
        if (!checkpointReached && p.x + p.width * 0.5f >= state.checkpointCol * TILE_SIZE) {
            checkpointReached = true
            sound.playCheckpoint()
            addScore(300, state.checkpointCol * TILE_SIZE, state.checkpointRow * TILE_SIZE - 16f, "CHECKPOINT!", 0xFF66BB6A)
        }

        // Goal Flagpole check
        val goalX = state.goalCol * TILE_SIZE
        if (!goalReached && p.x + p.width >= goalX && p.x <= goalX + TILE_SIZE) {
            goalReached = true
            sound.playStageClear()
            val heightBonus = (((12f * TILE_SIZE - p.y).coerceIn(0f, 250f)) * 4f).toInt()
            addScore(500 + heightBonus, goalX, p.y - 16f, "CLEAR +${500 + heightBonus}", 0xFFFFE066)
            phase = if (state.currentLevelIndex >= LevelCatalog.levels.lastIndex) {
                GamePhase.ALL_CLEAR
            } else {
                GamePhase.LEVEL_CLEAR
            }
        }

        // Update Particles
        for (i in particles.indices.reversed()) {
            val pt = particles[i]
            val nLife = pt.life - dt
            if (nLife <= 0f) {
                particles.removeAt(i)
            } else {
                particles[i] = pt.copy(
                    x = pt.x + pt.vx * dt,
                    y = pt.y + pt.vy * dt,
                    vy = pt.vy + pt.gravity * dt,
                    life = nLife
                )
            }
        }

        // Update Floating Texts
        for (i in texts.indices.reversed()) {
            val ft = texts[i]
            val nLife = ft.life - dt
            if (nLife <= 0f) {
                texts.removeAt(i)
            } else {
                texts[i] = ft.copy(y = ft.y - 36f * dt, life = nLife)
            }
        }

        // Camera Look-Ahead (shows upcoming jumps & enemies ahead of movement direction)
        val lookAhead = if (p.facingRight) TILE_SIZE * 2.3f else -TILE_SIZE * 1.1f
        val targetCamX = (p.x + p.width * 0.5f + lookAhead - viewportWorldW * 0.42f)
            .coerceIn(0f, max(0f, worldWidthPx - viewportWorldW))
        val targetCamY = (p.y - viewportWorldH * 0.62f)
            .coerceIn(0f, max(0f, worldHeightPx - viewportWorldH))

        val smoothX = state.cameraX + (targetCamX - state.cameraX) * min(1f, dt * 7.5f)
        val smoothY = state.cameraY + (targetCamY - state.cameraY) * min(1f, dt * 6f)
        val progress = (p.x / max(1f, goalX)).coerceIn(0f, 1f)

        return state.copy(
            phase = phase,
            tileBumps = bumps,
            player = p,
            coins = coins,
            popCoins = popCoins,
            powerUps = powerUps,
            fireballs = fireballs,
            enemies = enemies,
            particles = particles,
            floatingTexts = texts,
            cameraX = smoothX,
            cameraY = smoothY,
            score = score,
            bestScore = bestScore,
            coinCount = coinCount,
            lives = lives,
            checkpointReached = checkpointReached,
            goalReached = goalReached,
            elapsedTime = state.elapsedTime + dt,
            progressFraction = progress
        )
    }

    private fun handleBlockHit(
        col: Int,
        row: Int,
        tiles: List<MutableList<TileType>>,
        powerState: PlayerPowerState,
        bumps: MutableList<TileBump>,
        popCoins: MutableList<PopCoin>,
        powerUps: MutableList<PowerUpEntity>,
        particles: MutableList<Particle>,
        onCoinReward: (Float, Float) -> Unit,
        onBrickBreak: (Float, Float) -> Unit,
        onBump: () -> Unit,
        onPowerUpSpawn: () -> Unit
    ) {
        if (row !in tiles.indices || col !in tiles[0].indices) return
        val tile = tiles[row][col]
        val wx = col * TILE_SIZE
        val wy = row * TILE_SIZE

        when (tile) {
            TileType.QUESTION_COIN -> {
                tiles[row][col] = TileType.USED_BLOCK
                bumps += TileBump(col, row)
                popCoins += PopCoin(x = wx + 8f, y = wy - 14f)
                onCoinReward(wx + 16f, wy - 12f)
            }
            TileType.QUESTION_POWER -> {
                tiles[row][col] = TileType.USED_BLOCK
                bumps += TileBump(col, row)
                val pType = if (powerState == PlayerPowerState.SMALL) PowerUpType.MUSHROOM else PowerUpType.FIRE_FLOWER
                powerUps += PowerUpEntity(
                    id = nextPowerUpId++,
                    type = pType,
                    x = wx + 3f,
                    y = wy,
                    vx = if (pType == PowerUpType.MUSHROOM) 68f else 0f,
                    vy = 0f,
                    emergeProgress = 0f
                )
                onPowerUpSpawn()
            }
            TileType.BRICK -> {
                if (powerState != PlayerPowerState.SMALL) {
                    tiles[row][col] = TileType.EMPTY
                    onBrickBreak(wx + 16f, wy)
                    val dirs = listOf(-85f to -240f, 85f to -240f, -55f to -150f, 55f to -150f)
                    dirs.forEach { (dvx, dvy) ->
                        particles += Particle(
                            x = wx + 12f,
                            y = wy + 12f,
                            vx = dvx,
                            vy = dvy,
                            colorArgb = 0xFFC85A32,
                            size = 8f,
                            life = 0.55f,
                            maxLife = 0.55f
                        )
                    }
                } else {
                    bumps += TileBump(col, row)
                    onBump()
                }
            }
            else -> {
                onBump()
            }
        }
    }

    private fun isSolidAt(tiles: List<List<TileType>>, col: Int, row: Int): Boolean {
        if (row < 0 || row >= tiles.size) return false
        if (col < 0 || col >= tiles[0].size) return false
        return tiles[row][col].isSolid
    }

    private fun isAnySolid(tiles: List<List<TileType>>, col: Int, rowStart: Int, rowEnd: Int): Boolean {
        for (r in rowStart..rowEnd) {
            if (isSolidAt(tiles, col, r)) return true
        }
        return false
    }

    private fun isAnySolidRow(tiles: List<List<TileType>>, row: Int, colStart: Int, colEnd: Int): Boolean {
        for (c in colStart..colEnd) {
            if (isSolidAt(tiles, c, row)) return true
        }
        return false
    }

    private fun aabbOverlap(
        ax: Float, ay: Float, aw: Float, ah: Float,
        bx: Float, by: Float, bw: Float, bh: Float
    ): Boolean {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
    }
}
