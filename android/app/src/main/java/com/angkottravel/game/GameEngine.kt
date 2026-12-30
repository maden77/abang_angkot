package com.angkottravel.game

import android.content.Context
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class GameMode { MENU, PLAYING, PAUSED, GAME_OVER }

data class AngkotLivery(
    val id: String,
    val code: String,
    val name: String,
    val route: String,
    val body: Color,
    val stripe: Color,
    val roof: Color,
    val trim: Color
)

data class Destination(
    val id: String,
    val label: String,
    val color: Color,
    val bg: Color,
    val fare: Int
)

enum class EntityKind { CAR, MOTOR, POTHOLE, CART, FUEL, COIN }

data class RoadEntity(
    val kind: EntityKind,
    var x: Float,
    var y: Float,
    val w: Float,
    val h: Float,
    var speed: Float = 0f,
    val color: Color = Color.Gray,
    var swerve: Float = 0f
)

enum class RoadsideKind { PASSENGER, STOP }

data class RoadsideItem(
    val kind: RoadsideKind,
    val side: Int, // -1 kiri, 1 kanan
    val x: Float,
    var y: Float,
    val dest: Destination,
    var used: Boolean = false,
    var excited: Boolean = false,
    val shirt: Color = Color.Cyan,
    var wavePhase: Float = 0f,
    val variant: Int = 0
)

data class FloatText(
    val x: Float,
    var y: Float,
    val text: String,
    val color: Color,
    var life: Float = 1.0f
)

data class HornWave(
    val x: Float,
    val y: Float,
    var radius: Float = 20f,
    val maxRadius: Float = 260f
)

object GameConfig {
    const val NUM_LANES = 4
    const val MAX_CAPACITY = 8

    val liveries = listOf(
        AngkotLivery("biru", "01", "Biru 01", "Trayek 01 · Pasar → Terminal", Color(0xFF0EA5E9), Color(0xFFFACC15), Color(0xFFE0F2FE), Color(0xFF0369A1)),
        AngkotLivery("hijau", "02", "Hijau 02", "Trayek 02 · Kampus → Mall", Color(0xFF10B981), Color(0xFFFEF08A), Color(0xFFD1FAE5), Color(0xFF047857)),
        AngkotLivery("oranye", "03", "Oranye 03", "Trayek 03 · Stasiun → Pantai", Color(0xFFF97316), Color(0xFFFFFFFF), Color(0xFFFFEDD5), Color(0xFFC2410C)),
        AngkotLivery("merah", "04", "Travel 04", "Trayek 04 · Ekspres Antarkota", Color(0xFFE11D48), Color(0xFFFDE047), Color(0xFFFFE4E6), Color(0xFF9F1239))
    )

    val destinations = listOf(
        Destination("pasar", "PASAR", Color(0xFFF59E0B), Color(0xFFFEF3C7), 5000),
        Destination("stasiun", "STASIUN", Color(0xFF3B82F6), Color(0xFFDBEAFE), 6000),
        Destination("kampus", "KAMPUS", Color(0xFF10B981), Color(0xFFD1FAE5), 7000),
        Destination("mall", "MALL", Color(0xFFEC4899), Color(0xFFFCE7F3), 9000)
    )
}

class GameEngine(private val context: Context) {
    private val prefs = context.getSharedPreferences("abang_angkot_prefs", Context.MODE_PRIVATE)

    var mode: GameMode = GameMode.MENU
    var width: Float = 1080f
    var height: Float = 1920f
    var roadLeft: Float = 140f
    var roadRight: Float = 940f
    var roadWidth: Float = 800f
    var laneWidth: Float = 200f

    // Persistent data
    var bank: Int = prefs.getInt("bank", 0)
    var bestRun: Int = prefs.getInt("bestRun", 0)
    var liveryIndex: Int = prefs.getInt("liveryIndex", 0).coerceIn(0, GameConfig.liveries.lastIndex)
    var engineLvl: Int = prefs.getInt("engineLvl", 0)
    var tankLvl: Int = prefs.getInt("tankLvl", 0)
    var hornLvl: Int = prefs.getInt("hornLvl", 0)
    var armorLvl: Int = prefs.getInt("armorLvl", 0)

    // Run state
    var scrollOffset: Float = 0f
    var elapsed: Float = 0f
    var tripMoney: Float = 0f
    var tripPassengers: Int = 0
    var distanceM: Float = 0f
    var fuel: Float = 100f
    var lives: Int = 3
    var maxLives: Int = 3
    var combo: Int = 0
    var comboTimer: Float = 0f
    var invulnTimer: Float = 0f
    var hornCooldown: Float = 0f
    var hornWave: HornWave? = null
    var shakeTimer: Float = 0f
    var gameOverReason: String = ""
    var isNewRecord: Boolean = false

    // Input
    var gasPressed: Boolean = false
    var brakePressed: Boolean = false

    // Player
    var targetLane: Int = 1
    var playerX: Float = 0f
    var playerY: Float = 0f
    var playerTilt: Float = 0f
    var speed: Float = 520f
    val playerW: Float = 92f
    val playerH: Float = 172f

    val onboard = mutableListOf<Destination>()
    val entities = mutableListOf<RoadEntity>()
    val roadside = mutableListOf<RoadsideItem>()
    val floatTexts = mutableListOf<FloatText>()

    private var trafficTimer = 1.0f
    private var obstacleTimer = 2.0f
    private var passTimer = 1.2f
    private var stopTimer = 5.5f
    private var fuelTimer = 7.5f
    private var coinTimer = 2.0f

    val currentLivery: AngkotLivery
        get() = GameConfig.liveries[liveryIndex]

    fun onSizeChanged(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        width = w
        height = h
        roadWidth = (w * 0.78f).coerceAtMost(920f)
        roadLeft = (w - roadWidth) / 2f
        roadRight = roadLeft + roadWidth
        laneWidth = roadWidth / GameConfig.NUM_LANES
        playerY = h - (h * 0.25f)
        playerX = getLaneX(targetLane)
    }

    fun getLaneX(lane: Int): Float = roadLeft + laneWidth * (lane + 0.5f)

    fun savePrefs() {
        prefs.edit()
            .putInt("bank", bank)
            .putInt("bestRun", bestRun)
            .putInt("liveryIndex", liveryIndex)
            .putInt("engineLvl", engineLvl)
            .putInt("tankLvl", tankLvl)
            .putInt("hornLvl", hornLvl)
            .putInt("armorLvl", armorLvl)
            .apply()
    }

    fun selectLivery(index: Int) {
        liveryIndex = index.coerceIn(0, GameConfig.liveries.lastIndex)
        savePrefs()
        SoundEffects.coin()
    }

    fun upgradeCost(base: Int, lvl: Int): Int =
        (base * Math.pow(1.65, lvl.toDouble())).toInt()

    fun buyUpgrade(type: String): Boolean {
        when (type) {
            "engine" -> {
                val c = upgradeCost(25000, engineLvl)
                if (engineLvl < 5 && bank >= c) { bank -= c; engineLvl++; savePrefs(); SoundEffects.pickup(); return true }
            }
            "tank" -> {
                val c = upgradeCost(30000, tankLvl)
                if (tankLvl < 5 && bank >= c) { bank -= c; tankLvl++; savePrefs(); SoundEffects.pickup(); return true }
            }
            "horn" -> {
                val c = upgradeCost(20000, hornLvl)
                if (hornLvl < 5 && bank >= c) { bank -= c; hornLvl++; savePrefs(); SoundEffects.pickup(); return true }
            }
            "armor" -> {
                val c = upgradeCost(40000, armorLvl)
                if (armorLvl < 3 && bank >= c) { bank -= c; armorLvl++; savePrefs(); SoundEffects.pickup(); return true }
            }
        }
        return false
    }

    fun startGame() {
        maxLives = 3 + armorLvl
        lives = maxLives
        fuel = 100f
        tripMoney = 0f
        tripPassengers = 0
        distanceM = 0f
        combo = 0
        comboTimer = 0f
        invulnTimer = 0f
        hornCooldown = 0f
        hornWave = null
        shakeTimer = 0f
        elapsed = 0f
        isNewRecord = false
        targetLane = 1
        playerX = getLaneX(1)
        playerY = height - (height * 0.25f)
        playerTilt = 0f
        speed = 540f + engineLvl * 45f
        gasPressed = false
        brakePressed = false
        onboard.clear()
        entities.clear()
        roadside.clear()
        floatTexts.clear()
        trafficTimer = 1.0f
        obstacleTimer = 2.0f
        passTimer = 1.2f
        stopTimer = 5.5f
        fuelTimer = 7.5f
        coinTimer = 2.0f
        mode = GameMode.PLAYING
    }

    fun steer(dir: Int) {
        if (mode != GameMode.PLAYING) return
        val next = (targetLane + dir).coerceIn(0, GameConfig.NUM_LANES - 1)
        if (next != targetLane) {
            targetLane = next
            playerTilt = dir * 10f
        }
    }

    fun triggerHorn() {
        if (mode != GameMode.PLAYING || hornCooldown > 0f) return
        val cd = max(1.1f, 2.8f - hornLvl * 0.3f)
        hornCooldown = cd
        val range = 360f + hornLvl * 75f
        hornWave = HornWave(playerX, playerY - playerH * 0.35f, 30f, range)
        val useTelolet = hornLvl >= 2 && Random.nextFloat() < 0.65f
        SoundEffects.horn(useTelolet)
        floatTexts.add(FloatText(playerX, playerY - 120f, if (useTelolet) "TELOLET!" else "TIN-TIN!", Color(0xFFFDE047)))

        entities.forEach { e ->
            if ((e.kind == EntityKind.MOTOR || e.kind == EntityKind.CAR) &&
                hypot(e.x - playerX, e.y - playerY) < range && e.y < playerY + 80f
            ) {
                if (e.kind == EntityKind.MOTOR) {
                    e.swerve = if (e.x >= playerX) 1f else -1f
                } else {
                    e.speed *= 0.8f
                }
            }
        }
        roadside.forEach { r ->
            if (r.kind == RoadsideKind.PASSENGER && !r.used && hypot(r.x - playerX, r.y - playerY) < range + 80f) {
                r.excited = true
            }
        }
    }

    fun update(dt: Float) {
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        if (mode == GameMode.MENU || mode == GameMode.GAME_OVER) {
            scrollOffset += 340f * clampedDt
            return
        }
        if (mode == GameMode.PAUSED) return

        elapsed += clampedDt
        val baseSpd = 540f + engineLvl * 45f
        val maxSpd = 920f + engineLvl * 70f
        val difficulty = 1f + min(0.8f, distanceM / 12000f)
        val targetSpd = when {
            brakePressed -> max(270f, baseSpd * 0.52f)
            gasPressed -> maxSpd * min(1.2f, difficulty)
            else -> baseSpd * difficulty
        }
        speed += (targetSpd - speed) * min(1f, clampedDt * 5f)
        scrollOffset += speed * clampedDt
        distanceM += speed * clampedDt * 0.16f
        if (gasPressed) tripMoney += clampedDt * 55f

        val drain = (2.1f - tankLvl * 0.24f) * (if (gasPressed) 1.25f else if (brakePressed) 0.65f else 1f)
        fuel -= drain * clampedDt
        if (fuel <= 0f) {
            fuel = 0f
            finishRun("Bensin habis di tengah jalan!")
            return
        }

        if (invulnTimer > 0f) invulnTimer -= clampedDt
        if (comboTimer > 0f) {
            comboTimer -= clampedDt
            if (comboTimer <= 0f) combo = 0
        }
        if (hornCooldown > 0f) hornCooldown = max(0f, hornCooldown - clampedDt)
        if (shakeTimer > 0f) shakeTimer -= clampedDt
        hornWave?.let {
            it.radius += 1050f * clampedDt
            if (it.radius >= it.maxRadius) hornWave = null
        }

        val desiredX = getLaneX(targetLane)
        val dx = desiredX - playerX
        playerX += dx * min(1f, clampedDt * 13f)
        playerTilt += ((dx * 0.06f) - playerTilt) * min(1f, clampedDt * 12f)

        // Spawners
        trafficTimer -= clampedDt
        if (trafficTimer <= 0f) {
            spawnTraffic()
            trafficTimer = max(0.65f, 1.55f - distanceM / 20000f) * (0.85f + Random.nextFloat() * 0.4f)
        }
        obstacleTimer -= clampedDt
        if (obstacleTimer <= 0f) {
            spawnObstacle()
            obstacleTimer = max(1.3f, 2.7f - distanceM / 22000f)
        }
        fuelTimer -= clampedDt
        if (fuelTimer <= 0f) {
            spawnItem(EntityKind.FUEL)
            fuelTimer = if (fuel < 40f) 5.0f else 8.5f
        }
        coinTimer -= clampedDt
        if (coinTimer <= 0f) {
            spawnItem(EntityKind.COIN)
            coinTimer = 2.1f + Random.nextFloat() * 1.4f
        }
        passTimer -= clampedDt
        if (passTimer <= 0f) {
            spawnPassenger()
            passTimer = 1.9f + Random.nextFloat() * 1.2f
        }
        stopTimer -= clampedDt
        if (stopTimer <= 0f) {
            spawnStop()
            stopTimer = if (onboard.isNotEmpty()) 4.8f else 7.5f
        }

        // Entities
        val itE = entities.iterator()
        while (itE.hasNext()) {
            val e = itE.next()
            if (e.kind == EntityKind.CAR || e.kind == EntityKind.MOTOR) {
                e.y += (speed - e.speed) * clampedDt
                if (e.swerve != 0f) {
                    e.x = (e.x + e.swerve * 240f * clampedDt).coerceIn(roadLeft + 30f, roadRight - 30f)
                }
            } else {
                e.y += speed * clampedDt
            }

            if (e.y > height + 220f || e.y < -350f) {
                itE.remove()
                continue
            }

            val hitX = abs(e.x - playerX) < (e.w + playerW) * 0.40f
            val hitY = abs(e.y - playerY) < (e.h + playerH) * 0.40f
            if (hitX && hitY) {
                when (e.kind) {
                    EntityKind.FUEL -> {
                        fuel = min(100f, fuel + 32f)
                        SoundEffects.fuel()
                        floatTexts.add(FloatText(playerX, playerY - 95f, "+BENSIN", Color(0xFF4ADE80)))
                        itE.remove()
                    }
                    EntityKind.COIN -> {
                        tripMoney += 1500f
                        SoundEffects.coin()
                        floatTexts.add(FloatText(e.x, e.y - 40f, "+Rp 1.500", Color(0xFFFDE047)))
                        itE.remove()
                    }
                    else -> if (invulnTimer <= 0f) {
                        lives--
                        combo = 0
                        invulnTimer = 1.45f
                        speed *= 0.62f
                        shakeTimer = 0.28f
                        SoundEffects.crash()
                        val msg = when (e.kind) {
                            EntityKind.POTHOLE -> "JEDAG! LOBANG!"
                            EntityKind.CART -> "NABRAK GEROBAK!"
                            else -> "BRAK!"
                        }
                        floatTexts.add(FloatText(playerX, playerY - 90f, msg, Color(0xFFFB7185)))
                        itE.remove()
                        if (lives <= 0) {
                            finishRun("Angkot mogok kebanyakan nabrak!")
                            return
                        }
                    }
                }
            }
        }

        // Roadside
        val itR = roadside.iterator()
        while (itR.hasNext()) {
            val r = itR.next()
            r.y += speed * clampedDt
            r.wavePhase += clampedDt * 8f
            if (r.y > height + 220f) {
                itR.remove()
                continue
            }
            val nearSide = (r.side == -1 && targetLane == 0) || (r.side == 1 && targetLane == GameConfig.NUM_LANES - 1)
            val nearY = abs(r.y - playerY) < 150f

            if (r.kind == RoadsideKind.PASSENGER && !r.used && nearSide && nearY) {
                r.used = true
                if (onboard.size < GameConfig.MAX_CAPACITY) {
                    onboard.add(r.dest)
                    val tip = if (r.excited) 2000 else 1000
                    tripMoney += tip
                    SoundEffects.pickup()
                    floatTexts.add(FloatText(playerX, playerY - 110f, "NAIK! (${r.dest.label})", Color(0xFF7DD3FC)))
                } else {
                    floatTexts.add(FloatText(playerX, playerY - 100f, "PENUH! (8/8)", Color(0xFFF87171)))
                }
            } else if (r.kind == RoadsideKind.STOP && !r.used && nearSide && abs(r.y - playerY) < 170f) {
                val count = onboard.count { it.id == r.dest.id }
                if (count > 0) {
                    r.used = true
                    onboard.removeAll { it.id == r.dest.id }
                    tripPassengers += count
                    combo += count
                    comboTimer = 8f
                    val mult = 1f + min(1.5f, (combo - 1) * 0.15f)
                    val earned = (count * r.dest.fare * mult).toInt()
                    tripMoney += earned
                    SoundEffects.dropoff()
                    floatTexts.add(FloatText(playerX, playerY - 120f, "KIRI! +Rp ${formatRp(earned)}", Color(0xFF4ADE80)))
                }
            }
        }

        // Float texts
        val itF = floatTexts.iterator()
        while (itF.hasNext()) {
            val ft = itF.next()
            ft.y -= 120f * clampedDt
            ft.life -= clampedDt
            if (ft.life <= 0f) itF.remove()
        }
    }

    private fun finishRun(reason: String) {
        mode = GameMode.GAME_OVER
        gameOverReason = reason
        SoundEffects.gameOver()
        val earned = tripMoney.toInt()
        bank += earned
        isNewRecord = earned > bestRun
        if (isNewRecord) bestRun = earned
        savePrefs()
    }

    private fun spawnTraffic() {
        val lane = Random.nextInt(GameConfig.NUM_LANES)
        val x = getLaneX(lane)
        if (entities.any { it.y < 240f && abs(it.x - x) < laneWidth * 0.7f }) return
        if (Random.nextFloat() < 0.45f) {
            entities.add(
                RoadEntity(
                    EntityKind.MOTOR, x, -160f, 44f, 88f,
                    speed = 190f + Random.nextFloat() * 140f,
                    color = listOf(Color(0xFFEF4444), Color(0xFF22C55E), Color(0xFF1E293B), Color(0xFFF59E0B)).random()
                )
            )
        } else {
            entities.add(
                RoadEntity(
                    EntityKind.CAR, x, -200f, 84f, 152f,
                    speed = 120f + Random.nextFloat() * 120f,
                    color = listOf(Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFFDC2626), Color(0xFF2563EB)).random()
                )
            )
        }
    }

    private fun spawnObstacle() {
        val lane = Random.nextInt(GameConfig.NUM_LANES)
        val x = getLaneX(lane)
        if (entities.any { it.y < 200f && abs(it.x - x) < laneWidth * 0.75f }) return
        if (Random.nextFloat() < 0.6f) {
            entities.add(RoadEntity(EntityKind.POTHOLE, x, -90f, 76f, 52f))
        } else {
            entities.add(RoadEntity(EntityKind.CART, x, -120f, 72f, 96f))
        }
    }

    private fun spawnItem(kind: EntityKind) {
        val lane = Random.nextInt(GameConfig.NUM_LANES)
        val x = getLaneX(lane)
        entities.add(RoadEntity(kind, x, -90f, 58f, 64f))
    }

    private fun spawnPassenger() {
        val side = if (Random.nextBoolean()) -1 else 1
        val x = if (side == -1) roadLeft - 48f else roadRight + 48f
        if (roadside.any { it.y < 260f && it.side == side }) return
        roadside.add(
            RoadsideItem(
                RoadsideKind.PASSENGER,
                side,
                x,
                -100f,
                GameConfig.destinations.random(),
                shirt = listOf(Color(0xFFF43F5E), Color(0xFF3B82F6), Color(0xFFEAB308), Color(0xFF8B5CF6)).random(),
                variant = Random.nextInt(4)
            )
        )
    }

    private fun spawnStop() {
        val dest = if (onboard.isNotEmpty() && Random.nextFloat() < 0.85f) {
            onboard.random()
        } else {
            GameConfig.destinations.random()
        }
        val side = if (Random.nextBoolean()) -1 else 1
        val x = if (side == -1) roadLeft - 56f else roadRight + 56f
        if (roadside.any { it.y < 320f && it.side == side }) return
        roadside.add(RoadsideItem(RoadsideKind.STOP, side, x, -160f, dest))
    }
}

fun formatRp(amount: Int): String =
    amount.toString().reversed().chunked(3).joinToString(".").reversed()
