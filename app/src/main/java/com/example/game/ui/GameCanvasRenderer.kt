package com.example.game.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import com.example.game.model.*
import com.example.game.model.PhysicsConfig.TILE_SIZE
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

@Composable
fun GameWorldCanvas(
    state: WorldRuntimeState,
    onViewportMeasured: (worldW: Float, worldH: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val isLandscape = size.width > size.height
        val targetVisibleRows = if (isLandscape) 11.5f else 14.5f
        val scale = size.height / (targetVisibleRows * TILE_SIZE)
        val viewWorldW = size.width / scale
        val viewWorldH = size.height / scale
        onViewportMeasured(viewWorldW, viewWorldH)

        // 1. Sky Background Gradient
        val skyColors = when (state.theme) {
            LevelTheme.MEADOW -> listOf(Color(0xFF2B8CE6), Color(0xFF70C5FF), Color(0xFFBDE8FF))
            LevelTheme.SUNSET -> listOf(Color(0xFF2E1A47), Color(0xFF8A3B6B), Color(0xFFFF9666))
        }
        drawRect(
            brush = Brush.verticalGradient(skyColors),
            size = size
        )

        // 2. Parallax Sun / Moon, Clouds & Distant Hills
        drawParallaxLayers(state, scale, viewWorldW, viewWorldH)

        // Transform into world-space scaled coordinates
        val camX = state.cameraX
        val camY = state.cameraY

        // Helper converters
        fun sx(wx: Float) = (wx - camX) * scale
        fun sy(wy: Float) = (wy - camY) * scale
        fun sw(w: Float) = w * scale

        // 3. Visible Tile Grid
        val startCol = maxOf(0, floor(camX / TILE_SIZE).toInt() - 1)
        val endCol = minOf(state.widthCols - 1, floor((camX + viewWorldW) / TILE_SIZE).toInt() + 1)
        val startRow = maxOf(0, floor(camY / TILE_SIZE).toInt() - 1)
        val endRow = minOf(state.heightRows - 1, floor((camY + viewWorldH) / TILE_SIZE).toInt() + 1)

        val bumpMap = state.tileBumps.associateBy { it.row * 1000 + it.col }
        val tiles = state.tiles

        for (r in startRow..endRow) {
            if (r !in tiles.indices) continue
            val row = tiles[r]
            for (c in startCol..endCol) {
                val tile = row[c]
                if (tile == TileType.EMPTY) continue
                val bumpOff = bumpMap[r * 1000 + c]?.offsetY ?: 0f
                val x = sx(c * TILE_SIZE)
                val y = sy(r * TILE_SIZE + bumpOff)
                val ts = sw(TILE_SIZE)

                when (tile) {
                    TileType.GROUND -> drawGroundTile(x, y, ts, r == 0 || tiles[r - 1][c] != TileType.GROUND, state.theme)
                    TileType.BRICK -> drawBrickTile(x, y, ts)
                    TileType.QUESTION_COIN, TileType.QUESTION_POWER ->
                        drawQuestionTile(x, y, ts, state.elapsedTime, tile == TileType.QUESTION_POWER, textPaint)
                    TileType.USED_BLOCK -> drawUsedTile(x, y, ts)
                    TileType.STONE -> drawStoneTile(x, y, ts)
                    TileType.PIPE_TOP_L -> drawPipeTop(x, y, ts, isLeft = true)
                    TileType.PIPE_TOP_R -> drawPipeTop(x, y, ts, isLeft = false)
                    TileType.PIPE_BODY_L -> drawPipeBody(x, y, ts, isLeft = true)
                    TileType.PIPE_BODY_R -> drawPipeBody(x, y, ts, isLeft = false)
                    TileType.FLAG_POLE -> drawFlagPoleTile(x, y, ts, r == 9, state.goalReached)
                    TileType.CASTLE -> drawCastle(x, y, ts)
                    TileType.EMPTY -> Unit
                }
            }
        }

        // 4. Checkpoint Flag
        val cpX = sx(state.checkpointCol * TILE_SIZE + 8f)
        val cpY = sy(state.checkpointRow * TILE_SIZE - 8f)
        drawCheckpointFlag(cpX, cpY, scale, state.checkpointReached, state.elapsedTime)

        // 5. Floating Coins & Pop Coins
        for (coin in state.coins) {
            if (coin.collected) continue
            if (coin.x + 24f < camX || coin.x > camX + viewWorldW) continue
            val bobY = coin.y + sin(coin.bobPhase) * 2.5f
            val spinScale = maxOf(0.22f, abs(cos(coin.bobPhase * 0.9f)))
            drawCoinSprite(sx(coin.x), sy(bobY), sw(20f), sw(22f), spinScale)
        }
        for (pc in state.popCoins) {
            drawCoinSprite(sx(pc.x), sy(pc.y), sw(18f), sw(20f), abs(cos(pc.life * 22f)).coerceAtLeast(0.25f))
        }

        // 6. Power-Ups
        for (pu in state.powerUps) {
            if (pu.collected) continue
            drawPowerUp(sx(pu.x), sy(pu.y), sw(26f), pu.type, state.elapsedTime)
        }

        // 7. Enemies
        for (en in state.enemies) {
            if (!en.alive) continue
            if (en.x + en.width < camX - 32f || en.x > camX + viewWorldW + 32f) continue
            drawEnemy(sx(en.x), sy(en.y), sw(en.width), sw(en.height), en, state.elapsedTime)
        }

        // 8. Fireballs
        for (fb in state.fireballs) {
            val fx = sx(fb.x + 6f)
            val fy = sy(fb.y + 6f)
            drawCircle(Color(0xFFFF6D00), radius = sw(6.5f), center = Offset(fx, fy))
            drawCircle(Color(0xFFFFEA00), radius = sw(3.5f), center = Offset(fx, fy))
        }

        // 9. Player Hero
        val p = state.player
        val blinkHidden = p.invulnTimer > 0f && ((p.invulnTimer * 16f).toInt() % 2 == 0)
        if (!blinkHidden) {
            drawHero(
                x = sx(p.x),
                y = sy(p.y),
                w = sw(p.width),
                h = sw(p.height),
                player = p,
                elapsed = state.elapsedTime
            )
        }

        // 10. Particles
        for (pt in state.particles) {
            val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            drawRect(
                color = Color(pt.colorArgb).copy(alpha = alpha),
                topLeft = Offset(sx(pt.x), sy(pt.y)),
                size = Size(sw(pt.size), sw(pt.size))
            )
        }

        // 11. Floating Score Popups
        textPaint.textSize = (13f * scale).coerceAtLeast(24f)
        for (ft in state.floatingTexts) {
            val alphaInt = ((ft.life / ft.maxLife).coerceIn(0f, 1f) * 255).toInt()
            textPaint.color = (ft.colorArgb.toInt() and 0x00FFFFFF) or (alphaInt shl 24)
            drawContext.canvas.nativeCanvas.drawText(
                ft.text,
                sx(ft.x),
                sy(ft.y),
                textPaint
            )
        }
    }
}

private fun DrawScope.drawParallaxLayers(
    state: WorldRuntimeState,
    scale: Float,
    viewWorldW: Float,
    viewWorldH: Float
) {
    val isSunset = state.theme == LevelTheme.SUNSET
    // Sun / Glow
    val sunCenter = Offset(size.width * 0.78f, size.height * 0.22f)
    drawCircle(
        color = if (isSunset) Color(0x66FFCC66) else Color(0x44FFF59D),
        radius = size.minDimension * 0.14f,
        center = sunCenter
    )
    drawCircle(
        color = if (isSunset) Color(0xFFFFB74D) else Color(0xFFFFF176),
        radius = size.minDimension * 0.08f,
        center = sunCenter
    )

    // Distant Rolling Hills (0.18x parallax)
    val hillColorBack = if (isSunset) Color(0xFF532B5C) else Color(0xFF5DBB63)
    val hillColorFront = if (isSunset) Color(0xFF3E2049) else Color(0xFF43A047)
    val hillSpan = 340f * scale
    val hillOffset = -((state.cameraX * 0.18f * scale) % hillSpan)
    val baseY = size.height * 0.86f
    for (i in -1..((size.width / hillSpan).toInt() + 2)) {
        val hx = hillOffset + i * hillSpan
        drawOval(
            color = hillColorBack,
            topLeft = Offset(hx, baseY - hillSpan * 0.42f),
            size = Size(hillSpan * 0.9f, hillSpan * 0.85f)
        )
        drawOval(
            color = hillColorFront,
            topLeft = Offset(hx + hillSpan * 0.45f, baseY - hillSpan * 0.28f),
            size = Size(hillSpan * 0.72f, hillSpan * 0.65f)
        )
    }

    // Clouds (0.30x parallax)
    val cloudColor = if (isSunset) Color(0xCCFFE0B2) else Color(0xEEFFFFFF)
    val cloudSpan = 280f * scale
    val cloudOffset = -((state.cameraX * 0.30f * scale) % cloudSpan)
    for (i in -1..((size.width / cloudSpan).toInt() + 2)) {
        val cx = cloudOffset + i * cloudSpan + 40f * scale
        val cy = (48f + (i % 2) * 34f) * scale
        drawRoundRect(
            color = cloudColor,
            topLeft = Offset(cx, cy),
            size = Size(72f * scale, 24f * scale),
            cornerRadius = CornerRadius(12f * scale, 12f * scale)
        )
        drawCircle(cloudColor, radius = 16f * scale, center = Offset(cx + 22f * scale, cy + 2f * scale))
        drawCircle(cloudColor, radius = 20f * scale, center = Offset(cx + 44f * scale, cy - 2f * scale))
    }
}

private fun DrawScope.drawGroundTile(x: Float, y: Float, ts: Float, hasGrassTop: Boolean, theme: LevelTheme) {
    val soil = if (theme == LevelTheme.SUNSET) Color(0xFF6D3B2C) else Color(0xFF8D4E2A)
    val soilDark = if (theme == LevelTheme.SUNSET) Color(0xFF4A251B) else Color(0xFF5D3219)
    drawRect(color = soil, topLeft = Offset(x, y), size = Size(ts + 0.8f, ts + 0.8f))
    // Pebble accents
    drawRect(color = soilDark, topLeft = Offset(x + ts * 0.18f, y + ts * 0.46f), size = Size(ts * 0.22f, ts * 0.18f))
    drawRect(color = soilDark, topLeft = Offset(x + ts * 0.62f, y + ts * 0.72f), size = Size(ts * 0.20f, ts * 0.16f))

    if (hasGrassTop) {
        val grass = if (theme == LevelTheme.SUNSET) Color(0xFFD87A38) else Color(0xFF43A047)
        val grassLight = if (theme == LevelTheme.SUNSET) Color(0xFFFFA726) else Color(0xFF66BB6A)
        drawRect(color = grass, topLeft = Offset(x, y), size = Size(ts + 0.8f, ts * 0.30f))
        drawRect(color = grassLight, topLeft = Offset(x, y), size = Size(ts + 0.8f, ts * 0.12f))
    }
}

private fun DrawScope.drawBrickTile(x: Float, y: Float, ts: Float) {
    val mortar = Color(0xFF4E2312)
    val brick = Color(0xFFC85A32)
    val highlight = Color(0xFFE57B50)
    drawRect(color = mortar, topLeft = Offset(x, y), size = Size(ts, ts))
    val gap = ts * 0.06f
    val halfH = (ts - gap * 3f) / 2f
    // Top row (2 half bricks)
    val halfW = (ts - gap * 3f) / 2f
    drawRect(brick, Offset(x + gap, y + gap), Size(halfW, halfH))
    drawRect(highlight, Offset(x + gap, y + gap), Size(halfW, gap))
    drawRect(brick, Offset(x + gap * 2f + halfW, y + gap), Size(halfW, halfH))
    drawRect(highlight, Offset(x + gap * 2f + halfW, y + gap), Size(halfW, gap))
    // Bottom row (offset)
    drawRect(brick, Offset(x + gap, y + gap * 2f + halfH), Size(ts - gap * 2f, halfH))
    drawRect(highlight, Offset(x + gap, y + gap * 2f + halfH), Size(ts - gap * 2f, gap))
}

private fun DrawScope.drawQuestionTile(
    x: Float, y: Float, ts: Float, elapsed: Float, isPower: Boolean, paint: Paint
) {
    val pulse = (sin(elapsed * 6f) * 0.5f + 0.5f)
    val border = Color(0xFF7A4B00)
    val fill = if (isPower) {
        Color(0xFFFFB300).copy(alpha = 0.9f + pulse * 0.1f)
    } else {
        Color(0xFFFFCA28)
    }
    val inner = Color(0xFFFFE082)
    drawRoundRect(border, Offset(x, y), Size(ts, ts), CornerRadius(ts * 0.12f, ts * 0.12f))
    drawRoundRect(fill, Offset(x + ts * 0.07f, y + ts * 0.07f), Size(ts * 0.86f, ts * 0.86f), CornerRadius(ts * 0.08f, ts * 0.08f))
    drawRect(inner, Offset(x + ts * 0.14f, y + ts * 0.12f), Size(ts * 0.72f, ts * 0.10f))

    // Rivets
    val rivet = Color(0xFF8D5500)
    val rOff = ts * 0.16f
    val rSize = ts * 0.07f
    drawCircle(rivet, rSize, Offset(x + rOff, y + rOff))
    drawCircle(rivet, rSize, Offset(x + ts - rOff, y + rOff))
    drawCircle(rivet, rSize, Offset(x + rOff, y + ts - rOff))
    drawCircle(rivet, rSize, Offset(x + ts - rOff, y + ts - rOff))

    paint.textSize = ts * 0.64f
    paint.color = android.graphics.Color.WHITE
    drawContext.canvas.nativeCanvas.drawText("?", x + ts * 0.5f, y + ts * 0.73f, paint)
}

private fun DrawScope.drawUsedTile(x: Float, y: Float, ts: Float) {
    drawRoundRect(Color(0xFF4A3728), Offset(x, y), Size(ts, ts), CornerRadius(ts * 0.10f, ts * 0.10f))
    drawRoundRect(Color(0xFF8C6D46), Offset(x + ts * 0.08f, y + ts * 0.08f), Size(ts * 0.84f, ts * 0.84f), CornerRadius(ts * 0.06f, ts * 0.06f))
}

private fun DrawScope.drawStoneTile(x: Float, y: Float, ts: Float) {
    drawRect(Color(0xFF475467), Offset(x, y), Size(ts + 0.5f, ts + 0.5f))
    drawRect(Color(0xFF667085), Offset(x + ts * 0.08f, y + ts * 0.08f), Size(ts * 0.84f, ts * 0.84f))
    drawRect(Color(0xFF98A2B3), Offset(x + ts * 0.08f, y + ts * 0.08f), Size(ts * 0.84f, ts * 0.12f))
}

private fun DrawScope.drawPipeTop(x: Float, y: Float, ts: Float, isLeft: Boolean) {
    val dark = Color(0xFF1B5E20)
    val mid = Color(0xFF2E7D32)
    val hi = Color(0xFF66BB6A)
    drawRect(dark, Offset(x, y), Size(ts + 0.8f, ts + 0.8f))
    drawRect(mid, Offset(x + ts * 0.06f, y + ts * 0.08f), Size(ts * 0.88f, ts * 0.84f))
    if (isLeft) {
        drawRect(hi, Offset(x + ts * 0.22f, y + ts * 0.08f), Size(ts * 0.24f, ts * 0.84f))
    }
}

private fun DrawScope.drawPipeBody(x: Float, y: Float, ts: Float, isLeft: Boolean) {
    val inset = ts * 0.10f
    val dark = Color(0xFF1B5E20)
    val mid = Color(0xFF2E7D32)
    val hi = Color(0xFF66BB6A)
    if (isLeft) {
        drawRect(dark, Offset(x + inset, y), Size(ts - inset + 0.8f, ts + 0.8f))
        drawRect(mid, Offset(x + inset + ts * 0.06f, y), Size(ts - inset - ts * 0.06f, ts + 0.8f))
        drawRect(hi, Offset(x + inset + ts * 0.20f, y), Size(ts * 0.20f, ts + 0.8f))
    } else {
        drawRect(dark, Offset(x, y), Size(ts - inset, ts + 0.8f))
        drawRect(mid, Offset(x, y), Size(ts - inset - ts * 0.06f, ts + 0.8f))
    }
}

private fun DrawScope.drawCheckpointFlag(x: Float, y: Float, scale: Float, activated: Boolean, elapsed: Float) {
    val poleH = 42f * scale
    drawRect(Color(0xFFE5E7EB), Offset(x, y), Size(3.5f * scale, poleH))
    drawCircle(Color(0xFFFFD54F), radius = 4.5f * scale, center = Offset(x + 1.75f * scale, y))
    val wave = sin(elapsed * 7f) * 2.5f * scale
    val flagColor = if (activated) Color(0xFF4CAF50) else Color(0xFFFF7043)
    val path = Path().apply {
        moveTo(x + 3.5f * scale, y + 4f * scale)
        lineTo(x + 24f * scale, y + 10f * scale + wave)
        lineTo(x + 3.5f * scale, y + 19f * scale)
        close()
    }
    drawPath(path, flagColor)
}

private fun DrawScope.drawFlagPoleTile(x: Float, y: Float, ts: Float, isTop: Boolean, reached: Boolean) {
    val poleX = x + ts * 0.44f
    drawRect(Color(0xFFE0E0E0), Offset(poleX, y), Size(ts * 0.14f, ts + 0.8f))
    if (isTop) {
        drawCircle(Color(0xFFFFD54F), radius = ts * 0.22f, center = Offset(poleX + ts * 0.07f, y))
        val flagY = if (reached) y + ts * 1.4f else y + ts * 0.15f
        val path = Path().apply {
            moveTo(poleX + ts * 0.14f, flagY)
            lineTo(poleX + ts * 1.0f, flagY + ts * 0.35f)
            lineTo(poleX + ts * 0.14f, flagY + ts * 0.72f)
            close()
        }
        drawPath(path, Color(0xFFE53935))
    }
}

private fun DrawScope.drawCastle(x: Float, y: Float, ts: Float) {
    val cx = x - ts * 0.8f
    val cy = y - ts * 1.6f
    val cw = ts * 2.8f
    val ch = ts * 2.6f
    // Main castle fortress
    drawRect(Color(0xFFB7522B), Offset(cx, cy + ts * 0.6f), Size(cw, ch - ts * 0.6f))
    // Battlements
    for (i in 0..3) {
        drawRect(Color(0xFFC85A32), Offset(cx + i * (cw / 3.6f), cy + ts * 0.35f), Size(cw / 5.2f, ts * 0.3f))
    }
    // Arched door
    drawRoundRect(
        color = Color(0xFF1A1A2E),
        topLeft = Offset(cx + cw * 0.34f, cy + ch - ts * 1.05f),
        size = Size(cw * 0.32f, ts * 1.05f),
        cornerRadius = CornerRadius(cw * 0.16f, cw * 0.16f)
    )
}

private fun DrawScope.drawCoinSprite(x: Float, y: Float, w: Float, h: Float, spinScale: Float) {
    val drawW = w * spinScale
    val cx = x + (w - drawW) * 0.5f
    drawOval(Color(0xFFB28704), Offset(cx, y), Size(drawW, h))
    drawOval(Color(0xFFFFD54F), Offset(cx + drawW * 0.10f, y + h * 0.08f), Size(drawW * 0.80f, h * 0.84f))
    drawRect(Color(0xFFFFF59D), Offset(cx + drawW * 0.38f, y + h * 0.25f), Size(drawW * 0.24f, h * 0.50f))
}

private fun DrawScope.drawPowerUp(x: Float, y: Float, size: Float, type: PowerUpType, elapsed: Float) {
    when (type) {
        PowerUpType.MUSHROOM -> {
            // Stem
            drawRoundRect(
                color = Color(0xFFFFE0B2),
                topLeft = Offset(x + size * 0.22f, y + size * 0.48f),
                size = Size(size * 0.56f, size * 0.50f),
                cornerRadius = CornerRadius(size * 0.14f, size * 0.14f)
            )
            // Red cap
            drawOval(Color(0xFFE53935), Offset(x, y), Size(size, size * 0.66f))
            // Spots
            drawCircle(Color.White, radius = size * 0.15f, center = Offset(x + size * 0.50f, y + size * 0.28f))
            drawCircle(Color.White, radius = size * 0.10f, center = Offset(x + size * 0.20f, y + size * 0.36f))
            drawCircle(Color.White, radius = size * 0.10f, center = Offset(x + size * 0.80f, y + size * 0.36f))
            // Eyes
            drawRect(Color(0xFF212121), Offset(x + size * 0.36f, y + size * 0.64f), Size(size * 0.08f, size * 0.18f))
            drawRect(Color(0xFF212121), Offset(x + size * 0.56f, y + size * 0.64f), Size(size * 0.08f, size * 0.18f))
        }
        PowerUpType.FIRE_FLOWER -> {
            // Stem & leaves
            drawRect(Color(0xFF43A047), Offset(x + size * 0.42f, y + size * 0.52f), Size(size * 0.16f, size * 0.48f))
            drawOval(Color(0xFF66BB6A), Offset(x + size * 0.12f, y + size * 0.66f), Size(size * 0.34f, size * 0.22f))
            drawOval(Color(0xFF66BB6A), Offset(x + size * 0.54f, y + size * 0.66f), Size(size * 0.34f, size * 0.22f))
            // Pulsing flame blossom
            val outer = if ((elapsed * 8f).toInt() % 2 == 0) Color(0xFFFF5722) else Color(0xFFFF9800)
            drawOval(outer, Offset(x + size * 0.10f, y + size * 0.08f), Size(size * 0.80f, size * 0.54f))
            drawOval(Color(0xFFFFEB3B), Offset(x + size * 0.24f, y + size * 0.18f), Size(size * 0.52f, size * 0.34f))
            drawOval(Color.White, Offset(x + size * 0.36f, y + size * 0.26f), Size(size * 0.28f, size * 0.18f))
        }
    }
}

private fun DrawScope.drawEnemy(x: Float, y: Float, w: Float, h: Float, en: EnemyEntity, elapsed: Float) {
    when (en.type) {
        EnemyType.GOOMBUD -> {
            if (en.state == EnemyState.SQUASHED) {
                drawRoundRect(
                    color = Color(0xFF794127),
                    topLeft = Offset(x, y + h * 0.60f),
                    size = Size(w, h * 0.40f),
                    cornerRadius = CornerRadius(h * 0.15f, h * 0.15f)
                )
                return
            }
            // Cap
            drawOval(Color(0xFF8D4E2A), Offset(x, y), Size(w, h * 0.68f))
            // Body
            drawRoundRect(
                color = Color(0xFFFFD8B0),
                topLeft = Offset(x + w * 0.20f, y + h * 0.54f),
                size = Size(w * 0.60f, h * 0.34f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Waddling feet
            val step = sin(elapsed * 12f) * (w * 0.08f)
            drawOval(Color(0xFF3E2723), Offset(x + w * 0.08f + step, y + h * 0.76f), Size(w * 0.34f, h * 0.24f))
            drawOval(Color(0xFF3E2723), Offset(x + w * 0.58f - step, y + h * 0.76f), Size(w * 0.34f, h * 0.24f))
            // Angry eyes
            drawCircle(Color.White, radius = w * 0.11f, center = Offset(x + w * 0.34f, y + h * 0.40f))
            drawCircle(Color.White, radius = w * 0.11f, center = Offset(x + w * 0.66f, y + h * 0.40f))
            drawCircle(Color.Black, radius = w * 0.055f, center = Offset(x + w * 0.36f, y + h * 0.40f))
            drawCircle(Color.Black, radius = w * 0.055f, center = Offset(x + w * 0.64f, y + h * 0.40f))
        }
        EnemyType.SHELLBACK -> {
            val isShell = en.state != EnemyState.WALKING
            if (isShell) {
                drawOval(Color(0xFF2E7D32), Offset(x, y), Size(w, h))
                drawOval(Color(0xFFA5D6A7), Offset(x + w * 0.16f, y + h * 0.16f), Size(w * 0.68f, h * 0.52f))
                drawRect(Color(0xFFFFEB3B), Offset(x + w * 0.12f, y + h * 0.62f), Size(w * 0.76f, h * 0.18f))
            } else {
                // Shell on back
                drawOval(Color(0xFF2E7D32), Offset(x + w * 0.08f, y + h * 0.16f), Size(w * 0.84f, h * 0.64f))
                // Head
                val faceLeft = en.vx < 0f
                val headX = if (faceLeft) x else x + w * 0.55f
                drawCircle(Color(0xFFFFD54F), radius = w * 0.24f, center = Offset(headX + w * 0.22f, y + h * 0.28f))
                drawCircle(Color.Black, radius = w * 0.06f, center = Offset(headX + (if (faceLeft) w * 0.14f else w * 0.30f), y + h * 0.24f))
                // Feet
                val step = sin(elapsed * 12f) * (w * 0.07f)
                drawOval(Color(0xFFFFB300), Offset(x + w * 0.14f + step, y + h * 0.74f), Size(w * 0.30f, h * 0.24f))
                drawOval(Color(0xFFFFB300), Offset(x + w * 0.54f - step, y + h * 0.74f), Size(w * 0.30f, h * 0.24f))
            }
        }
        EnemyType.SKYWING -> {
            val wingFlap = sin(en.patrolPhase * 3.5f) * (h * 0.25f)
            // Wings
            drawOval(Color.White, Offset(x + w * 0.12f, y - wingFlap * 0.5f), Size(w * 0.36f, h * 0.55f))
            drawOval(Color.White, Offset(x + w * 0.52f, y - wingFlap * 0.5f), Size(w * 0.36f, h * 0.55f))
            // Crimson body
            drawOval(Color(0xFFD32F2F), Offset(x + w * 0.10f, y + h * 0.24f), Size(w * 0.80f, h * 0.70f))
            drawCircle(Color.White, radius = w * 0.11f, center = Offset(x + w * 0.34f, y + h * 0.52f))
            drawCircle(Color.White, radius = w * 0.11f, center = Offset(x + w * 0.66f, y + h * 0.52f))
            drawCircle(Color.Black, radius = w * 0.055f, center = Offset(x + w * 0.34f, y + h * 0.52f))
            drawCircle(Color.Black, radius = w * 0.055f, center = Offset(x + w * 0.66f, y + h * 0.52f))
        }
    }
}

private fun DrawScope.drawHero(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    player: PlayerState,
    elapsed: Float
) {
    val isBlaze = player.powerState == PlayerPowerState.BLAZE
    val capColor = if (isBlaze) Color(0xFFFFF8E1) else Color(0xFFE53935)
    val overallsColor = if (isBlaze) Color(0xFFE53935) else Color(0xFF1565C0)
    val shirtColor = if (isBlaze) Color(0xFFFFB300) else Color(0xFFE53935)
    val skinColor = Color(0xFFFFCC99)
    val shoeColor = Color(0xFF5D3219)

    val stride = if (player.onGround && abs(player.vx) > 10f) sin(player.walkAnimTime) * (w * 0.18f) else 0f

    // Legs / Shoes
    drawRoundRect(
        color = shoeColor,
        topLeft = Offset(x + w * 0.12f + stride, y + h * 0.82f),
        size = Size(w * 0.34f, h * 0.18f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = shoeColor,
        topLeft = Offset(x + w * 0.54f - stride, y + h * 0.82f),
        size = Size(w * 0.34f, h * 0.18f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Overalls & Shirt
    drawRoundRect(
        color = shirtColor,
        topLeft = Offset(x + w * 0.12f, y + h * 0.44f),
        size = Size(w * 0.76f, h * 0.30f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = overallsColor,
        topLeft = Offset(x + w * 0.16f, y + h * 0.56f),
        size = Size(w * 0.68f, h * 0.30f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    // Gold buttons
    drawCircle(Color(0xFFFFD54F), radius = w * 0.06f, center = Offset(x + w * 0.30f, y + h * 0.64f))
    drawCircle(Color(0xFFFFD54F), radius = w * 0.06f, center = Offset(x + w * 0.70f, y + h * 0.64f))

    // Head
    drawRoundRect(
        color = skinColor,
        topLeft = Offset(x + w * 0.14f, y + h * 0.14f),
        size = Size(w * 0.72f, h * 0.34f),
        cornerRadius = CornerRadius(w * 0.25f, w * 0.25f)
    )

    // Cap & Brim
    drawRoundRect(
        color = capColor,
        topLeft = Offset(x + w * 0.10f, y),
        size = Size(w * 0.80f, h * 0.22f),
        cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
    )
    val brimX = if (player.facingRight) x + w * 0.40f else x - w * 0.04f
    drawRoundRect(
        color = capColor,
        topLeft = Offset(brimX, y + h * 0.14f),
        size = Size(w * 0.64f, h * 0.08f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Eye & Mustache oriented by facingRight
    val eyeX = if (player.facingRight) x + w * 0.66f else x + w * 0.34f
    drawCircle(Color(0xFF1A1A1A), radius = w * 0.07f, center = Offset(eyeX, y + h * 0.29f))
    val stacheX = if (player.facingRight) x + w * 0.46f else x + w * 0.16f
    drawRoundRect(
        color = Color(0xFF4E2712),
        topLeft = Offset(stacheX, y + h * 0.37f),
        size = Size(w * 0.38f, h * 0.07f),
        cornerRadius = CornerRadius(3f, 3f)
    )

    // Raised jump arm
    if (!player.onGround) {
        val armX = if (player.facingRight) x + w * 0.78f else x + w * 0.04f
        drawRoundRect(
            color = shirtColor,
            topLeft = Offset(armX, y + h * 0.28f),
            size = Size(w * 0.18f, h * 0.24f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}
