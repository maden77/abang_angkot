package com.angkottravel.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AbangAngkotGameScreen() {
    val context = LocalContext.current
    val engine = remember { GameEngine(context) }

    // Load all game sprite assets from res/drawable/
    val bgJalan = ImageBitmap.imageResource(R.drawable.bg_jalan_kota)
    val sprAngkot = ImageBitmap.imageResource(R.drawable.sprite_angkot_biru)
    val sprMotor = ImageBitmap.imageResource(R.drawable.sprite_motor_ojek)
    val sprMobil = ImageBitmap.imageResource(R.drawable.sprite_mobil_putih)
    val sprGerobak = ImageBitmap.imageResource(R.drawable.sprite_gerobak_bakso)
    val sprLobang = ImageBitmap.imageResource(R.drawable.sprite_lobang_jalan)
    val sprBensin = ImageBitmap.imageResource(R.drawable.sprite_bensin)
    val sprKoin = ImageBitmap.imageResource(R.drawable.sprite_koin_emas)
    val sprHalte = ImageBitmap.imageResource(R.drawable.sprite_halte_biru)
    val sprPenumpangList = listOf(
        ImageBitmap.imageResource(R.drawable.penumpang_pelajar),
        ImageBitmap.imageResource(R.drawable.penumpang_ibu),
        ImageBitmap.imageResource(R.drawable.penumpang_batik),
        ImageBitmap.imageResource(R.drawable.penumpang_traveler)
    )

    var tick by remember { mutableIntStateOf(0) }
    var showGarage by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(SoundEffects.muted) }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else (now - lastNanos) / 1_000_000_000f
                lastNanos = now
                engine.update(dt)
                tick++
            }
        }
    }

    val textPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .pointerInput(Unit) {
                var dragAccum = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                        if (dragAccum > 70f) {
                            engine.steer(1)
                            dragAccum = 0f
                        } else if (dragAccum < -70f) {
                            engine.steer(-1)
                            dragAccum = 0f
                        }
                    }
                )
            }
    ) {
        val frame = tick

        Canvas(modifier = Modifier.fillMaxSize()) {
            engine.onSizeChanged(size.width, size.height)
            @Suppress("UNUSED_EXPRESSION") frame

            val w = size.width
            val h = size.height
            val rl = engine.roadLeft
            val rr = engine.roadRight
            val lw = engine.laneWidth

            // 1. Seamless scrolling city & road background (bg_jalan_kota.jpg)
            val tileH = (w * bgJalan.height.toFloat() / bgJalan.width.toFloat()).coerceAtLeast(h)
            val scrollY = engine.scrollOffset % tileH
            var drawY = scrollY - tileH
            while (drawY < h) {
                drawImage(
                    image = bgJalan,
                    dstOffset = IntOffset(0, drawY.roundToInt()),
                    dstSize = IntSize(w.roundToInt(), tileH.roundToInt() + 2)
                )
                drawY += tileH
            }

            // 2. Roadside stops (Halte) & waving Indonesian passengers
            engine.roadside.forEach { r ->
                if (r.kind == RoadsideKind.STOP) {
                    val wantHere = engine.onboard.any { it.id == r.dest.id }
                    val bayX = if (r.side == -1) rl else rr - lw
                    drawRect(
                        color = r.dest.color.copy(alpha = if (wantHere) 0.45f else 0.22f),
                        topLeft = Offset(bayX, r.y - 75f),
                        size = Size(lw, 150f)
                    )
                    drawImage(
                        image = sprHalte,
                        dstOffset = IntOffset((r.x - 56f).roundToInt(), (r.y - 56f).roundToInt()),
                        dstSize = IntSize(112, 112)
                    )
                    drawRoundRect(
                        color = r.dest.color,
                        topLeft = Offset(r.x - 46f, r.y + 42f),
                        size = Size(92f, 28f),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                    textPaint.textSize = 18f
                    textPaint.color = android.graphics.Color.WHITE
                    drawContext.canvas.nativeCanvas.drawText(r.dest.label, r.x, r.y + 62f, textPaint)
                } else if (!r.used) {
                    val bob = sin(r.wavePhase) * 6f
                    val pImg = sprPenumpangList[r.variant.coerceIn(0, sprPenumpangList.lastIndex)]
                    val pSize = 96
                    drawImage(
                        image = pImg,
                        dstOffset = IntOffset((r.x - pSize / 2f).roundToInt(), (r.y - pSize / 2f + bob).roundToInt()),
                        dstSize = IntSize(pSize, pSize)
                    )
                    drawRoundRect(
                        color = r.dest.bg,
                        topLeft = Offset(r.x - 44f, r.y - 78f + bob),
                        size = Size(88f, 28f),
                        cornerRadius = CornerRadius(9f, 9f)
                    )
                    textPaint.textSize = 17f
                    textPaint.color = android.graphics.Color.BLACK
                    drawContext.canvas.nativeCanvas.drawText(r.dest.label, r.x, r.y - 58f + bob, textPaint)
                }
            }

            // 3. Traffic, obstacles, fuel & coins using sprites
            engine.entities.forEach { e ->
                when (e.kind) {
                    EntityKind.CAR -> {
                        drawImage(
                            image = sprMobil,
                            dstOffset = IntOffset((e.x - 68f).roundToInt(), (e.y - 84f).roundToInt()),
                            dstSize = IntSize(136, 168),
                            colorFilter = ColorFilter.tint(e.color.copy(alpha = 0.25f))
                        )
                    }
                    EntityKind.MOTOR -> {
                        drawImage(
                            image = sprMotor,
                            dstOffset = IntOffset((e.x - 48f).roundToInt(), (e.y - 56f).roundToInt()),
                            dstSize = IntSize(96, 112)
                        )
                    }
                    EntityKind.POTHOLE -> {
                        drawImage(
                            image = sprLobang,
                            dstOffset = IntOffset((e.x - 48f).roundToInt(), (e.y - 48f).roundToInt()),
                            dstSize = IntSize(96, 96)
                        )
                    }
                    EntityKind.CART -> {
                        drawImage(
                            image = sprGerobak,
                            dstOffset = IntOffset((e.x - 58f).roundToInt(), (e.y - 62f).roundToInt()),
                            dstSize = IntSize(116, 124)
                        )
                    }
                    EntityKind.FUEL -> {
                        val pulse = (1f + sin(engine.elapsed * 6f) * 0.08f)
                        val sz = (78f * pulse).roundToInt()
                        drawImage(
                            image = sprBensin,
                            dstOffset = IntOffset((e.x - sz / 2f).roundToInt(), (e.y - sz / 2f).roundToInt()),
                            dstSize = IntSize(sz, sz)
                        )
                    }
                    EntityKind.COIN -> {
                        val pulse = (1f + sin(engine.elapsed * 7f) * 0.06f)
                        val sz = (66f * pulse).roundToInt()
                        drawImage(
                            image = sprKoin,
                            dstOffset = IntOffset((e.x - sz / 2f).roundToInt(), (e.y - sz / 2f).roundToInt()),
                            dstSize = IntSize(sz, sz)
                        )
                    }
                }
            }

            // 4. Horn shockwave
            engine.hornWave?.let { hw ->
                val alpha = (1f - hw.radius / hw.maxRadius).coerceIn(0f, 1f)
                drawCircle(
                    color = Color(0xFFFACC15).copy(alpha = alpha),
                    radius = hw.radius,
                    center = Offset(hw.x, hw.y),
                    style = Stroke(8f)
                )
            }

            // 5. Player Angkot sprite (sprite_angkot_biru.png)
            val blink = engine.invulnTimer > 0f && ((engine.invulnTimer * 12).toInt() % 2 == 0)
            if (!blink) {
                val liv = engine.currentLivery
                rotate(degrees = engine.playerTilt, pivot = Offset(engine.playerX, engine.playerY)) {
                    val szW = 166
                    val szH = 196
                    drawImage(
                        image = sprAngkot,
                        dstOffset = IntOffset((engine.playerX - szW / 2f).roundToInt(), (engine.playerY - szH / 2f).roundToInt()),
                        dstSize = IntSize(szW, szH),
                        colorFilter = if (liv.id == "biru") null else ColorFilter.tint(liv.body.copy(alpha = 0.28f))
                    )
                    // Route number badge on roof
                    drawRoundRect(
                        color = liv.trim,
                        topLeft = Offset(engine.playerX - 22f, engine.playerY - 12f),
                        size = Size(44f, 30f),
                        cornerRadius = CornerRadius(7f, 7f)
                    )
                    textPaint.textSize = 22f
                    textPaint.color = android.graphics.Color.WHITE
                    drawContext.canvas.nativeCanvas.drawText(liv.code, engine.playerX, engine.playerY + 11f, textPaint)
                }
            }

            // 6. Floating score / feedback texts
            engine.floatTexts.forEach { ft ->
                textPaint.textSize = 32f
                textPaint.color = android.graphics.Color.argb((ft.life.coerceIn(0f, 1f) * 255).toInt(), 255, 238, 88)
                drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, textPaint)
            }
        }

        // Top HUD & Touch Controls
        if (engine.mode == GameMode.PLAYING || engine.mode == GameMode.PAUSED) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudPill("Rp ${formatRp(engine.tripMoney.toInt())}", Color(0xFFFDE047))
                        HudPill("${engine.onboard.size}/${GameConfig.MAX_CAPACITY}", Color(0xFF7DD3FC))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(68.dp)
                                .height(14.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xCC0F172A))
                                .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(50))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth((engine.fuel / 100f).coerceIn(0f, 1f))
                                    .background(if (engine.fuel < 25f) Color(0xFFEF4444) else Color(0xFF22C55E))
                            )
                        }
                        HudPill("❤".repeat(engine.lives.coerceAtLeast(0)), Color.White)
                        IconButton(
                            onClick = { engine.mode = if (engine.mode == GameMode.PLAYING) GameMode.PAUSED else GameMode.PLAYING },
                            modifier = Modifier.size(34.dp).background(Color(0xCC0F172A), RoundedCornerShape(10.dp))
                        ) {
                            Text(if (engine.mode == GameMode.PLAYING) "⏸" else "▶", fontSize = 14.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlBtn("◀") { engine.steer(-1) }
                    ControlBtn("▶") { engine.steer(1) }
                }
                Button(
                    onClick = { engine.triggerHorn() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFACC15), contentColor = Color(0xFF0F172A)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(58.dp)
                ) {
                    Text("KLAKSON", fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldBtn("REM", Color(0xFFFB7185)) { engine.brakePressed = it }
                    HoldBtn("GAS", Color(0xFF34D399)) { engine.gasPressed = it }
                }
            }
        }

        if (engine.mode == GameMode.MENU && !showGarage) {
            OverlayCard {
                Text("ABANG ANGKOT", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("TRAVEL EDITION", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFDE047))
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("Dompet", "Rp ${formatRp(engine.bank)}", Modifier.weight(1f))
                    StatBox("Rekor", "Rp ${formatRp(engine.bestRun)}", Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GameConfig.liveries.forEachIndexed { idx, liv ->
                        val active = idx == engine.liveryIndex
                        Button(
                            onClick = { engine.selectLivery(idx) },
                            colors = ButtonDefaults.buttonColors(containerColor = liv.body),
                            contentPadding = PaddingValues(4.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .border(if (active) 2.dp else 0.dp, Color(0xFFFDE047), RoundedCornerShape(12.dp))
                        ) { Text(liv.code, fontWeight = FontWeight.Black, color = Color.White, fontSize = 13.sp) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { engine.startGame() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("MULAI NARIK!", fontWeight = FontWeight.Black, color = Color(0xFF0F172A)) }
                    Button(
                        onClick = { showGarage = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFACC15)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp)
                    ) { Text("Garasi", fontWeight = FontWeight.Black, color = Color(0xFF0F172A)) }
                }
                TextButton(onClick = { muted = !muted; SoundEffects.muted = muted }) {
                    Text(if (muted) "Suara: Mati" else "Suara: Aktif", color = Color(0xFFCBD5E1))
                }
            }
        }

        if (showGarage) {
            OverlayCard {
                Text("Garasi Angkot", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("Saldo: Rp ${formatRp(engine.bank)}", color = Color(0xFFFDE047), fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                UpgradeRow("Mesin Bore-Up", engine.engineLvl, 5, engine.upgradeCost(25000, engine.engineLvl), engine.bank) { engine.buyUpgrade("engine") }
                UpgradeRow("Tangki Besar", engine.tankLvl, 5, engine.upgradeCost(30000, engine.tankLvl), engine.bank) { engine.buyUpgrade("tank") }
                UpgradeRow("Klakson Telolet", engine.hornLvl, 5, engine.upgradeCost(20000, engine.hornLvl), engine.bank) { engine.buyUpgrade("horn") }
                UpgradeRow("Suspensi Empuk", engine.armorLvl, 3, engine.upgradeCost(40000, engine.armorLvl), engine.bank) { engine.buyUpgrade("armor") }
                Spacer(Modifier.height(12.dp))
                Button(onClick = { showGarage = false }, modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("Tutup", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (engine.mode == GameMode.PAUSED) {
            OverlayCard {
                Text("Ngetem Sebentar", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
                Spacer(Modifier.height(14.dp))
                Button(onClick = { engine.mode = GameMode.PLAYING }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("Lanjut Jalan", fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { engine.mode = GameMode.MENU }, modifier = Modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("Menu Utama", color = Color.White)
                }
            }
        }

        if (engine.mode == GameMode.GAME_OVER && !showGarage) {
            OverlayCard {
                Text("Narik Selesai!", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text(engine.gameOverReason, fontSize = 13.sp, color = Color(0xFFFB7185), textAlign = TextAlign.Center)
                if (engine.isNewRecord) {
                    Spacer(Modifier.height(6.dp))
                    Text("REKOR BARU!", color = Color(0xFF4ADE80), fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("Setoran", "Rp ${formatRp(engine.tripMoney.toInt())}", Modifier.weight(1f))
                    StatBox("Penumpang", "${engine.tripPassengers} org", Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { engine.startGame() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("NARIK LAGI!", fontWeight = FontWeight.Black, color = Color(0xFF0F172A)) }
                    Button(
                        onClick = { showGarage = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFACC15)),
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Garasi", fontWeight = FontWeight.Black, color = Color(0xFF0F172A)) }
                }
                TextButton(onClick = { engine.mode = GameMode.MENU }) {
                    Text("Kembali ke Menu", color = Color(0xFFCBD5E1))
                }
            }
        }
    }
}

@Composable
private fun HudPill(text: String, color: Color) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xCC0F172A))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 6.dp)
    ) { Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Black) }
}

@Composable
private fun ControlBtn(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xCC0F172A), contentColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(58.dp).border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(16.dp))
    ) { Text(label, fontSize = 22.sp, fontWeight = FontWeight.Black) }
}

@Composable
private fun HoldBtn(label: String, accent: Color, onHold: (Boolean) -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(width = 56.dp, height = 58.dp).clip(RoundedCornerShape(16.dp))
            .background(Color(0xCC0F172A)).border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures(onPress = { onHold(true); tryAwaitRelease(); onHold(false) })
            }
    ) { Text(label, color = accent, fontWeight = FontWeight.Black, fontSize = 12.sp) }
}

@Composable
private fun BoxScope.OverlayCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.align(Alignment.Center).padding(20.dp).fillMaxWidth().widthIn(max = 380.dp)
            .clip(RoundedCornerShape(24.dp)).background(Color(0xE00F172A))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp)).padding(20.dp),
        content = content
    )
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF1E293B)).padding(10.dp)) {
        Text(label, fontSize = 11.sp, color = Color(0xFF94A3B8))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color(0xFFFDE047))
    }
}

@Composable
private fun UpgradeRow(name: String, lvl: Int, max: Int, cost: Int, bank: Int, onBuy: () -> Unit) {
    val isMax = lvl >= max
    val canBuy = !isMax && bank >= cost
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1E293B)).padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$name (Lv $lvl/$max)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Button(onClick = onBuy, enabled = canBuy, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), shape = RoundedCornerShape(10.dp)) {
            Text(if (isMax) "MAX" else "Rp ${formatRp(cost)}", fontSize = 11.sp, fontWeight = FontWeight.Black)
        }
    }
}
