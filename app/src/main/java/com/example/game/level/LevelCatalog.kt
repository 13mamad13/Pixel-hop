package com.example.game.level

import com.example.game.model.CoinEntity
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.LevelDefinition
import com.example.game.model.LevelTheme
import com.example.game.model.PhysicsConfig.TILE_SIZE
import com.example.game.model.TileType

/**
 * Handcrafted Mario-inspired levels built from readable ASCII maps.
 *
 * Legend:
 *  . = Empty sky
 *  # = Ground turf & soil
 *  B = Brick block (breakable when Super/Blaze)
 *  ? = Question block (Coin)
 *  P = Question block (Power-up: Mushroom -> Fire Flower)
 *  S = Solid stone block
 *  L / R = Pipe Top Left / Right
 *  l / r = Pipe Body Left / Right
 *  o = Collectible spinning coin
 *  G = Goombud (walking patrol enemy)
 *  K = Shellback (koopa-style shell enemy)
 *  F = Skywing (hovering flying enemy)
 *  C = Checkpoint flag position
 *  W = Goal Flagpole column (extends downward)
 *  M = Goal Castle landmark
 */
object LevelCatalog {

    val levels: List<LevelDefinition> by lazy {
        listOf(
            buildWorld1_1(),
            buildWorld1_2()
        )
    }

    private fun buildWorld1_1(): LevelDefinition {
        // 15 rows high, 128 cols wide
        // Sections:
        //  0..15  : Start zone + coin arc
        // 16..31  : Tutorial ? blocks + first Mushroom power-up
        // 32..49  : First Goombud teach moment + stepped warp pipes
        // 50..71  : Elevated brick bridge over pit + coin trail
        // 72..81  : Mid-level Checkpoint Flag
        // 82..106 : Shellback + Skywing terrace challenge + high brick path
        // 107..127: Final stone staircase, Goal Flagpole & Castle
        val rows = listOf(
            "................................................................................................................................", // 0
            "................................................................................................................................", // 1
            "................................................................................................................................", // 2
            "................................................................................................................................", // 3
            "........................................................oooo....................................................................", // 4
            ".........................P........................................................BBBB..P.BBBB..................................", // 5
            "................................................................................................................................", // 6
            ".............ooo.........................................................................................S......................", // 7
            "..........?.......?B?B?......................................BBBB.......................................SS......................", // 8
            "........................................oo..............oo..............ooo............K...............SSS.........W............", // 9
            "..............................LR........LR......LR......LR..............C.........F...................SSSS.........W............", // 10
            ".....ooo...............G......lr........lr......lr......lr......G.......S......G.........K...........SSSSS.........W.....M......", // 11
            "########################################################..######################################################################", // 12
            "########################################################..######################################################################", // 13
            "########################################################..######################################################################"  // 14
        )
        // Add a second wider pit between cols 92..94 and refine enemy spacing cleanly
        val patchedRows = rows.toMutableList()
        patchedRows[8]  = "..........?.......?B?B?......................................BBBB.............o.o.o.....................SS......................"
        patchedRows[9]  = "........................................oo..............oo............................K................SSS.........W............"
        patchedRows[10] = "..............................LR........LR......LR......LR.............C..........F...................SSSS.........W............"
        patchedRows[11] = ".....ooo...............G......lr........lr......lr......lr......G......S.......G.........K...........SSSSS.........W.....M......"
        patchedRows[12] = "########################################################..###############################...####################################"
        patchedRows[13] = "########################################################..###############################...####################################"
        patchedRows[14] = "########################################################..###############################...####################################"

        return parseAsciiLevel(
            index = 0,
            worldCode = "1-1",
            title = "Sunlit Meadow",
            theme = LevelTheme.MEADOW,
            rows = patchedRows,
            spawnCol = 3,
            spawnRow = 10
        )
    }

    private fun buildWorld1_2(): LevelDefinition {
        // Sunset Skyway: aerial gaps, Skywings, paired Shellbacks, Fire Flower block, and high platforms
        val rows = listOf(
            "........................................................................................................................................", // 0
            "........................................................................................................................................", // 1
            "........................................................................................................................................", // 2
            "........................................................................................................................................", // 3
            "..................................................oooo..................................................................................", // 4
            "....................P...............................................................BBBB..P..BBBB.......................................", // 5
            ".............................................BBBBBBBB...................................................................................", // 6
            "............ooo................................................................................................S........................", // 7
            ".........B?B?B...............................................o.o.o.........?B?................................SS........................", // 8
            ".................................F....................................................K...........F..........SSS...........W............", // 9
            ".......................LR..................LR...............LR......C......LR...............................SSSS...........W............", // 10
            ".....ooo.........G.....lr........G.........lr........K......lr......S......lr......G.......K...............SSSSS...........W.....M......", // 11
            "##################...#########################...################..##################################...################################", // 12
            "##################...#########################...################..##################################...################################", // 13
            "##################...#########################...################..##################################...################################"  // 14
        )
        return parseAsciiLevel(
            index = 1,
            worldCode = "1-2",
            title = "Sunset Skyway",
            theme = LevelTheme.SUNSET,
            rows = rows,
            spawnCol = 3,
            spawnRow = 10
        )
    }

    private fun parseAsciiLevel(
        index: Int,
        worldCode: String,
        title: String,
        theme: LevelTheme,
        rows: List<String>,
        spawnCol: Int,
        spawnRow: Int
    ): LevelDefinition {
        val heightRows = rows.size
        val widthCols = rows.maxOf { it.length }
        val grid = MutableList(heightRows) { MutableList(widthCols) { TileType.EMPTY } }
        val coins = mutableListOf<CoinEntity>()
        val enemies = mutableListOf<EnemyEntity>()

        var coinId = 1
        var enemyId = 1
        var checkpointCol = widthCols / 2
        var checkpointRow = 10
        var goalCol = widthCols - 10

        for (r in 0 until heightRows) {
            val rowStr = rows[r]
            for (c in 0 until widthCols) {
                val ch = if (c < rowStr.length) rowStr[c] else '.'
                val worldX = c * TILE_SIZE
                val worldY = r * TILE_SIZE

                when (ch) {
                    '#' -> grid[r][c] = TileType.GROUND
                    'B' -> grid[r][c] = TileType.BRICK
                    '?' -> grid[r][c] = TileType.QUESTION_COIN
                    'P' -> grid[r][c] = TileType.QUESTION_POWER
                    'S' -> grid[r][c] = TileType.STONE
                    'L' -> grid[r][c] = TileType.PIPE_TOP_L
                    'R' -> grid[r][c] = TileType.PIPE_TOP_R
                    'l' -> grid[r][c] = TileType.PIPE_BODY_L
                    'r' -> grid[r][c] = TileType.PIPE_BODY_R
                    'W' -> {
                        grid[r][c] = TileType.FLAG_POLE
                        goalCol = c
                    }
                    'M' -> grid[r][c] = TileType.CASTLE
                    'C' -> {
                        checkpointCol = c
                        checkpointRow = r
                    }
                    'o' -> {
                        coins += CoinEntity(
                            id = coinId++,
                            x = worldX + 6f,
                            y = worldY + 5f,
                            bobPhase = (c * 0.45f)
                        )
                    }
                    'G' -> {
                        enemies += EnemyEntity(
                            id = enemyId++,
                            type = EnemyType.GOOMBUD,
                            x = worldX + 3f,
                            y = worldY + 6f,
                            vx = -52f,
                            width = 26f,
                            height = 26f
                        )
                    }
                    'K' -> {
                        enemies += EnemyEntity(
                            id = enemyId++,
                            type = EnemyType.SHELLBACK,
                            x = worldX + 3f,
                            y = worldY + 4f,
                            vx = -60f,
                            width = 26f,
                            height = 28f
                        )
                    }
                    'F' -> {
                        enemies += EnemyEntity(
                            id = enemyId++,
                            type = EnemyType.SKYWING,
                            x = worldX + 2f,
                            y = worldY,
                            vx = -46f,
                            baseY = worldY,
                            patrolPhase = c * 0.6f,
                            width = 28f,
                            height = 24f
                        )
                    }
                }
            }
        }

        return LevelDefinition(
            index = index,
            worldCode = worldCode,
            title = title,
            theme = theme,
            widthCols = widthCols,
            heightRows = heightRows,
            initialTiles = grid.map { it.toList() },
            coins = coins,
            enemies = enemies,
            spawnCol = spawnCol,
            spawnRow = spawnRow,
            checkpointCol = checkpointCol,
            checkpointRow = checkpointRow,
            goalCol = goalCol
        )
    }
}
